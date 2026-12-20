package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BusinessSettings
import com.example.data.CategoryEntity
import com.example.data.MarketCatalog
import com.example.data.UnitEntity
import com.example.ui.MercaditoUiState
import com.example.ui.components.MarketCard
import com.example.ui.theme.MercaditoTokens
import com.example.util.FormatUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusinessScreen(
    state: MercaditoUiState,
    onSaveSettings: (BusinessSettings) -> Unit,
    onAddCategory: (String) -> Unit,
    onRenameCategory: (CategoryEntity, String) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onAddUnit: (String) -> Unit,
    onRenameUnit: (UnitEntity, String) -> Unit,
    onDeleteUnit: (UnitEntity) -> Unit,
    onExportInventoryPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = MercaditoTokens.colors
    val sym = state.settings.currencySymbol
    val ov = state.overview

    var businessName by remember(state.settings.businessName) { mutableStateOf(state.settings.businessName) }
    var businessType by remember(state.settings.businessType) { mutableStateOf(state.settings.businessType) }
    var ownerName by remember(state.settings.ownerName) { mutableStateOf(state.settings.ownerName) }
    var phone by remember(state.settings.phone) { mutableStateOf(state.settings.phone) }
    var address by remember(state.settings.address) { mutableStateOf(state.settings.address) }

    var newCategoryName by remember { mutableStateOf("") }
    var categoryToRename by remember { mutableStateOf<CategoryEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var categoryToDelete by remember { mutableStateOf<CategoryEntity?>(null) }

    var newUnitName by remember { mutableStateOf("") }
    var unitToRename by remember { mutableStateOf<UnitEntity?>(null) }
    var renameUnitText by remember { mutableStateOf("") }
    var unitToDelete by remember { mutableStateOf<UnitEntity?>(null) }

    categoryToRename?.let { cat ->
        AlertDialog(
            onDismissRequest = { categoryToRename = null },
            title = { Text("Renombrar categoría") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Nuevo nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameText.isNotBlank()) {
                            onRenameCategory(cat, renameText)
                            categoryToRename = null
                        }
                    }
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { categoryToRename = null }) { Text("Cancelar") }
            }
        )
    }

    categoryToDelete?.let { cat ->
        AlertDialog(
            onDismissRequest = { categoryToDelete = null },
            title = { Text("¿Eliminar categoría?") },
            text = {
                Text("Se quitará \"${cat.name}\" de la lista de categorías. Los productos ya registrados conservarán su etiqueta actual.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCategory(cat)
                        categoryToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { categoryToDelete = null }) { Text("Cancelar") }
            }
        )
    }

    unitToRename?.let { unit ->
        AlertDialog(
            onDismissRequest = { unitToRename = null },
            title = { Text("Editar unidad") },
            text = {
                OutlinedTextField(
                    value = renameUnitText,
                    onValueChange = { renameUnitText = it },
                    label = { Text("Nombre o abreviatura (ej. kg, lb, L, Oz)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_unit_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameUnitText.isNotBlank()) {
                            onRenameUnit(unit, renameUnitText)
                            unitToRename = null
                        }
                    },
                    modifier = Modifier.testTag("confirm_rename_unit_button")
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { unitToRename = null }) { Text("Cancelar") }
            }
        )
    }

    unitToDelete?.let { unit ->
        AlertDialog(
            onDismissRequest = { unitToDelete = null },
            title = { Text("¿Eliminar unidad?") },
            text = {
                Text("Se quitará \"${unit.name}\" de la lista de unidades. Los productos ya registrados conservarán su etiqueta actual.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUnit(unit)
                        unitToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { unitToDelete = null }) { Text("Cancelar") }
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Mi negocio",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Valoración, categorías y datos para tus reportes PDF",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            }
        }

        // Valuation & Lifetime Summary Card
        item {
            MarketCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text("Resumen general del negocio", style = MaterialTheme.typography.titleMedium)
                    }
                    StatRow("Productos activos", "${ov.productCount} (${ov.outOfStockCount} agotados)")
                    StatRow("Unidades en almacén", FormatUtils.quantity(ov.totalUnits))
                    StatRow("Valor de inventario (costo)", FormatUtils.currency(ov.inventoryCostValue, sym))
                    StatRow("Valor potencial de venta", FormatUtils.currency(ov.inventorySaleValue, sym), MaterialTheme.colorScheme.primary)
                    StatRow("Ganancia potencial en stock", FormatUtils.currency(ov.potentialProfit, sym), ext.positive)
                    HorizontalDivider(color = ext.cardBorder)
                    StatRow("Ventas acumuladas", FormatUtils.currency(ov.lifetimeSales, sym))
                    StatRow("Mermas acumuladas", "-${FormatUtils.currency(ov.lifetimeShrinkage, sym)}", ext.merma)
                    StatRow(
                        "Ganancia neta acumulada",
                        FormatUtils.currency(ov.lifetimeNetProfit, sym),
                        if (ov.lifetimeNetProfit >= 0) ext.positive else ext.merma,
                        bold = true
                    )
                }
            }
        }

        // Inventory PDF export (preserved exactly as requested)
        item {
            OutlinedButton(
                onClick = onExportInventoryPdf,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("export_inventory_pdf_button")
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Exportar inventario completo en PDF",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Category Management Card
        item {
            MarketCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Category,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text("Categorías (${state.categories.size})", style = MaterialTheme.typography.titleMedium)
                            Text("Organiza los productos de tu mercado", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it },
                            placeholder = { Text("Nueva categoría...") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_category_input")
                        )
                        Surface(
                            onClick = {
                                if (newCategoryName.isNotBlank()) {
                                    onAddCategory(newCategoryName)
                                    newCategoryName = ""
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(54.dp)
                                .testTag("add_category_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "Agregar categoría",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.categories.forEach { cat ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 12.dp, end = 2.dp)
                                ) {
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    IconButton(
                                        onClick = {
                                            renameText = cat.name
                                            categoryToRename = cat
                                        }
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Renombrar ${cat.name}",
                                            tint = ext.mutedText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { categoryToDelete = cat }
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Eliminar ${cat.name}",
                                            tint = ext.merma,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Units Management Card (right under Categories)
        item {
            MarketCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Scale,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text("Unidades de medida (${state.units.size})", style = MaterialTheme.typography.titleMedium)
                            Text("Añade o edita kg, lb, L, Oz, caja, lata, botella...", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newUnitName,
                            onValueChange = { newUnitName = it },
                            placeholder = { Text("Nueva unidad (ej. lb, Oz, lata)...") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_unit_input")
                        )
                        Surface(
                            onClick = {
                                if (newUnitName.isNotBlank()) {
                                    onAddUnit(newUnitName)
                                    newUnitName = ""
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(54.dp)
                                .testTag("add_unit_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "Agregar unidad",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.units.forEach { unit ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 12.dp, end = 2.dp)
                                ) {
                                    Text(
                                        text = unit.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    IconButton(
                                        onClick = {
                                            renameUnitText = unit.name
                                            unitToRename = unit
                                        },
                                        modifier = Modifier.testTag("edit_unit_${unit.id}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Editar ${unit.name}",
                                            tint = ext.mutedText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { unitToDelete = unit },
                                        modifier = Modifier.testTag("delete_unit_${unit.id}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Eliminar ${unit.name}",
                                            tint = ext.merma,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Business Profile Form (for PDF header)
        item {
            MarketCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text("Datos para tus reportes PDF", style = MaterialTheme.typography.titleMedium)
                            Text("Aparecen en el encabezado al exportar", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                        }
                    }

                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text("Nombre del mercado o negocio") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("business_name_input")
                    )
                    OutlinedTextField(
                        value = businessType,
                        onValueChange = { businessType = it },
                        label = { Text("Tipo de negocio") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("business_type_input")
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MarketCatalog.businessTypes.filter { it != "Otro" }.forEach { preset ->
                            val selected = businessType.equals(preset, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { businessType = preset },
                                label = { Text(preset, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = { Text("Responsable / Propietario (opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Teléfono") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Ubicación / Puesto") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = {
                            onSaveSettings(
                                state.settings.copy(
                                    businessName = businessName,
                                    businessType = businessType.trim().ifBlank { "Mercado / Agro" },
                                    ownerName = ownerName,
                                    phone = phone,
                                    address = address
                                )
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_business_settings_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Guardar datos del negocio")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}

@Composable
private fun StatRow(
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
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}
