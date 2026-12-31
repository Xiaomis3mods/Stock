package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LicensePlan
import com.example.data.MarketCatalog
import com.example.data.ThemeMode
import com.example.printing.PrinterConfig
import com.example.sync.DirectLinkUiState
import com.example.sync.DiscoveredPeer
import com.example.sync.SyncUiState
import com.example.ui.MercaditoUiState
import com.example.ui.components.DeveloperModeDialog
import com.example.ui.components.DeveloperSettingsCard
import com.example.ui.components.LicenseStatusCard
import com.example.ui.components.LocalWebServerCard
import com.example.ui.components.LocalWifiSyncCard
import com.example.ui.components.MarketCard
import com.example.ui.components.PrinterSettingsCard
import com.example.ui.components.RenewLicenseDialog
import com.example.ui.theme.MercaditoTokens
import com.example.web.WebServerUiState

@Composable
fun SettingsScreen(
    state: MercaditoUiState,
    syncState: SyncUiState,
    directSyncState: DirectLinkUiState = DirectLinkUiState(),
    nowMillis: Long,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectCurrency: (String) -> Unit,
    onToggleWifiSync: (Boolean) -> Unit,
    onStartWifiScan: () -> Unit,
    onStopWifiScan: () -> Unit,
    onRequestPair: (DiscoveredPeer) -> Unit,
    onConnectByIp: (String) -> Unit,
    onUnpairPeer: (String) -> Unit,
    onSyncNow: () -> Unit,
    onStartHotspot: () -> Unit = {},
    onStopHotspot: () -> Unit = {},
    onStartP2pDiscovery: () -> Unit = {},
    onStopP2pDiscovery: () -> Unit = {},
    onCreateP2pGroup: () -> Unit = {},
    onConnectP2pPeer: (String) -> Unit = {},
    onDisconnectP2p: () -> Unit = {},
    printerConfig: PrinterConfig = PrinterConfig(),
    onConnectBluetoothPrinter: () -> Unit = {},
    onConnectWifiPrinter: () -> Unit = {},
    onTogglePrinterAutoPrint: (Boolean) -> Unit = {},
    onPrintTestTicket: () -> Unit = {},
    onDisconnectPrinter: () -> Unit = {},
    onSaveBackup: () -> Unit,
    onShareBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onClearMovements: () -> Unit,
    onResetAllData: () -> Unit,
    onVerifyMasterPassword: (String) -> Boolean = { false },
    onRenewLicenseWithMasterKey: (String, LicensePlan) -> Boolean = { _, _ -> false },
    onRenewLicenseAddDaysWithMasterKey: (String, Int) -> Boolean = { _, _ -> false },
    onUpdateDeveloperModesWithMasterKey: (String, Boolean, Boolean) -> Boolean = { _, _, _ -> false },
    webServerState: WebServerUiState = WebServerUiState(),
    onToggleWebServer: (Boolean) -> Unit = {},
    onRefreshWebServerIp: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = MercaditoTokens.colors
    var showClearMovementsDialog by remember { mutableStateOf(false) }
    var showResetAllDialog by remember { mutableStateOf(false) }
    var showRenewLicenseDialog by remember { mutableStateOf(false) }
    var showDeveloperDialog by remember { mutableStateOf(false) }

    if (showRenewLicenseDialog) {
        RenewLicenseDialog(
            currentPlan = state.settings.licensePlan,
            currentExpiresAt = state.settings.licenseExpiresAt,
            onVerifyMasterPassword = onVerifyMasterPassword,
            onRenewWithMasterPassword = onRenewLicenseWithMasterKey,
            onRenewCustomDaysWithMasterPassword = onRenewLicenseAddDaysWithMasterKey,
            onDismiss = { showRenewLicenseDialog = false }
        )
    }

    if (showDeveloperDialog) {
        DeveloperModeDialog(
            storeModeEnabled = state.settings.storeModeEnabled,
            restaurantModeEnabled = state.settings.restaurantModeEnabled,
            onVerifyMasterPassword = onVerifyMasterPassword,
            onSaveModesWithMasterPassword = onUpdateDeveloperModesWithMasterKey,
            onDismiss = { showDeveloperDialog = false }
        )
    }

    if (showClearMovementsDialog) {
        AlertDialog(
            onDismissRequest = { showClearMovementsDialog = false },
            title = { Text("¿Borrar historial de movimientos?") },
            text = {
                Text("Se eliminarán todas las ventas, entradas, rebajas y mermas registradas. Tus productos, categorías y existencias se conservarán.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearMovements()
                        showClearMovementsDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.warning)
                ) { Text("Borrar historial") }
            },
            dismissButton = {
                TextButton(onClick = { showClearMovementsDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showResetAllDialog) {
        AlertDialog(
            onDismissRequest = { showResetAllDialog = false },
            title = { Text("¿Restablecer todos los datos?") },
            text = {
                Text("Esta acción eliminará todos los productos y todo el historial guardado en este dispositivo. Recomendamos crear una copia de seguridad primero.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetAllData()
                        showResetAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar todo") }
            },
            dismissButton = {
                TextButton(onClick = { showResetAllDialog = false }) { Text("Cancelar") }
            }
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWide = maxWidth >= 800.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Ajustes",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Licencia, sincronización WiFi local, apariencia y copias de seguridad",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                }
            }

            if (isWide) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            LicenseStatusCard(
                                settings = state.settings,
                                nowMillis = nowMillis,
                                onRenewLicenseClick = { showRenewLicenseDialog = true }
                            )
                            DeveloperSettingsCard(
                                settings = state.settings,
                                onOpenDeveloperClick = { showDeveloperDialog = true }
                            )
                            AppearanceAndCurrencyCard(
                                currentTheme = state.settings.themeMode,
                                currentCurrency = state.settings.currencySymbol,
                                onSelectTheme = onSelectTheme,
                                onSelectCurrency = onSelectCurrency
                            )
                            PrivacyInfoCard()
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            LocalWifiSyncCard(
                                syncState = syncState,
                                directState = directSyncState,
                                businessName = state.settings.businessName,
                                onToggleEnabled = onToggleWifiSync,
                                onStartScan = onStartWifiScan,
                                onStopScan = onStopWifiScan,
                                onRequestPair = onRequestPair,
                                onConnectByIp = onConnectByIp,
                                onUnpair = onUnpairPeer,
                                onSyncNow = onSyncNow,
                                onStartHotspot = onStartHotspot,
                                onStopHotspot = onStopHotspot,
                                onStartP2pDiscovery = onStartP2pDiscovery,
                                onStopP2pDiscovery = onStopP2pDiscovery,
                                onCreateP2pGroup = onCreateP2pGroup,
                                onConnectP2pPeer = onConnectP2pPeer,
                                onDisconnectP2p = onDisconnectP2p
                            )
                            LocalWebServerCard(
                                webState = webServerState,
                                onToggleEnabled = onToggleWebServer,
                                onRefreshIp = onRefreshWebServerIp,
                                onCopyFeedback = onShowMessage
                            )
                            PrinterSettingsCard(
                                isAdmin = state.isAdmin,
                                printerConfig = printerConfig,
                                onConnectBluetooth = onConnectBluetoothPrinter,
                                onConnectWifi = onConnectWifiPrinter,
                                onToggleAutoPrint = onTogglePrinterAutoPrint,
                                onPrintTest = onPrintTestTicket,
                                onDisconnectPrinter = onDisconnectPrinter
                            )
                            BackupRestoreCard(
                                productCount = state.overview.productCount,
                                categoryCount = state.categoryNames.size,
                                movementCount = state.overview.totalMovementCount,
                                onSaveBackup = onSaveBackup,
                                onShareBackup = onShareBackup,
                                onImportBackup = onImportBackup
                            )
                            DataMaintenanceCard(
                                onClearMovements = { showClearMovementsDialog = true },
                                onResetAllData = { showResetAllDialog = true }
                            )
                        }
                    }
                }
            } else {
                item {
                    LicenseStatusCard(
                        settings = state.settings,
                        nowMillis = nowMillis,
                        onRenewLicenseClick = { showRenewLicenseDialog = true }
                    )
                }
                item {
                    DeveloperSettingsCard(
                        settings = state.settings,
                        onOpenDeveloperClick = { showDeveloperDialog = true }
                    )
                }
                item {
                    LocalWifiSyncCard(
                        syncState = syncState,
                        directState = directSyncState,
                        businessName = state.settings.businessName,
                        onToggleEnabled = onToggleWifiSync,
                        onStartScan = onStartWifiScan,
                        onStopScan = onStopWifiScan,
                        onRequestPair = onRequestPair,
                        onConnectByIp = onConnectByIp,
                        onUnpair = onUnpairPeer,
                        onSyncNow = onSyncNow,
                        onStartHotspot = onStartHotspot,
                        onStopHotspot = onStopHotspot,
                        onStartP2pDiscovery = onStartP2pDiscovery,
                        onStopP2pDiscovery = onStopP2pDiscovery,
                        onCreateP2pGroup = onCreateP2pGroup,
                        onConnectP2pPeer = onConnectP2pPeer,
                        onDisconnectP2p = onDisconnectP2p
                    )
                }
                item {
                    LocalWebServerCard(
                        webState = webServerState,
                        onToggleEnabled = onToggleWebServer,
                        onRefreshIp = onRefreshWebServerIp,
                        onCopyFeedback = onShowMessage
                    )
                }
                item {
                    PrinterSettingsCard(
                        isAdmin = state.isAdmin,
                        printerConfig = printerConfig,
                        onConnectBluetooth = onConnectBluetoothPrinter,
                        onConnectWifi = onConnectWifiPrinter,
                        onToggleAutoPrint = onTogglePrinterAutoPrint,
                        onPrintTest = onPrintTestTicket,
                        onDisconnectPrinter = onDisconnectPrinter
                    )
                }
                item {
                    AppearanceAndCurrencyCard(
                        currentTheme = state.settings.themeMode,
                        currentCurrency = state.settings.currencySymbol,
                        onSelectTheme = onSelectTheme,
                        onSelectCurrency = onSelectCurrency
                    )
                }
                item {
                    BackupRestoreCard(
                        productCount = state.overview.productCount,
                        categoryCount = state.categoryNames.size,
                        movementCount = state.overview.totalMovementCount,
                        onSaveBackup = onSaveBackup,
                        onShareBackup = onShareBackup,
                        onImportBackup = onImportBackup
                    )
                }
                item {
                    DataMaintenanceCard(
                        onClearMovements = { showClearMovementsDialog = true },
                        onResetAllData = { showResetAllDialog = true }
                    )
                }
                item {
                    PrivacyInfoCard()
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun AppearanceAndCurrencyCard(
    currentTheme: ThemeMode,
    currentCurrency: String,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectCurrency: (String) -> Unit
) {
    val ext = MercaditoTokens.colors
    val themeOptions = listOf(
        Triple(ThemeMode.SYSTEM, "Sistema", Icons.Rounded.BrightnessAuto),
        Triple(ThemeMode.LIGHT, "Claro", Icons.Rounded.LightMode),
        Triple(ThemeMode.DARK, "Oscuro", Icons.Rounded.DarkMode)
    )

    MarketCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Apariencia y tema",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                themeOptions.forEachIndexed { index, (mode, label, icon) ->
                    SegmentedButton(
                        selected = currentTheme == mode,
                        onClick = { onSelectTheme(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, themeOptions.size),
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("theme_option_${mode.name.lowercase()}")
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            HorizontalDivider(color = ext.cardBorder)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CurrencyExchange,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = "Moneda principal",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MarketCatalog.currencies.forEach { code ->
                    val label = if (code == "CUP") "CUP · Peso cubano" else "USD · Dólar"
                    FilterChip(
                        selected = currentCurrency == code,
                        onClick = { onSelectCurrency(code) },
                        label = {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_currency_${code.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
private fun BackupRestoreCard(
    productCount: Int,
    categoryCount: Int,
    movementCount: Int,
    onSaveBackup: () -> Unit,
    onShareBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val ext = MercaditoTokens.colors
    MarketCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Backup,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column {
                    Text(
                        text = "Copias de seguridad locales",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$productCount prod. · $categoryCount cat. · $movementCount mov.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                }
            }
            Text(
                text = "Genera un archivo local con todos tus productos, categorías, historial de ventas, mermas y ajustes. Podrás importarlo aquí si reinstalas la app o cambias de dispositivo.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText
            )

            Button(
                onClick = onSaveBackup,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_backup_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Crear y guardar copia de seguridad")
            }

            OutlinedButton(
                onClick = onShareBackup,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("share_backup_button")
            ) {
                Icon(
                    Icons.Rounded.Share,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Compartir archivo de copia", color = MaterialTheme.colorScheme.primary)
            }

            HorizontalDivider(color = ext.cardBorder)

            OutlinedButton(
                onClick = onImportBackup,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ext.positive),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("import_backup_button")
            ) {
                Icon(
                    Icons.Rounded.Restore,
                    contentDescription = null,
                    tint = ext.positive,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Importar / Restaurar copia de seguridad",
                    color = ext.positive,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun DataMaintenanceCard(
    onClearMovements: () -> Unit,
    onResetAllData: () -> Unit
) {
    val ext = MercaditoTokens.colors
    MarketCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Mantenimiento de datos",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            TextButton(
                onClick = onClearMovements,
                colors = ButtonDefaults.textButtonColors(contentColor = ext.warning),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_clear_movements_button")
            ) {
                Text("Limpiar solo historial de movimientos")
            }
            TextButton(
                onClick = onResetAllData,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_reset_all_button")
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Restablecer todos los datos locales")
            }
        }
    }
}

@Composable
private fun PrivacyInfoCard() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Mercadito · 100% local (SQLite / Room)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "Sin inicio de sesión ni servicios obligatorios en la nube. Toda tu información permanece persistente en este dispositivo. Versión 10.0.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
            }
        }
    }
}
