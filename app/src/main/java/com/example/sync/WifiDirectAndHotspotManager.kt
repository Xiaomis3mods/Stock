package com.example.sync

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

data class WifiDirectPeerItem(
    val deviceName: String,
    val deviceAddress: String,
    val status: Int
) {
    val statusLabel: String
        get() = when (status) {
            WifiP2pDevice.CONNECTED -> "Conectado"
            WifiP2pDevice.INVITED -> "Invitado"
            WifiP2pDevice.AVAILABLE -> "Disponible"
            WifiP2pDevice.FAILED -> "Falló"
            WifiP2pDevice.UNAVAILABLE -> "No disponible"
            else -> "Desconocido"
        }
}

data class DirectLinkUiState(
    val isHotspotSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
    val isHotspotStarting: Boolean = false,
    val isHotspotActive: Boolean = false,
    val hotspotSsid: String = "",
    val hotspotPassphrase: String = "",
    val hotspotHostIp: String = "",
    val isP2pSupported: Boolean = false,
    val isP2pEnabled: Boolean = false,
    val isP2pDiscovering: Boolean = false,
    val isP2pGroupFormed: Boolean = false,
    val isP2pGroupOwner: Boolean = false,
    val p2pGroupOwnerIp: String = "",
    val p2pNetworkName: String = "",
    val p2pPassphrase: String = "",
    val p2pPeers: List<WifiDirectPeerItem> = emptyList(),
    val p2pStatusMessage: String = "",
    val lastDirectError: String? = null
)

/**
 * Manages real offline peer-to-peer links on Android 7.0+ (API 24+):
 * 1) Local-Only Hotspot (API 26+) so other phones connect directly with SSID & password.
 * 2) Wi-Fi Direct (WifiP2pManager) so two Android devices pair directly without any router or mobile data.
 */
