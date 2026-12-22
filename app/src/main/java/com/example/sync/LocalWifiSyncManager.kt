package com.example.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.NoRouteToHostException
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Offline local WiFi LAN synchronization engine.
 * Combines Android NSD (_mercadito._tcp.) with UDP LAN broadcast beacons for reliable
 * discovery across routers and hotspots without requiring Internet access.
 *
 * Devices connect only after manual user approval. Once paired, credentials and last
 * known addresses are persisted so peers automatically reconnect and sync in real time.
 */
class LocalWifiSyncManager(
    context: Context,
    private val businessNameProvider: () -> String,
    private val snapshotBuilder: suspend () -> Pair<String, Long>,
    private val snapshotApplier: suspend (payloadJson: String, remoteBusinessUpdatedAt: Long) -> Boolean,
    private val onEventMessage: (message: String, isError: Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val prefs = SyncPreferences(appContext)
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private data class TcpCallResult(val json: JSONObject?, val errorDetail: String?)

    private val _state = MutableStateFlow(
        SyncUiState(
            enabled = prefs.isEnabled(),
            deviceId = prefs.deviceId,
            deviceLabel = prefs.deviceLabel,
            pairedPeers = prefs.loadPairedPeers()
        )
    )
    val state: StateFlow<SyncUiState> = _state.asStateFlow()

    @Volatile
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var listenPort: Int = 0
    @Volatile
    private var udpSocket: DatagramSocket? = null
    @Volatile
    private var multicastLock: WifiManager.MulticastLock? = null
    @Volatile
    private var wifiLock: WifiManager.WifiLock? = null
    private val remoteMergeDepth = AtomicInteger(0)
    private val pendingLocalChange = AtomicBoolean(false)

    private var acceptJob: Job? = null
    private var udpListenJob: Job? = null
    private var beaconJob: Job? = null
    private var reconnectJob: Job? = null
    private var debouncedPushJob: Job? = null
    private var scanTimeoutJob: Job? = null
    private var directBeaconJob: Job? = null

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private val resolvingServices = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val discoveredMap = ConcurrentHashMap<String, DiscoveredPeer>()
    private val awaitingPairIds = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val connectedMap = ConcurrentHashMap<String, Long>()
    private val secureRandom = SecureRandom()

    init {
        if (prefs.isEnabled()) {
            startInternal()
        }
    }

    fun setEnabled(enabled: Boolean) {
        prefs.setEnabled(enabled)
        _state.update { it.copy(enabled = enabled, lastError = null) }
        if (enabled) {
            startInternal()
            onEventMessage("Sincronización WiFi local activada.", false)
        } else {
            stopInternal()
            onEventMessage("Sincronización WiFi local desactivada.", false)
        }
    }

    fun refreshBusinessIdentity() {
        if (_state.value.isRunning) {
            scope.launch {
                unregisterNsdService()
                registerNsdService()
                sendUdpBeacon()
            }
        }
    }

    fun startSmartScan() {
        if (!_state.value.enabled) {
            onEventMessage("Activa primero la sincronización WiFi local.", true)
            return
        }
        if (!_state.value.isRunning) {
            startInternal()
        }
        val localIps = collectLocalLanIpv4Addresses()
        val displayIp = localIps.firstOrNull().orEmpty()
        discoveredMap.clear()
        refreshDiscoveredList()
        _state.update {
            it.copy(
                isScanning = true,
                localIp = displayIp,
                lastError = if (localIps.isEmpty()) {
                    "No se detectó una red WiFi o hotspot activo en este dispositivo."
                } else {
                    null
                }
            )
        }
        acquireMulticastLock()
        startNsdDiscovery()

        scanTimeoutJob?.cancel()
        scanTimeoutJob = scope.launch {
            // 1. Immediate UDP broadcast burst + active TCP subnet sweep (bypasses hotspot multicast/broadcast isolation)
            val udpJob = launch {
                repeat(5) {
                    if (!isActive) return@launch
                    sendUdpBeacon()
                    delay(2_000L)
                }
            }
            val tcpSweepJob = launch {
                performTcpSubnetSweep(localIps)
            }
            // Wait for TCP sweep + brief extra window for late NSD/UDP replies
            tcpSweepJob.join()
            if (isActive && discoveredMap.isEmpty()) {
                // One second sweep pass in case the peer just opened the app or woke from WiFi power-save
                delay(1_000L)
                performTcpSubnetSweep(collectLocalLanIpv4Addresses())
            }
            udpJob.join()
            pruneStalePeers()
            stopSmartScan()
        }
    }

    /**
     * Connects directly to a peer by IPv4 address (useful if a mobile hotspot blocks peer discovery).
     */
    fun connectByIp(rawIp: String) {
        val cleanIp = rawIp.trim()
        val ipRegex = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")
        val match = ipRegex.matchEntire(cleanIp)
        if (match == null || match.groupValues.drop(1).any { it.toIntOrNull()?.let { n -> n in 0..255 } != true }) {
            onEventMessage("Escribe una dirección IP válida (ej. 192.168.43.12).", true)
            return
        }
        if (!_state.value.enabled) {
            onEventMessage("Activa primero la sincronización WiFi local.", true)
            return
        }
        if (!_state.value.isRunning) {
            startInternal()
        }
        scope.launch {
            _state.update { it.copy(lastError = null) }
            val probe = probeTcpHost(cleanIp, SyncProtocol.DEFAULT_TCP_PORT, connectTimeoutMs = 2_500)
            if (probe != null) {
                val peer = DiscoveredPeer(
                    deviceId = probe.deviceId,
                    businessName = probe.businessName,
                    deviceLabel = probe.deviceLabel,
                    host = probe.host,
                    port = probe.port,
                    lastSeenAt = probe.lastSeenAt,
                    isPaired = _state.value.pairedPeers.any { it.deviceId == probe.deviceId }
                )
                if (peer.isPaired) {
                    onEventMessage("Ese dispositivo ya está vinculado. Reconectando...", false)
                    val paired = _state.value.pairedPeers.firstOrNull { it.deviceId == peer.deviceId }
                    if (paired != null) pushSnapshotToPeer(paired, wantReply = true)
                } else {
                    requestPair(peer)
                }
            } else {
                val msg = "No se encontró Mercadito en $cleanIp. Verifica que la sincronización WiFi local esté activa en ambos dispositivos."
                _state.update { it.copy(lastError = msg) }
                onEventMessage(msg, true)
            }
        }
    }

    fun refreshLocalIp() {
        val ip = findLocalIpv4Address()
        _state.update { it.copy(localIp = ip) }
    }

    /**
     * Triggered when a direct Hotspot or Wi-Fi Direct (P2P) link is established.
     * Immediately refreshes the local IP, broadcasts on the direct subnet, and discovers/syncs peers.
     */
    fun onDirectLinkEstablished(peerOrHostIp: String, isHost: Boolean) {
        if (!_state.value.enabled) return
        if (!_state.value.isRunning) {
            startInternal()
        }
        val cleanTarget = normalizeHostAddress(peerOrHostIp)
        directBeaconJob?.cancel()
        directBeaconJob = scope.launch {
            val localIps = collectLocalLanIpv4Addresses()
            val displayIp = localIps.firstOrNull().orEmpty().ifBlank { cleanTarget }
            _state.update { it.copy(localIp = displayIp, lastError = null) }
            registerNsdService()

            // Continuous short beacon burst so peers that finish associating seconds later discover us immediately
            val beaconBurstJob = launch {
                repeat(10) {
                    if (!isActive) return@launch
                    sendUdpBeacon()
                    delay(2_500L)
                }
            }

            if (!isHost) {
                val targetHosts = buildList {
                    if (cleanTarget.isNotBlank()) add(cleanTarget)
                    if ("192.168.49.1" !in this) add("192.168.49.1")
                }
                var foundPeer: DiscoveredPeer? = null
                for (attempt in 1..5) {
                    if (!isActive || foundPeer != null) break
                    for (host in targetHosts) {
                        val probe = probeTcpHost(host, SyncProtocol.DEFAULT_TCP_PORT, connectTimeoutMs = 2_500)
                        if (probe != null) {
                            foundPeer = probe
                            break
                        }
                    }
                    if (foundPeer == null && attempt < 5) {
                        delay(1_500L)
                    }
                }
                if (foundPeer != null) {
                    val existing = _state.value.pairedPeers.firstOrNull { it.deviceId == foundPeer.deviceId }
                    if (existing != null) {
                        val updated = existing.copy(lastHost = foundPeer.host, lastPort = foundPeer.port)
                        upsertPairedPeer(updated)
                        val synced = pushSnapshotToPeer(updated, wantReply = true)
                        if (synced) {
                            onEventMessage("Sincronizado por conexión directa con \"${foundPeer.businessName}\".", false)
                        }
                    } else {
                        onEventMessage(
                            "Anfitrión directo detectado (${foundPeer.businessName} · ${foundPeer.host}). Pulsa 'Conectar' para vincular.",
                            false
                        )
                    }
                } else {
                    // Fallback subnet sweep in case Hotspot gateway IP is non-standard
                    val sweepIps = (collectLocalLanIpv4Addresses() + targetHosts).distinct()
                    performTcpSubnetSweep(sweepIps)
                }
            } else {
                // Host/Group Owner: sweep repeatedly so clients that join a few seconds later are discovered automatically
                val sweepDelays = listOf(0L, 4_000L, 6_000L, 8_000L)
                for (waitMs in sweepDelays) {
                    if (!isActive) break
                    if (waitMs > 0L) delay(waitMs)
                    val refreshedIps = collectLocalLanIpv4Addresses()
                    val bestIp = refreshedIps.firstOrNull().orEmpty().ifBlank { cleanTarget }
                    if (bestIp.isNotBlank() && bestIp != _state.value.localIp) {
                        _state.update { it.copy(localIp = bestIp) }
                    }
                    val sweepIps = (refreshedIps + listOfNotNull(cleanTarget.takeIf { it.isNotBlank() })).distinct()
                    performTcpSubnetSweep(sweepIps)
                    val peers = _state.value.pairedPeers
                    peers.forEach { peer ->
                        if (peer.deviceId in discoveredMap.keys && !connectedMap.containsKey(peer.deviceId)) {
                            pushSnapshotToPeer(peer, wantReply = true)
                        }
                    }
                }
            }

            beaconBurstJob.join()
        }
    }

    fun stopDirectLinkSync() {
        directBeaconJob?.cancel()
        directBeaconJob = null
    }

    fun stopSmartScan() {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null
        stopNsdDiscovery()
        releaseMulticastLock()
        _state.update { it.copy(isScanning = false) }
    }

    fun requestPair(peer: DiscoveredPeer) {
        if (!_state.value.isRunning) {
            onEventMessage("Activa la sincronización WiFi local antes de vincular.", true)
            return
        }
        val cleanHost = normalizeHostAddress(peer.host)
        if (cleanHost.isBlank()) {
            onEventMessage("Dirección IP no válida para \"${peer.businessName}\".", true)
            return
        }
        awaitingPairIds.add(peer.deviceId)
        _state.update { it.copy(awaitingApprovalDeviceIds = awaitingPairIds.toSet(), lastError = null) }
        scope.launch {
            val request = JSONObject().apply {
                put("type", SyncProtocol.TYPE_PAIR_REQUEST)
                put("deviceId", prefs.deviceId)
                put("businessName", businessNameProvider().ifBlank { "Mi Mercado" })
                put("deviceLabel", prefs.deviceLabel)
                put("port", listenPort)
                put("sentAt", System.currentTimeMillis())
            }
            val candidatePorts = buildList {
                if (peer.port > 0) add(peer.port)
                if (SyncProtocol.DEFAULT_TCP_PORT != peer.port) add(SyncProtocol.DEFAULT_TCP_PORT)
            }
            var resp: JSONObject? = null
            var lastErrorDetail: String? = null
            outer@ for (port in candidatePorts) {
                for (attempt in 1..2) {
                    val result = sendTcpRequestDetailed(
                        host = cleanHost,
                        port = port,
                        payload = request,
                        connectTimeoutMs = 5_000,
                        readTimeoutMs = 15_000
                    )
                    if (result.json != null) {
                        resp = result.json
                        break@outer
                    }
                    lastErrorDetail = result.errorDetail
                    if (attempt == 1) delay(700L)
                }
            }
            if (resp != null && resp.optString("type") == SyncProtocol.TYPE_ACK) {
                onEventMessage("Solicitud enviada a \"${peer.businessName}\". Acepta en el otro dispositivo.", false)
            } else {
                awaitingPairIds.remove(peer.deviceId)
                val reason = lastErrorDetail?.takeIf { it.isNotBlank() } ?: "Sin respuesta del equipo"
                _state.update {
                    it.copy(
                        awaitingApprovalDeviceIds = awaitingPairIds.toSet(),
                        lastError = "No se pudo contactar a ${peer.businessName} ($cleanHost): $reason."
                    )
                }
                onEventMessage("No se pudo conectar con \"${peer.businessName}\" ($reason).", true)
            }
        }
    }

    fun respondToPairRequest(accept: Boolean) {
        val req = _state.value.pendingPairRequest ?: return
        _state.update { it.copy(pendingPairRequest = null) }
        val cleanHost = normalizeHostAddress(req.host)
        scope.launch {
            if (!accept) {
                val rejectMsg = JSONObject().apply {
                    put("type", SyncProtocol.TYPE_PAIR_REJECT)
                    put("deviceId", prefs.deviceId)
                    put("businessName", businessNameProvider().ifBlank { "Mi Mercado" })
                }
                sendTcpRequestWithRetry(cleanHost, req.port, rejectMsg)
                onEventMessage("Solicitud de \"${req.businessName}\" rechazada.", false)
                return@launch
            }

            val token = generateToken()
            val now = System.currentTimeMillis()
            val newPeer = PairedPeer(
                deviceId = req.deviceId,
                businessName = req.businessName,
                deviceLabel = req.deviceLabel,
                lastHost = cleanHost,
                lastPort = req.port,
                pairToken = token,
                pairedAt = now,
                lastSeenAt = now
            )
            upsertPairedPeer(newPeer)
            connectedMap[newPeer.deviceId] = now
            refreshConnectedIds()
            refreshDiscoveredList()

            val acceptMsg = JSONObject().apply {
                put("type", SyncProtocol.TYPE_PAIR_ACCEPT)
                put("deviceId", prefs.deviceId)
                put("businessName", businessNameProvider().ifBlank { "Mi Mercado" })
                put("deviceLabel", prefs.deviceLabel)
                put("port", listenPort)
                put("pairToken", token)
                put("sentAt", now)
            }
            val result = sendTcpRequestWithRetry(cleanHost, req.port, acceptMsg)
            if (result.json != null && result.json.optString("type") == SyncProtocol.TYPE_ACK) {
                onEventMessage("Vinculado con \"${req.businessName}\". Sincronizando datos...", false)
                pushSnapshotToPeer(newPeer, wantReply = true)
            } else {
                val reason = result.errorDetail?.takeIf { it.isNotBlank() } ?: "Sin respuesta"
                onEventMessage("No se pudo confirmar la vinculación con \"${req.businessName}\" ($reason).", true)
            }
        }
    }

    fun unpairPeer(deviceId: String) {
        val target = _state.value.pairedPeers.firstOrNull { it.deviceId == deviceId } ?: return
        val remaining = _state.value.pairedPeers.filterNot { it.deviceId == deviceId }
        prefs.savePairedPeers(remaining)
        connectedMap.remove(deviceId)
        _state.update {
            it.copy(
                pairedPeers = remaining,
                connectedPeerIds = connectedMap.keys.toSet()
            )
        }
        refreshDiscoveredList()
        scope.launch {
            if (target.lastHost.isNotBlank() && target.lastPort > 0) {
                val msg = JSONObject().apply {
                    put("type", SyncProtocol.TYPE_UNPAIR)
                    put("deviceId", prefs.deviceId)
                    put("pairToken", target.pairToken)
                }
                sendTcpRequest(target.lastHost, target.lastPort, msg)
            }
            onEventMessage("Dispositivo \"${target.businessName}\" desvinculado.", false)
        }
    }

    fun syncNow() {
        if (!_state.value.enabled || !_state.value.isRunning) {
            onEventMessage("Activa la sincronización WiFi local primero.", true)
            return
        }
        val peers = _state.value.pairedPeers
        if (peers.isEmpty()) {
            onEventMessage("Primero vincula otro dispositivo con el escáner WiFi.", false)
            return
        }
        scope.launch {
            _state.update { it.copy(isSyncing = true, lastError = null) }
            sendUdpBeacon()
            var successCount = 0
            peers.forEach { peer ->
                if (pushSnapshotToPeer(peer, wantReply = true)) {
                    successCount++
                }
            }
            _state.update {
                it.copy(
                    isSyncing = false,
                    lastSyncSummary = if (successCount > 0) {
                        "Sincronizado con $successCount dispositivo(s)"
                    } else {
                        "Sin conexión con dispositivos vinculados"
                    }
                )
            }
            if (successCount > 0) {
                onEventMessage("Datos sincronizados con $successCount dispositivo(s).", false)
            } else {
                onEventMessage("Ningún dispositivo vinculado respondió en este WiFi.", true)
            }
        }
    }

    /**
     * Called when local Room data or business settings change.
     * Debounces rapid writes and queues a follow-up push if a remote merge is currently in flight
     * so rapid local edits or deletions are never dropped.
     */
    fun notifyLocalDataChanged() {
        if (!_state.value.enabled || !_state.value.isRunning) return
        if (_state.value.pairedPeers.isEmpty()) return
        if (remoteMergeDepth.get() > 0) {
            pendingLocalChange.set(true)
            return
        }

        scheduleDebouncedPush()
    }

    private fun scheduleDebouncedPush() {
        debouncedPushJob?.cancel()
        debouncedPushJob = scope.launch {
            delay(450L)
            if (remoteMergeDepth.get() > 0) {
                pendingLocalChange.set(true)
                return@launch
            }
            val peers = _state.value.pairedPeers
            if (peers.isEmpty()) return@launch
            peers.forEach { peer ->
                pushSnapshotToPeer(peer, wantReply = false)
            }
        }
    }

    private suspend fun applyRemoteSnapshotSafely(
        payloadJson: String,
        remoteBizUpdated: Long
    ): Boolean {
        remoteMergeDepth.incrementAndGet()
        return try {
            runCatching {
                snapshotApplier(payloadJson, remoteBizUpdated)
            }.getOrDefault(false)
        } finally {
            // Brief settle window so Room Flow emissions triggered by this merge are ignored cleanly
            delay(350L)
            val remaining = remoteMergeDepth.decrementAndGet()
            if (remaining <= 0 && pendingLocalChange.compareAndSet(true, false)) {
                scheduleDebouncedPush()
            }
        }
    }

    fun shutdown() {
        stopInternal()
        scope.cancel()
    }

    private fun startInternal() {
        if (_state.value.isRunning) return
        val localIp = findLocalIpv4Address()
        val socket = openServerSocket()
        if (socket == null) {
            _state.update {
                it.copy(
                    isRunning = false,
                    localIp = localIp,
                    lastError = "No se pudo abrir el puerto local WiFi."
                )
            }
            return
        }
        serverSocket = socket
        listenPort = socket.localPort
        acquireWifiLock()
        _state.update {
            it.copy(
                isRunning = true,
                localIp = localIp,
                listenPort = listenPort,
                lastError = null
            )
        }

        acceptJob = scope.launch { runTcpServer(socket) }
        udpListenJob = scope.launch { runUdpListener() }
        registerNsdService()

        beaconJob = scope.launch {
            // Immediate discovery burst on startup so paired peers reconnect fast
            repeat(3) {
                if (!isActive) return@launch
                sendUdpBeacon()
                delay(1_200L)
            }
            while (isActive) {
                sendUdpBeacon()
                delay(10_000L)
            }
        }

        reconnectJob = scope.launch {
            delay(1_500L)
            while (isActive) {
                val currentIp = findLocalIpv4Address()
                if (currentIp != _state.value.localIp) {
                    _state.update { it.copy(localIp = currentIp) }
                }
                val peers = _state.value.pairedPeers
                if (peers.isNotEmpty()) {
                    val directGateways = collectDirectSubnetGateways()
                    peers.forEach { peer ->
                        val wasConnected = connectedMap.containsKey(peer.deviceId)
                        var activePeer = peer
                        var alive = pingPeer(activePeer)
                        if (!alive && directGateways.isNotEmpty()) {
                            for (gateway in directGateways) {
                                val probe = probeTcpHost(gateway, SyncProtocol.DEFAULT_TCP_PORT, connectTimeoutMs = 1_500)
                                if (probe != null && probe.deviceId == peer.deviceId) {
                                    activePeer = peer.copy(lastHost = probe.host, lastPort = probe.port)
                                    upsertPairedPeer(activePeer)
                                    alive = pingPeer(activePeer)
                                    if (alive) break
                                }
                            }
                        }
                        if (alive && !wasConnected) {
                            // Auto-reconnected! Exchange full snapshot bidirectionally
                            pushSnapshotToPeer(activePeer, wantReply = true)
                        }
                    }
                    pruneConnectedPeers()
                }
                delay(8_000L)
            }
        }
    }

    private fun stopInternal() {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null
        directBeaconJob?.cancel()
        directBeaconJob = null
        debouncedPushJob?.cancel()
        debouncedPushJob = null
        beaconJob?.cancel()
        beaconJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        acceptJob?.cancel()
        acceptJob = null
        udpListenJob?.cancel()
        udpListenJob = null

        stopNsdDiscovery()
        unregisterNsdService()
        releaseMulticastLock()
        releaseWifiLock()

        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { udpSocket?.close() }
        udpSocket = null
        listenPort = 0
        connectedMap.clear()
        awaitingPairIds.clear()
        discoveredMap.clear()

        _state.update {
            it.copy(
                isRunning = false,
                isScanning = false,
                isSyncing = false,
                listenPort = 0,
                discoveredPeers = emptyList(),
                connectedPeerIds = emptySet(),
                awaitingApprovalDeviceIds = emptySet(),
                pendingPairRequest = null
            )
        }
    }

    private fun openServerSocket(): ServerSocket? {
        return runCatching {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(SyncProtocol.DEFAULT_TCP_PORT))
            }
        }.getOrElse {
            runCatching {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(0))
                }
            }.getOrNull()
        }
    }

    private suspend fun runTcpServer(server: ServerSocket) {
        while (!server.isClosed) {
            val client = runCatching { server.accept() }.getOrNull() ?: break
            scope.launch { handleClientSocket(client) }
        }
    }

    private suspend fun handleClientSocket(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 30_000
                val remoteIp = normalizeHostAddress(s.inetAddress?.hostAddress.orEmpty())
                val reader = BufferedReader(InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))
                val line = reader.readLine() ?: return@runCatching
                if (line.length > SyncProtocol.MAX_MESSAGE_BYTES) return@runCatching
                val msg = JSONObject(line)
                val response = processIncomingMessage(msg, remoteIp)
                val writer = BufferedWriter(OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))
                writer.write(response.toString())
                writer.write("\n")
                writer.flush()
            }
        }
    }

    private suspend fun processIncomingMessage(msg: JSONObject, remoteIp: String): JSONObject {
        val type = msg.optString("type")
        val senderId = msg.optString("deviceId").trim()
        if (senderId.isBlank() || senderId == prefs.deviceId) {
            return JSONObject().put("type", SyncProtocol.TYPE_ERROR)
        }

        return when (type) {
            SyncProtocol.TYPE_DISCOVER -> {
                val bName = msg.optString("businessName", "").trim()
                val dLabel = msg.optString("deviceLabel", "Dispositivo").trim()
                val port = msg.optInt("port", SyncProtocol.DEFAULT_TCP_PORT)
                if (bName.isNotBlank() && remoteIp.isNotBlank()) {
                    handleDiscoveredPeer(
                        deviceId = senderId,
                        businessName = bName,
                        deviceLabel = dLabel,
                        host = remoteIp,
                        port = port
                    )
                }
                JSONObject()
                    .put("type", SyncProtocol.TYPE_BEACON)
                    .put("deviceId", prefs.deviceId)
                    .put("businessName", businessNameProvider().ifBlank { "Mi Mercado" })
                    .put("deviceLabel", prefs.deviceLabel)
                    .put("port", listenPort)
            }

            SyncProtocol.TYPE_PAIR_REQUEST -> {
                val bName = msg.optString("businessName", "Mercadito").trim().ifBlank { "Mercadito" }
                val dLabel = msg.optString("deviceLabel", "Dispositivo").trim().ifBlank { "Dispositivo" }
                val port = msg.optInt("port", SyncProtocol.DEFAULT_TCP_PORT)
                _state.update {
                    it.copy(
                        pendingPairRequest = PendingPairRequest(
                            requestId = UUID.randomUUID().toString(),
                            deviceId = senderId,
                            businessName = bName,
                            deviceLabel = dLabel,
                            host = remoteIp,
                            port = port
                        )
                    )
                }
                JSONObject().put("type", SyncProtocol.TYPE_ACK)
            }

            SyncProtocol.TYPE_PAIR_ACCEPT -> {
                if (!awaitingPairIds.remove(senderId)) {
                    return JSONObject().put("type", SyncProtocol.TYPE_ERROR)
                }
                val token = msg.optString("pairToken").trim()
                if (token.length < 16) {
                    return JSONObject().put("type", SyncProtocol.TYPE_ERROR)
                }
                val bName = msg.optString("businessName", "Mercadito").trim().ifBlank { "Mercadito" }
                val dLabel = msg.optString("deviceLabel", "Dispositivo").trim().ifBlank { "Dispositivo" }
                val port = msg.optInt("port", SyncProtocol.DEFAULT_TCP_PORT)
                val now = System.currentTimeMillis()
                val peer = PairedPeer(
                    deviceId = senderId,
                    businessName = bName,
                    deviceLabel = dLabel,
                    lastHost = remoteIp,
                    lastPort = port,
                    pairToken = token,
                    pairedAt = now,
                    lastSeenAt = now
                )
                upsertPairedPeer(peer)
                connectedMap[senderId] = now
                _state.update { it.copy(awaitingApprovalDeviceIds = awaitingPairIds.toSet()) }
                refreshConnectedIds()
                refreshDiscoveredList()
                onEventMessage("¡Conectado con \"$bName\"! Sincronización automática activa.", false)
                scope.launch { pushSnapshotToPeer(peer, wantReply = true) }
                JSONObject().put("type", SyncProtocol.TYPE_ACK)
            }

            SyncProtocol.TYPE_PAIR_REJECT -> {
                awaitingPairIds.remove(senderId)
                val bName = msg.optString("businessName", "el otro dispositivo")
                _state.update { it.copy(awaitingApprovalDeviceIds = awaitingPairIds.toSet()) }
                onEventMessage("Solicitud rechazada por \"$bName\".", true)
                JSONObject().put("type", SyncProtocol.TYPE_ACK)
            }

            SyncProtocol.TYPE_PING -> {
                val peer = findVerifiedPeer(senderId, msg.optString("pairToken"))
                    ?: return JSONObject().put("type", SyncProtocol.TYPE_ERROR)
                val now = System.currentTimeMillis()
                val bName = msg.optString("businessName", peer.businessName).ifBlank { peer.businessName }
                val port = msg.optInt("port", peer.lastPort)
                upsertPairedPeer(
                    peer.copy(
                        businessName = bName,
                        lastHost = remoteIp.ifBlank { peer.lastHost },
                        lastPort = port,
                        lastSeenAt = now
                    )
                )
                connectedMap[senderId] = now
                refreshConnectedIds()
                JSONObject()
                    .put("type", SyncProtocol.TYPE_PONG)
                    .put("deviceId", prefs.deviceId)
                    .put("businessName", businessNameProvider().ifBlank { "Mi Mercado" })
                    .put("port", listenPort)
            }

            SyncProtocol.TYPE_UNPAIR -> {
                val peer = findVerifiedPeer(senderId, msg.optString("pairToken"))
                    ?: return JSONObject().put("type", SyncProtocol.TYPE_ERROR)
                val remaining = _state.value.pairedPeers.filterNot { it.deviceId == senderId }
                prefs.savePairedPeers(remaining)
                connectedMap.remove(senderId)
                _state.update {
                    it.copy(
                        pairedPeers = remaining,
                        connectedPeerIds = connectedMap.keys.toSet()
                    )
                }
                refreshDiscoveredList()
                onEventMessage("\"${peer.businessName}\" cerró la vinculación WiFi.", false)
                JSONObject().put("type", SyncProtocol.TYPE_ACK)
            }

            SyncProtocol.TYPE_SNAPSHOT -> {
                val peer = findVerifiedPeer(senderId, msg.optString("pairToken"))
                    ?: return JSONObject().put("type", SyncProtocol.TYPE_ERROR)
                val payloadJson = msg.optString("payloadJson")
                val remoteBizUpdated = msg.optLong("businessUpdatedAt", 0L)
                val wantReply = msg.optBoolean("wantReply", false)
                val now = System.currentTimeMillis()
                val bName = msg.optString("businessName", peer.businessName).ifBlank { peer.businessName }
                val port = msg.optInt("port", peer.lastPort)

                connectedMap[senderId] = now
                refreshConnectedIds()

                if (payloadJson.isNotBlank()) {
                    _state.update { it.copy(isSyncing = true) }
                    applyRemoteSnapshotSafely(payloadJson, remoteBizUpdated)
                    upsertPairedPeer(
                        peer.copy(
                            businessName = bName,
                            lastHost = remoteIp.ifBlank { peer.lastHost },
                            lastPort = port,
                            lastSeenAt = now,
                            lastSyncedAt = now
                        )
                    )
                    _state.update {
                        it.copy(
                            isSyncing = false,
                            lastSyncAt = now,
                            lastSyncSummary = "Sincronizado con $bName"
                        )
                    }
                    if (wantReply) {
                        val (myJson, myBizUpdated) = snapshotBuilder()
                        return JSONObject()
                            .put("type", SyncProtocol.TYPE_SNAPSHOT)
                            .put("deviceId", prefs.deviceId)
                            .put("businessName", businessNameProvider().ifBlank { "Mi Mercado" })
                            .put("port", listenPort)
                            .put("pairToken", peer.pairToken)
                            .put("businessUpdatedAt", myBizUpdated)
                            .put("payloadJson", myJson)
                    }
                }
                JSONObject().put("type", SyncProtocol.TYPE_ACK)
            }

            else -> JSONObject().put("type", SyncProtocol.TYPE_ERROR)
        }
    }

    private suspend fun pingPeer(peer: PairedPeer): Boolean {
        if (peer.lastHost.isBlank() || peer.lastPort <= 0) return false
        val msg = JSONObject().apply {
            put("type", SyncProtocol.TYPE_PING)
            put("deviceId", prefs.deviceId)
            put("businessName", businessNameProvider().ifBlank { "Mi Mercado" })
            put("port", listenPort)
            put("pairToken", peer.pairToken)
        }
        val resp = sendTcpRequest(peer.lastHost, peer.lastPort, msg, connectTimeoutMs = 2_500)
        return if (resp != null && resp.optString("type") == SyncProtocol.TYPE_PONG) {
            val now = System.currentTimeMillis()
            connectedMap[peer.deviceId] = now
            refreshConnectedIds()
            val updatedName = resp.optString("businessName", peer.businessName).ifBlank { peer.businessName }
            upsertPairedPeer(peer.copy(businessName = updatedName, lastSeenAt = now))
            true
        } else {
            false
        }
    }

    private suspend fun pushSnapshotToPeer(peer: PairedPeer, wantReply: Boolean): Boolean {
        if (peer.lastHost.isBlank() || peer.lastPort <= 0) return false
        return runCatching {
            val (myJson, myBizUpdated) = snapshotBuilder()
            val msg = JSONObject().apply {
                put("type", SyncProtocol.TYPE_SNAPSHOT)
                put("deviceId", prefs.deviceId)
                put("businessName", businessNameProvider().ifBlank { "Mi Mercado" })
                put("port", listenPort)
                put("pairToken", peer.pairToken)
                put("businessUpdatedAt", myBizUpdated)
                put("wantReply", wantReply)
                put("payloadJson", myJson)
            }
            val resp = sendTcpRequest(peer.lastHost, peer.lastPort, msg, connectTimeoutMs = 4_000, readTimeoutMs = 30_000)
                ?: return@runCatching false

            val now = System.currentTimeMillis()
            connectedMap[peer.deviceId] = now
            refreshConnectedIds()

            if (resp.optString("type") == SyncProtocol.TYPE_SNAPSHOT) {
                val remoteJson = resp.optString("payloadJson")
                val remoteBizUpdated = resp.optLong("businessUpdatedAt", 0L)
                if (remoteJson.isNotBlank()) {
                    applyRemoteSnapshotSafely(remoteJson, remoteBizUpdated)
                }
            } else if (resp.optString("type") != SyncProtocol.TYPE_ACK) {
                return@runCatching false
            }

            upsertPairedPeer(peer.copy(lastSeenAt = now, lastSyncedAt = now))
            _state.update {
                it.copy(
                    lastSyncAt = now,
                    lastSyncSummary = "Sincronizado con ${peer.businessName}"
                )
            }
            true
        }.getOrDefault(false)
    }

    private suspend fun sendTcpRequestWithRetry(
        host: String,
        port: Int,
        payload: JSONObject,
        connectTimeoutMs: Int = 5_000,
        readTimeoutMs: Int = 15_000
    ): TcpCallResult {
        var lastResult = TcpCallResult(null, null)
        for (attempt in 1..2) {
            lastResult = sendTcpRequestDetailed(host, port, payload, connectTimeoutMs, readTimeoutMs)
            if (lastResult.json != null) return lastResult
            if (attempt == 1) delay(700L)
        }
        return lastResult
    }

    private fun sendTcpRequest(
        host: String,
        port: Int,
        payload: JSONObject,
        connectTimeoutMs: Int = 3_500,
        readTimeoutMs: Int = 10_000
    ): JSONObject? {
        return sendTcpRequestDetailed(host, port, payload, connectTimeoutMs, readTimeoutMs).json
    }

    private fun sendTcpRequestDetailed(
        host: String,
        port: Int,
        payload: JSONObject,
        connectTimeoutMs: Int = 5_000,
        readTimeoutMs: Int = 15_000
    ): TcpCallResult {
        val cleanHost = normalizeHostAddress(host)
        if (cleanHost.isBlank() || port <= 0) {
            return TcpCallResult(null, "IP o puerto inválido")
        }

        val wifiNetwork = findActiveWifiNetwork()
        val preferUnboundSocket = isDirectLinkHost(cleanHost)
        val socketAttempts: List<() -> Socket> = when {
            wifiNetwork == null -> listOf { Socket() }
            preferUnboundSocket -> listOf(
                { Socket() },
                { wifiNetwork.socketFactory.createSocket() }
            )
            else -> listOf(
                { wifiNetwork.socketFactory.createSocket() },
                { Socket() }
            )
        }

        var lastError: Throwable? = null
        for (factory in socketAttempts) {
            try {
                factory().use { socket ->
                    socket.connect(InetSocketAddress(cleanHost, port), connectTimeoutMs)
                    socket.soTimeout = readTimeoutMs
                    val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))
                    writer.write(payload.toString())
                    writer.write("\n")
                    writer.flush()
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
                    val line = reader.readLine() ?: return TcpCallResult(null, "El otro equipo cerró la conexión")
                    if (line.length > SyncProtocol.MAX_MESSAGE_BYTES) {
                        return TcpCallResult(null, "Respuesta demasiado grande")
                    }
                    return TcpCallResult(JSONObject(line), null)
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        return TcpCallResult(null, describeNetworkError(lastError))
    }

    private fun describeNetworkError(error: Throwable?): String {
        return when (error) {
            is SocketTimeoutException -> "Tiempo de espera agotado"
            is ConnectException -> "Conexión rechazada"
            is NoRouteToHostException -> "Sin ruta al equipo en el WiFi"
            null -> "Sin respuesta"
            else -> error.localizedMessage?.take(60)?.ifBlank { "Error de red" } ?: "Error de red"
        }
    }

    private fun normalizeHostAddress(raw: String): String {
        var host = raw.trim()
        if (host.startsWith("::ffff:", ignoreCase = true)) {
            host = host.substring(7)
        }
        val zoneIdx = host.indexOf('%')
        if (zoneIdx >= 0) {
            host = host.substring(0, zoneIdx)
        }
        return host.trim()
    }

    private fun isIpv4Address(host: String): Boolean {
        return host.contains('.') && !host.contains(':')
    }

    private fun findActiveWifiNetwork(): Network? {
        val cm = connectivityManager ?: return null
        return runCatching {
            @Suppress("DEPRECATION")
            cm.allNetworks.firstOrNull { net ->
                val caps = cm.getNetworkCapabilities(net)
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
        }.getOrNull()
    }

    private suspend fun runUdpListener() {
        val socket = runCatching {
            DatagramSocket(null).apply {
                reuseAddress = true
                broadcast = true
                bind(InetSocketAddress(SyncProtocol.UDP_DISCOVERY_PORT))
            }
        }.getOrNull() ?: return
        udpSocket = socket
        val buffer = ByteArray(2048)
        while (!socket.isClosed) {
            runCatching {
                val packet = DatagramPacket(buffer, buffer.size)
                socket.receive(packet)
                val senderIp = normalizeHostAddress(packet.address?.hostAddress.orEmpty())
                val raw = String(packet.data, 0, packet.length, StandardCharsets.UTF_8)
                val obj = JSONObject(raw)
                if (obj.optString("type") == SyncProtocol.TYPE_BEACON) {
                    handleDiscoveredPeer(
                        deviceId = obj.optString("deviceId").trim(),
                        businessName = obj.optString("businessName", "Mercadito").trim(),
                        deviceLabel = obj.optString("deviceLabel", "Dispositivo").trim(),
                        host = senderIp,
                        port = obj.optInt("port", SyncProtocol.DEFAULT_TCP_PORT)
                    )
                }
            }
        }
    }

    private fun sendUdpBeacon() {
        if (listenPort <= 0) return
        val message = JSONObject().apply {
            put("type", SyncProtocol.TYPE_BEACON)
            put("deviceId", prefs.deviceId)
            put("businessName", businessNameProvider().ifBlank { "Mi Mercado" })
            put("deviceLabel", prefs.deviceLabel)
            put("port", listenPort)
        }.toString().toByteArray(StandardCharsets.UTF_8)

        val targets = collectBroadcastAddresses()
        val wifiNet = findActiveWifiNetwork()
        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                if (wifiNet != null) {
                    runCatching { wifiNet.bindSocket(socket) }
                }
                targets.forEach { address ->
                    runCatching {
                        socket.send(
                            DatagramPacket(message, message.size, address, SyncProtocol.UDP_DISCOVERY_PORT)
                        )
                    }
                }
            }
        }
    }

    private fun collectBroadcastAddresses(): List<InetAddress> {
        val results = mutableSetOf<InetAddress>()
        runCatching { results.add(InetAddress.getByName("255.255.255.255")) }
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            for (nif in Collections.list(interfaces)) {
                if (nif.isLoopback || !nif.isUp) continue
                nif.interfaceAddresses.forEach { ia ->
                    ia.broadcast?.let { b -> results.add(b) }
                }
            }
        }
        // Explicitly include directed .255 broadcasts for all local LAN/AP/P2P subnets
        collectLocalLanIpv4Addresses().forEach { ip ->
            val lastDot = ip.lastIndexOf('.')
            if (lastDot > 0) {
                val bcast = ip.substring(0, lastDot + 1) + "255"
                runCatching { results.add(InetAddress.getByName(bcast)) }
            }
        }
        if (directBeaconJob?.isActive == true) {
            runCatching { results.add(InetAddress.getByName("192.168.49.255")) }
        }
        return results.toList()
    }

    private fun isDirectLinkHost(host: String): Boolean {
        if (host.startsWith("192.168.49.")) return true
        return collectDirectSubnetPrefixes().any { host.startsWith(it) }
    }

    private fun collectDirectSubnetPrefixes(): List<String> {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching emptyList()
            val directKeywords = listOf("p2p", "swlan", "softap", "ap")
            val prefixes = mutableSetOf<String>()
            for (nif in Collections.list(interfaces)) {
                if (nif.isLoopback || !nif.isUp) continue
                val name = nif.name.orEmpty().lowercase()
                if (directKeywords.none { name.contains(it) }) continue
                for (addr in Collections.list(nif.inetAddresses)) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        val lastDot = ip.lastIndexOf('.')
                        if (lastDot > 0) prefixes.add(ip.substring(0, lastDot + 1))
                    }
                }
            }
            prefixes.toList()
        }.getOrDefault(emptyList())
    }

    private fun collectDirectSubnetGateways(): List<String> {
        val prefixes = (collectDirectSubnetPrefixes() + listOf("192.168.49.")).distinct()
        return prefixes.map { "${it}1" }
    }

    private suspend fun performTcpSubnetSweep(localIps: List<String>) {
        if (listenPort <= 0) return
        val selfSet = localIps.toSet()
        val prefixes = localIps
            .mapNotNull { ip ->
                val lastDot = ip.lastIndexOf('.')
                if (lastDot > 0) ip.substring(0, lastDot + 1) else null
            }
            .distinct()
            .toMutableList()

        if (prefixes.isEmpty()) {
            // Fallback common mobile hotspot and Wi-Fi Direct subnets in case Android hides the interface name
            prefixes.addAll(listOf("192.168.49.", "192.168.43.", "192.168.137.", "172.20.10.", "192.168.1.", "192.168.0."))
        }

        // Probe gateways (.1) first with a slightly longer timeout so hotspot/P2P owners respond quickly
        val gatewayCandidates = prefixes.map { "${it}1" }.filter { it !in selfSet }.distinct()
        coroutineScope {
            gatewayCandidates.forEach { gatewayIp ->
                if (!isActive) return@coroutineScope
                probeTcpHost(gatewayIp, SyncProtocol.DEFAULT_TCP_PORT, connectTimeoutMs = 1_100)
            }
        }

        val candidates = buildList {
            // Probe previously paired IPs first
            _state.value.pairedPeers.forEach { p ->
                if (p.lastHost.isNotBlank() && p.lastHost !in selfSet) {
                    add(p.lastHost to p.lastPort)
                }
            }
            prefixes.forEach { prefix ->
                for (hostNum in 2..254) {
                    val ip = "$prefix$hostNum"
                    if (ip !in selfSet) {
                        add(ip to SyncProtocol.DEFAULT_TCP_PORT)
                    }
                }
            }
        }.distinct()

        val semaphore = Semaphore(40)
        coroutineScope {
            candidates.map { (host, port) ->
                async {
                    if (!isActive) return@async
                    semaphore.withPermit {
                        if (!isActive) return@withPermit
                        probeTcpHost(host, port, connectTimeoutMs = 550)
                    }
                }
            }.awaitAll()
        }
    }

    private fun probeTcpHost(host: String, port: Int, connectTimeoutMs: Int): DiscoveredPeer? {
        val cleanHost = normalizeHostAddress(host)
        if (cleanHost.isBlank() || port <= 0) return null
        val discoverMsg = JSONObject().apply {
            put("type", SyncProtocol.TYPE_DISCOVER)
            put("deviceId", prefs.deviceId)
            put("businessName", businessNameProvider().ifBlank { "Mi Mercado" })
            put("deviceLabel", prefs.deviceLabel)
            put("port", listenPort)
        }
        val resp = sendTcpRequest(
            host = cleanHost,
            port = port,
            payload = discoverMsg,
            connectTimeoutMs = connectTimeoutMs,
            readTimeoutMs = 1_500
        ) ?: return null
        if (resp.optString("type") != SyncProtocol.TYPE_BEACON) return null
        val remoteId = resp.optString("deviceId").trim()
        if (remoteId.isBlank() || remoteId == prefs.deviceId) return null
        val bName = resp.optString("businessName", "Mercadito").trim().ifBlank { "Mercadito" }
        val dLabel = resp.optString("deviceLabel", "Dispositivo").trim().ifBlank { "Dispositivo" }
        val remotePort = resp.optInt("port", port)
        handleDiscoveredPeer(
            deviceId = remoteId,
            businessName = bName,
            deviceLabel = dLabel,
            host = host,
            port = remotePort
        )
        return discoveredMap[remoteId]
    }

    private fun collectLocalLanIpv4Addresses(): List<String> {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching emptyList()
            val prioritized = mutableListOf<String>()
            val others = mutableListOf<String>()
            val blockedPrefixes = listOf("rmnet", "ccmni", "pdp", "wwan", "tun", "ppp", "dummy", "lo", "clat", "v4-rmnet")
            val preferredKeywords = listOf("p2p", "wlan", "swlan", "softap", "ap", "wifi", "rndis", "eth", "usb")

            for (nif in Collections.list(interfaces)) {
                if (nif.isLoopback || !nif.isUp) continue
                val name = nif.name.orEmpty().lowercase()
                if (blockedPrefixes.any { name.startsWith(it) || name.contains("rmnet") }) continue
                for (addr in Collections.list(nif.inetAddresses)) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (ip.isBlank()) continue
                        if (preferredKeywords.any { name.contains(it) }) {
                            prioritized.add(ip)
                        } else {
                            others.add(ip)
                        }
                    }
                }
            }
            (prioritized + others).distinct()
        }.getOrDefault(emptyList())
    }

    private fun findLocalIpv4Address(): String {
        return collectLocalLanIpv4Addresses().firstOrNull().orEmpty()
    }

    private fun registerNsdService() {
        val manager = nsdManager ?: return
        if (listenPort <= 0) return
        val safeBiz = businessNameProvider()
            .replace(Regex("[^A-Za-z0-9 ]"), "")
            .trim()
            .take(18)
            .ifBlank { "Mercadito" }
        val shortId = prefs.deviceId.take(6)
        val info = NsdServiceInfo().apply {
            serviceName = "Mercadito-$safeBiz-$shortId"
            serviceType = SyncProtocol.SERVICE_TYPE
            port = listenPort
            runCatching {
                setAttribute("id", prefs.deviceId)
                setAttribute("biz", businessNameProvider().take(40))
                setAttribute("dev", prefs.deviceLabel.take(32))
            }
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        registrationListener = listener
        runCatching {
            manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun unregisterNsdService() {
        val manager = nsdManager ?: return
        val listener = registrationListener ?: return
        registrationListener = null
        runCatching { manager.unregisterService(listener) }
    }

    private fun startNsdDiscovery() {
        val manager = nsdManager ?: return
        stopNsdDiscovery()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                val name = serviceInfo.serviceName.orEmpty()
                if (!name.startsWith("Mercadito-")) return
                if (!resolvingServices.add(name)) return
                @Suppress("DEPRECATION")
                runCatching {
                    manager.resolveService(
                        serviceInfo,
                        object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                                resolvingServices.remove(name)
                            }

                            override fun onServiceResolved(info: NsdServiceInfo) {
                                resolvingServices.remove(name)
                                val rawHost = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                    val addrs = info.hostAddresses
                                    addrs.firstOrNull { it is Inet4Address }?.hostAddress
                                        ?: addrs.firstOrNull()?.hostAddress
                                        ?: info.host?.hostAddress
                                        .orEmpty()
                                } else {
                                    @Suppress("DEPRECATION")
                                    info.host?.hostAddress.orEmpty()
                                }
                                val host = normalizeHostAddress(rawHost)
                                val port = info.port
                                val attrs = info.attributes
                                val idBytes = attrs?.get("id")
                                val bizBytes = attrs?.get("biz")
                                val devBytes = attrs?.get("dev")
                                val resolvedId = idBytes?.let { String(it, StandardCharsets.UTF_8) }
                                    ?.takeIf { it.isNotBlank() }
                                    ?: name
                                val resolvedBiz = bizBytes?.let { String(it, StandardCharsets.UTF_8) }
                                    ?.takeIf { it.isNotBlank() }
                                    ?: name.removePrefix("Mercadito-").substringBeforeLast("-")
                                val resolvedDev = devBytes?.let { String(it, StandardCharsets.UTF_8) }
                                    ?.takeIf { it.isNotBlank() }
                                    ?: "Dispositivo Mercadito"

                                handleDiscoveredPeer(
                                    deviceId = resolvedId,
                                    businessName = resolvedBiz,
                                    deviceLabel = resolvedDev,
                                    host = host,
                                    port = port
                                )
                            }
                        }
                    )
                }.onFailure {
                    resolvingServices.remove(name)
                }
            }
        }
        discoveryListener = listener
        runCatching {
            manager.discoverServices(SyncProtocol.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun stopNsdDiscovery() {
        val manager = nsdManager ?: return
        val listener = discoveryListener ?: return
        discoveryListener = null
        resolvingServices.clear()
        runCatching { manager.stopServiceDiscovery(listener) }
    }

    private fun acquireMulticastLock() {
        runCatching {
            if (multicastLock == null) {
                multicastLock = wifiManager?.createMulticastLock("mercadito_lan_sync")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
    }

    private fun acquireWifiLock() {
        runCatching {
            if (wifiLock == null) {
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wifiManager?.createWifiLock(mode, "mercadito_wifi_sync_lock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        }
    }

    private fun releaseWifiLock() {
        runCatching {
            if (wifiLock?.isHeld == true) {
                wifiLock?.release()
            }
        }
    }

    private fun handleDiscoveredPeer(
        deviceId: String,
        businessName: String,
        deviceLabel: String,
        host: String,
        port: Int
    ) {
        val cleanHost = normalizeHostAddress(host)
        if (deviceId.isBlank() || deviceId == prefs.deviceId || cleanHost.isBlank() || port <= 0) return

        // Prefer IPv4 over IPv6 when the same peer is discovered via multiple channels (NSD + UDP/TCP)
        val existingDiscovered = discoveredMap[deviceId]
        val chosenHost = if (
            existingDiscovered != null &&
            isIpv4Address(existingDiscovered.host) &&
            !isIpv4Address(cleanHost)
        ) {
            existingDiscovered.host
        } else {
            cleanHost
        }

        val now = System.currentTimeMillis()
        val pairedList = _state.value.pairedPeers
        val existingPaired = pairedList.firstOrNull { it.deviceId == deviceId }
        if (existingPaired != null) {
            val pairedHost = if (isIpv4Address(existingPaired.lastHost) && !isIpv4Address(chosenHost)) {
                existingPaired.lastHost
            } else {
                chosenHost
            }
            val ipChanged = existingPaired.lastHost != pairedHost || existingPaired.lastPort != port
            upsertPairedPeer(
                existingPaired.copy(
                    businessName = businessName.ifBlank { existingPaired.businessName },
                    deviceLabel = deviceLabel.ifBlank { existingPaired.deviceLabel },
                    lastHost = pairedHost,
                    lastPort = port,
                    lastSeenAt = now
                )
            )
            if (ipChanged || !connectedMap.containsKey(deviceId)) {
                scope.launch {
                    val refreshed = _state.value.pairedPeers.firstOrNull { it.deviceId == deviceId }
                    if (refreshed != null && pingPeer(refreshed)) {
                        pushSnapshotToPeer(refreshed, wantReply = true)
                    }
                }
            }
        }

        discoveredMap[deviceId] = DiscoveredPeer(
            deviceId = deviceId,
            businessName = businessName.ifBlank { "Mercadito" },
            deviceLabel = deviceLabel.ifBlank { "Dispositivo" },
            host = chosenHost,
            port = port,
            lastSeenAt = now,
            isPaired = existingPaired != null
        )
        refreshDiscoveredList()
    }

    private fun pruneStalePeers() {
        val cutoff = System.currentTimeMillis() - 20_000L
        discoveredMap.entries.removeIf { it.value.lastSeenAt < cutoff }
        refreshDiscoveredList()
    }

    private fun pruneConnectedPeers() {
        val cutoff = System.currentTimeMillis() - 22_000L
        connectedMap.entries.removeIf { it.value < cutoff }
        refreshConnectedIds()
    }

    private fun refreshDiscoveredList() {
        val pairedIds = _state.value.pairedPeers.map { it.deviceId }.toSet()
        val sorted = discoveredMap.values
            .map { it.copy(isPaired = it.deviceId in pairedIds) }
            .sortedWith(compareByDescending<DiscoveredPeer> { it.isPaired }.thenBy { it.businessName.lowercase() })
        _state.update { it.copy(discoveredPeers = sorted) }
    }

    private fun refreshConnectedIds() {
        _state.update { it.copy(connectedPeerIds = connectedMap.keys.toSet()) }
    }

    private fun upsertPairedPeer(peer: PairedPeer) {
        val current = _state.value.pairedPeers.toMutableList()
        val idx = current.indexOfFirst { it.deviceId == peer.deviceId }
        if (idx >= 0) {
            current[idx] = peer
        } else {
            current.add(peer)
        }
        prefs.savePairedPeers(current)
        _state.update { it.copy(pairedPeers = current) }
    }

    private fun findVerifiedPeer(deviceId: String, token: String): PairedPeer? {
        if (token.isBlank()) return null
        val peer = _state.value.pairedPeers.firstOrNull { it.deviceId == deviceId } ?: return null
        val match = MessageDigest.isEqual(
            peer.pairToken.toByteArray(StandardCharsets.UTF_8),
            token.toByteArray(StandardCharsets.UTF_8)
        )
        return if (match) peer else null
    }

    private fun generateToken(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
