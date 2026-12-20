package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CashClosureCodec
import com.example.data.CashClosureEntity
import com.example.data.CashClosurePreview
import com.example.ui.theme.MercaditoTokens
import com.example.util.FormatUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashClosureSheet(
    preview: CashClosurePreview,
    closedByName: String,
    currencySymbol: String,
    isAdmin: Boolean,
    onDismiss: () -> Unit,
    onConfirmClosure: (
        openingCash: Double,
        countedCash: Double?,
        note: String,
        onSaved: (CashClosureEntity) -> Unit
    ) -> Unit,
    onSharePdf: (CashClosureEntity) -> Unit,
    onSavePdf: (CashClosureEntity) -> Unit,
    onPrintClosureTicket: (CashClosureEntity) -> Unit = {},
    onPrintDailySalesTicket: () -> Unit = {}
) {
    val ext = MercaditoTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }

    var openingInput by remember(preview.openingCash) {
        mutableStateOf(if (preview.openingCash > 0.0) FormatUtils.quantity(preview.openingCash) else "")
    }
    var countedInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var savedClosure by remember { mutableStateOf<CashClosureEntity?>(null) }

    val openingCash = FormatUtils.parseDecimalInput(openingInput) ?: 0.0
    val expectedCash = openingCash.coerceAtLeast(0.0) + preview.totalSales
    val countedCash = if (countedInput.isBlank()) null else FormatUtils.parseDecimalInput(countedInput)
    val difference = if (countedCash != null) countedCash - expectedCash else 0.0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        val currentSaved = savedClosure
        if (currentSaved != null) {
            // Post-closure success screen with PDF actions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = ext.positive,
                    modifier = Modifier.size(54.dp)
                )
                Text(
                    text = "Cierre de caja completado",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Cerrado por ${currentSaved.closedByName} · ${timeFmt.format(Date(currentSaved.closedAt))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.mermaContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "La caja quedó cerrada. Para volver a cobrar ventas pulsa el botón \"Abrir Caja\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.onMermaContainer,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.cardSurface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ClosureRow("Ventas del turno", FormatUtils.currency(currentSaved.totalSales, currencySymbol), MaterialTheme.colorScheme.primary, bold = true)
                        ClosureRow("Fondo inicial", FormatUtils.currency(currentSaved.openingCash, currencySymbol))
                        ClosureRow("Esperado en caja", FormatUtils.currency(currentSaved.expectedCash, currencySymbol), ext.positive, bold = true)
                        currentSaved.countedCash?.let { counted ->
                            ClosureRow("Dinero contado", FormatUtils.currency(counted, currencySymbol))
                            val diffColor = when {
                                abs(currentSaved.difference) < 0.01 -> ext.positive
                                currentSaved.difference > 0 -> MaterialTheme.colorScheme.primary
                                else -> ext.merma
                            }
                            val prefix = if (currentSaved.difference > 0) "+" else ""
                            ClosureRow("Diferencia", "$prefix${FormatUtils.currency(currentSaved.difference, currencySymbol)}", diffColor, bold = true)
                        }
                    }
                }

                Button(
                    onClick = { onPrintClosureTicket(currentSaved) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("closure_print_ticket_button")
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Imprimir ticket de cierre")
                }
                OutlinedButton(
                    onClick = onPrintDailySalesTicket,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("closure_print_daily_sales_button")
                ) {
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Imprimir ventas del día (ticket)")
                }
                if (isAdmin) {
                    OutlinedButton(
                        onClick = { onSharePdf(currentSaved) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("closure_share_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Compartir cierre en PDF")
                    }
                    OutlinedButton(
                        onClick = { onSavePdf(currentSaved) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Guardar PDF en el dispositivo")
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Listo")
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.PointOfSale,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column {
                        Text(
                            text = "Cierre de caja",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$closedByName · ${timeFmt.format(Date(preview.startedAt))} - ${timeFmt.format(Date(preview.endedAt))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }
                }

                // Summary card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (preview.hasPreviousClosureToday) "DINERO ESPERADO (ESTE TURNO)" else "DINERO ESPERADO EN CAJA",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Text(
                            text = FormatUtils.currency(expectedCash, currencySymbol),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Ventas: ${FormatUtils.currency(preview.totalSales, currencySymbol)}  ·  ${preview.saleTicketsCount} ticket(s)  ·  ${FormatUtils.quantity(preview.unitsSold)} u.",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        if (preview.hasPreviousClosureToday) {
                            Text(
                                text = "Acumulado del día: ${FormatUtils.currency(preview.fullDayTotalSales, currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                    }
                }

                // Cash count inputs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = openingInput,
                        onValueChange = { openingInput = it },
                        label = { Text("Fondo inicial") },
                        placeholder = { Text("0.00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("closure_opening_cash_input")
                    )
                    OutlinedTextField(
                        value = countedInput,
                        onValueChange = { countedInput = it },
                        label = { Text("Contado en caja") },
                        placeholder = { Text("Opcional") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("closure_counted_cash_input")
                    )
                }

                if (countedCash != null) {
                    val isExact = abs(difference) < 0.01
                    val diffColor = when {
                        isExact -> ext.positive
                        difference > 0 -> MaterialTheme.colorScheme.primary
                        else -> ext.merma
                    }
                    val diffBg = when {
                        isExact -> ext.positive.copy(alpha = 0.12f)
                        difference > 0 -> MaterialTheme.colorScheme.primaryContainer
                        else -> ext.mermaContainer
                    }
                    val diffLabel = when {
                        isExact -> "Caja cuadrada exacta"
                        difference > 0 -> "Sobrante: +${FormatUtils.currency(difference, currencySymbol)}"
                        else -> "Faltante: ${FormatUtils.currency(difference, currencySymbol)}"
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = diffBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = diffLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = diffColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                // Admin-only financial summary
                if (isAdmin) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Resumen financiero (Admin)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            ClosureRow("Costo mercancía vendida", FormatUtils.currency(preview.totalCost, currencySymbol))
                            ClosureRow("Mermas del turno", "-${FormatUtils.currency(preview.totalShrinkage, currencySymbol)}", ext.merma)
                            ClosureRow(
                                "Ganancia neta del turno",
                                FormatUtils.currency(preview.netProfit, currencySymbol),
                                if (preview.netProfit >= 0) ext.positive else ext.merma,
                                bold = true
                            )
                        }
                    }
                }

                // Category breakdown
                if (preview.categoryBreakdown.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Ventas por categoría", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            preview.categoryBreakdown.forEach { cat ->
                                ClosureRow(
                                    label = "${cat.category} (${FormatUtils.quantity(cat.units)} u.)",
                                    value = FormatUtils.currency(cat.totalAmount, currencySymbol)
                                )
                            }
                        }
                    }
                }

                // Itemized product breakdown
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.cardSurface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "Desglose por producto (${preview.productBreakdown.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (preview.productBreakdown.isEmpty()) {
                            Text(
                                "No hay ventas registradas en este turno todavía.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText
                            )
                        } else {
                            preview.productBreakdown.forEachIndexed { idx, line ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = line.productName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${FormatUtils.quantity(line.quantity)} ${line.unit} · ${line.category}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.mutedText
                                        )
                                    }
                                    Text(
                                        text = FormatUtils.currency(line.totalAmount, currencySymbol),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (idx < preview.productBreakdown.lastIndex) {
                                    HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Observaciones del cierre (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        onConfirmClosure(openingCash, countedCash, noteInput) { saved ->
                            savedClosure = saved
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_cash_closure_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Confirmar cierre de caja", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashClosureDetailSheet(
    closure: CashClosureEntity,
    currencySymbol: String,
    isAdmin: Boolean = true,
    onDismiss: () -> Unit,
    onSharePdf: () -> Unit,
    onSavePdf: () -> Unit,
    onPrintClosureTicket: () -> Unit = {},
    onPrintDailySalesTicket: () -> Unit = {}
) {
    val ext = MercaditoTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val items = remember(closure.breakdownJson) { CashClosureCodec.decodeBreakdown(closure.breakdownJson) }
    val fmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Detalle de cierre de caja", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Por ${closure.closedByName} · ${fmt.format(Date(closure.closedAt))}", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClosureRow("Ventas del turno", FormatUtils.currency(closure.totalSales, currencySymbol), MaterialTheme.colorScheme.primary, bold = true)
                    ClosureRow("Tickets / Unidades", "${closure.saleTicketsCount} / ${FormatUtils.quantity(closure.unitsSold)}")
                    ClosureRow("Fondo inicial", FormatUtils.currency(closure.openingCash, currencySymbol))
                    ClosureRow("Esperado en caja", FormatUtils.currency(closure.expectedCash, currencySymbol), ext.positive, bold = true)
                    closure.countedCash?.let {
                        ClosureRow("Dinero contado", FormatUtils.currency(it, currencySymbol))
                        val prefix = if (closure.difference > 0) "+" else ""
                        ClosureRow("Diferencia", "$prefix${FormatUtils.currency(closure.difference, currencySymbol)}", if (closure.difference < -0.01) ext.merma else ext.positive, bold = true)
                    }
                    HorizontalDivider(color = ext.cardBorder)
                    ClosureRow("Ganancia neta", FormatUtils.currency(closure.netProfit, currencySymbol), if (closure.netProfit >= 0) ext.positive else ext.merma, bold = true)
                }
            }
            if (items.isNotEmpty()) {
                Text("Productos vendidos (${items.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                items.forEach { item ->
                    ClosureRow(
                        label = "${item.productName} (${FormatUtils.quantity(item.quantity)} ${item.unit})",
                        value = FormatUtils.currency(item.totalAmount, currencySymbol)
                    )
                }
            }
            if (closure.note.isNotBlank()) {
                Text("Nota: ${closure.note}", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
            }
            Button(
                onClick = onPrintClosureTicket,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Imprimir ticket de cierre")
            }
            OutlinedButton(
                onClick = onPrintDailySalesTicket,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Imprimir ventas del día (ticket)")
            }
            if (isAdmin) {
                OutlinedButton(
                    onClick = onSharePdf,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Compartir PDF del cierre")
                }
                OutlinedButton(
                    onClick = onSavePdf,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Guardar PDF")
                }
            }
        }
    }
}

@Composable
private fun ClosureRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1
        )
    }
}