class WifiDirectAndHotspotManager(
    context: Context,
    private val onDirectLinkReady: (hostOrLocalIp: String, isHost: Boolean) -> Unit,
    private val onHotspotStopped: () -> Unit,
    private val onEventMessage: (message: String, isError: Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val p2pManager = appContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var p2pChannel: WifiP2pManager.Channel? = null
    private var hotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var receiverRegistered = false
    private var lastNotifiedLinkKey: String = ""

    private val _state = MutableStateFlow(
        DirectLinkUiState(
            isHotspotSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
            isP2pSupported = p2pManager != null
        )
    )
    val state: StateFlow<DirectLinkUiState> = _state.asStateFlow()

    private val p2pReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                    val stateInt = intent.getIntExtra(
                        WifiP2pManager.EXTRA_WIFI_STATE,
                        WifiP2pManager.WIFI_P2P_STATE_DISABLED
                    )
                    val enabled = stateInt == WifiP2pManager.WIFI_P2P_STATE_ENABLED
                    _state.update { it.copy(isP2pEnabled = enabled) }
                }
                WifiP2pManager.WIFI_P2P_DISCOVERY_CHANGED_ACTION -> {
                    val discState = intent.getIntExtra(
                        WifiP2pManager.EXTRA_DISCOVERY_STATE,
                        WifiP2pManager.WIFI_P2P_DISCOVERY_STOPPED
                    )
                    _state.update {
                        it.copy(isP2pDiscovering = discState == WifiP2pManager.WIFI_P2P_DISCOVERY_STARTED)
                    }
                }
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                    requestP2pPeers()
                }
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    requestP2pConnectionAndGroupInfo()
                    mainHandler.postDelayed({ requestP2pConnectionAndGroupInfo() }, 1_200L)
                }
                WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION -> Unit
            }
        }
    }

    init {
        initP2pIfAvailable()
    }

    private fun initP2pIfAvailable() {
        val manager = p2pManager ?: return
        if (p2pChannel == null) {
            runCatching {
                p2pChannel = manager.initialize(appContext, Looper.getMainLooper()) {
                    _state.update {
                        it.copy(
                            isP2pDiscovering = false,
                            isP2pGroupFormed = false,
                            p2pStatusMessage = "Canal Wi-Fi Direct reiniciado."
                        )
                    }
                }
            }
        }
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_DISCOVERY_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
            }
            runCatching {
                ContextCompat.registerReceiver(
                    appContext,
                    p2pReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                receiverRegistered = true
            }
        }
        requestP2pConnectionAndGroupInfo()
    }

    @SuppressLint("MissingPermission")
    fun startLocalHotspot() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            val msg = "El hotspot automático requiere Android 8.0 o superior. Usa Ajustes del sistema para activar tu zona Wi-Fi."
            _state.update { it.copy(lastDirectError = msg) }
            onEventMessage(msg, true)
            return
        }
        val manager = wifiManager ?: run {
            val msg = "Este dispositivo no expone servicio Wi-Fi."
            _state.update { it.copy(lastDirectError = msg) }
            onEventMessage(msg, true)
            return
        }
        if (!hasDirectWifiPermissions(appContext)) {
            val msg = "Permiso de dispositivos cercanos requerido para crear el hotspot."
            _state.update { it.copy(lastDirectError = msg) }
            onEventMessage(msg, true)
            return
        }
        if (isLegacyLocationOff()) {
            val msg = "Activa la Ubicación (GPS) del dispositivo para crear el hotspot en Android 12 o anterior."
            _state.update { it.copy(lastDirectError = msg) }
            onEventMessage(msg, true)
            return
        }
        if (_state.value.isHotspotActive) return

        _state.update { it.copy(isHotspotStarting = true, lastDirectError = null) }
        runCatching {
            manager.startLocalOnlyHotspot(
                object : WifiManager.LocalOnlyHotspotCallback() {
                    override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation?) {
                        hotspotReservation = reservation
                        val (ssid, pass) = extractHotspotCredentials(reservation)
                        val hostIp = findHotspotHostIp()
                        _state.update {
                            it.copy(
                                isHotspotStarting = false,
                                isHotspotActive = true,
                                hotspotSsid = ssid,
                                hotspotPassphrase = pass,
                                hotspotHostIp = hostIp,
                                lastDirectError = null
                            )
                        }
                        onEventMessage("Hotspot local activo. Conecta el otro teléfono a '$ssid'.", false)
                        // Brief staged retries so Android finishes bringing up the AP IPv4 interface
                        mainHandler.postDelayed({
                            val refreshedIp = findHotspotHostIp()
                            if (refreshedIp.isNotBlank()) {
                                _state.update { it.copy(hotspotHostIp = refreshedIp) }
                            }
                            onDirectLinkReady(refreshedIp, true)
                        }, 1_200L)
                        mainHandler.postDelayed({
                            if (_state.value.isHotspotActive) {
                                val refreshedIp = findHotspotHostIp()
                                if (refreshedIp.isNotBlank() && refreshedIp != _state.value.hotspotHostIp) {
                                    _state.update { it.copy(hotspotHostIp = refreshedIp) }
                                    onDirectLinkReady(refreshedIp, true)
                                }
                            }
                        }, 2_800L)
                    }

                    override fun onStopped() {
                        hotspotReservation = null
                        _state.update {
                            it.copy(
                                isHotspotStarting = false,
                                isHotspotActive = false,
                                hotspotSsid = "",
                                hotspotPassphrase = "",
                                hotspotHostIp = ""
                            )
                        }
                        onHotspotStopped()
                    }

                    override fun onFailed(reason: Int) {
                        hotspotReservation = null
                        val reasonText = when (reason) {
                            ERROR_NO_CHANNEL -> "No hay canal Wi-Fi disponible. Desactiva el hotspot del sistema e inténtalo de nuevo."
                            ERROR_GENERIC -> "No se pudo iniciar el hotspot en este dispositivo. Usa el botón 'Ajustes' para activar tu zona Wi-Fi."
                            ERROR_INCOMPATIBLE_MODE -> "El Wi-Fi está en un modo incompatible. Desactiva Wi-Fi Direct o el hotspot actual."
                            ERROR_TETHERING_DISALLOWED -> "El sistema no permite crear hotspot ahora."
                            else -> "Error al iniciar hotspot (código $reason)."
                        }
                        _state.update {
                            it.copy(
                                isHotspotStarting = false,
                                isHotspotActive = false,
                                lastDirectError = reasonText
                            )
                        }
                        onEventMessage(reasonText, true)
                    }
                },
                mainHandler
            )
        }.onFailure { err ->
            val msg = err.message ?: "No se pudo activar el hotspot local."
            _state.update { it.copy(isHotspotStarting = false, lastDirectError = msg) }
            onEventMessage(msg, true)
        }
    }

    fun stopLocalHotspot() {
        runCatching { hotspotReservation?.close() }
        hotspotReservation = null
        _state.update {
            it.copy(
                isHotspotStarting = false,
                isHotspotActive = false,
                hotspotSsid = "",
                hotspotPassphrase = "",
                hotspotHostIp = ""
            )
        }
        onHotspotStopped()
        onEventMessage("Hotspot local detenido.", false)
    }

    @SuppressLint("MissingPermission")
    fun startP2pDiscovery() {
        initP2pIfAvailable()
        val manager = p2pManager
        val channel = p2pChannel
        if (manager == null || channel == null) {
            onEventMessage("Este dispositivo no soporta Wi-Fi Direct.", true)
            return
        }
        if (!hasDirectWifiPermissions(appContext)) {
            val msg = "Se necesita permiso para buscar dispositivos Wi-Fi Direct."
            _state.update { it.copy(lastDirectError = msg) }
            onEventMessage(msg, true)
            return
        }
        if (isLegacyLocationOff()) {
            val msg = "Activa la Ubicación (GPS) en Android 12 o anterior para usar Wi-Fi Direct."
            _state.update { it.copy(lastDirectError = msg, p2pStatusMessage = msg) }
            onEventMessage(msg, true)
            return
        }
        _state.update { it.copy(lastDirectError = null, p2pStatusMessage = "Buscando dispositivos Wi-Fi Direct...") }
        runCatching {
            manager.discoverPeers(channel, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _state.update {
                        it.copy(
                            isP2pDiscovering = true,
                            p2pStatusMessage = "Escaneando dispositivos cercanos..."
                        )
                    }
                    requestP2pPeers()
                }

                override fun onFailure(reason: Int) {
                    val msg = p2pFailureReason(reason)
                    _state.update {
                        it.copy(
                            isP2pDiscovering = false,
                            lastDirectError = msg,
                            p2pStatusMessage = msg
                        )
                    }
                    onEventMessage(msg, true)
                }
            })
        }.onFailure { err ->
            val msg = err.message ?: "Error al iniciar Wi-Fi Direct."
            _state.update { it.copy(isP2pDiscovering = false, lastDirectError = msg) }
            onEventMessage(msg, true)
        }
    }

    @SuppressLint("MissingPermission")
    fun stopP2pDiscovery() {
        val manager = p2pManager ?: return
        val channel = p2pChannel ?: return
        runCatching { manager.stopPeerDiscovery(channel, null) }
        _state.update { it.copy(isP2pDiscovering = false) }
    }

    @SuppressLint("MissingPermission")
    fun createP2pGroup() {
        initP2pIfAvailable()
        val manager = p2pManager
        val channel = p2pChannel
        if (manager == null || channel == null) {
            onEventMessage("Este dispositivo no soporta Wi-Fi Direct.", true)
            return
        }
        if (!hasDirectWifiPermissions(appContext)) {
            val msg = "Se necesita permiso para crear un grupo Wi-Fi Direct."
            _state.update { it.copy(lastDirectError = msg) }
            onEventMessage(msg, true)
            return
        }
        if (isLegacyLocationOff()) {
            val msg = "Activa la Ubicación (GPS) en Android 12 o anterior para crear un grupo Wi-Fi Direct."
            _state.update { it.copy(lastDirectError = msg, p2pStatusMessage = msg) }
            onEventMessage(msg, true)
            return
        }
        _state.update { it.copy(lastDirectError = null, p2pStatusMessage = "Creando grupo Wi-Fi Direct...") }
        runCatching {
            manager.createGroup(channel, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    onEventMessage("Grupo Wi-Fi Direct creado. Esperando conexión...", false)
                    mainHandler.postDelayed({ requestP2pConnectionAndGroupInfo() }, 700L)
                    mainHandler.postDelayed({ requestP2pConnectionAndGroupInfo() }, 2_000L)
                }

                override fun onFailure(reason: Int) {
                    val msg = p2pFailureReason(reason)
                    _state.update { it.copy(lastDirectError = msg, p2pStatusMessage = msg) }
                    onEventMessage(msg, true)
                }
            })
        }.onFailure { err ->
            val msg = err.message ?: "No se pudo crear el grupo Wi-Fi Direct."
            _state.update { it.copy(lastDirectError = msg) }
            onEventMessage(msg, true)
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToP2pPeer(deviceAddress: String) {
        val manager = p2pManager ?: return
        val channel = p2pChannel ?: return
        if (deviceAddress.isBlank()) return
        if (!hasDirectWifiPermissions(appContext)) {
            onEventMessage("Se necesita permiso para conectar por Wi-Fi Direct.", true)
            return
        }
        val config = WifiP2pConfig().apply {
            this.deviceAddress = deviceAddress
            wps.setup = WpsInfo.PBC
        }
        _state.update { it.copy(lastDirectError = null, p2pStatusMessage = "Enviando invitación Wi-Fi Direct...") }
        runCatching {
            manager.connect(channel, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    onEventMessage("Invitación Wi-Fi Direct enviada. Acéptala en el otro dispositivo.", false)
                }

                override fun onFailure(reason: Int) {
                    val msg = p2pFailureReason(reason)
                    _state.update { it.copy(lastDirectError = msg, p2pStatusMessage = msg) }
                    onEventMessage(msg, true)
                }
            })
        }.onFailure { err ->
            onEventMessage(err.message ?: "Error al conectar por Wi-Fi Direct.", true)
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectP2p() {
        val manager = p2pManager ?: return
        val channel = p2pChannel ?: return
        lastNotifiedLinkKey = ""
        runCatching { manager.stopPeerDiscovery(channel, null) }
        runCatching { manager.cancelConnect(channel, null) }
        runCatching {
            manager.removeGroup(channel, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _state.update {
                        it.copy(
                            isP2pDiscovering = false,
                            isP2pGroupFormed = false,
                            isP2pGroupOwner = false,
                            p2pGroupOwnerIp = "",
                            p2pNetworkName = "",
                            p2pPassphrase = "",
                            p2pStatusMessage = "Wi-Fi Direct desconectado."
                        )
                    }
                    onHotspotStopped()
                    onEventMessage("Wi-Fi Direct desconectado.", false)
                }

                override fun onFailure(reason: Int) {
                    _state.update {
                        it.copy(
                            isP2pDiscovering = false,
                            isP2pGroupFormed = false,
                            isP2pGroupOwner = false,
                            p2pGroupOwnerIp = "",
                            p2pNetworkName = "",
                            p2pPassphrase = ""
                        )
                    }
                    onHotspotStopped()
                }
            })
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestP2pPeers() {
        val manager = p2pManager ?: return
        val channel = p2pChannel ?: return
        if (!hasDirectWifiPermissions(appContext)) return
        runCatching {
            manager.requestPeers(channel) { list ->
                val mapped = list?.deviceList
                    ?.map { d ->
                        WifiDirectPeerItem(
                            deviceName = d.deviceName.orEmpty().ifBlank { "Dispositivo Android" },
                            deviceAddress = d.deviceAddress.orEmpty(),
                            status = d.status
                        )
                    }
                    ?.sortedWith(compareBy<WifiDirectPeerItem> { it.status != WifiP2pDevice.CONNECTED }.thenBy { it.deviceName.lowercase() })
                    .orEmpty()
                _state.update {
                    it.copy(
                        p2pPeers = mapped,
                        p2pStatusMessage = if (mapped.isEmpty() && it.isP2pDiscovering) {
                            "Buscando dispositivos cercanos..."
                        } else if (mapped.isNotEmpty()) {
                            "${mapped.size} dispositivo(s) cercano(s) encontrado(s)"
                        } else {
                            it.p2pStatusMessage
                        }
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestP2pConnectionAndGroupInfo() {
        val manager = p2pManager ?: return
        val channel = p2pChannel ?: return
        runCatching {
            manager.requestConnectionInfo(channel) { info ->
                if (info != null && info.groupFormed) {
                    val rawOwnerIp = info.groupOwnerAddress?.hostAddress.orEmpty()
                    val ownerIp = normalizeIp(rawOwnerIp).ifBlank { "192.168.49.1" }
                    val isOwner = info.isGroupOwner
                    _state.update {
                        it.copy(
                            isP2pGroupFormed = true,
                            isP2pGroupOwner = isOwner,
                            p2pGroupOwnerIp = ownerIp,
                            p2pStatusMessage = if (isOwner) {
                                "Conectado como anfitrión ($ownerIp)"
                            } else {
                                "Conectado al anfitrión $ownerIp"
                            },
                            lastDirectError = null
                        )
                    }
                    val linkKey = "$ownerIp|$isOwner"
                    if (linkKey != lastNotifiedLinkKey) {
                        lastNotifiedLinkKey = linkKey
                        onDirectLinkReady(ownerIp, isOwner)
                    }
                } else {
                    lastNotifiedLinkKey = ""
                    _state.update {
                        it.copy(
                            isP2pGroupFormed = false,
                            isP2pGroupOwner = false,
                            p2pGroupOwnerIp = "",
                            p2pNetworkName = "",
                            p2pPassphrase = ""
                        )
                    }
                }
            }
        }
        if (hasDirectWifiPermissions(appContext)) {
            runCatching {
                manager.requestGroupInfo(channel) { group ->
                    if (group != null) {
                        _state.update {
                            it.copy(
                                p2pNetworkName = group.networkName.orEmpty(),
                                p2pPassphrase = group.passphrase.orEmpty()
                            )
                        }
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractHotspotCredentials(reservation: WifiManager.LocalOnlyHotspotReservation?): Pair<String, String> {
        if (reservation == null) return "" to ""
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cfg = reservation.softApConfiguration
            val ssid = cfg.ssid.orEmpty().trim('"')
            val pass = cfg.passphrase.orEmpty()
            ssid to pass
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val cfg = reservation.wifiConfiguration
            val ssid = cfg?.SSID.orEmpty().trim('"')
            val pass = cfg?.preSharedKey.orEmpty()
            ssid to pass
        } else {
            "" to ""
        }
    }

    private fun findHotspotHostIp(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching ""
            val candidates = mutableListOf<String>()
            val hotspotKeywords = listOf("swlan", "softap", "ap", "wlan", "p2p")
            for (nif in Collections.list(interfaces)) {
                if (nif.isLoopback || !nif.isUp) continue
                val name = nif.name.orEmpty().lowercase()
                if (hotspotKeywords.none { name.contains(it) }) continue
                for (addr in Collections.list(nif.inetAddresses)) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (ip.endsWith(".1")) return@runCatching ip
                        if (ip.isNotBlank()) candidates.add(ip)
                    }
                }
            }
            candidates.firstOrNull().orEmpty()
        }.getOrDefault("")
    }

    private fun normalizeIp(raw: String): String {
        var ip = raw.trim()
        if (ip.startsWith("::ffff:", ignoreCase = true)) {
            ip = ip.substring(7)
        }
        val zoneIdx = ip.indexOf('%')
        if (zoneIdx >= 0) {
            ip = ip.substring(0, zoneIdx)
        }
        return ip.trim()
    }

    private fun isLegacyLocationOff(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return false
        val lm = locationManager ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                !lm.isLocationEnabled
            } else {
                !lm.isProviderEnabled(LocationManager.GPS_PROVIDER) &&
                    !lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }
        }.getOrDefault(false)
    }

    private fun p2pFailureReason(reason: Int): String = when (reason) {
        WifiP2pManager.P2P_UNSUPPORTED -> "Wi-Fi Direct no está soportado en este dispositivo."
        WifiP2pManager.BUSY -> "Wi-Fi Direct está ocupado. Espera un momento e inténtalo de nuevo."
        WifiP2pManager.ERROR -> "Activa el Wi-Fi (y la ubicación en Android 12 o anterior) para usar Wi-Fi Direct."
        else -> "Error en Wi-Fi Direct (código $reason)."
    }

    fun shutdown() {
        runCatching { hotspotReservation?.close() }
        hotspotReservation = null
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(p2pReceiver) }
            receiverRegistered = false
        }
    }

    companion object {
        fun requiredDirectWifiPermissions(): Array<String> {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }

        fun hasDirectWifiPermissions(context: Context): Boolean {
            return requiredDirectWifiPermissions().all { perm ->
                ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
            }
        }
    }
}
