package com.example.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.BusinessSettings
import com.example.data.MovementEntity
import com.example.data.MovementType
import com.example.data.ProductEntity
import com.example.ui.BusinessOverview
import com.example.ui.DailySummary
import com.example.ui.ReasonBreakdown
import com.example.ui.TopProductSale
import com.example.util.FormatUtils
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    private val brandGreen = Color.parseColor("#0F2C59")
    private val deepGreen = Color.parseColor("#0A1E3D")
    private val softCream = Color.parseColor("#F4F7FB")
    private val softRow = Color.parseColor("#EEF3F9")
    private val hairline = Color.parseColor("#D4DFEC")
    private val inkDark = Color.parseColor("#0E1B2E")
    private val inkMuted = Color.parseColor("#52647D")
    private val mermaRed = Color.parseColor("#B83227")
    private val mermaBg = Color.parseColor("#FDE7E5")
    private val tealPositive = Color.parseColor("#0B6E75")
    private val tealBg = Color.parseColor("#D8F0F2")
    private val amberWarn = Color.parseColor("#AD6800")
    private val amberBg = Color.parseColor("#FEF3D8")

    fun generateDailyReport(
        context: Context,
        settings: BusinessSettings,
        summary: DailySummary,
        movements: List<MovementEntity>,
        shrinkageByReason: List<ReasonBreakdown>,
        topProducts: List<TopProductSale>
    ): File {
        val doc = PdfDocument()
        val sym = settings.currencySymbol
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = drawHeader(
            canvas = canvas,
            settings = settings,
            title = "Reporte Diario de Operación",
            subtitle = FormatUtils.dateKeyToFullSpanish(summary.dateKey)
        )

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 52f) {
                drawFooter(canvas, pageNumber)
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = drawMiniHeader(canvas, settings.businessName, "Reporte Diario · ${summary.dateKey}")
            }
        }

        // KPI Cards (2 rows x 3 cols)
        val cardGap = 10f
        val cardWidth = (CONTENT_WIDTH - cardGap * 2) / 3f
        val cardHeight = 56f

        drawKpiCard(
            canvas, MARGIN, y, cardWidth, cardHeight,
            "VENTAS TOTALES", FormatUtils.currency(summary.salesRevenue, sym),
            "${summary.saleCount} venta(s)", brandGreen
        )
        drawKpiCard(
            canvas, MARGIN + cardWidth + cardGap, y, cardWidth, cardHeight,
            "GANANCIA BRUTA", FormatUtils.currency(summary.grossProfit, sym),
            "Costo: ${FormatUtils.currency(summary.costOfGoodsSold, sym)}", tealPositive
        )
        drawKpiCard(
            canvas, MARGIN + (cardWidth + cardGap) * 2, y, cardWidth, cardHeight,
            "MERMAS DEL DÍA", FormatUtils.currency(summary.shrinkageCost, sym),
            "${summary.shrinkageCount} registro(s)", mermaRed
        )
        y += cardHeight + 10f

        drawKpiCard(
            canvas, MARGIN, y, cardWidth, cardHeight,
            "GANANCIA NETA", FormatUtils.currency(summary.netProfit, sym),
            "Margen: ${FormatUtils.percent(summary.profitMarginPercent)}",
            if (summary.netProfit >= 0) brandGreen else mermaRed,
            highlight = true
        )
        drawKpiCard(
            canvas, MARGIN + cardWidth + cardGap, y, cardWidth, cardHeight,
            "INVERSIÓN / SURTIDO", FormatUtils.currency(summary.restockCost, sym),
            "Entradas de stock", inkDark
        )
        drawKpiCard(
            canvas, MARGIN + (cardWidth + cardGap) * 2, y, cardWidth, cardHeight,
            "MOVIMIENTOS", summary.movementCount.toString(),
            "Registrados hoy", inkDark
        )
        y += cardHeight + 20f

        // Shrinkage breakdown section
        if (shrinkageByReason.isNotEmpty()) {
            ensureSpace(40f + shrinkageByReason.size * 22f)
            y = drawSectionTitle(canvas, y, "Desglose de Mermas por Motivo")
            shrinkageByReason.forEach { item ->
                ensureSpace(24f)
                val barX = MARGIN + 195f
                val barW = 190f
                val textPaint = paint(9.5f, inkDark, false)
                canvas.drawText(truncate(item.reason, 32), MARGIN + 4f, y + 12f, textPaint)

                // Track
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = softRow }
                canvas.drawRoundRect(RectF(barX, y + 4f, barX + barW, y + 13f), 4f, 4f, bgPaint)
                // Fill
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mermaRed }
                val fillW = (barW * item.share).coerceAtLeast(4f)
                canvas.drawRoundRect(RectF(barX, y + 4f, barX + fillW, y + 13f), 4f, 4f, fillPaint)

                val valPaint = paint(9.5f, mermaRed, true).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText(
                    "${FormatUtils.currency(item.cost, sym)} (${FormatUtils.percent(item.share * 100.0)})",
                    PAGE_WIDTH - MARGIN,
                    y + 12f,
                    valPaint
                )
                y += 22f
            }
            y += 12f
        }

        // Top products sold
        if (topProducts.isNotEmpty()) {
            ensureSpace(44f + topProducts.size * 20f)
            y = drawSectionTitle(canvas, y, "Productos Más Vendidos")
            y = drawTableHeader(
                canvas, y,
                listOf("Producto" to MARGIN + 6f, "Cantidad" to MARGIN + 260f, "Ingreso" to MARGIN + 390f, "Ganancia" to PAGE_WIDTH - MARGIN - 6f),
                rightAlignLastTwo = true
            )
            topProducts.forEachIndexed { idx, prod ->
                ensureSpace(22f)
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, Paint().apply { color = softRow })
                }
                canvas.drawText(truncate(prod.productName, 36), MARGIN + 6f, y + 13.5f, paint(9.5f, inkDark))
                canvas.drawText("${FormatUtils.quantity(prod.quantity)} ${prod.unit}", MARGIN + 260f, y + 13.5f, paint(9.5f, inkMuted))
                canvas.drawText(FormatUtils.currency(prod.revenue, sym), MARGIN + 390f, y + 13.5f, paint(9.5f, inkDark, true).apply { textAlign = Paint.Align.RIGHT })
                canvas.drawText(FormatUtils.currency(prod.profit, sym), PAGE_WIDTH - MARGIN - 6f, y + 13.5f, paint(9.5f, tealPositive, true).apply { textAlign = Paint.Align.RIGHT })
                y += 20f
            }
            y += 14f
        }

        // Full movement log
        ensureSpace(50f)
        y = drawSectionTitle(canvas, y, "Detalle de Movimientos (${movements.size})")
        if (movements.isEmpty()) {
            canvas.drawText(
                "No se registraron movimientos en esta fecha.",
                MARGIN + 6f, y + 16f, paint(10f, inkMuted)
            )
            y += 28f
        } else {
            y = drawMovementTableHeader(canvas, y)
            movements.forEachIndexed { idx, m ->
                ensureSpace(24f)
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, Paint().apply { color = softRow })
                }
                canvas.drawText(FormatUtils.timeOnly(m.timestamp), MARGIN + 4f, y + 14.5f, paint(8.5f, inkMuted))

                val (badgeColor, badgeBg) = when (m.type) {
                    MovementType.SALE -> tealPositive to tealBg
                    MovementType.SHRINKAGE -> mermaRed to mermaBg
                    MovementType.RESTOCK, MovementType.ADJUSTMENT_IN -> brandGreen to Color.parseColor("#E1EAF6")
                    MovementType.ADJUSTMENT_OUT -> amberWarn to amberBg
                }
                val badgeRect = RectF(MARGIN + 38f, y + 4.5f, MARGIN + 88f, y + 17.5f)
                canvas.drawRoundRect(badgeRect, 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeBg })
                canvas.drawText(m.type.badge, badgeRect.centerX(), y + 13.8f, paint(6.8f, badgeColor, true).apply { textAlign = Paint.Align.CENTER })

                canvas.drawText(truncate(m.productName, 26), MARGIN + 94f, y + 14.5f, paint(8.5f, inkDark, true))
                val sign = if (m.type.isOutgoing) "-" else "+"
                canvas.drawText("$sign${FormatUtils.quantity(m.quantity)} ${m.unit}", MARGIN + 245f, y + 14.5f, paint(8.5f, inkDark))
                canvas.drawText(truncate(m.reason.ifBlank { "—" }, 24), MARGIN + 312f, y + 14.5f, paint(8f, inkMuted))

                val amountText = FormatUtils.currency(m.totalAmount, sym)
                canvas.drawText(amountText, PAGE_WIDTH - MARGIN - 54f, y + 14.5f, paint(8.5f, inkDark, true).apply { textAlign = Paint.Align.RIGHT })

                val profitText = when (m.type) {
                    MovementType.SALE -> "+${FormatUtils.currency(m.profit, sym)}"
                    MovementType.SHRINKAGE -> FormatUtils.currency(m.profit, sym)
                    else -> "—"
                }
                val profitColor = when {
                    m.profit > 0 -> tealPositive
                    m.profit < 0 -> mermaRed
                    else -> inkMuted
                }
                canvas.drawText(profitText, PAGE_WIDTH - MARGIN - 4f, y + 14.5f, paint(8f, profitColor, true).apply { textAlign = Paint.Align.RIGHT })
                y += 22f
            }
        }

        drawFooter(canvas, pageNumber)
        doc.finishPage(page)

        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(reportsDir, "reporte_diario_${summary.dateKey}.pdf")
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        return file
    }

    fun generateInventoryReport(
        context: Context,
        settings: BusinessSettings,
        products: List<ProductEntity>,
        overview: BusinessOverview
    ): File {
        val doc = PdfDocument()
        val sym = settings.currencySymbol
        val today = SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale("es", "MX")).format(Date())
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = drawHeader(canvas, settings, "Inventario General de Productos", "Corte al $today")

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 52f) {
                drawFooter(canvas, pageNumber)
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = drawMiniHeader(canvas, settings.businessName, "Inventario General · $stamp")
            }
        }

        val cardGap = 10f
        val cardWidth = (CONTENT_WIDTH - cardGap * 2) / 3f
        val cardHeight = 56f
        drawKpiCard(canvas, MARGIN, y, cardWidth, cardHeight, "PRODUCTOS", overview.productCount.toString(), "${overview.lowStockCount} en stock bajo", brandGreen)
        drawKpiCard(canvas, MARGIN + cardWidth + cardGap, y, cardWidth, cardHeight, "VALOR A COSTO", FormatUtils.currency(overview.inventoryCostValue, sym), "Capital invertido", inkDark)
        drawKpiCard(canvas, MARGIN + (cardWidth + cardGap) * 2, y, cardWidth, cardHeight, "VALOR DE VENTA", FormatUtils.currency(overview.inventorySaleValue, sym), "Ganancia est.: ${FormatUtils.currency(overview.potentialProfit, sym)}", tealPositive, highlight = true)
        y += cardHeight + 20f

        y = drawSectionTitle(canvas, y, "Existencias por Producto (${products.size})")
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, Paint().apply { color = brandGreen })
        canvas.drawText("Producto", MARGIN + 6f, y + 14.5f, paint(8.5f, Color.WHITE, true))
        canvas.drawText("Categoría", MARGIN + 175f, y + 14.5f, paint(8.5f, Color.WHITE, true))
        canvas.drawText("Stock", MARGIN + 265f, y + 14.5f, paint(8.5f, Color.WHITE, true))
        canvas.drawText("Costo", MARGIN + 355f, y + 14.5f, paint(8.5f, Color.WHITE, true).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText("Venta", MARGIN + 425f, y + 14.5f, paint(8.5f, Color.WHITE, true).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText("Val. Costo", PAGE_WIDTH - MARGIN - 6f, y + 14.5f, paint(8.5f, Color.WHITE, true).apply { textAlign = Paint.Align.RIGHT })
        y += 22f

        if (products.isEmpty()) {
            canvas.drawText("No hay productos registrados en el inventario.", MARGIN + 6f, y + 18f, paint(10f, inkMuted))
        } else {
            products.forEachIndexed { idx, p ->
                ensureSpace(22f)
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, Paint().apply { color = softRow })
                }
                canvas.drawText(truncate(p.name, 28), MARGIN + 6f, y + 13.5f, paint(8.8f, inkDark, true))
                canvas.drawText(truncate(p.category, 14), MARGIN + 175f, y + 13.5f, paint(8.5f, inkMuted))
                val stockColor = if (p.isLowStock) mermaRed else inkDark
                val stockFlag = if (p.isLowStock) " (!)" else ""
                canvas.drawText("${FormatUtils.quantity(p.stock)} ${p.unit}$stockFlag", MARGIN + 265f, y + 13.5f, paint(8.5f, stockColor, p.isLowStock))
                canvas.drawText(FormatUtils.currency(p.costPrice, sym), MARGIN + 355f, y + 13.5f, paint(8.5f, inkMuted).apply { textAlign = Paint.Align.RIGHT })
                canvas.drawText(FormatUtils.currency(p.salePrice, sym), MARGIN + 425f, y + 13.5f, paint(8.5f, inkDark).apply { textAlign = Paint.Align.RIGHT })
                canvas.drawText(FormatUtils.currency(p.stockCostValue, sym), PAGE_WIDTH - MARGIN - 6f, y + 13.5f, paint(8.5f, brandGreen, true).apply { textAlign = Paint.Align.RIGHT })
                y += 20f
            }
        }

        drawFooter(canvas, pageNumber)
        doc.finishPage(page)

        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(reportsDir, "inventario_$stamp.pdf")
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        return file
    }

    fun generateCashClosureReport(
        context: Context,
        settings: BusinessSettings,
        closure: com.example.data.CashClosureEntity,
        includeAdminFinancials: Boolean
    ): File {
        val doc = PdfDocument()
        val sym = settings.currencySymbol
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
        val fullFmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US)
        val items = com.example.data.CashClosureCodec.decodeBreakdown(closure.breakdownJson)
        val categoryTotals = items
            .groupBy { it.category.ifBlank { "Otros" } }
            .map { (cat, list) ->
                Triple(cat, list.sumOf { it.quantity }, list.sumOf { it.totalAmount })
            }
            .sortedByDescending { it.third }

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = drawHeader(
            canvas = canvas,
            settings = settings,
            title = "Cierre de Caja",
            subtitle = "${FormatUtils.dateKeyToFullSpanish(closure.dateKey)} · ${timeFmt.format(Date(closure.startedAt))} - ${timeFmt.format(Date(closure.closedAt))}"
        )

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 52f) {
                drawFooter(canvas, pageNumber)
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = drawMiniHeader(canvas, settings.businessName, "Cierre de Caja · ${closure.dateKey}")
            }
        }

        // Metadata line
        canvas.drawText(
            "Cerrado por: ${closure.closedByName.ifBlank { "Usuario" }}   ·   Fecha/hora de cierre: ${fullFmt.format(Date(closure.closedAt))}",
            MARGIN,
            y + 4f,
            paint(9f, inkMuted, true)
        )
        y += 18f

        // Cash KPI row
        val cardGap = 10f
        val cardWidth = (CONTENT_WIDTH - cardGap * 2) / 3f
        val cardHeight = 56f

        drawKpiCard(
            canvas, MARGIN, y, cardWidth, cardHeight,
            "VENTAS DEL TURNO", FormatUtils.currency(closure.totalSales, sym),
            "${closure.saleTicketsCount} ticket(s) · ${FormatUtils.quantity(closure.unitsSold)} u.", brandGreen,
            highlight = true
        )
        drawKpiCard(
            canvas, MARGIN + cardWidth + cardGap, y, cardWidth, cardHeight,
            "FONDO INICIAL", FormatUtils.currency(closure.openingCash, sym),
            "Efectivo para cambio", inkDark
        )
        drawKpiCard(
            canvas, MARGIN + (cardWidth + cardGap) * 2, y, cardWidth, cardHeight,
            "ESPERADO EN CAJA", FormatUtils.currency(closure.expectedCash, sym),
            "Fondo + Ventas", tealPositive,
            highlight = true
        )
        y += cardHeight + 10f

        // Arqueo / difference row if counted cash provided
        val counted = closure.countedCash
        if (counted != null) {
            val diffAccent = when {
                kotlin.math.abs(closure.difference) < 0.01 -> tealPositive
                closure.difference > 0 -> brandGreen
                else -> mermaRed
            }
            val diffLabel = when {
                kotlin.math.abs(closure.difference) < 0.01 -> "Caja cuadrada exacta"
                closure.difference > 0 -> "Sobrante en caja"
                else -> "Faltante en caja"
            }
            drawKpiCard(
                canvas, MARGIN, y, cardWidth, cardHeight,
                "DINERO CONTADO", FormatUtils.currency(counted, sym),
                "Arqueo físico", inkDark
            )
            drawKpiCard(
                canvas, MARGIN + cardWidth + cardGap, y, cardWidth, cardHeight,
                "DIFERENCIA", "${if (closure.difference > 0) "+" else ""}${FormatUtils.currency(closure.difference, sym)}",
                diffLabel, diffAccent,
                highlight = true
            )
            if (includeAdminFinancials) {
                drawKpiCard(
                    canvas, MARGIN + (cardWidth + cardGap) * 2, y, cardWidth, cardHeight,
                    "GANANCIA NETA", FormatUtils.currency(closure.netProfit, sym),
                    "Mermas: ${FormatUtils.currency(closure.totalShrinkage, sym)}",
                    if (closure.netProfit >= 0) tealPositive else mermaRed
                )
            }
            y += cardHeight + 16f
        } else if (includeAdminFinancials) {
            drawKpiCard(
                canvas, MARGIN, y, cardWidth, cardHeight,
                "COSTO DE VENTAS", FormatUtils.currency(closure.totalCost, sym),
                "Mercancía vendida", inkDark
            )
            drawKpiCard(
                canvas, MARGIN + cardWidth + cardGap, y, cardWidth, cardHeight,
                "MERMAS DEL TURNO", FormatUtils.currency(closure.totalShrinkage, sym),
                "Pérdidas registradas", mermaRed
            )
            drawKpiCard(
                canvas, MARGIN + (cardWidth + cardGap) * 2, y, cardWidth, cardHeight,
                "GANANCIA NETA", FormatUtils.currency(closure.netProfit, sym),
                "Ventas - Costo - Mermas",
                if (closure.netProfit >= 0) tealPositive else mermaRed,
                highlight = true
            )
            y += cardHeight + 16f
        } else {
            y += 6f
        }

        // Category breakdown
        if (categoryTotals.isNotEmpty()) {
            ensureSpace(44f + categoryTotals.size * 20f)
            y = drawSectionTitle(canvas, y, "Resumen por Categoría")
            y = drawTableHeader(
                canvas, y,
                listOf(
                    "Categoría" to MARGIN + 6f,
                    "Unidades" to PAGE_WIDTH - MARGIN - 115f,
                    "Total vendido" to PAGE_WIDTH - MARGIN - 6f
                ),
                rightAlignLastTwo = true
            )
            categoryTotals.forEachIndexed { idx, (cat, qty, amt) ->
                ensureSpace(20f)
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 19f, Paint().apply { color = softRow })
                }
                canvas.drawText(truncate(cat, 32), MARGIN + 6f, y + 13f, paint(8.8f, inkDark, true))
                canvas.drawText(FormatUtils.quantity(qty), PAGE_WIDTH - MARGIN - 115f, y + 13f, paint(8.8f, inkMuted).apply { textAlign = Paint.Align.RIGHT })
                canvas.drawText(FormatUtils.currency(amt, sym), PAGE_WIDTH - MARGIN - 6f, y + 13f, paint(8.8f, brandGreen, true).apply { textAlign = Paint.Align.RIGHT })
                y += 19f
            }
            y += 14f
        }

        // Product breakdown
        ensureSpace(44f + items.size * 20f)
        y = drawSectionTitle(canvas, y, "Desglose de Productos Vendidos (${items.size})")
        if (items.isEmpty()) {
            canvas.drawText("No se registraron ventas durante este turno.", MARGIN + 6f, y + 14f, paint(9.5f, inkMuted))
            y += 28f
        } else {
            y = drawTableHeader(
                canvas, y,
                listOf(
                    "Producto" to MARGIN + 6f,
                    "Categoría" to MARGIN + 225f,
                    "Cant." to PAGE_WIDTH - MARGIN - 108f,
                    "Subtotal" to PAGE_WIDTH - MARGIN - 6f
                ),
                rightAlignLastTwo = true
            )
            items.forEachIndexed { idx, item ->
                ensureSpace(20f)
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 19f, Paint().apply { color = softRow })
                }
                canvas.drawText(truncate(item.productName, 32), MARGIN + 6f, y + 13f, paint(8.8f, inkDark, true))
                canvas.drawText(truncate(item.category, 18), MARGIN + 225f, y + 13f, paint(8.5f, inkMuted))
                canvas.drawText("${FormatUtils.quantity(item.quantity)} ${item.unit}", PAGE_WIDTH - MARGIN - 108f, y + 13f, paint(8.6f, inkDark).apply { textAlign = Paint.Align.RIGHT })
                canvas.drawText(FormatUtils.currency(item.totalAmount, sym), PAGE_WIDTH - MARGIN - 6f, y + 13f, paint(8.8f, brandGreen, true).apply { textAlign = Paint.Align.RIGHT })
                y += 19f
            }
            y += 16f
        }

        if (closure.note.isNotBlank()) {
            ensureSpace(40f)
            y = drawSectionTitle(canvas, y, "Observaciones")
            canvas.drawText(truncate(closure.note, 96), MARGIN + 6f, y + 6f, paint(9f, inkDark))
            y += 26f
        }

        ensureSpace(58f)
        y += 22f
        val lineW = 190f
        canvas.drawLine(MARGIN + 18f, y, MARGIN + 18f + lineW, y, Paint().apply { color = hairline; strokeWidth = 1f })
        canvas.drawLine(PAGE_WIDTH - MARGIN - 18f - lineW, y, PAGE_WIDTH - MARGIN - 18f, y, Paint().apply { color = hairline; strokeWidth = 1f })
        canvas.drawText("Firma de entrega (${truncate(closure.closedByName.ifBlank { "Cajero" }, 18)})", MARGIN + 18f, y + 14f, paint(8.2f, inkMuted))
        canvas.drawText("Firma de conformidad (Admin)", PAGE_WIDTH - MARGIN - 18f - lineW, y + 14f, paint(8.2f, inkMuted))

        drawFooter(canvas, pageNumber)
        doc.finishPage(page)

        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val fileStamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date(closure.closedAt))
        val file = File(reportsDir, "cierre_caja_$fileStamp.pdf")
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        return file
    }

    private fun drawHeader(canvas: Canvas, settings: BusinessSettings, title: String, subtitle: String): Float {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 98f, Paint().apply { color = brandGreen })
        canvas.drawRect(0f, 92f, PAGE_WIDTH.toFloat(), 98f, Paint().apply { color = Color.parseColor("#3B78C2") })

        canvas.drawText(settings.businessName.uppercase(Locale.getDefault()), MARGIN, 34f, paint(17f, Color.WHITE, true))
        canvas.drawText(title, MARGIN, 56f, paint(12f, Color.parseColor("#DCE8F8"), false))
        canvas.drawText(subtitle, MARGIN, 74f, paint(10f, Color.parseColor("#B9D0EE"), false))

        val rightMeta = mutableListOf<String>()
        if (settings.businessType.isNotBlank()) rightMeta.add(truncate(settings.businessType, 28))
        if (settings.ownerName.isNotBlank()) rightMeta.add("Resp.: ${settings.ownerName}")
        if (settings.phone.isNotBlank()) rightMeta.add("Tel.: ${settings.phone}")
        if (settings.address.isNotBlank()) rightMeta.add(truncate(settings.address, 28))
        var metaY = 28f
        val metaPaint = paint(8.8f, Color.parseColor("#EAF1FA")).apply { textAlign = Paint.Align.RIGHT }
        rightMeta.forEach {
            canvas.drawText(it, PAGE_WIDTH - MARGIN, metaY, metaPaint)
            metaY += 14f
        }
        return 118f
    }

    private fun drawMiniHeader(canvas: Canvas, businessName: String, title: String): Float {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 36f, Paint().apply { color = deepGreen })
        canvas.drawText("$businessName  ·  $title", MARGIN, 23f, paint(10f, Color.WHITE, true))
        return 54f
    }

    private fun drawKpiCard(
        canvas: Canvas,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        label: String,
        value: String,
        sub: String,
        accent: Int,
        highlight: Boolean = false
    ) {
        val rect = RectF(x, y, x + width, y + height)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (highlight) softCream else Color.WHITE }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (highlight) accent else hairline
            style = Paint.Style.STROKE
            strokeWidth = if (highlight) 1.5f else 1f
        }
        canvas.drawRoundRect(rect, 8f, 8f, fill)
        canvas.drawRoundRect(rect, 8f, 8f, stroke)
        // Top accent bar
        canvas.drawRoundRect(RectF(x, y, x + width, y + 4f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })

        canvas.drawText(label, x + 10f, y + 18f, paint(7.2f, inkMuted, true))
        canvas.drawText(truncate(value, 16), x + 10f, y + 36f, paint(13.5f, accent, true))
        canvas.drawText(truncate(sub, 24), x + 10f, y + 49f, paint(7.6f, inkMuted))
    }

    private fun drawSectionTitle(canvas: Canvas, y: Float, title: String): Float {
        canvas.drawText(title, MARGIN, y + 12f, paint(12f, deepGreen, true))
        canvas.drawLine(MARGIN, y + 18f, PAGE_WIDTH - MARGIN, y + 18f, Paint().apply {
            color = hairline
            strokeWidth = 1f
        })
        return y + 26f
    }

    private fun drawTableHeader(
        canvas: Canvas,
        y: Float,
        cols: List<Pair<String, Float>>,
        rightAlignLastTwo: Boolean
    ): Float {
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, Paint().apply { color = brandGreen })
        cols.forEachIndexed { i, (label, x) ->
            val p = paint(8.5f, Color.WHITE, true)
            if (rightAlignLastTwo && i >= cols.size - 2) {
                p.textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(label, x, y + 13.5f, p)
        }
        return y + 20f
    }

    private fun drawMovementTableHeader(canvas: Canvas, y: Float): Float {
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, Paint().apply { color = brandGreen })
        canvas.drawText("Hora", MARGIN + 4f, y + 13.5f, paint(8f, Color.WHITE, true))
        canvas.drawText("Tipo", MARGIN + 44f, y + 13.5f, paint(8f, Color.WHITE, true))
        canvas.drawText("Producto", MARGIN + 94f, y + 13.5f, paint(8f, Color.WHITE, true))
        canvas.drawText("Cant.", MARGIN + 245f, y + 13.5f, paint(8f, Color.WHITE, true))
        canvas.drawText("Motivo / Nota", MARGIN + 312f, y + 13.5f, paint(8f, Color.WHITE, true))
        canvas.drawText("Monto", PAGE_WIDTH - MARGIN - 54f, y + 13.5f, paint(8f, Color.WHITE, true).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText("Gan./Pérd.", PAGE_WIDTH - MARGIN - 4f, y + 13.5f, paint(8f, Color.WHITE, true).apply { textAlign = Paint.Align.RIGHT })
        return y + 20f
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int) {
        val genTime = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date())
        canvas.drawLine(MARGIN, PAGE_HEIGHT - 36f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 36f, Paint().apply {
            color = hairline
            strokeWidth = 0.8f
        })
        canvas.drawText("Generado con Mercadito (Almacenamiento local) · $genTime", MARGIN, PAGE_HEIGHT - 22f, paint(8f, inkMuted))
        canvas.drawText("Página $pageNumber", PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 22f, paint(8f, inkMuted).apply { textAlign = Paint.Align.RIGHT })
    }

    private fun paint(size: Float, color: Int, bold: Boolean = false): Paint {
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
        }
    }

    private fun truncate(text: String, maxChars: Int): String {
        return if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"
    }
}
