package com.example.sync

import android.content.Context
import android.os.Build
import java.util.UUID

class SyncPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("mercadito_sync", Context.MODE_PRIVATE)

    val deviceId: String by lazy {
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) {
            existing
        } else {
            val created = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_DEVICE_ID, created).apply()
            created
        }
    }

    val deviceLabel: String
        get() {
            val model = Build.MODEL.orEmpty().trim()
            val brand = Build.MANUFACTURER.orEmpty().trim()
            return when {
                model.isBlank() && brand.isBlank() -> "Dispositivo Android"
                model.startsWith(brand, ignoreCase = true) -> model
                brand.isBlank() -> model
                else -> "${brand.replaceFirstChar { it.uppercase() }} $model"
            }
        }

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_SYNC_ENABLED, false)

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SYNC_ENABLED, enabled).apply()
    }

    fun loadPairedPeers(): List<PairedPeer> {
        return SyncProtocol.decodePairedPeers(prefs.getString(KEY_PAIRED_PEERS, "").orEmpty())
    }

    fun savePairedPeers(peers: List<PairedPeer>) {
        prefs.edit().putString(KEY_PAIRED_PEERS, SyncProtocol.encodePairedPeers(peers)).apply()
    }

    companion object {
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_SYNC_ENABLED = "sync_enabled"
        private const val KEY_PAIRED_PEERS = "paired_peers"
    }
}
