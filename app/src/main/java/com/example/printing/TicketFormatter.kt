package com.example.printing

import com.example.data.BusinessSettings
import com.example.data.CashClosureEntity
import com.example.data.MovementEntity
import com.example.data.MovementType
import com.example.data.PaymentMethod
import com.example.data.ProductEntity
import java.io.ByteArrayOutputStream
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FormattedTicket(
    val title: String,
    val lines: List<String>,
    val escPosBytes: ByteArray
)

/**
 * Generates clean 58mm (32-col) and 80mm (48-col) thermal receipts in both plain text
 * (for Android PrintManager / PDF) and raw ESC/POS bytes (for Bluetooth SPP / TCP 9100).
 */
object TicketFormatter {
    private val dateTimeFmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    private val dateFmt = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    private fun lineSep(width: Int, ch: Char = '-'): String = ch.toString().repeat(width)

    private fun centerText(text: String, width: Int): String {
        val clean = text.trim()
        if (clean.length >= width) return clean.take(width)
        val padLeft = (width - clean.length) / 2
        return " ".repeat(padLeft) + clean
    }

    private fun row(left: String, right: String, width: Int): String {
        val r = right.trim()
        val maxLeft = (width - r.length - 1).coerceAtLeast(1)
        val l = if (left.length > maxLeft) left.take(maxLeft) else left
        val spaces = (width - l.length - r.length).coerceAtLeast(1)
        return l + " ".repeat(spaces) + r
    }

