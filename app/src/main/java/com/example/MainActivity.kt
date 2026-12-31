package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.BackupPayload
import com.example.data.CashClosureEntity
import com.example.data.CashClosurePreview
import com.example.data.MovementType
import com.example.data.ProductEntity
import com.example.data.ThemeMode
import com.example.ui.MercaditoViewModel
import com.example.ui.UiEvent
import com.example.ui.components.CashClosureDetailSheet
import com.example.ui.components.CashClosureSheet
import com.example.ui.components.MovementRecorderSheet
import com.example.ui.components.PdfExportSheet
import com.example.ui.components.ProductEditorSheet
import com.example.ui.screens.BusinessScreen
import com.example.ui.screens.CreateFirstAdminScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.LicenseExpiredScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupLockScreen
import com.example.ui.screens.UsersScreen
import com.example.ui.theme.MercaditoTheme
import com.example.ui.theme.MercaditoTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MarketTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    POS("caja", "Caja", Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale),
    HOME("inicio", "Inicio", Icons.Rounded.Home, Icons.Outlined.Home),
    INVENTORY("inventario", "Inventario", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    REPORTS("reportes", "Reportes", Icons.Rounded.Assessment, Icons.Outlined.Assessment),
    SETTINGS("ajustes", "Ajustes", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

private enum class PendingPdfKind { DAILY, INVENTORY }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MercaditoViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val syncState by viewModel.syncState.collectAsStateWithLifecycle()
            var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

            LaunchedEffect(state.settings.licenseExpiresAt, state.settings.isInitialSetupDone) {
                while (true) {
                    val now = System.currentTimeMillis()
                    nowMillis = now
                    if (state.settings.isInitialSetupDone && state.settings.licenseExpiresAt != null) {
                        viewModel.heartbeatLicense(now)
                    }
                    delay(1_000L)
                }
            }

            val useDarkTheme = when (state.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val isExpired = state.settings.isLicenseExpired(nowMillis)

            MercaditoTheme(darkTheme = useDarkTheme) {
                when {
                    !state.usersLoaded -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }
                    !state.settings.isInitialSetupDone -> {
                        SetupLockScreen(
                            onVerifyPassword = viewModel::verifyAdminPassword,
                            onCompleteSetup = viewModel::completeInitialSetupWithAdmin
                        )
                    }
                    isExpired -> {
                        LicenseExpiredScreen(
                            businessName = state.settings.businessName,
                            expiredPlanLabel = state.settings.licensePlan.label,
                            expiredAt = state.settings.licenseExpiresAt,
                            onVerifyPassword = viewModel::verifyAdminPassword,
                            onRenewLicense = viewModel::renewLicense
                        )
                    }
                    !state.hasAdminUser -> {
                        CreateFirstAdminScreen(
                            businessName = state.settings.businessName,
                            onCreateAdmin = viewModel::createFirstAdmin
                        )
                    }
                    state.currentUser == null -> {
                        LoginScreen(
                            businessName = state.settings.businessName,
                            users = state.users,
                            onLogin = viewModel::login
                        )
                    }
                    else -> {
                        MercaditoApp(
                            viewModel = viewModel,
                            nowMillis = nowMillis
                        )
                    }
                }

                // Manual approval dialog for incoming local WiFi pairing requests
                syncState.pendingPairRequest?.let { req ->
                    AlertDialog(
                        onDismissRequest = { viewModel.respondToPairRequest(false) },
                        title = { Text("Solicitud de conexión WiFi") },
                        text = {
                            Text(
                                "El dispositivo \"${req.deviceLabel}\" del negocio \"${req.businessName}\" (${req.host}) desea vincularse para sincronizar datos en tiempo real por WiFi local.\n\n¿Deseas permitir la vinculación?"
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = { viewModel.respondToPairRequest(true) },
                                modifier = Modifier.testTag("accept_wifi_pair_button")
                            ) {
                                Text("Aceptar y vincular")
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { viewModel.respondToPairRequest(false) },
                                modifier = Modifier.testTag("reject_wifi_pair_button")
                            ) {
                                Text("Rechazar")
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MercaditoApp(
    viewModel: MercaditoViewModel,
    nowMillis: Long
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val directSyncState by viewModel.directSyncState.collectAsStateWithLifecycle()
    val webServerState by viewModel.webServerState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val busyLabel by viewModel.busyLabel.collectAsStateWithLifecycle()

    val cartQuantities by viewModel.cartQuantities.collectAsStateWithLifecycle()
    val cartDiscount by viewModel.cartDiscount.collectAsStateWithLifecycle()
    val cartNote by viewModel.cartNote.collectAsStateWithLifecycle()
    val posCategory by viewModel.posCategory.collectAsStateWithLifecycle()
    val posSearch by viewModel.posSearch.collectAsStateWithLifecycle()
    val posSortByPrice by viewModel.posSortByPrice.collectAsStateWithLifecycle()
    val posAccounts by viewModel.posAccounts.collectAsStateWithLifecycle()
    val activePosAccountId by viewModel.activePosAccountId.collectAsStateWithLifecycle()

    val paymentMethod by viewModel.paymentMethod.collectAsStateWithLifecycle()
    val splitCashInput by viewModel.splitCashInput.collectAsStateWithLifecycle()
    val splitTransferInput by viewModel.splitTransferInput.collectAsStateWithLifecycle()
    val cashTenderedInput by viewModel.cashTenderedInput.collectAsStateWithLifecycle()
    val lastSaleTicket by viewModel.lastSaleTicket.collectAsStateWithLifecycle()
    val printerConfig by viewModel.printerConfig.collectAsStateWithLifecycle()
    val pairedPrinters by viewModel.pairedPrinters.collectAsStateWithLifecycle()

    val isAdmin = state.isAdmin
    val activeUserName = state.currentUser?.displayName.orEmpty().ifBlank { "Usuario" }

    var currentTab by remember { mutableStateOf(MarketTab.POS) }
    var settingsSubTab by remember { mutableStateOf(0) } // 0 = Ajustes, 1 = Usuarios, 2 = Negocio

    LaunchedEffect(isAdmin) {
        if (!isAdmin) currentTab = MarketTab.POS
    }

    var showProductSheet by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }

    var showMovementSheet by remember { mutableStateOf(false) }
    var movementTargetProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var movementInitialType by remember { mutableStateOf(MovementType.SALE) }

    var pendingPdfExport by remember { mutableStateOf<PendingPdfKind?>(null) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    var pendingBackupJson by remember { mutableStateOf<String?>(null) }
    var restorePreview by remember { mutableStateOf<BackupPayload?>(null) }

    var closurePreview by remember { mutableStateOf<CashClosurePreview?>(null) }
    var selectedClosureDetail by remember { mutableStateOf<CashClosureEntity?>(null) }

    var showPosPrintMenu by remember { mutableStateOf(false) }
    var showPrinterSettings by remember { mutableStateOf(false) }
    var initialPrinterMode by remember { mutableStateOf<com.example.printing.PrinterConnectionType?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.refreshPairedPrinters()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Permiso Bluetooth denegado. Puedes usar Impresora del sistema o WiFi IP.")
            }
        }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val file = pendingSaveFile
        pendingSaveFile = null
        if (uri != null && file != null && file.exists()) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            file.inputStream().use { input -> input.copyTo(out) }
                        }
                    }.isSuccess
                }
                if (ok) {
                    viewModel.notifyMessage("PDF guardado correctamente en tu dispositivo.")
                } else {
                    viewModel.notifyMessage("No se pudo guardar el archivo PDF.", isError = true)
                }
            }
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingBackupJson
        pendingBackupJson = null
        if (uri != null && json != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }.isSuccess
                }
                if (ok) {
                    viewModel.notifyMessage("Copia de seguridad guardada correctamente.")
                } else {
                    viewModel.notifyMessage("No se pudo guardar la copia de seguridad.", isError = true)
                }
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val content = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                }
                if (content.isNullOrBlank()) {
                    viewModel.notifyMessage("No se pudo leer el archivo seleccionado.", isError = true)
                } else {
                    viewModel.parseBackupFile(content)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> {
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = SnackbarDuration.Short
                    )
                }
                is UiEvent.SharePdf -> {
                    runCatching {
                        val authority = "${context.packageName}.fileprovider"
                        val contentUri = FileProvider.getUriForFile(context, authority, event.file)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, contentUri)
                            putExtra(Intent.EXTRA_SUBJECT, event.title)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Compartir reporte PDF"))
                    }.onFailure {
                        viewModel.notifyMessage("No se encontró una app para compartir el PDF.", isError = true)
                    }
                }
                is UiEvent.ShareBackup -> {
                    runCatching {
                        val authority = "${context.packageName}.fileprovider"
                        val contentUri = FileProvider.getUriForFile(context, authority, event.file)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_STREAM, contentUri)
                            putExtra(Intent.EXTRA_SUBJECT, event.title)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Compartir copia de seguridad"))
                    }.onFailure {
                        viewModel.notifyMessage("No se encontró una app para compartir la copia.", isError = true)
                    }
                }
                is UiEvent.SaveBackupReady -> {
                    pendingBackupJson = event.json
                    createBackupLauncher.launch(event.suggestedFileName)
                }
                is UiEvent.RestorePreviewReady -> {
                    restorePreview = event.payload
                }
            }
        }
    }

    if (currentTab != MarketTab.POS) {
        BackHandler { currentTab = MarketTab.POS }
    }

    restorePreview?.let { payload ->
        val dateText = remember(payload.exportedAt) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(payload.exportedAt))
        }
        AlertDialog(
            onDismissRequest = { restorePreview = null },
            title = { Text("¿Restaurar copia de seguridad?") },
            text = {
                Text(
                    "Negocio: ${payload.settings.businessName}\n" +
                        "Fecha: $dateText\n" +
                        "Contenido: ${payload.products.size} producto(s), ${payload.categories.size} categoría(s) y ${payload.movements.size} movimiento(s).\n\n" +
                        "Los datos actuales de este dispositivo se reemplazarán por esta copia."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.confirmRestoreBackup(payload)
                        restorePreview = null
                    },
                    modifier = Modifier.testTag("confirm_restore_backup_button")
                ) {
                    Text("Restaurar ahora")
                }
            },
            dismissButton = {
                TextButton(onClick = { restorePreview = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    fun openAddProduct() {
        editingProduct = null
        showProductSheet = true
    }

    fun openEditProduct(product: ProductEntity) {
        editingProduct = product
        showProductSheet = true
    }

    fun openMovement(product: ProductEntity?, type: MovementType) {
        if (state.products.isEmpty()) {
            viewModel.notifyMessage("Primero añade un producto para registrar movimientos.")
            openAddProduct()
            return
        }
        movementTargetProduct = product
        movementInitialType = type
        showMovementSheet = true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp || maxWidth > maxHeight
        val isShortLandscape = useRail && maxHeight < 480.dp

        Scaffold(
            contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(14.dp),
                        containerColor = MaterialTheme.colorScheme.onBackground,
                        contentColor = MaterialTheme.colorScheme.background
                    )
                }
            },
            floatingActionButton = {
                if (isAdmin && (currentTab == MarketTab.HOME || currentTab == MarketTab.INVENTORY)) {
                    ExtendedFloatingActionButton(
                        onClick = { openAddProduct() },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("Nuevo producto") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("fab_add_product")
                    )
                }
            },
            bottomBar = {
                if (isAdmin && !useRail) {
                    NavigationBar(
                        containerColor = MercaditoTokens.colors.cardSurface,
                        tonalElevation = 0.dp
                    ) {
                        MarketTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                alwaysShowLabel = true,
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        letterSpacing = 0.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Visible
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MercaditoTokens.colors.mutedText,
                                    unselectedTextColor = MercaditoTokens.colors.mutedText
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isAdmin && useRail) {
                    NavigationRail(
                        containerColor = MercaditoTokens.colors.cardSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = if (isShortLandscape) 2.dp else 8.dp),
                            verticalArrangement = Arrangement.spacedBy(if (isShortLandscape) 0.dp else 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            MarketTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    alwaysShowLabel = true,
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                            modifier = Modifier.size(if (isShortLandscape) 20.dp else 24.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            fontSize = 10.sp,
                                            lineHeight = 12.sp,
                                            letterSpacing = 0.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MercaditoTokens.colors.mutedText,
                                        unselectedTextColor = MercaditoTokens.colors.mutedText
                                    ),
                                    modifier = Modifier.testTag("rail_${tab.route}")
                                )
                            }
                        }
                    }
                    VerticalDivider(color = MercaditoTokens.colors.cardBorder)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val effectiveTab = if (isAdmin) currentTab else MarketTab.POS
                    AnimatedContent(
                        targetState = effectiveTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "tab_content",
                        modifier = if (effectiveTab == MarketTab.POS) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier
                                .fillMaxSize()
                                .widthIn(max = 1200.dp)
                        }
                    ) { tab ->
                        when (tab) {
                            MarketTab.POS -> PosScreen(
                                state = state,
                                isAdmin = isAdmin,
                                activeUserName = activeUserName,
                                cartQuantities = cartQuantities,
                                cartDiscount = cartDiscount,
                                cartNote = cartNote,
                                selectedCategory = posCategory,
                                searchQuery = posSearch,
                                sortByPrice = posSortByPrice,
                                onCategorySelect = viewModel::setPosCategory,
                                onSearchChange = viewModel::setPosSearch,
                                onToggleSort = viewModel::togglePosSort,
                                onProductTap = viewModel::addProductToCart,
                                onAdjustCartQty = viewModel::adjustCartQty,
                                onRemoveFromCart = viewModel::removeFromCart,
                                onSetDiscount = viewModel::setCartDiscount,
                                onSetNote = viewModel::setCartNote,
                                onClearCart = viewModel::clearCart,
                                onCheckout = { viewModel.checkoutCart() },
                                onAddNewProduct = { if (isAdmin) openAddProduct() },
                                onOpenCashRegister = { openingCash, note ->
                                    viewModel.openCashRegister(openingCash, note)
                                },
                                onOpenCashClosure = { closurePreview = viewModel.buildCurrentClosurePreview() },
                                onLogout = viewModel::logout,
                                paymentMethod = paymentMethod,
                                splitCashInput = splitCashInput,
                                splitTransferInput = splitTransferInput,
                                cashTenderedInput = cashTenderedInput,
                                onSelectPaymentMethod = viewModel::setPaymentMethod,
                                onSplitCashChanged = viewModel::onCashSplitAmountChanged,
                                onSplitTransferChanged = viewModel::onTransferAmountChanged,
                                onCashTenderedChanged = viewModel::onCashTenderedChanged,
                                onOpenPrintMenu = { showPosPrintMenu = true },
                                posAccounts = posAccounts,
                                activePosAccountId = activePosAccountId,
                                onSelectPosAccount = viewModel::selectPosAccount,
                                onCreatePosAccount = viewModel::createPosAccount,
                                onDeletePosAccount = viewModel::deletePosAccount
                            )
                            MarketTab.HOME -> HomeScreen(
                                state = state,
                                onQuickAction = { type -> openMovement(null, type) },
                                onRestockProduct = { prod -> openMovement(prod, MovementType.RESTOCK) },
                                onAddProduct = { openAddProduct() },
                                onOpenInventory = { lowStock ->
                                    viewModel.toggleOnlyLowStock(lowStock)
                                    currentTab = MarketTab.INVENTORY
                                },
                                onOpenReports = { currentTab = MarketTab.REPORTS },
                                onExportDailyPdf = { pendingPdfExport = PendingPdfKind.DAILY }
                            )
                            MarketTab.INVENTORY -> InventoryScreen(
                                state = state,
                                onSearchChange = viewModel::setSearchQuery,
                                onCategorySelect = viewModel::setSelectedCategory,
                                onToggleLowStock = { viewModel.toggleOnlyLowStock() },
                                onAddProduct = { openAddProduct() },
                                onEditProduct = { openEditProduct(it) },
                                onMoveProduct = { prod, type -> openMovement(prod, type) },
                                onExportInventoryPdf = { pendingPdfExport = PendingPdfKind.INVENTORY }
                            )
                            MarketTab.REPORTS -> ReportsScreen(
                                state = state,
                                onShiftDate = viewModel::shiftSelectedDate,
                                onSelectDate = viewModel::setSelectedDateKey,
                                onFilterMovement = viewModel::setReportMovementFilter,
                                onSearchMovementChange = viewModel::setReportSearchQuery,
                                onUndoMovement = viewModel::undoMovement,
                                onExportPdf = { pendingPdfExport = PendingPdfKind.DAILY },
                                onExportInventoryPdf = { pendingPdfExport = PendingPdfKind.INVENTORY },
                                onOpenClosure = { selectedClosureDetail = it }
                            )
                            MarketTab.SETTINGS -> Column(modifier = Modifier.fillMaxSize()) {
                                SingleChoiceSegmentedButtonRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(top = 12.dp)
                                ) {
                                    SegmentedButton(
                                        selected = settingsSubTab == 0,
                                        onClick = { settingsSubTab = 0 },
                                        shape = SegmentedButtonDefaults.itemShape(0, 3),
                                        colors = SegmentedButtonDefaults.colors(
                                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.testTag("subtab_ajustes")
                                    ) {
                                        Text("Ajustes", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    SegmentedButton(
                                        selected = settingsSubTab == 1,
                                        onClick = { settingsSubTab = 1 },
                                        shape = SegmentedButtonDefaults.itemShape(1, 3),
                                        colors = SegmentedButtonDefaults.colors(
                                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.testTag("subtab_usuarios")
                                    ) {
                                        Text("Usuarios", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    SegmentedButton(
                                        selected = settingsSubTab == 2,
                                        onClick = { settingsSubTab = 2 },
                                        shape = SegmentedButtonDefaults.itemShape(2, 3),
                                        colors = SegmentedButtonDefaults.colors(
                                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.testTag("subtab_negocio")
                                    ) {
                                        Text("Negocio", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    when (settingsSubTab) {
                                        0 -> SettingsScreen(
                                            state = state,
                                            syncState = syncState,
                                            directSyncState = directSyncState,
                                            nowMillis = nowMillis,
                                            onSelectTheme = viewModel::setThemeMode,
                                            onSelectCurrency = viewModel::setCurrency,
                                            onToggleWifiSync = viewModel::setWifiSyncEnabled,
                                            onStartWifiScan = viewModel::startWifiScan,
                                            onStopWifiScan = viewModel::stopWifiScan,
                                            onRequestPair = viewModel::requestPairWithPeer,
                                            onConnectByIp = viewModel::connectWifiByIp,
                                            onUnpairPeer = viewModel::unpairPeer,
                                            onSyncNow = viewModel::syncNow,
                                            onStartHotspot = viewModel::startHotspotSync,
                                            onStopHotspot = viewModel::stopHotspotSync,
                                            onStartP2pDiscovery = viewModel::startWifiDirectDiscovery,
                                            onStopP2pDiscovery = viewModel::stopWifiDirectDiscovery,
                                            onCreateP2pGroup = viewModel::createWifiDirectGroup,
                                            onConnectP2pPeer = viewModel::connectWifiDirectPeer,
                                            onDisconnectP2p = viewModel::disconnectWifiDirect,
                                            printerConfig = printerConfig,
                                            onConnectBluetoothPrinter = {
                                                initialPrinterMode = com.example.printing.PrinterConnectionType.BLUETOOTH
                                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                                                    !com.example.printing.TicketPrinterManager.hasBluetoothConnectPermission(context)
                                                ) {
                                                    bluetoothPermissionLauncher.launch(android.Manifest.permission.BLUETOOTH_CONNECT)
                                                } else {
                                                    viewModel.refreshPairedPrinters()
                                                }
                                                showPrinterSettings = true
                                            },
                                            onConnectWifiPrinter = {
                                                initialPrinterMode = com.example.printing.PrinterConnectionType.NETWORK_TCP
                                                showPrinterSettings = true
                                            },
                                            onTogglePrinterAutoPrint = { enabled ->
                                                viewModel.updatePrinterConfig(printerConfig.copy(autoPrintOnSale = enabled))
                                            },
                                            onPrintTestTicket = viewModel::printTestTicket,
                                            onDisconnectPrinter = viewModel::disconnectPrinter,
                                            onSaveBackup = viewModel::prepareBackupForSave,
                                            onShareBackup = viewModel::prepareBackupForShare,
                                            onImportBackup = {
                                                openBackupLauncher.launch(
                                                    arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")
                                                )
                                            },
                                            onClearMovements = viewModel::clearAllMovements,
                                            onResetAllData = viewModel::resetAllData,
                                            onVerifyMasterPassword = viewModel::verifyAdminPassword,
                                            onRenewLicenseWithMasterKey = viewModel::renewLicenseWithMasterKey,
                                            onRenewLicenseAddDaysWithMasterKey = viewModel::renewLicenseAddDaysWithMasterKey,
                                            onUpdateDeveloperModesWithMasterKey = viewModel::updateDeveloperModesWithMasterKey,
                                            webServerState = webServerState,
                                            onToggleWebServer = viewModel::setWebServerEnabled,
                                            onRefreshWebServerIp = viewModel::refreshWebServerIp,
                                            onShowMessage = { msg -> viewModel.notifyMessage(msg) }
                                        )
                                        1 -> UsersScreen(
                                            state = state,
                                            onCreateCashier = viewModel::createCashierUser,
                                            onUpdateUser = viewModel::updateUserProfile,
                                            onDeleteUser = viewModel::deleteUser,
                                            onLogout = viewModel::logout
                                        )
                                        else -> BusinessScreen(
                                            state = state,
                                            onSaveSettings = viewModel::updateSettings,
                                            onAddCategory = viewModel::addCategory,
                                            onRenameCategory = viewModel::renameCategory,
                                            onDeleteCategory = viewModel::deleteCategory,
                                            onAddUnit = viewModel::addUnit,
                                            onRenameUnit = viewModel::renameUnit,
                                            onDeleteUnit = viewModel::deleteUnit,
                                            onExportInventoryPdf = { pendingPdfExport = PendingPdfKind.INVENTORY }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Loading overlay during PDF/backup work
        if (isBusy) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(shape = RoundedCornerShape(18.dp), color = MercaditoTokens.colors.cardSurface) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Text(
                            text = "  $busyLabel",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }
    }

    closurePreview?.let { preview ->
        CashClosureSheet(
            preview = preview,
            closedByName = activeUserName,
            currencySymbol = state.settings.currencySymbol,
            isAdmin = isAdmin,
            onDismiss = { closurePreview = null },
            onConfirmClosure = { opening, counted, note, onSaved ->
                viewModel.confirmCashClosure(preview, opening, counted, note, onSaved)
            },
            onSharePdf = { saved ->
                viewModel.generateCashClosurePdf(saved, shareAfter = true)
            },
            onSavePdf = { saved ->
                viewModel.generateCashClosurePdf(saved, shareAfter = false) { file ->
                    pendingSaveFile = file
                    createPdfLauncher.launch("cierre_caja_${saved.dateKey}.pdf")
                }
            },
            onPrintClosureTicket = { saved ->
                viewModel.printCashClosureTicket(saved)
            },
            onPrintDailySalesTicket = {
                viewModel.printDailySalesTicket(preview.dateKey)
            }
        )
    }

    selectedClosureDetail?.let { closure ->
        if (isAdmin) {
            CashClosureDetailSheet(
                closure = closure,
                currencySymbol = state.settings.currencySymbol,
                isAdmin = isAdmin,
                onDismiss = { selectedClosureDetail = null },
                onSharePdf = {
                    viewModel.generateCashClosurePdf(closure, shareAfter = true)
                },
                onSavePdf = {
                    viewModel.generateCashClosurePdf(closure, shareAfter = false) { file ->
                        pendingSaveFile = file
                        createPdfLauncher.launch("cierre_caja_${closure.dateKey}.pdf")
                    }
                },
                onPrintClosureTicket = {
                    viewModel.printCashClosureTicket(closure)
                },
                onPrintDailySalesTicket = {
                    viewModel.printDailySalesTicket(closure.dateKey)
                }
            )
        }
    }

    if (showPosPrintMenu) {
        val latestTodayClosure = state.cashClosures
            .filter { it.dateKey == state.todayKey }
            .maxByOrNull { it.closedAt }
        com.example.ui.components.PosPrintMenuSheet(
            isAdmin = isAdmin,
            printerConfig = printerConfig,
            lastSaleTicket = lastSaleTicket,
            hasTodayClosure = latestTodayClosure != null,
            onDismiss = { showPosPrintMenu = false },
            onPrintLastSale = viewModel::printLastSaleTicket,
            onPrintInventoryTicket = viewModel::printInventoryTicket,
            onPrintInventoryPdf = { viewModel.generateInventoryReportPdf(shareAfter = true) },
            onPrintLatestClosureTicket = {
                latestTodayClosure?.let { viewModel.printCashClosureTicket(it) }
            },
            onPrintLatestClosurePdf = {
                latestTodayClosure?.let { viewModel.generateCashClosurePdf(it, shareAfter = true) }
            },
            onPrintDailySalesTicket = { viewModel.printDailySalesTicket(state.todayKey) },
            onPrintDailySalesPdf = { viewModel.generateDailyReportPdf(shareAfter = true) },
            onOpenPrinterSettings = {
                initialPrinterMode = null
                viewModel.refreshPairedPrinters()
                showPrinterSettings = true
            }
        )
    }

    if (showPrinterSettings) {
        com.example.ui.components.PrinterSettingsDialog(
            isAdmin = isAdmin,
            currentConfig = printerConfig,
            pairedPrinters = pairedPrinters,
            initialMode = initialPrinterMode,
            onRequestBluetoothPermissionAndRefresh = {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                    !com.example.printing.TicketPrinterManager.hasBluetoothConnectPermission(context)
                ) {
                    bluetoothPermissionLauncher.launch(android.Manifest.permission.BLUETOOTH_CONNECT)
                } else {
                    viewModel.refreshPairedPrinters()
                }
            },
            onSave = viewModel::updatePrinterConfig,
            onPrintTest = { cfg ->
                viewModel.updatePrinterConfig(cfg)
                viewModel.printTestTicket()
            },
            onDismiss = {
                showPrinterSettings = false
                initialPrinterMode = null
            }
        )
    }

    if (isAdmin && showProductSheet) {
        ProductEditorSheet(
            editingProduct = editingProduct,
            categories = state.categoryNames,
            units = state.unitNames,
            currencySymbol = state.settings.currencySymbol,
            onDismiss = { showProductSheet = false },
            onSave = { name, category, unit, cost, sale, stock, minStock, notes, imageFileName, imageUpdatedAt ->
                val target = editingProduct
                if (target == null) {
                    viewModel.addProduct(name, category, unit, cost, sale, stock, minStock, notes, imageFileName, imageUpdatedAt)
                } else {
                    viewModel.updateProduct(
                        target.copy(
                            name = name,
                            category = category,
                            unit = unit,
                            costPrice = cost,
                            salePrice = sale,
                            minStock = minStock,
                            notes = notes,
                            imageFileName = imageFileName,
                            imageUpdatedAt = imageUpdatedAt
                        )
                    )
                }
                showProductSheet = false
            },
            onDelete = { prod ->
                viewModel.deleteProduct(prod)
                showProductSheet = false
            }
        )
    }

    if (isAdmin && showMovementSheet) {
        MovementRecorderSheet(
            products = state.products,
            initialProduct = movementTargetProduct,
            initialType = movementInitialType,
            currencySymbol = state.settings.currencySymbol,
            onDismiss = { showMovementSheet = false },
            onConfirm = { productId, type, qty, customPrice, reason ->
                val targetDate = if (currentTab == MarketTab.REPORTS) state.selectedDateKey else state.todayKey
                viewModel.recordMovement(
                    productId = productId,
                    type = type,
                    quantity = qty,
                    customUnitPrice = customPrice,
                    reason = reason,
                    dateKey = targetDate
                )
                showMovementSheet = false
            }
        )
    }

    if (isAdmin) {
        pendingPdfExport?.let { kind ->
            val isDaily = kind == PendingPdfKind.DAILY
            PdfExportSheet(
                title = if (isDaily) "Exportar reporte diario" else "Exportar inventario",
                subtitle = if (isDaily) {
                    "Incluye ventas, ganancias, mermas por motivo y movimientos del ${state.selectedDateKey}"
                } else {
                    "Listado completo con existencias, costos, precios y valoración"
                },
                onDismiss = { pendingPdfExport = null },
                onShare = {
                    if (isDaily) {
                        viewModel.generateDailyReportPdf(shareAfter = true)
                    } else {
                        viewModel.generateInventoryReportPdf(shareAfter = true)
                    }
                },
                onSave = {
                    if (isDaily) {
                        viewModel.generateDailyReportPdf(shareAfter = false) { file ->
                            pendingSaveFile = file
                            createPdfLauncher.launch("reporte_diario_${state.selectedDateKey}.pdf")
                        }
                    } else {
                        viewModel.generateInventoryReportPdf(shareAfter = false) { file ->
                            pendingSaveFile = file
                            createPdfLauncher.launch("inventario_${state.todayKey}.pdf")
                        }
                    }
                }
            )
        }
    }
}
