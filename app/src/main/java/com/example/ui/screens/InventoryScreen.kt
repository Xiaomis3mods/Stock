package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MarketCatalog
import com.example.data.MovementType
import com.example.data.ProductEntity
import com.example.ui.MercaditoUiState
import com.example.ui.components.EmptyMarketState
import com.example.ui.components.MarketCard
import com.example.ui.theme.MercaditoTokens
import com.example.util.FormatUtils
import com.example.util.categoryVisual

@Composable
fun InventoryScreen(
    state: MercaditoUiState,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (String) -> Unit,
    onToggleLowStock: () -> Unit,
    onAddProduct: () -> Unit,
    onEditProduct: (ProductEntity) -> Unit,
    onMoveProduct: (ProductEntity, MovementType) -> Unit,
    onExportInventoryPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sym = state.settings.currencySymbol
    val ext = MercaditoTokens.colors
    val filtered = state.filteredProducts
    val filterCategories = listOf("Todas") + state.categoryNames

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useTwoColumns = maxWidth >= 740.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Inventario",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${state.overview.productCount} producto(s) · Valor costo ${FormatUtils.currency(state.overview.inventoryCostValue, sym)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }
                    Surface(
                        onClick = onExportInventoryPdf,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("inventory_export_pdf_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = "Exportar inventario en PDF",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "PDF",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }

            // Search input
            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Buscar producto o categoría...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = ext.cardSurface,
                        focusedContainerColor = ext.cardSurface,
                        unfocusedBorderColor = ext.cardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inventory_search_input")
                )
            }

            // Category + Low stock filter chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = state.onlyLowStock,
                            onClick = onToggleLowStock,
                            label = { Text("Stock bajo (${state.overview.lowStockCount})") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.warningContainer,
                                selectedLabelColor = ext.onWarningContainer,
                                selectedLeadingIconColor = ext.warning
                            ),
                            modifier = Modifier.testTag("filter_low_stock_chip")
                        )
                    }
                    items(filterCategories) { cat ->
                        FilterChip(
                            selected = state.selectedCategory == cat,
                            onClick = { onCategorySelect(cat) },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    MarketCard(modifier = Modifier.fillMaxWidth()) {
                        if (state.products.isEmpty()) {
                            EmptyMarketState(
                                title = "Tu inventario está listo",
                                subtitle = "Agrega tu primer producto manualmente para controlar existencias, precios, ventas y mermas.",
                                actionLabel = "Nuevo producto",
                                onAction = onAddProduct
                            )
                        } else {
                            EmptyMarketState(
                                title = "Sin coincidencias",
                                subtitle = "No hay productos que coincidan con los filtros seleccionados.",
                                actionLabel = "Mostrar todos",
                                onAction = {
                                    onSearchChange("")
                                    onCategorySelect("Todas")
                                    if (state.onlyLowStock) onToggleLowStock()
                                },
                                showCrateIllustration = false
                            )
                        }
                    }
                }
            } else if (useTwoColumns) {
                items(filtered.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { product ->
                            Box(modifier = Modifier.weight(1f)) {
                                ProductCard(
                                    product = product,
                                    currencySymbol = sym,
                                    onEdit = { onEditProduct(product) },
                                    onSell = { onMoveProduct(product, MovementType.SALE) },
                                    onRestock = { onMoveProduct(product, MovementType.RESTOCK) },
                                    onReduce = { onMoveProduct(product, MovementType.ADJUSTMENT_OUT) },
                                    onShrinkage = { onMoveProduct(product, MovementType.SHRINKAGE) }
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { product ->
                    ProductCard(
                        product = product,
                        currencySymbol = sym,
                        onEdit = { onEditProduct(product) },
                        onSell = { onMoveProduct(product, MovementType.SALE) },
                        onRestock = { onMoveProduct(product, MovementType.RESTOCK) },
                        onReduce = { onMoveProduct(product, MovementType.ADJUSTMENT_OUT) },
                        onShrinkage = { onMoveProduct(product, MovementType.SHRINKAGE) }
                    )
                }
            }

            item { Spacer(Modifier.height(84.dp)) }
        }
    }
}

@Composable
private fun ProductCard(
    product: ProductEntity,
    currencySymbol: String,
    onEdit: () -> Unit,
    onSell: () -> Unit,
    onRestock: () -> Unit,
    onReduce: () -> Unit,
    onShrinkage: () -> Unit
) {
    val ext = MercaditoTokens.colors
    val visual = categoryVisual(product.category)
    val stockBg = when {
        product.isOutOfStock -> ext.mermaContainer
        product.isLowStock -> ext.warningContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val stockColor = when {
        product.isOutOfStock -> ext.merma
        product.isLowStock -> ext.warning
        else -> MaterialTheme.colorScheme.primary
    }

    MarketCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Info
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = visual.tint.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        com.example.ui.components.ProductPhotoOrFallback(
                            fileName = product.imageFileName,
                            imageUpdatedAt = product.imageUpdatedAt,
                            contentDescription = product.name,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            fallback = {
                                Icon(
                                    imageVector = visual.icon,
                                    contentDescription = product.category,
                                    tint = visual.tint,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = product.category + if (product.notes.isNotBlank()) " · ${product.notes}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(stockBg)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${FormatUtils.quantity(product.stock)} ${product.unit}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = stockColor
                    )
                }
            }

            // Pricing strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PriceMeta(
                    label = "Costo",
                    value = FormatUtils.currency(product.costPrice, currencySymbol),
                    color = ext.mutedText,
                    modifier = Modifier.weight(1f)
                )
                PriceMeta(
                    label = "Venta",
                    value = FormatUtils.currency(product.salePrice, currencySymbol),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                PriceMeta(
                    label = "Gan. (${FormatUtils.percent(product.marginPercent)})",
                    value = FormatUtils.currency(product.unitProfit, currencySymbol),
                    color = if (product.unitProfit >= 0) ext.positive else ext.merma,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = ext.cardBorder)

            // Quick Actions row (all 48dp min touch targets)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onSell,
                    shape = RoundedCornerShape(10.dp),
                    color = ext.positiveContainer,
                    border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .height(48.dp)
                        .padding(vertical = 5.dp)
                        .testTag("sell_product_${product.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.PointOfSale,
                            contentDescription = null,
                            tint = ext.positive,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "Vender",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.positive,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRestock,
                        modifier = Modifier.testTag("restock_product_${product.id}")
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Añadir stock",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = onReduce,
                        modifier = Modifier.testTag("reduce_product_${product.id}")
                    ) {
                        Icon(
                            Icons.Rounded.Remove,
                            contentDescription = "Rebajar stock",
                            tint = ext.warning,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = onShrinkage,
                        modifier = Modifier.testTag("merma_product_${product.id}")
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = "Registrar merma",
                            tint = ext.merma,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_product_${product.id}")
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Editar producto",
                            tint = ext.mutedText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceMeta(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MercaditoTokens.colors.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            value,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
