package com.example.printing

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

sealed interface PrintResult {
    data class Success(val message: String) : PrintResult
    data class Error(val message: String) : PrintResult
}

/**
 * Universal ticket printing manager compatible with:
 * - Any Android system printer (WiFi, USB, Mopria, or PDF) via PrintManager
 * - Any paired Bluetooth classic SPP ESC/POS thermal printer (58mm/80mm)
 * - Any LAN/WiFi raw TCP ESC/POS thermal printer (port 9100 by default)
 */
object TicketPrinterManager {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Returns true only when a real thermal printer is configured and ready for automatic printing on sale.
     * Prevents unwanted print-error popups when no Bluetooth or Wi-Fi printer is connected.
     */
    @SuppressLint("MissingPermission")
    fun isPrinterReadyForAutoPrint(context: Context, config: PrinterConfig): Boolean {
        return when (config.connectionType) {
            PrinterConnectionType.BLUETOOTH -> {
                if (config.bluetoothAddress.isBlank() || !hasBluetoothConnectPermission(context)) {
                    false
                } else {
                    val adapter = runCatching {
                        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                        bm?.adapter ?: @Suppress("DEPRECATION") BluetoothAdapter.getDefaultAdapter()
                    }.getOrNull()
                    adapter?.isEnabled == true
                }
            }
            PrinterConnectionType.NETWORK_TCP -> config.tcpHost.isNotBlank()
            PrinterConnectionType.SYSTEM_PRINT -> false
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedBluetoothPrinters(context: Context): List<PairedBluetoothPrinter> {
        if (!hasBluetoothConnectPermission(context)) return emptyList()
        val adapter: BluetoothAdapter? = runCatching {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            bm?.adapter ?: @Suppress("DEPRECATION") BluetoothAdapter.getDefaultAdapter()
        }.getOrNull()
        if (adapter == null || !adapter.isEnabled) return emptyList()
        return runCatching {
            adapter.bondedDevices.orEmpty()
                .map { device ->
                    PairedBluetoothPrinter(
                        name = runCatching { device.name }.getOrNull().orEmpty().ifBlank { "Impresora BT" },
                        address = device.address.orEmpty()
                    )
                }
                .filter { it.address.isNotBlank() }
                .sortedBy { it.name.lowercase() }
        }.getOrDefault(emptyList())
    }

    suspend fun printTicket(
        context: Context,
        config: PrinterConfig,
        ticket: FormattedTicket
    ): PrintResult {
        return when (config.connectionType) {
            PrinterConnectionType.SYSTEM_PRINT -> {
                withContext(Dispatchers.Main) {
                    printViaSystemManager(context, ticket, config.paperWidthChars)
                }
            }
            PrinterConnectionType.BLUETOOTH -> {
                withContext(Dispatchers.IO) {
                    printViaBluetooth(context, config.bluetoothAddress, ticket.escPosBytes)
                }
            }
            PrinterConnectionType.NETWORK_TCP -> {
                withContext(Dispatchers.IO) {
                    printViaNetworkTcp(config.tcpHost, config.tcpPort, ticket.escPosBytes)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun printViaBluetooth(
        context: Context,
        address: String,
        bytes: ByteArray
    ): PrintResult {
        if (!hasBluetoothConnectPermission(context)) {
            return PrintResult.Error("Otorga permiso de Bluetooth para imprimir en impresora térmica.")
        }
        val cleanAddr = address.trim()
        if (cleanAddr.isBlank()) {
            return PrintResult.Error("Selecciona una impresora Bluetooth en la configuración de impresora.")
        }
        val adapter: BluetoothAdapter = runCatching {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            bm?.adapter ?: @Suppress("DEPRECATION") BluetoothAdapter.getDefaultAdapter()
        }.getOrNull() ?: return PrintResult.Error("Este dispositivo no tiene Bluetooth disponible.")

        if (!adapter.isEnabled) {
            return PrintResult.Error("Activa el Bluetooth para conectar con la impresora de tickets.")
        }

        return runCatching {
            val device = adapter.getRemoteDevice(cleanAddr)
            runCatching { adapter.cancelDiscovery() }
            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.use { s ->
                s.connect()
                val out = s.outputStream
                out.write(bytes)
                out.flush()
            }
            PrintResult.Success("Ticket enviado a impresora Bluetooth.")
        }.getOrElse { err ->
            PrintResult.Error("No se pudo imprimir por Bluetooth: ${err.localizedMessage ?: "error de conexión"}")
        }
    }

    private fun printViaNetworkTcp(
        host: String,
        port: Int,
        bytes: ByteArray
    ): PrintResult {
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) {
            return PrintResult.Error("Escribe la dirección IP de la impresora de red (ej. 192.168.1.100).")
        }
        return runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(cleanHost, port.coerceIn(1, 65535)), 4_500)
                socket.soTimeout = 6_000
                val out = socket.getOutputStream()
                out.write(bytes)
                out.flush()
            }
            PrintResult.Success("Ticket enviado a $cleanHost:$port.")
        }.getOrElse { err ->
            PrintResult.Error("No se pudo conectar a la impresora $cleanHost:$port (${err.localizedMessage ?: "sin respuesta"}). ")
        }
    }

    private fun printViaSystemManager(
        context: Context,
        ticket: FormattedTicket,
        paperWidthChars: Int
    ): PrintResult {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return PrintResult.Error("El servicio de impresión no está disponible en este dispositivo.")

        return runCatching {
            val mediaSize = if (paperWidthChars >= 42) {
                PrintAttributes.MediaSize("THERMAL_80MM", "Ticket 80mm", 3150, 11000)
            } else {
                PrintAttributes.MediaSize("THERMAL_58MM", "Ticket 58mm", 2280, 11000)
            }
            val attrs = PrintAttributes.Builder()
                .setMediaSize(mediaSize)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()

            val adapter = ThermalTextPrintAdapter(ticket.title, ticket.lines, paperWidthChars)
            printManager.print(ticket.title, adapter, attrs)
            PrintResult.Success("Diálogo de impresión abierto para \"${ticket.title}\".")
        }.getOrElse { err ->
            PrintResult.Error("No se pudo abrir la impresión: ${err.localizedMessage ?: "error"}")
        }
    }

    /**
     * Lightweight PdfDocument-backed PrintDocumentAdapter (zero WebView leaks, API 24+).
     */
    private class ThermalTextPrintAdapter(
        private val jobTitle: String,
        private val lines: List<String>,
        private val paperWidthChars: Int
    ) : PrintDocumentAdapter() {
        private var currentAttrs: PrintAttributes? = null

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            currentAttrs = newAttributes
            val info = PrintDocumentInfo.Builder("$jobTitle.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            val is80mm = paperWidthChars >= 42
            val pageWidthPt = if (is80mm) 227 else 164 // ~80mm / ~58mm in PostScript points
            val marginPt = 10f
            val fontSize = if (is80mm) 7.5f else 6.6f
            val lineHeight = fontSize * 1.38f

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                textSize = fontSize
            }

            val totalContentHeight = (lines.size * lineHeight + marginPt * 3f).toInt().coerceAtLeast(180)
            val maxPageHeight = 792 // ~11in single roll chunk
            val pdfDoc = PdfDocument()

            try {
                if (totalContentHeight <= maxPageHeight) {
                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPt, totalContentHeight, 1).create()
                    val page = pdfDoc.startPage(pageInfo)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)
                    var y = marginPt + fontSize
                    lines.forEach { line ->
                        canvas.drawText(line, marginPt, y, paint)
                        y += lineHeight
                    }
                    pdfDoc.finishPage(page)
                } else {
                    val linesPerPage = ((maxPageHeight - marginPt * 2f) / lineHeight).toInt().coerceAtLeast(10)
                    val chunks = lines.chunked(linesPerPage)
                    chunks.forEachIndexed { idx, chunk ->
                        if (cancellationSignal?.isCanceled == true) {
                            callback.onWriteCancelled()
                            pdfDoc.close()
                            return
                        }
                        val chunkH = (chunk.size * lineHeight + marginPt * 2.5f).toInt().coerceAtLeast(120)
                        val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPt, chunkH, idx + 1).create()
                        val page = pdfDoc.startPage(pageInfo)
                        val canvas = page.canvas
                        canvas.drawColor(Color.WHITE)
                        var y = marginPt + fontSize
                        chunk.forEach { line ->
                            canvas.drawText(line, marginPt, y, paint)
                            y += lineHeight
                        }
                        pdfDoc.finishPage(page)
                    }
                }
                FileOutputStream(destination.fileDescriptor).use { out ->
                    pdfDoc.writeTo(out)
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.localizedMessage)
            } finally {
                pdfDoc.close()
            }
        }
    }
}
