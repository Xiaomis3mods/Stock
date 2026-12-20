package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.MarketCatalog
import com.example.data.MovementType
import com.example.data.ProductEntity
import com.example.ui.theme.MercaditoTokens
import com.example.util.FormatUtils
import com.example.util.ProductPhotoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditorSheet(
    editingProduct: ProductEntity?,
    categories: List<String>,
    units: List<String>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        category: String,
        unit: String,
        costPrice: Double,
        salePrice: Double,
        initialStock: Double,
        minStock: Double,
        notes: String,
        imageFileName: String,
        imageUpdatedAt: Long
    ) -> Unit,
    onDelete: ((ProductEntity) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val availableCategories = remember(categories, editingProduct) {
        val base = categories.ifEmpty { MarketCatalog.categories }
        val existing = editingProduct?.category
        if (existing != null && existing !in base) base + existing else base
    }
    val availableUnits = remember(units, editingProduct) {
        val base = units.ifEmpty { MarketCatalog.units }
        val existing = editingProduct?.unit
        if (existing != null && existing !in base) base + existing else base
    }
    var name by remember(editingProduct) { mutableStateOf(editingProduct?.name.orEmpty()) }
    var category by remember(editingProduct, availableCategories) {
        mutableStateOf(editingProduct?.category ?: availableCategories.first())
    }
    var unit by remember(editingProduct, availableUnits) {
        mutableStateOf(editingProduct?.unit ?: availableUnits.first())
    }
    var costInput by remember(editingProduct) {
        mutableStateOf(editingProduct?.let { FormatUtils.quantity(it.costPrice) }.orEmpty())
    }
    var saleInput by remember(editingProduct) {
        mutableStateOf(editingProduct?.let { FormatUtils.quantity(it.salePrice) }.orEmpty())
    }
    var stockInput by remember(editingProduct) {
        mutableStateOf(editingProduct?.let { FormatUtils.quantity(it.stock) }.orEmpty())
    }
    var minStockInput by remember(editingProduct) {
        mutableStateOf(editingProduct?.let { FormatUtils.quantity(it.minStock) } ?: "5")
    }
    var notes by remember(editingProduct) { mutableStateOf(editingProduct?.notes.orEmpty()) }
    var imageFileName by remember(editingProduct) { mutableStateOf(editingProduct?.imageFileName.orEmpty()) }
    var imageUpdatedAt by remember(editingProduct) { mutableLongStateOf(editingProduct?.imageUpdatedAt ?: 0L) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingPhoto = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    ProductPhotoManager.savePhotoFromUri(context, uri)
                }
                isProcessingPhoto = false
                res.onSuccess { savedName ->
                    imageFileName = savedName
                    imageUpdatedAt = System.currentTimeMillis()
                    errorMsg = null
                }.onFailure { err ->
                    errorMsg = err.message ?: "No se pudo cargar la fotografía."
                }
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (success && file != null) {
            isProcessingPhoto = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    ProductPhotoManager.savePhotoFromFile(context, file)
                }
                isProcessingPhoto = false
                res.onSuccess { savedName ->
                    imageFileName = savedName
                    imageUpdatedAt = System.currentTimeMillis()
                    errorMsg = null
                }.onFailure { err ->
                    errorMsg = err.message ?: "No se pudo guardar la foto de la cámara."
                }
            }
        } else if (file != null) {
            runCatching { file.delete() }
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val (file, uri) = ProductPhotoManager.createCameraCaptureTarget(context)
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        }.onFailure {
            errorMsg = "No se pudo abrir la cámara en este dispositivo."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            errorMsg = "Se requiere permiso de cámara para tomar la foto del producto."
        }
    }

    val cost = FormatUtils.parseDecimalInput(costInput) ?: 0.0
    val sale = FormatUtils.parseDecimalInput(saleInput) ?: 0.0
    val profitPerUnit = sale - cost
    val marginPct = if (sale > 0) (profitPerUnit / sale) * 100.0 else 0.0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (editingProduct == null) "Nuevo producto" else "Editar producto",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar")
                }
            }

            // Product Photo selector (Camera + Android Photo Picker)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        ProductPhotoOrFallback(
                            fileName = imageFileName,
                            imageUpdatedAt = imageUpdatedAt,
                            contentDescription = "Foto del producto",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            fallback = {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CameraAlt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        text = if (isProcessingPhoto) "Guardando..." else "Sin foto",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Foto del producto (opcional)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) launchCameraCapture()
                                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                enabled = !isProcessingPhoto,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("product_photo_camera_btn")
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Cámara", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    galleryPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isProcessingPhoto,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("product_photo_gallery_btn")
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Galería", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (imageFileName.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    imageFileName = ""
                                    imageUpdatedAt = System.currentTimeMillis()
                                },
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Quitar foto", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMsg = null
                },
                label = { Text("Nombre del producto *") },
                placeholder = { Text("Ej. Tomate saladet, Manzana roja...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_name_input")
            )

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Categoría", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                            leadingIcon = if (category == cat) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }

            // Unit chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Unidad de medida", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableUnits.forEach { u ->
                        FilterChip(
                            selected = unit == u,
                            onClick = { unit = u },
                            label = { Text(u) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }
            }

            // Prices
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = costInput,
                    onValueChange = { costInput = it; errorMsg = null },
                    label = { Text("Precio costo ($currencySymbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_cost_input")
                )
                OutlinedTextField(
                    value = saleInput,
                    onValueChange = { saleInput = it; errorMsg = null },
                    label = { Text("Precio venta ($currencySymbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_sale_input")
                )
            }

            // Live margin preview
            if (cost > 0 || sale > 0) {
                val ext = MercaditoTokens.colors
                val positive = profitPerUnit >= 0
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (positive) ext.positiveContainer else ext.mermaContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (positive) "Ganancia por $unit" else "Pérdida por $unit",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (positive) ext.onPositiveContainer else ext.onMermaContainer
                        )
                        Text(
                            text = "${FormatUtils.currency(profitPerUnit, currencySymbol)} (${FormatUtils.percent(marginPct)})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (positive) ext.positive else ext.merma
                        )
                    }
                }
            }

            // Stock fields
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (editingProduct == null) {
                    OutlinedTextField(
                        value = stockInput,
                        onValueChange = { stockInput = it; errorMsg = null },
                        label = { Text("Stock inicial ($unit)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_stock_input")
                    )
                }
                OutlinedTextField(
                    value = minStockInput,
                    onValueChange = { minStockInput = it; errorMsg = null },
                    label = { Text("Alerta stock bajo ($unit)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_min_stock_input")
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notas o proveedor (opcional)") },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium
                )
            }

            Button(
                onClick = {
                    val cleanName = name.trim()
                    val parsedCost = FormatUtils.parseDecimalInput(costInput) ?: 0.0
                    val parsedSale = FormatUtils.parseDecimalInput(saleInput) ?: 0.0
                    val parsedStock = if (editingProduct == null) FormatUtils.parseDecimalInput(stockInput) ?: 0.0 else editingProduct.stock
                    val parsedMin = FormatUtils.parseDecimalInput(minStockInput) ?: 0.0

                    when {
                        cleanName.isBlank() -> errorMsg = "Escribe el nombre del producto."
                        parsedCost < 0 || parsedSale < 0 -> errorMsg = "Los precios no pueden ser negativos."
                        parsedStock < 0 || parsedMin < 0 -> errorMsg = "Las cantidades no pueden ser negativas."
                        else -> onSave(
                            cleanName,
                            category,
                            unit,
                            parsedCost,
                            parsedSale,
                            parsedStock,
                            parsedMin,
                            notes,
                            imageFileName,
                            imageUpdatedAt
                        )
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_product_button")
            ) {
                Text(
                    text = if (editingProduct == null) "Guardar producto" else "Actualizar producto",
                    style = MaterialTheme.typography.titleSmall
                )
            }

            if (editingProduct != null && onDelete != null) {
                TextButton(
                    onClick = { onDelete(editingProduct) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("delete_product_button")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Eliminar producto del catálogo")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovementRecorderSheet(
    products: List<ProductEntity>,
    initialProduct: ProductEntity?,
    initialType: MovementType,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (productId: Long, type: MovementType, quantity: Double, customPrice: Double?, reason: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedProductId by remember(initialProduct, products) {
        mutableStateOf(initialProduct?.id ?: products.firstOrNull()?.id)
    }
    var selectedType by remember(initialType) { mutableStateOf(initialType) }
    var quantityInput by remember { mutableStateOf("1") }
    var customPriceInput by remember(selectedProductId, selectedType) {
        val prod = products.find { it.id == selectedProductId }
        mutableStateOf(prod?.let { FormatUtils.quantity(it.salePrice) }.orEmpty())
    }
    var selectedReasonChip by remember(selectedType) {
        mutableStateOf(
            when (selectedType) {
                MovementType.SHRINKAGE -> MarketCatalog.shrinkageReasons.first()
                MovementType.ADJUSTMENT_OUT -> MarketCatalog.reduceReasons.first()
                else -> ""
            }
        )
    }
    var customReasonNote by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val selectedProduct = products.find { it.id == selectedProductId }
    val qty = FormatUtils.parseDecimalInput(quantityInput) ?: 0.0
    val effectiveSalePrice = FormatUtils.parseDecimalInput(customPriceInput) ?: (selectedProduct?.salePrice ?: 0.0)
    val projectedStock = selectedProduct?.let {
        if (selectedType.isOutgoing) it.stock - qty else it.stock + qty
    } ?: 0.0

    val modeOptions = listOf(
        MovementType.SALE to "Venta",
        MovementType.RESTOCK to "Entrada",
        MovementType.ADJUSTMENT_OUT to "Rebaja",
        MovementType.SHRINKAGE to "Merma"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Registrar movimiento",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar")
                }
            }

            // Segmented movement mode
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                modeOptions.forEachIndexed { index, (type, label) ->
                    SegmentedButton(
                        selected = selectedType == type,
                        onClick = {
                            selectedType = type
                            errorMsg = null
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, modeOptions.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = when (type) {
                                MovementType.SHRINKAGE -> MercaditoTokens.colors.mermaContainer
                                MovementType.SALE -> MercaditoTokens.colors.positiveContainer
                                MovementType.ADJUSTMENT_OUT -> MercaditoTokens.colors.warningContainer
                                else -> MaterialTheme.colorScheme.primaryContainer
                            },
                            activeContentColor = when (type) {
                                MovementType.SHRINKAGE -> MercaditoTokens.colors.onMermaContainer
                                MovementType.SALE -> MercaditoTokens.colors.onPositiveContainer
                                MovementType.ADJUSTMENT_OUT -> MercaditoTokens.colors.onWarningContainer
                                else -> MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }

            // Product selector row
            if (products.isEmpty()) {
                Text(
                    text = "Primero agrega al menos un producto en Inventario.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Producto", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        products.forEach { prod ->
                            val isSelected = prod.id == selectedProductId
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedProductId = prod.id
                                    customPriceInput = FormatUtils.quantity(prod.salePrice)
                                    errorMsg = null
                                },
                                label = {
                                    Text(
                                        "${prod.name} (${FormatUtils.quantity(prod.stock)} ${prod.unit})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            }

            if (selectedProduct != null) {
                // Quantity input with stepper
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Cantidad (${selectedProduct.unit}) · Disponible: ${FormatUtils.quantity(selectedProduct.stock)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = {
                                val next = (qty - 1.0).coerceAtLeast(0.0)
                                quantityInput = FormatUtils.quantity(next)
                                errorMsg = null
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Restar 1")
                            }
                        }
                        OutlinedTextField(
                            value = quantityInput,
                            onValueChange = { quantityInput = it; errorMsg = null },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("movement_qty_input")
                        )
                        Surface(
                            onClick = {
                                quantityInput = FormatUtils.quantity(qty + 1.0)
                                errorMsg = null
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "Sumar 1",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.5, 1.0, 5.0, 10.0).forEach { delta ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    quantityInput = FormatUtils.quantity(qty + delta)
                                    errorMsg = null
                                },
                                label = { Text("+${FormatUtils.quantity(delta)}") }
                            )
                        }
                    }
                }

                // Sale price override
                if (selectedType == MovementType.SALE) {
                    OutlinedTextField(
                        value = customPriceInput,
                        onValueChange = { customPriceInput = it },
                        label = { Text("Precio de venta por ${selectedProduct.unit} ($currencySymbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("movement_sale_price_input")
                    )
                }

                // Shrinkage or reduce mandatory reason chips
                if (selectedType == MovementType.SHRINKAGE || selectedType == MovementType.ADJUSTMENT_OUT) {
                    val reasons = if (selectedType == MovementType.SHRINKAGE) {
                        MarketCatalog.shrinkageReasons
                    } else {
                        MarketCatalog.reduceReasons
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (selectedType == MovementType.SHRINKAGE) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MercaditoTokens.colors.merma,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = if (selectedType == MovementType.SHRINKAGE) "Motivo de la merma *" else "Motivo de la rebaja",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            reasons.forEach { r ->
                                FilterChip(
                                    selected = selectedReasonChip == r,
                                    onClick = {
                                        selectedReasonChip = r
                                        errorMsg = null
                                    },
                                    label = { Text(r) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = if (selectedType == MovementType.SHRINKAGE) {
                                            MercaditoTokens.colors.mermaContainer
                                        } else {
                                            MercaditoTokens.colors.warningContainer
                                        },
                                        selectedLabelColor = if (selectedType == MovementType.SHRINKAGE) {
                                            MercaditoTokens.colors.onMermaContainer
                                        } else {
                                            MercaditoTokens.colors.onWarningContainer
                                        }
                                    )
                                )
                            }
                        }
                        OutlinedTextField(
                            value = customReasonNote,
                            onValueChange = { customReasonNote = it; errorMsg = null },
                            label = {
                                Text(
                                    if (selectedReasonChip == "Otro") "Describe el motivo *"
                                    else "Detalle adicional (opcional)"
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("movement_reason_input")
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = customReasonNote,
                        onValueChange = { customReasonNote = it },
                        label = { Text("Nota o referencia (opcional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Live impact preview card
                val ext = MercaditoTokens.colors
                val insufficient = selectedType.isOutgoing && projectedStock < -0.0001
                val cardBg = when {
                    insufficient || selectedType == MovementType.SHRINKAGE -> ext.mermaContainer
                    selectedType == MovementType.SALE -> ext.positiveContainer
                    selectedType == MovementType.ADJUSTMENT_OUT -> ext.warningContainer
                    else -> MaterialTheme.colorScheme.primaryContainer
                }
                val textTint = when {
                    insufficient || selectedType == MovementType.SHRINKAGE -> ext.merma
                    selectedType == MovementType.SALE -> ext.positive
                    selectedType == MovementType.ADJUSTMENT_OUT -> ext.warning
                    else -> MaterialTheme.colorScheme.primary
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Nuevo stock proyectado", style = MaterialTheme.typography.labelMedium, color = textTint)
                            Text(
                                text = "${FormatUtils.quantity(projectedStock.coerceAtLeast(0.0))} ${selectedProduct.unit}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = textTint
                            )
                        }
                        when (selectedType) {
                            MovementType.SALE -> {
                                val rev = qty * effectiveSalePrice
                                val gain = (effectiveSalePrice - selectedProduct.costPrice) * qty
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Total venta", style = MaterialTheme.typography.bodySmall, color = textTint)
                                    Text(
                                        text = "${FormatUtils.currency(rev, currencySymbol)} · Ganancia ${FormatUtils.currency(gain, currencySymbol)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = textTint
                                    )
                                }
                            }
                            MovementType.SHRINKAGE -> {
                                val loss = qty * selectedProduct.costPrice
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Pérdida estimada (a costo)", style = MaterialTheme.typography.bodySmall, color = textTint)
                                    Text(
                                        text = "-${FormatUtils.currency(loss, currencySymbol)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = textTint
                                    )
                                }
                            }
                            MovementType.RESTOCK -> {
                                val cost = qty * selectedProduct.costPrice
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Inversión en surtido", style = MaterialTheme.typography.bodySmall, color = textTint)
                                    Text(
                                        text = FormatUtils.currency(cost, currencySymbol),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = textTint
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium
                    )
                }

                val buttonColor = when (selectedType) {
                    MovementType.SHRINKAGE -> MercaditoTokens.colors.merma
                    MovementType.SALE -> MercaditoTokens.colors.positive
                    MovementType.ADJUSTMENT_OUT -> MercaditoTokens.colors.warning
                    else -> MaterialTheme.colorScheme.primary
                }
                Button(
                    onClick = {
                        val finalReason = when {
                            selectedReasonChip == "Otro" -> customReasonNote.trim()
                            selectedReasonChip.isNotBlank() && customReasonNote.isNotBlank() ->
                                "$selectedReasonChip — ${customReasonNote.trim()}"
                            selectedReasonChip.isNotBlank() -> selectedReasonChip
                            else -> customReasonNote.trim()
                        }
                        when {
                            qty <= 0.0 -> errorMsg = "Ingresa una cantidad mayor a cero."
                            selectedType.isOutgoing && qty > selectedProduct.stock + 0.0001 ->
                                errorMsg = "No hay suficiente stock disponible."
                            selectedType == MovementType.SHRINKAGE && finalReason.isBlank() ->
                                errorMsg = "Indica el motivo de la merma."
                            else -> onConfirm(
                                selectedProduct.id,
                                selectedType,
                                qty,
                                if (selectedType == MovementType.SALE) effectiveSalePrice else null,
                                finalReason
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = buttonColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_movement_button")
                ) {
                    Text(
                        text = when (selectedType) {
                            MovementType.SALE -> "Registrar venta"
                            MovementType.RESTOCK -> "Añadir al inventario"
                            MovementType.ADJUSTMENT_OUT -> "Registrar rebaja"
                            MovementType.SHRINKAGE -> "Registrar merma"
                            MovementType.ADJUSTMENT_IN -> "Registrar ajuste"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfExportSheet(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MercaditoTokens.colors.mutedText)
                }
            }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    onDismiss()
                    onShare()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("pdf_share_button")
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Compartir / Imprimir PDF")
            }
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onSave()
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("pdf_save_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Guardar PDF en el dispositivo")
            }
        }
    }
}
