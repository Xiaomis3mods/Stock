package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MovementType
import com.example.data.ProductEntity
import com.example.ui.MercaditoUiState
import com.example.ui.components.EmptyMarketState
import com.example.ui.components.KpiTile
import com.example.ui.components.MarketCard
import com.example.ui.components.MovementRowItem
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MercaditoTokens
import com.example.util.FormatUtils

@Composable
fun HomeScreen(
    state: MercaditoUiState,
    onQuickAction: (MovementType) -> Unit,
    onRestockProduct: (ProductEntity) -> Unit,
    onAddProduct: () -> Unit,
    onOpenInventory: (onlyLowStock: Boolean) -> Unit,
    onOpenReports: () -> Unit,
    onExportDailyPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sym = state.settings.currencySymbol
    val today = state.todaySummary
    val ext = MercaditoTokens.colors

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Brand Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.settings.businessName,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = FormatUtils.dateKeyToDisplay(state.todayKey, state.todayKey),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                }
                Surface(
                    onClick = onExportDailyPdf,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.testTag("home_export_pdf_button")
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = "Exportar reporte diario en PDF",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "PDF",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Hero Net Profit Banner with generated market artwork
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ext.heroStart,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_market_banner),
                        contentDescription = "Ilustración del mercado",
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(24.dp)),
                        contentScale = ContentScale.Crop,
                        alpha = 0.88f
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        ext.heroStart.copy(alpha = 0.99f),
                                        ext.heroStart.copy(alpha = 0.94f),
                                        ext.heroEnd.copy(alpha = 0.48f),
                                        ext.heroEnd.copy(alpha = 0.14f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Ganancia neta de hoy",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFEAF5EF)
                            )
                        }
                        Text(
                            text = FormatUtils.currency(today.netProfit, sym),
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HeroPill(
                                label = "Ventas",
                                value = FormatUtils.currency(today.salesRevenue, sym),
                                bg = Color.White.copy(alpha = 0.15f)
                            )
                            HeroPill(
                                label = "Mermas",
                                value = FormatUtils.currency(today.shrinkageCost, sym),
                                bg = Color(0xFFB83227).copy(alpha = 0.50f)
                            )
                        }
                    }
                }
            }
        }

        // Dinero en caja hoy: Total + Desglose Efectivo vs Transferencia
        item {
            val openingCash = state.activeCashSession
                ?.takeIf { it.dateKey == state.todayKey }
                ?.openingCash ?: 0.0
            val cashSalesToday = today.cashSales
            val transferSalesToday = today.transferSales
            val totalCashInDrawer = openingCash + cashSalesToday
            val totalExpectedAll = totalCashInDrawer + transferSalesToday

            MarketCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_cash_breakdown_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dinero total en caja hoy",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (openingCash > 0.0) {
                                    "Incluye fondo inicial de ${FormatUtils.currency(openingCash, sym)}"
                                } else {
                                    "Ventas cobradas hoy (${today.saleCount})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = FormatUtils.currency(totalExpectedAll, sym),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("home_total_cash_value")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PaymentBreakdownTile(
                            label = "Efectivo",
                            value = FormatUtils.currency(totalCashInDrawer, sym),
                            subtitle = if (openingCash > 0.0) {
                                "Ventas: ${FormatUtils.currency(cashSalesToday, sym)} + fondo"
                            } else {
                                "Cobrado en efectivo"
                            },
                            icon = Icons.Rounded.Payments,
                            container = ext.positiveContainer,
                            tint = ext.positive,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_cash_only_tile")
                        )
                        PaymentBreakdownTile(
                            label = "Transferencia",
                            value = FormatUtils.currency(transferSalesToday, sym),
                            subtitle = "Cobrado por transf.",
                            icon = Icons.Rounded.AccountBalance,
                            container = MaterialTheme.colorScheme.primaryContainer,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_transfer_only_tile")
                        )
                    }
                }
            }
        }

        // Quick Actions (3 thumb-friendly buttons)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    label = "Vender",
                    icon = Icons.Rounded.PointOfSale,
                    container = ext.positiveContainer,
                    tint = ext.positive,
                    onClick = { onQuickAction(MovementType.SALE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_sell_button")
                )
                QuickActionTile(
                    label = "Surtir",
                    icon = Icons.Rounded.AddCircle,
                    container = MaterialTheme.colorScheme.primaryContainer,
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = { onQuickAction(MovementType.RESTOCK) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_restock_button")
                )
                QuickActionTile(
                    label = "Merma",
                    icon = Icons.Rounded.WarningAmber,
                    container = ext.mermaContainer,
                    tint = ext.merma,
                    onClick = { onQuickAction(MovementType.SHRINKAGE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_shrinkage_button")
                )
            }
        }

        // 2x2 KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = "Ventas hoy",
                        value = FormatUtils.currency(today.salesRevenue, sym),
                        subtitle = "${today.saleCount} transacción(es)",
                        icon = Icons.Rounded.TrendingUp,
                        accent = ext.positive,
                        accentContainer = ext.positiveContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenReports
                    )
                    KpiTile(
                        label = "Mermas hoy",
                        value = FormatUtils.currency(today.shrinkageCost, sym),
                        subtitle = "${today.shrinkageCount} registro(s)",
                        icon = Icons.Rounded.WarningAmber,
                        accent = ext.merma,
                        accentContainer = ext.mermaContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenReports
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = "Inventario",
                        value = FormatUtils.currency(state.overview.inventoryCostValue, sym),
                        subtitle = "${state.overview.productCount} producto(s)",
                        icon = Icons.Rounded.Inventory2,
                        accent = MaterialTheme.colorScheme.primary,
                        accentContainer = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenInventory(false) }
                    )
                    KpiTile(
                        label = "Stock bajo",
                        value = state.overview.lowStockCount.toString(),
                        subtitle = if (state.overview.lowStockCount > 0) "Revisar ahora" else "Todo en orden",
                        icon = Icons.Rounded.NotificationsActive,
                        accent = if (state.overview.lowStockCount > 0) ext.warning else ext.positive,
                        accentContainer = if (state.overview.lowStockCount > 0) ext.warningContainer else ext.positiveContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenInventory(true) }
                    )
                }
            }
        }

        // Weekly Trend Mini Chart on Dashboard
        if (state.products.isNotEmpty()) {
            item {
                MarketCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Resumen de 7 días ($sym)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            androidx.compose.material3.TextButton(onClick = onOpenReports) {
                                Text("Detalles")
                            }
                        }
                        com.example.ui.components.WeeklyTrendChart(
                            points = state.weeklyTrend,
                            currencySymbol = sym
                        )
                    }
                }
            }
        }

        // Low stock alert carousel
        if (state.lowStockProducts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Productos por surtir",
                        actionLabel = "Ver todos",
                        onAction = { onOpenInventory(true) }
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.lowStockProducts.take(8), key = { it.id }) { prod ->
                            Surface(
                                onClick = { onRestockProduct(prod) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (prod.isOutOfStock) ext.mermaContainer else ext.warningContainer,
                                border = BorderStroke(
                                    1.dp,
                                    if (prod.isOutOfStock) ext.merma.copy(alpha = 0.25f) else ext.warning.copy(alpha = 0.25f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = prod.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (prod.isOutOfStock) ext.onMermaContainer else ext.onWarningContainer,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "Queda: ${FormatUtils.quantity(prod.stock)} ${prod.unit}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (prod.isOutOfStock) ext.merma else ext.warning
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Surtir ${prod.name}",
                                        tint = if (prod.isOutOfStock) ext.merma else ext.warning,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // First-time prompt or Recent Movements
        if (state.products.isEmpty()) {
            item {
                MarketCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyMarketState(
                        title = "Bienvenido a tu mercado",
                        subtitle = "Agrega tus productos con su precio de compra y venta para controlar inventario, mermas y ganancias. Todo se guarda en local, sin inicio de sesión.",
                        actionLabel = "Añadir primer producto",
                        onAction = onAddProduct
                    )
                }
            }
        } else {
            item {
                SectionHeader(
                    title = "Movimientos de hoy",
                    actionLabel = if (state.todayMovements.isNotEmpty()) "Ver reporte" else null,
                    onAction = onOpenReports
                )
            }
            if (state.todayMovements.isEmpty()) {
                item {
                    MarketCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyMarketState(
                            title = "Sin movimientos hoy",
                            subtitle = "Usa Vender, Surtir o Merma arriba para registrar la actividad del día.",
                            showCrateIllustration = false
                        )
                    }
                }
            } else {
                item {
                    MarketCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            state.todayMovements.take(6).forEachIndexed { idx, mov ->
                                MovementRowItem(movement = mov, currencySymbol = sym)
                                if (idx < minOf(state.todayMovements.size, 6) - 1) {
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

        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
private fun HeroPill(label: String, value: String, bg: Color) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFE5F2EB)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PaymentBreakdownTile(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    container: Color,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = container.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.16f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = tint,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MercaditoTokens.colors.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    container: Color,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = container,
        modifier = modifier.height(78.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = tint,
                maxLines = 1
            )
        }
    }
}
