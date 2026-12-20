package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Local storage, compression, caching, and LAN sync Base64 encoding for product photos.
 * Uses Android's built-in API 24+ APIs (android.util.Base64, ExifInterface, BitmapFactory).
 */
object ProductPhotoManager {
    private const val PHOTOS_DIR = "product_photos"
    private const val CAMERA_CACHE_DIR = "camera"
    private const val MAX_DIMENSION_PX = 720
    private const val JPEG_QUALITY = 72

    private val bitmapCache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return value.byteCount / 1024
        }
    }

    fun photosDir(context: Context): File {
        return File(context.applicationContext.filesDir, PHOTOS_DIR).apply { mkdirs() }
    }

    fun photoFile(context: Context, fileName: String): File? {
        val clean = sanitizeFileName(fileName) ?: return null
        return File(photosDir(context), clean)
    }

    fun createCameraCaptureTarget(context: Context): Pair<File, Uri> {
        val cacheDir = File(context.applicationContext.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
        val file = File(cacheDir, "cap_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(
            context.applicationContext,
            "${context.applicationContext.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    /**
     * Reads, rotates (EXIF), scales down (max 720px), compresses to JPEG, and saves into internal storage.
     * Returns the generated file name on success.
     */
    fun savePhotoFromUri(context: Context, sourceUri: Uri): Result<String> = runCatching {
        val appContext = context.applicationContext
        val rawBytes = appContext.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
            ?: error("No se pudo leer la imagen seleccionada.")
        saveCompressedBytes(appContext, rawBytes)
    }

    fun savePhotoFromFile(context: Context, file: File): Result<String> = runCatching {
        require(file.exists() && file.length() > 0L) { "La foto tomada está vacía." }
        val rawBytes = file.readBytes()
        val saved = saveCompressedBytes(context.applicationContext, rawBytes)
        runCatching { file.delete() }
        saved
    }

    private fun saveCompressedBytes(context: Context, rawBytes: ByteArray): String {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "El archivo no es una imagen válida." }

        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION_PX)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: error("No se pudo decodificar la imagen.")

        val rotationDegrees = readExifRotation(rawBytes)
        val rotated = if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val scaled = scaleDownIfNeeded(rotated, MAX_DIMENSION_PX).also {
            if (it !== rotated) rotated.recycle()
        }

        val fileName = "prod_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
        val outFile = File(photosDir(context), fileName)
        FileOutputStream(outFile).use { fos ->
            val ok = scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
            fos.flush()
            require(ok) { "No se pudo guardar la fotografía." }
        }
        bitmapCache.put(fileName, scaled)
        return fileName
    }

    fun loadBitmap(context: Context, fileName: String): Bitmap? {
        val clean = sanitizeFileName(fileName) ?: return null
        bitmapCache.get(clean)?.let { if (!it.isRecycled) return it }
        val file = File(photosDir(context), clean)
        if (!file.exists() || file.length() == 0L) return null
        val bmp = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull() ?: return null
        bitmapCache.put(clean, bmp)
        return bmp
    }

    fun deletePhoto(context: Context, fileName: String) {
        val clean = sanitizeFileName(fileName) ?: return
        bitmapCache.remove(clean)
        runCatching {
            val file = File(photosDir(context), clean)
            if (file.exists()) file.delete()
        }
    }

    fun encodePhotosToBase64Map(
        context: Context,
        fileNames: Collection<String>
    ): Map<String, String> {
        val out = linkedMapOf<String, String>()
        val dir = photosDir(context)
        fileNames.forEach { raw ->
            val clean = sanitizeFileName(raw) ?: return@forEach
            if (out.containsKey(clean)) return@forEach
            val file = File(dir, clean)
            if (file.exists() && file.length() in 1..(2 * 1024 * 1024)) {
                runCatching {
                    val bytes = file.readBytes()
                    out[clean] = Base64.encodeToString(bytes, Base64.NO_WRAP)
                }
            }
        }
        return out
    }

    fun writeSyncedPhotosFromBase64Map(
        context: Context,
        photosMap: Map<String, String>
    ): Int {
        if (photosMap.isEmpty()) return 0
        var written = 0
        val dir = photosDir(context)
        photosMap.forEach { (rawName, b64) ->
            val clean = sanitizeFileName(rawName) ?: return@forEach
            if (b64.isBlank()) return@forEach
            val dest = File(dir, clean)
            if (dest.exists() && dest.length() > 0L) return@forEach
            runCatching {
                val bytes = Base64.decode(b64, Base64.NO_WRAP)
                if (bytes.isNotEmpty()) {
                    val tmp = File(dir, "$clean.tmp")
                    FileOutputStream(tmp).use { it.write(bytes) }
                    if (tmp.renameTo(dest)) {
                        bitmapCache.remove(clean)
                        written++
                    } else {
                        dest.writeBytes(bytes)
                        tmp.delete()
                        bitmapCache.remove(clean)
                        written++
                    }
                }
            }
        }
        return written
    }

    fun sanitizeFileName(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains("..")) return null
        if (!trimmed.endsWith(".jpg", ignoreCase = true) && !trimmed.endsWith(".jpeg", ignoreCase = true) && !trimmed.endsWith(".png", ignoreCase = true)) {
            return null
        }
        return trimmed
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = maxOf(width, height)
        while ((largest / inSampleSize) > maxDim * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val largest = maxOf(src.width, src.height)
        if (largest <= maxDim) return src
        val ratio = maxDim.toFloat() / largest.toFloat()
        val newW = (src.width * ratio).toInt().coerceAtLeast(1)
        val newH = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, newW, newH, true)
    }

    private fun readExifRotation(bytes: ByteArray): Float {
        return runCatching {
            val orientation = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                ExifInterface(bytes.inputStream()).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } else {
                ExifInterface.ORIENTATION_NORMAL
            }
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
    }
}
