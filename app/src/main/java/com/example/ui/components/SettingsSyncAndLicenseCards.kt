package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BusinessSettings
import com.example.data.LicenseFormatter
import com.example.sync.DirectLinkUiState
import com.example.sync.DiscoveredPeer
import com.example.sync.SyncUiState
import com.example.sync.WifiDirectAndHotspotManager
import com.example.ui.theme.MercaditoTokens

@Composable
fun LicenseStatusCard(
    settings: BusinessSettings,
    nowMillis: Long,
    onRenewLicenseClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = MercaditoTokens.colors
    val isPro = settings.licensePlan.isPro || settings.licenseExpiresAt == null
    val remainingMillis = settings.remainingLicenseMillis(nowMillis)
    val isUrgent = remainingMillis != null && remainingMillis <= 24L * 60L * 60L * 1000L

    MarketCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isPro) MaterialTheme.colorScheme.primaryContainer
                                else if (isUrgent) MaterialTheme.colorScheme.errorContainer
                                else MaterialTheme.colorScheme.secondaryContainer
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPro) Icons.Rounded.VerifiedUser else Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = if (isPro) MaterialTheme.colorScheme.primary
                            else if (isUrgent) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Licencia de la aplicación",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = settings.licenseDisplayLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isPro) ext.positive.copy(alpha = 0.14f)
                    else if (isUrgent) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = if (isPro) "PRO" else if (isUrgent) "POR VENCER" else "ACTIVA",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isPro) ext.positive
                        else if (isUrgent) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Tiempo restante",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText
                        )
                        Text(
                            text = LicenseFormatter.formatRemaining(remainingMillis),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isUrgent) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("settings_license_remaining")
                        )
                    }
                    if (isPro) {
                        Icon(
                            imageVector = Icons.Rounded.AllInclusive,
                            contentDescription = "Sin caducidad",
                            tint = ext.positive,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            if (!isPro) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Activada",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText
                        )
                        Text(
                            text = LicenseFormatter.formatDateTime(settings.licenseActivatedAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Vence",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText
                        )
                        Text(
                            text = LicenseFormatter.formatDateTime(settings.licenseExpiresAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Text(
                text = if (isPro) {
                    "Licencia permanente activa en este dispositivo. No tiene fecha de vencimiento."
                } else {
                    "Al finalizar el tiempo, la app se bloqueará hasta reactivarla con la contraseña maestra sin borrar ningún dato."
                },
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText
            )

            OutlinedButton(
                onClick = onRenewLicenseClick,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_renew_license_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockReset,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Renovar licencia",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun LocalWifiSyncCard(
    syncState: SyncUiState,
    directState: DirectLinkUiState = DirectLinkUiState(),
    businessName: String,
    onToggleEnabled: (Boolean) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onRequestPair: (DiscoveredPeer) -> Unit,
    onConnectByIp: (String) -> Unit,
    onUnpair: (String) -> Unit,
    onSyncNow: () -> Unit,
    onStartHotspot: () -> Unit = {},
    onStopHotspot: () -> Unit = {},
    onStartP2pDiscovery: () -> Unit = {},
    onStopP2pDiscovery: () -> Unit = {},
    onCreateP2pGroup: () -> Unit = {},
    onConnectP2pPeer: (String) -> Unit = {},
    onDisconnectP2p: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = MercaditoTokens.colors
    val context = LocalContext.current
    val connectedCount = syncState.connectedCount
    var showIpDialog by remember { mutableStateOf(false) }
    var pendingDirectAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val directPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            pendingDirectAction?.invoke()
        }
        pendingDirectAction = null
    }

    fun runWithDirectPermissions(action: () -> Unit) {
        if (WifiDirectAndHotspotManager.hasDirectWifiPermissions(context)) {
            action()
        } else {
            pendingDirectAction = action
            directPermissionLauncher.launch(WifiDirectAndHotspotManager.requiredDirectWifiPermissions())
        }
    }

    fun copyToClipboard(label: String, text: String) {
        runCatching {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cb?.setPrimaryClip(ClipData.newPlainText(label, text))
        }
    }

    fun openHotspotSystemSettings() {
        val tetherIntent = Intent("android.settings.TETHER_SETTINGS")
        runCatching { context.startActivity(tetherIntent) }
            .onFailure {
                runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
            }
    }

    if (showIpDialog) {
        var ipInput by remember {
            val prefix = syncState.localIp.substringBeforeLast('.', missingDelimiterValue = "")
            mutableStateOf(if (prefix.isNotBlank()) "$prefix." else "")
        }
        AlertDialog(
            onDismissRequest = { showIpDialog = false },
            title = { Text("Conectar por IP") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = buildString {
                            append("Útil si el hotspot o router bloquea el escáner automático. Escribe la dirección IP que muestra el otro dispositivo en Ajustes")
                            if (syncState.localIp.isNotBlank()) {
                                append(" (la de este equipo es ${syncState.localIp})")
                            }
                            append(".")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                    OutlinedTextField(
                        value = ipInput,
                        onValueChange = { ipInput = it },
                        label = { Text("IP del otro dispositivo") },
                        placeholder = { Text("192.168.43.12") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wifi_manual_ip_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConnectByIp(ipInput)
                        showIpDialog = false
                    },
                    modifier = Modifier.testTag("wifi_manual_ip_confirm")
                ) {
                    Text("Conectar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showIpDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    MarketCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (syncState.enabled) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (syncState.enabled) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = if (syncState.enabled) MaterialTheme.colorScheme.primary else ext.mutedText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Sincronización WiFi local",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                !syncState.enabled -> "Desactivada · Solo este dispositivo"
                                connectedCount > 0 -> "$connectedCount dispositivo(s) conectado(s) en tiempo real"
                                syncState.isRunning -> "Activa · Esperando dispositivos en la red WiFi"
                                else -> "Iniciando red local..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (connectedCount > 0) ext.positive else ext.mutedText
                        )
                    }
                }
                Switch(
                    checked = syncState.enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("wifi_sync_toggle")
                )
            }

            Text(
                text = "Conecta otros teléfonos o tablets en la misma red WiFi sin necesidad de Internet. Solo se vinculan cuando lo apruebas manualmente y luego se reconectan automáticamente.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText
            )

            AnimatedVisibility(visible = syncState.enabled) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Visible como: $businessName",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = buildString {
                                    append(syncState.deviceLabel)
                                    if (syncState.localIp.isNotBlank()) {
                                        append(" · IP ")
                                        append(syncState.localIp)
                                    } else {
                                        append(" · Conéctate a un WiFi local")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText
                            )
                            if (syncState.lastSyncAt > 0L) {
                                Text(
                                    text = "Última sincronización: ${LicenseFormatter.formatDateTime(syncState.lastSyncAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.positive,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { if (syncState.isScanning) onStopScan() else onStartScan() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("wifi_scan_button")
                        ) {
                            if (syncState.isScanning) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Detener escáner", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            } else {
                                Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Escáner WiFi", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        if (syncState.pairedPeers.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onSyncNow,
                                enabled = !syncState.isSyncing,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("wifi_sync_now_button")
                            ) {
                                if (syncState.isSyncing) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.Sync,
                                        contentDescription = "Sincronizar ahora",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Sincronizar", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    if (!syncState.lastError.isNullOrBlank()) {
                        Text(
                            text = syncState.lastError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    TextButton(
                        onClick = { showIpDialog = true },
                        modifier = Modifier
                            .align(Alignment.Start)
                            .testTag("wifi_connect_by_ip_button")
                    ) {
                        Text(
                            text = "¿Usas hotspot y no aparece? Conectar por IP",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    HorizontalDivider(color = ext.cardBorder)

                    // Direct Connection section: Hotspot Local & Wi-Fi Direct (no router / no mobile data)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("direct_sync_section")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WifiTethering,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Conexión directa (Hotspot / Wi-Fi Direct)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Sincroniza dos equipos cara a cara sin router ni datos móviles.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.mutedText
                                    )
                                }
                            }

                            // Hotspot controls
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (directState.isHotspotActive) {
                                            onStopHotspot()
                                        } else {
                                            runWithDirectPermissions(onStartHotspot)
                                        }
                                    },
                                    enabled = !directState.isHotspotStarting,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                        .testTag("hotspot_toggle_button")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        if (directState.isHotspotStarting) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                "Iniciando...",
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        } else {
                                            Icon(
                                                Icons.Rounded.WifiTethering,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = if (directState.isHotspotActive) "Detener hotspot" else "Crear hotspot",
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { openHotspotSystemSettings() },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("hotspot_system_settings_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Settings,
                                        contentDescription = "Ajustes de hotspot del sistema",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (directState.isHotspotActive) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Hotspot activo · Conecta el otro teléfono a:",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (directState.hotspotSsid.isNotBlank()) {
                                            Text(
                                                text = "Red (SSID): ${directState.hotspotSsid}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        if (directState.hotspotPassphrase.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "Clave: ${directState.hotspotPassphrase}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = { copyToClipboard("Clave Hotspot", directState.hotspotPassphrase) },
                                                    modifier = Modifier.testTag("hotspot_copy_pass_button")
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.ContentCopy,
                                                        contentDescription = "Copiar contraseña del hotspot",
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (directState.hotspotHostIp.isNotBlank()) {
                                            Text(
                                                text = "IP anfitrión: ${directState.hotspotHostIp}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = ext.cardBorder)

                            // Wi-Fi Direct (P2P) controls
                            Text(
                                text = "Wi-Fi Direct (P2P)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (directState.isP2pDiscovering) {
                                            onStopP2pDiscovery()
                                        } else {
                                            runWithDirectPermissions(onStartP2pDiscovery)
                                        }
                                    },
                                    enabled = directState.isP2pSupported,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                        .testTag("p2p_discover_button")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        if (directState.isP2pDiscovering) {
                                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                            Text(
                                                "Detener",
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        } else {
                                            Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Text(
                                                "Buscar P2P",
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (directState.isP2pGroupFormed) {
                                            onDisconnectP2p()
                                        } else {
                                            runWithDirectPermissions(onCreateP2pGroup)
                                        }
                                    },
                                    enabled = directState.isP2pSupported,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                        .testTag("p2p_group_button")
                                ) {
                                    Text(
                                        text = if (directState.isP2pGroupFormed) "Desconectar" else "Crear grupo",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (!directState.isP2pSupported) {
                                Text(
                                    text = "Este equipo no reporta soporte para Wi-Fi Direct.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText
                                )
                            } else if (directState.p2pStatusMessage.isNotBlank()) {
                                Text(
                                    text = directState.p2pStatusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (directState.isP2pGroupFormed) ext.positive else ext.mutedText
                                )
                            }

                            if (directState.isP2pGroupFormed) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ext.positiveContainer.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = if (directState.isP2pGroupOwner) {
                                                "Grupo P2P activo · Este equipo es el anfitrión"
                                            } else {
                                                "Conectado por Wi-Fi Direct al anfitrión"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ext.positive,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (directState.p2pGroupOwnerIp.isNotBlank()) {
                                            Text(
                                                text = "IP anfitrión: ${directState.p2pGroupOwnerIp}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (directState.p2pNetworkName.isNotBlank()) {
                                            Text(
                                                text = "Red: ${directState.p2pNetworkName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (directState.p2pPassphrase.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "Clave: ${directState.p2pPassphrase}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = { copyToClipboard("Clave Wi-Fi Direct", directState.p2pPassphrase) },
                                                    modifier = Modifier.testTag("p2p_copy_pass_button")
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.ContentCopy,
                                                        contentDescription = "Copiar clave Wi-Fi Direct",
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (directState.p2pPeers.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    directState.p2pPeers.forEach { p2p ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = ext.cardSurface,
                                            border = BorderStroke(1.dp, ext.cardBorder),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = p2p.deviceName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = p2p.statusLabel,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = ext.mutedText,
                                                        maxLines = 1
                                                    )
                                                }
                                                TextButton(
                                                    onClick = { runWithDirectPermissions { onConnectP2pPeer(p2p.deviceAddress) } },
                                                    modifier = Modifier.testTag("p2p_connect_${p2p.deviceAddress.takeLast(5)}")
                                                ) {
                                                    Text("Conectar", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (!directState.lastDirectError.isNullOrBlank()) {
                                Text(
                                    text = directState.lastDirectError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    // Smart scanner results
                    if (syncState.isScanning || syncState.discoveredPeers.isNotEmpty()) {
                        HorizontalDivider(color = ext.cardBorder)
                        Text(
                            text = if (syncState.isScanning) {
                                "Escaneando red WiFi / hotspot..."
                            } else {
                                "Dispositivos detectados"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (syncState.discoveredPeers.isEmpty()) {
                            Text(
                                text = "Buscando en toda la red local (NSD, UDP y barrido TCP directo). Asegúrate de que el otro dispositivo tenga abierta la app con Sincronización WiFi local activada.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                syncState.discoveredPeers.forEach { peer ->
                                    val isAwaiting = peer.deviceId in syncState.awaitingApprovalDeviceIds
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = ext.cardSurface,
                                        border = BorderStroke(1.dp, ext.cardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Devices,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                    Text(
                                                        text = peer.businessName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = peer.deviceLabel,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = ext.mutedText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "IP ${peer.host}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            when {
                                                peer.isPaired -> {
                                                    Text(
                                                        text = "Vinculado",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = ext.positive,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                isAwaiting -> {
                                                    Text(
                                                        text = "Esperando...",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                                else -> {
                                                    TextButton(
                                                        onClick = { onRequestPair(peer) },
                                                        modifier = Modifier.testTag("wifi_connect_${peer.host}")
                                                    ) {
                                                        Text("Conectar", fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Paired devices list
                    if (syncState.pairedPeers.isNotEmpty()) {
                        HorizontalDivider(color = ext.cardBorder)
                        Text(
                            text = "Dispositivos vinculados (reconexión automática)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            syncState.pairedPeers.forEach { peer ->
                                val isOnline = peer.deviceId in syncState.connectedPeerIds
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isOnline) ext.positive.copy(alpha = 0.4f) else ext.cardBorder
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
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
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isOnline) ext.positive else ext.mutedText.copy(alpha = 0.4f))
                                            )
                                            Column {
                                                Text(
                                                    text = peer.businessName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = buildString {
                                                        append(if (isOnline) "En línea" else "Desconectado")
                                                        append(" · ")
                                                        append(peer.deviceLabel)
                                                        if (peer.lastSyncedAt > 0L) {
                                                            append(" · ")
                                                            append(LicenseFormatter.formatDateTime(peer.lastSyncedAt))
                                                        }
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (isOnline) ext.positive else ext.mutedText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onUnpair(peer.deviceId) },
                                            modifier = Modifier.testTag("wifi_unpair_${peer.deviceId.take(6)}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LinkOff,
                                                contentDescription = "Desvincular dispositivo",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
