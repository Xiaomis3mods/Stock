package com.example.sync

import org.json.JSONArray
import org.json.JSONObject

data class PairedPeer(
    val deviceId: String,
    val businessName: String,
    val deviceLabel: String,
    val lastHost: String,
    val lastPort: Int,
    val pairToken: String,
    val pairedAt: Long,
    val lastSeenAt: Long = 0L,
    val lastSyncedAt: Long = 0L
)

data class DiscoveredPeer(
    val deviceId: String,
    val businessName: String,
    val deviceLabel: String,
    val host: String,
    val port: Int,
    val lastSeenAt: Long,
    val isPaired: Boolean = false
)

data class PendingPairRequest(
    val requestId: String,
    val deviceId: String,
    val businessName: String,
    val deviceLabel: String,
    val host: String,
    val port: Int,
    val receivedAt: Long = System.currentTimeMillis()
)

data class SyncUiState(
    val enabled: Boolean = false,
    val isRunning: Boolean = false,
    val isScanning: Boolean = false,
    val isSyncing: Boolean = false,
    val localIp: String = "",
    val listenPort: Int = 0,
    val deviceId: String = "",
    val deviceLabel: String = "",
    val discoveredPeers: List<DiscoveredPeer> = emptyList(),
    val pairedPeers: List<PairedPeer> = emptyList(),
    val connectedPeerIds: Set<String> = emptySet(),
    val awaitingApprovalDeviceIds: Set<String> = emptySet(),
    val pendingPairRequest: PendingPairRequest? = null,
    val lastSyncAt: Long = 0L,
    val lastSyncSummary: String = "",
    val lastError: String? = null
) {
    val connectedCount: Int get() = connectedPeerIds.size
    val hasActiveConnection: Boolean get() = enabled && isRunning && connectedPeerIds.isNotEmpty()
}

object SyncProtocol {
    const val SERVICE_TYPE = "_mercadito._tcp."
    const val DEFAULT_TCP_PORT = 47831
    const val UDP_DISCOVERY_PORT = 47832
    const val MAX_MESSAGE_BYTES = 16 * 1024 * 1024

    const val TYPE_BEACON = "BEACON"
    const val TYPE_DISCOVER = "DISCOVER"
    const val TYPE_PAIR_REQUEST = "PAIR_REQUEST"
    const val TYPE_PAIR_ACCEPT = "PAIR_ACCEPT"
    const val TYPE_PAIR_REJECT = "PAIR_REJECT"
    const val TYPE_PING = "PING"
    const val TYPE_PONG = "PONG"
    const val TYPE_SNAPSHOT = "SNAPSHOT"
    const val TYPE_UNPAIR = "UNPAIR"
    const val TYPE_ACK = "ACK"
    const val TYPE_ERROR = "ERROR"

    fun encodePairedPeers(peers: List<PairedPeer>): String {
        val arr = JSONArray()
        peers.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("deviceId", p.deviceId)
                    put("businessName", p.businessName)
                    put("deviceLabel", p.deviceLabel)
                    put("lastHost", p.lastHost)
                    put("lastPort", p.lastPort)
                    put("pairToken", p.pairToken)
                    put("pairedAt", p.pairedAt)
                    put("lastSeenAt", p.lastSeenAt)
                    put("lastSyncedAt", p.lastSyncedAt)
                }
            )
        }
        return arr.toString()
    }

    fun decodePairedPeers(raw: String): List<PairedPeer> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val deviceId = obj.optString("deviceId").trim()
                    val token = obj.optString("pairToken").trim()
                    if (deviceId.isBlank() || token.isBlank()) continue
                    add(
                        PairedPeer(
                            deviceId = deviceId,
                            businessName = obj.optString("businessName", "Mercadito").ifBlank { "Mercadito" },
                            deviceLabel = obj.optString("deviceLabel", "Dispositivo").ifBlank { "Dispositivo" },
                            lastHost = obj.optString("lastHost", ""),
                            lastPort = obj.optInt("lastPort", DEFAULT_TCP_PORT),
                            pairToken = token,
                            pairedAt = obj.optLong("pairedAt", 0L),
                            lastSeenAt = obj.optLong("lastSeenAt", 0L),
                            lastSyncedAt = obj.optLong("lastSyncedAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
