package com.example.printing

import com.example.data.PaymentMethod

enum class PrinterConnectionType(val label: String, val description: String) {
    SYSTEM_PRINT(
        "Impresora del sistema",
        "Compatible con impresoras WiFi, USB, Bluetooth o Mopria instaladas en Android"
    ),
    BLUETOOTH(
        "Bluetooth térmica (ESC/POS)",
        "Impresora de tickets Bluetooth emparejada (58mm o 80mm)"
    ),
    NETWORK_TCP(
        "WiFi / Red local (TCP 9100)",
        "Impresora térmica ESC/POS conectada al mismo WiFi por IP"
    )
}

data class PrinterConfig(
    val connectionType: PrinterConnectionType = PrinterConnectionType.SYSTEM_PRINT,
    val bluetoothAddress: String = "",
    val bluetoothName: String = "",
    val tcpHost: String = "",
    val tcpPort: Int = 9100,
    val paperWidthChars: Int = 32, // 32 = 58mm, 48 = 80mm
    val autoPrintOnSale: Boolean = true
) {
    val isPrinterConfigured: Boolean
        get() = when (connectionType) {
            PrinterConnectionType.BLUETOOTH -> bluetoothAddress.isNotBlank()
            PrinterConnectionType.NETWORK_TCP -> tcpHost.isNotBlank()
            PrinterConnectionType.SYSTEM_PRINT -> false
        }

    val summaryLabel: String
        get() = when (connectionType) {
            PrinterConnectionType.SYSTEM_PRINT -> "Sistema Android (${if (paperWidthChars >= 42) "80mm" else "58mm"})"
            PrinterConnectionType.BLUETOOTH -> bluetoothName.ifBlank {
                if (bluetoothAddress.isNotBlank()) bluetoothAddress else "Bluetooth sin seleccionar"
            }
            PrinterConnectionType.NETWORK_TCP -> if (tcpHost.isNotBlank()) "$tcpHost:$tcpPort" else "Red local sin IP"
        }
}

data class PairedBluetoothPrinter(
    val name: String,
    val address: String
)

data class SaleTicketItem(
    val name: String,
    val unit: String,
    val quantity: Double,
    val unitPrice: Double,
    val lineTotal: Double
)

data class SaleTicketData(
    val ticketNumber: String,
    val timestamp: Long,
    val cashierName: String,
    val items: List<SaleTicketItem>,
    val subtotal: Double,
    val discountAmount: Double,
    val total: Double,
    val paymentMethod: PaymentMethod,
    val cashAmount: Double,
    val transferAmount: Double,
    val tenderedAmount: Double?,
    val changeAmount: Double,
    val note: String = ""
)
