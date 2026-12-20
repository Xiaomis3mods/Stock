package com.example.printing

import android.content.Context

class PrinterPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("mercadito_printer", Context.MODE_PRIVATE)

    fun load(): PrinterConfig {
        val rawType = prefs.getString("connection_type", PrinterConnectionType.SYSTEM_PRINT.name)
        val type = runCatching { PrinterConnectionType.valueOf(rawType.orEmpty()) }
            .getOrDefault(PrinterConnectionType.SYSTEM_PRINT)
        val paperWidth = prefs.getInt("paper_width_chars", 32).let { if (it >= 42) 48 else 32 }
        val port = prefs.getInt("tcp_port", 9100).coerceIn(1, 65535)
        return PrinterConfig(
            connectionType = type,
            bluetoothAddress = prefs.getString("bt_address", "").orEmpty(),
            bluetoothName = prefs.getString("bt_name", "").orEmpty(),
            tcpHost = prefs.getString("tcp_host", "").orEmpty(),
            tcpPort = port,
            paperWidthChars = paperWidth,
            autoPrintOnSale = prefs.getBoolean("auto_print_on_sale", true)
        )
    }

    fun save(config: PrinterConfig) {
        prefs.edit()
            .putString("connection_type", config.connectionType.name)
            .putString("bt_address", config.bluetoothAddress.trim())
            .putString("bt_name", config.bluetoothName.trim())
            .putString("tcp_host", config.tcpHost.trim())
            .putInt("tcp_port", config.tcpPort.coerceIn(1, 65535))
            .putInt("paper_width_chars", if (config.paperWidthChars >= 42) 48 else 32)
            .putBoolean("auto_print_on_sale", config.autoPrintOnSale)
            .apply()
    }
}