    private fun wrapText(text: String, width: Int): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        var remaining = clean
        while (remaining.length > width) {
            val cut = remaining.lastIndexOf(' ', width).let { if (it <= 0) width else it }
            result.add(remaining.substring(0, cut).trimEnd())
            remaining = remaining.substring(cut).trimStart()
        }
        if (remaining.isNotEmpty()) result.add(remaining)
        return result
    }

    private fun fmtMoney(amount: Double, currency: String): String {
        return "${String.format(Locale.US, "%.2f", amount)} $currency"
    }

    private fun fmtQty(qty: Double): String {
        return if (qty % 1.0 == 0.0) qty.toLong().toString()
        else String.format(Locale.US, "%.2f", qty).trimEnd('0').trimEnd('.')
    }

    private fun toAsciiSafe(text: String): String {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFD)
        return normalized
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace("·", "-")
            .replace("—", "-")
            .replace("–", "-")
            .replace("•", "*")
            .replace("¿", "")
            .replace("¡", "")
            .replace(Regex("[^\\x20-\\x7E]"), "")
    }

    private fun buildEscPosBytes(
        headerTitle: String,
        headerSubLines: List<String>,
        bodyLines: List<String>,
        footerLines: List<String>
    ): ByteArray {
        val out = ByteArrayOutputStream()
        fun raw(vararg bytes: Int) {
            bytes.forEach { out.write(it) }
        }
        fun writeLine(line: String) {
            out.write(toAsciiSafe(line).toByteArray(Charsets.US_ASCII))
            out.write('\n'.code)
        }

        // ESC @ - Initialize printer
        raw(0x1B, 0x40)
        // Center alignment + Bold + Double height for business title
        raw(0x1B, 0x61, 0x01)
        raw(0x1B, 0x45, 0x01)
        raw(0x1D, 0x21, 0x11)
        writeLine(headerTitle.take(24))
        raw(0x1D, 0x21, 0x00)
        raw(0x1B, 0x45, 0x00)
        headerSubLines.forEach { writeLine(it) }

        // Left alignment for body
        raw(0x1B, 0x61, 0x00)
        bodyLines.forEach { line ->
            if (line.startsWith("**")) {
                raw(0x1B, 0x45, 0x01)
                writeLine(line.removePrefix("**"))
                raw(0x1B, 0x45, 0x00)
            } else {
                writeLine(line)
            }
        }

        // Center footer
        if (footerLines.isNotEmpty()) {
            raw(0x1B, 0x61, 0x01)
            footerLines.forEach { writeLine(it) }
        }

        // Feed & partial cut
        out.write("\n\n\n\n".toByteArray(Charsets.US_ASCII))
        raw(0x1D, 0x56, 0x42, 0x00)
        return out.toByteArray()
    }

    private fun buildPlainLines(
        headerTitle: String,
        headerSubLines: List<String>,
        bodyLines: List<String>,
        footerLines: List<String>,
        width: Int
    ): List<String> {
        return buildList {
            add(centerText(headerTitle.uppercase(Locale.getDefault()), width))
            headerSubLines.forEach { add(centerText(it, width)) }
            bodyLines.forEach { add(it.removePrefix("**")) }
            footerLines.forEach { add(centerText(it, width)) }
        }
    }

    private fun businessHeaderSubLines(settings: BusinessSettings, width: Int): List<String> {
        return buildList {
            if (settings.businessType.isNotBlank()) add(settings.businessType.take(width))
            if (settings.address.isNotBlank()) addAll(wrapText(settings.address, width))
            if (settings.phone.isNotBlank()) add("Tel: ${settings.phone}".take(width))
        }
    }

    fun formatSaleTicket(
        settings: BusinessSettings,
        ticket: SaleTicketData,
        width: Int
    ): FormattedTicket {
        val cur = settings.currencySymbol
        val headerTitle = settings.businessName.ifBlank { "Mi Mercado" }
        val headerSubs = businessHeaderSubLines(settings, width)
        val body = buildList {
            add(lineSep(width, '='))
            add("**" + centerText("TICKET DE VENTA", width))
            add(lineSep(width, '-'))
            add(row("Ticket:", ticket.ticketNumber, width))
            add(row("Fecha:", dateTimeFmt.format(Date(ticket.timestamp)), width))
            if (ticket.cashierName.isNotBlank()) {
                add(row("Atendio:", ticket.cashierName.take(width - 9), width))
            }
            add(lineSep(width, '-'))
            add(row("PRODUCTO / CANT x PRECIO", "IMPORTE", width))
            add(lineSep(width, '-'))
            ticket.items.forEach { item ->
                wrapText(item.name, width).forEach { add(it) }
                val qtyStr = "${fmtQty(item.quantity)} ${item.unit} x ${String.format(Locale.US, "%.2f", item.unitPrice)}"
                add(row("  $qtyStr", fmtMoney(item.lineTotal, cur), width))
            }
            add(lineSep(width, '-'))
            if (ticket.discountAmount > 0.005) {
                add(row("Subtotal:", fmtMoney(ticket.subtotal, cur), width))
                add(row("Descuento:", "-${fmtMoney(ticket.discountAmount, cur)}", width))
            }
            add("**" + row("TOTAL:", fmtMoney(ticket.total, cur), width))
            add(lineSep(width, '='))
            add(row("Forma de pago:", ticket.paymentMethod.label, width))
            when (ticket.paymentMethod) {
                PaymentMethod.CASH -> {
                    add(row("Pago en efectivo:", fmtMoney(ticket.cashAmount, cur), width))
                }
                PaymentMethod.TRANSFER -> {
                    add(row("Transferencia:", fmtMoney(ticket.transferAmount, cur), width))
                }
                PaymentMethod.MIXED -> {
                    add(row("Efectivo:", fmtMoney(ticket.cashAmount, cur), width))
                    add(row("Transferencia:", fmtMoney(ticket.transferAmount, cur), width))
                }
            }
            if (ticket.tenderedAmount != null && ticket.tenderedAmount > 0.0) {
                add(row("Recibido (billete):", fmtMoney(ticket.tenderedAmount, cur), width))
                add("**" + row("CAMBIO:", fmtMoney(ticket.changeAmount, cur), width))
            } else if (ticket.paymentMethod != PaymentMethod.TRANSFER && ticket.changeAmount > 0.0) {
                add("**" + row("CAMBIO:", fmtMoney(ticket.changeAmount, cur), width))
            }
            if (ticket.note.isNotBlank()) {
                add(lineSep(width, '-'))
                addAll(wrapText("Nota: ${ticket.note}", width))
            }
            add(lineSep(width, '-'))
        }
        val footer = listOf("Gracias por su compra!", "Conserve su ticket")
        return FormattedTicket(
            title = "Ticket Venta ${ticket.ticketNumber}",
            lines = buildPlainLines(headerTitle, headerSubs, body, footer, width),
            escPosBytes = buildEscPosBytes(headerTitle, headerSubs, body, footer)
        )
    }

    fun formatInventoryTicket(
        settings: BusinessSettings,
        products: List<ProductEntity>,
        width: Int
    ): FormattedTicket {
        val cur = settings.currencySymbol
        val headerTitle = settings.businessName.ifBlank { "Mi Mercado" }
        val headerSubs = businessHeaderSubLines(settings, width)
        val totalCost = products.sumOf { it.stockCostValue }
        val totalSale = products.sumOf { it.stockSaleValue }
        val lowCount = products.count { it.isLowStock }

        val body = buildList {
            add(lineSep(width, '='))
            add("**" + centerText("REPORTE DE INVENTARIO", width))
            add(row("Fecha:", dateTimeFmt.format(Date()), width))
            add(row("Productos:", products.size.toString(), width))
            add(row("Bajo stock:", lowCount.toString(), width))
            add(lineSep(width, '-'))
            products.sortedBy { it.name.lowercase(Locale.getDefault()) }.forEach { p ->
                val flag = if (p.isOutOfStock) " [AGOT]" else if (p.isLowStock) " [BAJO]" else ""
                wrapText("${p.name}$flag", width).forEach { add(it) }
                add(
                    row(
                        "  ${fmtQty(p.stock)} ${p.unit} (${p.category.take(10)})",
                        fmtMoney(p.salePrice, cur),
                        width
                    )
                )
            }
            add(lineSep(width, '='))
            add(row("Valor costo:", fmtMoney(totalCost, cur), width))
            add("**" + row("Valor venta:", fmtMoney(totalSale, cur), width))
            add(lineSep(width, '-'))
        }
        val footer = listOf("Fin de reporte de inventario")
        return FormattedTicket(
            title = "Inventario ${dateFmt.format(Date())}",
            lines = buildPlainLines(headerTitle, headerSubs, body, footer, width),
            escPosBytes = buildEscPosBytes(headerTitle, headerSubs, body, footer)
        )
    }

    fun formatCashClosureTicket(
        settings: BusinessSettings,
        closure: CashClosureEntity,
        movements: List<MovementEntity>,
        width: Int
    ): FormattedTicket {
        val cur = settings.currencySymbol
        val headerTitle = settings.businessName.ifBlank { "Mi Mercado" }
        val headerSubs = businessHeaderSubLines(settings, width)
        val salesInWindow = movements.filter {
            it.type == MovementType.SALE &&
                it.dateKey == closure.dateKey &&
                it.timestamp >= closure.startedAt &&
                it.timestamp <= closure.closedAt
        }
        val cashSales = salesInWindow.sumOf { it.cashAmount.takeIf { c -> c > 0.0 || it.transferAmount > 0.0 } ?: it.totalAmount }
        val transferSales = salesInWindow.sumOf { it.transferAmount }
        val expectedDrawerCash = closure.openingCash + cashSales

        val body = buildList {
            add(lineSep(width, '='))
            add("**" + centerText("CIERRE DE CAJA", width))
            add(row("Fecha:", closure.dateKey, width))
            add(row("Apertura:", timeFmt.format(Date(closure.startedAt)), width))
            add(row("Cierre:", timeFmt.format(Date(closure.closedAt)), width))
            if (closure.closedByName.isNotBlank()) {
                add(row("Responsable:", closure.closedByName.take(width - 13), width))
            }
            add(lineSep(width, '-'))
            add(row("Fondo inicial:", fmtMoney(closure.openingCash, cur), width))
            add(row("Tickets venta:", closure.saleTicketsCount.toString(), width))
            add(row("Unidades vend.:", fmtQty(closure.unitsSold), width))
            add(lineSep(width, '-'))
            add("**" + row("VENTAS TOTAL:", fmtMoney(closure.totalSales, cur), width))
            add(row("  En efectivo:", fmtMoney(cashSales, cur), width))
            add(row("  Transferencia:", fmtMoney(transferSales, cur), width))
            add(row("Mermas:", fmtMoney(closure.totalShrinkage, cur), width))
            add(row("Ganancia neta:", fmtMoney(closure.netProfit, cur), width))
            add(lineSep(width, '-'))
            add("**" + row("Efectivo esperado:", fmtMoney(expectedDrawerCash, cur), width))
            if (closure.countedCash != null) {
                add(row("Efectivo contado:", fmtMoney(closure.countedCash, cur), width))
                val diff = closure.countedCash - expectedDrawerCash
                val diffSign = if (diff > 0.0) "+" else ""
                add("**" + row("Diferencia:", "$diffSign${fmtMoney(diff, cur)}", width))
            }
            if (closure.note.isNotBlank()) {
                add(lineSep(width, '-'))
                addAll(wrapText("Nota: ${closure.note}", width))
            }
            add(lineSep(width, '='))
        }
        val footer = listOf("Cierre registrado correctamente")
        return FormattedTicket(
            title = "Cierre de Caja ${closure.dateKey}",
            lines = buildPlainLines(headerTitle, headerSubs, body, footer, width),
            escPosBytes = buildEscPosBytes(headerTitle, headerSubs, body, footer)
        )
    }

    fun formatDailySalesTicket(
        settings: BusinessSettings,
        dateKey: String,
        salesMovements: List<MovementEntity>,
        cashierFilter: String?,
        width: Int
    ): FormattedTicket {
        val cur = settings.currencySymbol
        val headerTitle = settings.businessName.ifBlank { "Mi Mercado" }
        val headerSubs = businessHeaderSubLines(settings, width)
        val sortedSales = salesMovements
            .filter { it.type == MovementType.SALE }
            .sortedBy { it.timestamp }
        val totalSales = sortedSales.sumOf { it.totalAmount }
        val totalCash = sortedSales.sumOf {
            if (it.cashAmount > 0.0 || it.transferAmount > 0.0) it.cashAmount else it.totalAmount
        }
        val totalTransfer = sortedSales.sumOf { it.transferAmount }
        val ticketGroups = sortedSales.groupBy { it.timestamp }.entries.sortedBy { it.key }

        val body = buildList {
            add(lineSep(width, '='))
            add("**" + centerText("VENTAS DEL DIA", width))
            add(row("Fecha:", dateKey, width))
            add(row("Emitido:", timeFmt.format(Date()), width))
            if (!cashierFilter.isNullOrBlank()) {
                add(row("Usuario:", cashierFilter.take(width - 9), width))
            }
            add(row("Tickets:", ticketGroups.size.toString(), width))
            add(lineSep(width, '-'))
            if (ticketGroups.isEmpty()) {
                add(centerText("Sin ventas registradas", width))
            } else {
                ticketGroups.forEachIndexed { idx, (ts, lines) ->
                    val ticketTotal = lines.sumOf { it.totalAmount }
                    val method = lines.first().paymentMethod.shortLabel
                    add("**" + row("#${idx + 1} ${timeFmt.format(Date(ts))} [$method]", fmtMoney(ticketTotal, cur), width))
                    lines.forEach { m ->
                        val itemLine = "  ${fmtQty(m.quantity)} ${m.unit} ${m.productName}"
                        add(row(itemLine, String.format(Locale.US, "%.2f", m.totalAmount), width))
                    }
                }
            }
            add(lineSep(width, '='))
            add(row("Efectivo:", fmtMoney(totalCash, cur), width))
            add(row("Transferencia:", fmtMoney(totalTransfer, cur), width))
            add("**" + row("TOTAL DEL DIA:", fmtMoney(totalSales, cur), width))
            add(lineSep(width, '-'))
        }
        val footer = listOf("Fin de reporte de ventas")
        return FormattedTicket(
            title = "Ventas del Dia $dateKey",
            lines = buildPlainLines(headerTitle, headerSubs, body, footer, width),
            escPosBytes = buildEscPosBytes(headerTitle, headerSubs, body, footer)
        )
    }

    fun formatTestTicket(settings: BusinessSettings, config: PrinterConfig): FormattedTicket {
        val width = config.paperWidthChars
        val headerTitle = settings.businessName.ifBlank { "Mi Mercado" }
        val headerSubs = businessHeaderSubLines(settings, width)
        val body = listOf(
            lineSep(width, '='),
            "**" + centerText("PRUEBA DE IMPRESORA", width),
            lineSep(width, '-'),
            row("Fecha:", dateTimeFmt.format(Date()), width),
            row("Modo:", config.connectionType.label.take(width - 6), width),
            row("Ancho:", "${if (width >= 42) "80mm" else "58mm"} ($width col)", width),
            lineSep(width, '-'),
            centerText("Impresion correcta!", width),
            lineSep(width, '=')
        )
        val footer = listOf("Mercadito POS")
        return FormattedTicket(
            title = "Prueba de Impresora",
            lines = buildPlainLines(headerTitle, headerSubs, body, footer, width),
            escPosBytes = buildEscPosBytes(headerTitle, headerSubs, body, footer)
        )
    }
}
