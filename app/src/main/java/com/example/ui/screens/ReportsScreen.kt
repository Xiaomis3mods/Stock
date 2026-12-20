package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CashClosureEntity
import com.example.data.CashRegisterSessionEntity
import com.example.data.MovementEntity
import com.example.data.MovementType
import com.example.ui.MercaditoUiState
import com.example.ui.components.EmptyMarketState
import com.example.ui.components.MarketCard
import com.example.ui.components.MovementRowItem
import com.example.ui.components.SectionHeader
import com.example.ui.components.WeeklyTrendChart
import com.example.ui.theme.MercaditoTokens
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: MercaditoUiState,
    onShiftDate: (Int) -> Unit,
    onSelectDate: (String) -> Unit,
    onFilterMovement: (MovementType?) -> Unit,
    onSearchMovementChange: (String) -> Unit,
    onUndoMovement: (MovementEntity) -> Unit,
    onExportPdf: () -> Unit,
    onExportInventoryPdf: () -> Unit,
    onOpenClosure: (com.example.data.CashClosureEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val sym = state.settings.currencySymbol
    val ext = MercaditoTokens.colors
    val summary = state.selectedDaySummary
    var showDatePicker by remember { mutableStateOf(false) }
    var pendingUndo by remember { mutableStateOf<MovementEntity?>(null) }
    var showAllSessions by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = FormatUtils.millisFromDateKey(state.selectedDateKey)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onSelectDate(FormatUtils.dateKeyFromMillis(millis))
                        }
                        showDatePicker = false
                    }
                ) { Text("Seleccionar") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    pendingUndo?.let { mov ->
        AlertDialog(
            onDismissRequest = { pendingUndo = null },
            title = { Text("¿Revertir movimiento?") },
            text = {
                Text(
                    "Se eliminará el registro de ${mov.type.label.lowercase()} de ${FormatUtils.quantity(mov.quantity)} ${mov.unit} de \"${mov.productName}\" y se ajustará el stock automáticamente."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUndoMovement(mov)
                        pendingUndo = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Revertir") }
            },
            dismissButton = {
                TextButton(onClick = { pendingUndo = null }) { Text("Cancelar") }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Reportes diarios",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Date Navigator Card
        item {
            MarketCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { onShiftDate(-1) },
                        modifier = Modifier.testTag("report_prev_day_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Día anterior")
                    }
                    Surface(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.testTag("report_date_picker_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = FormatUtils.dateKeyToDisplay(state.selectedDateKey, state.todayKey),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(
                        onClick = { onShiftDate(1) },
                        modifier = Modifier.testTag("report_next_day_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Día siguiente")
                    }
                }
            }
        }

        // Prominent PDF Export Buttons
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onExportPdf,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("reports_export_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Exportar reporte del día en PDF", style = MaterialTheme.typography.titleSmall)
                }
                androidx.compose.material3.OutlinedButton(
                    onClick = onExportInventoryPdf,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reports_export_inventory_pdf_button")
                ) {
                    Icon(
                        Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Exportar inventario completo en PDF",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Daily Financial Breakdown
        item {
            MarketCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Balance financiero",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FinanceLine("Ventas totales (${summary.saleCount})", FormatUtils.currency(summary.salesRevenue, sym), MaterialTheme.colorScheme.primary)
                    FinanceLine("Costo de mercancía vendida", "-${FormatUtils.currency(summary.costOfGoodsSold, sym)}", ext.mutedText)
                    FinanceLine("Ganancia bruta", FormatUtils.currency(summary.grossProfit, sym), ext.positive)
                    FinanceLine("Pérdidas por merma (${summary.shrinkageCount})", "-${FormatUtils.currency(summary.shrinkageCost, sym)}", ext.merma)
                    HorizontalDivider(color = ext.cardBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Ganancia neta del día", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Margen neto: ${FormatUtils.percent(summary.profitMarginPercent)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText
                            )
                        }
                        Text(
                            text = FormatUtils.currency(summary.netProfit, sym),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (summary.netProfit >= 0) ext.positive else ext.merma
                        )
                    }
                    if (summary.restockCost > 0.0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Inversión en surtido", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                                Text(
                                    FormatUtils.currency(summary.restockCost, sym),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7-Day Trend Chart
        item {
            MarketCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Tendencia de 7 días ($sym)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    WeeklyTrendChart(points = state.weeklyTrend, currencySymbol = sym)
                }
            }
        }

        // Shrinkage breakdown by reason
        if (state.selectedDayShrinkageByReason.isNotEmpty()) {
            item {
                MarketCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Motivos de merma",
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.merma
                        )
                        state.selectedDayShrinkageByReason.forEach { item ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = item.reason,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${FormatUtils.currency(item.cost, sym)} (${FormatUtils.percent(item.share * 100.0)})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ext.merma,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { item.share },
                                    color = ext.merma,
                                    trackColor = ext.mermaContainer,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top products sold
        if (state.selectedDayTopProducts.isNotEmpty()) {
            item {
                MarketCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Más vendidos del día",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        state.selectedDayTopProducts.forEachIndexed { idx, prod ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prod.productName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${FormatUtils.quantity(prod.quantity)} ${prod.unit}", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(FormatUtils.currency(prod.revenue, sym), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("+${FormatUtils.currency(prod.profit, sym)}", style = MaterialTheme.typography.labelSmall, color = ext.positive)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Cash register open / close log (visible to Admin)
        item {
            val sessionsToShow = if (showAllSessions) state.cashRegisterSessions else state.selectedDaySessions
            val dtFmt = remember { java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.US) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Aperturas y cierres (${sessionsToShow.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !showAllSessions,
                            onClick = { showAllSessions = false },
                            label = { Text("Este día") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                        FilterChip(
                            selected = showAllSessions,
                            onClick = { showAllSessions = true },
                            label = { Text("Todo") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
                MarketCard(modifier = Modifier.fillMaxWidth()) {
                    if (sessionsToShow.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Sin registros de caja",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Cada vez que un dependiente o administrador abra o cierre la caja quedará registrado aquí con fecha y hora.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText
                            )
                        }
                    } else {
                        Column {
                            sessionsToShow.forEachIndexed { idx, session ->
                                val linkedClosure = session.closureId?.let { cid ->
                                    state.cashClosures.firstOrNull { it.id == cid }
                                }
                                CashRegisterSessionRow(
                                    session = session,
                                    currencySymbol = sym,
                                    dateTimeFormatter = dtFmt,
                                    onClick = linkedClosure?.let { closure ->
                                        { onOpenClosure(closure) }
                                    }
                                )
                                if (idx < sessionsToShow.lastIndex) {
                                    HorizontalDivider(
                                        color = ext.cardBorder,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Cash register closures for the selected day
        if (state.selectedDayClosures.isNotEmpty()) {
            item {
                val timeFmt = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.US) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = "Cierres de caja (${state.selectedDayClosures.size})")
                    MarketCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            state.selectedDayClosures.forEachIndexed { idx, closure ->
                                Surface(
                                    onClick = { onOpenClosure(closure) },
                                    color = Color.Transparent,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Rounded.AssignmentTurnedIn,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = "Cierre ${timeFmt.format(java.util.Date(closure.closedAt))} · ${closure.closedByName}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${closure.saleTicketsCount} ticket(s) · Esperado: ${FormatUtils.currency(closure.expectedCash, sym)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ext.mutedText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Text(
                                            text = FormatUtils.currency(closure.totalSales, sym),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (idx < state.selectedDayClosures.lastIndex) {
                                    HorizontalDivider(
                                        color = ext.cardBorder,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Filterable & Searchable Movement History
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "Movimientos (${state.filteredReportMovements.size})")
                androidx.compose.material3.OutlinedTextField(
                    value = state.reportSearchQuery,
                    onValueChange = onSearchMovementChange,
                    placeholder = { Text("Buscar operación, producto o motivo...") },
                    leadingIcon = {
                        Icon(
                            androidx.compose.material.icons.Icons.Rounded.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (state.reportSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchMovementChange("") }) {
                                Icon(
                                    androidx.compose.material.icons.Icons.Rounded.Clear,
                                    contentDescription = "Limpiar búsqueda"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = ext.cardSurface,
                        focusedContainerColor = ext.cardSurface,
                        unfocusedBorderColor = ext.cardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reports_search_input")
                )
                val filters: List<Pair<MovementType?, String>> = listOf(
                    null to "Todos",
                    MovementType.SALE to "Ventas",
                    MovementType.SHRINKAGE to "Mermas",
                    MovementType.RESTOCK to "Entradas",
                    MovementType.ADJUSTMENT_OUT to "Rebajas"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filters) { (type, label) ->
                        FilterChip(
                            selected = state.reportMovementFilter == type,
                            onClick = { onFilterMovement(type) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }
        }

        if (state.filteredReportMovements.isEmpty()) {
            item {
                MarketCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyMarketState(
                        title = "Sin movimientos",
                        subtitle = "No hay registros para la fecha y filtro seleccionados.",
                        showCrateIllustration = false
                    )
                }
            }
        } else {
            item {
                MarketCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        state.filteredReportMovements.forEachIndexed { idx, mov ->
                            MovementRowItem(
                                movement = mov,
                                currencySymbol = sym,
                                onUndo = { pendingUndo = mov }
                            )
                            if (idx < state.filteredReportMovements.lastIndex) {
                                HorizontalDivider(
                                    color = ext.cardBorder,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}

@Composable
private fun FinanceLine(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}

@Composable
private fun CashRegisterSessionRow(
    session: CashRegisterSessionEntity,
    currencySymbol: String,
    dateTimeFormatter: java.text.SimpleDateFormat,
    onClick: (() -> Unit)?
) {
    val ext = MercaditoTokens.colors
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                if (session.isOpen) ext.positiveContainer
                                else MaterialTheme.colorScheme.primaryContainer
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (session.isOpen) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (session.isOpen) ext.positive else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (session.isOpen) ext.positiveContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = if (session.isOpen) "ABIERTA" else "CERRADA",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (session.isOpen) ext.positive else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                if (!session.isOpen) {
                    Text(
                        text = FormatUtils.currency(session.totalSales, currencySymbol),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Open timestamp line
            Text(
                text = "Apertura: ${dateTimeFormatter.format(java.util.Date(session.openedAt))} · ${session.openedByName} (${session.openedByRole.label})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Fondo inicial: ${FormatUtils.currency(session.openingCash, currencySymbol)}" +
                    if (session.openingNote.isNotBlank()) " · ${session.openingNote}" else "",
                style = MaterialTheme.typography.labelSmall,
                color = ext.mutedText
            )

            // Close timestamp line if closed
            session.closedAt?.let { closedAt ->
                val roleLabel = session.closedByRole?.label?.let { " ($it)" } ?: ""
                Text(
                    text = "Cierre: ${dateTimeFormatter.format(java.util.Date(closedAt))} · ${session.closedByName}$roleLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )
                val diffText = session.countedCash?.let { counted ->
                    val prefix = if (session.difference > 0) "+" else ""
                    " · Contado: ${FormatUtils.currency(counted, currencySymbol)} ($prefix${FormatUtils.currency(session.difference, currencySymbol)})"
                } ?: ""
                Text(
                    text = "Esperado: ${FormatUtils.currency(session.expectedCash, currencySymbol)}$diffText",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (session.countedCash != null && session.difference < -0.01) ext.merma else ext.mutedText
                )
                if (session.closingNote.isNotBlank()) {
                    Text(
                        text = "Nota cierre: ${session.closingNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.mutedText
                    )
                }
            }
            if (onClick != null) {
                Text(
                    text = "Toca para ver el desglose completo y PDF",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth()
        ) {
            content()
        }
    } else {
        content()
    }
}
