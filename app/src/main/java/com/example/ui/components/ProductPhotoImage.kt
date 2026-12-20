package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.util.ProductPhotoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads and caches a product photo from app-private internal storage asynchronously.
 * Renders [fallback] when [fileName] is blank or the file has not arrived yet.
 */
@Composable
fun ProductPhotoOrFallback(
    fileName: String,
    imageUpdatedAt: Long,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallback: @Composable () -> Unit
) {
    val context = LocalContext.current
    val bitmapState = produceState<Bitmap?>(initialValue = null, key1 = fileName, key2 = imageUpdatedAt) {
        value = if (fileName.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                ProductPhotoManager.loadBitmap(context, fileName)
            }
        }
    }
    val bmp = bitmapState.value
    if (bmp != null && !bmp.isRecycled) {
        val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
        Image(
            bitmap = imageBitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        fallback()
    }
}
