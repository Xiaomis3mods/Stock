package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.printing.PairedBluetoothPrinter
import com.example.printing.PrinterConfig
import com.example.printing.PrinterConnectionType
import com.example.printing.SaleTicketData
import com.example.ui.theme.MercaditoTokens

/**
 * Role-aware printing menu opened from the POS header.
 * - ADMIN: optional thermal ticket OR PDF export.
 * - CASHIER (Dependiente): ONLY thermal ticket printing (no PDF options).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosPrintMenuSheet(
    isAdmin: Boolean,
    printerConfig: PrinterConfig,
    lastSaleTicket: SaleTicketData?,
    hasTodayClosure: Boolean,
    onDismiss: () -> Unit,
    onPrintLastSale: () -> Unit,
    onPrintInventoryTicket: () -> Unit,
    onPrintInventoryPdf: () -> Unit,
    onPrintLatestClosureTicket: () -> Unit,
    onPrintLatestClosurePdf: () -> Unit,
    onPrintDailySalesTicket: () -> Unit,
    onPrintDailySalesPdf: () -> Unit,
    onOpenPrinterSettings: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Imprimir",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Impresora: ${printerConfig.summaryLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenPrinterSettings()
                    },
                    modifier = Modifier.testTag("open_printer_settings_btn")
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Impresora")
                }
            }

            if (!isAdmin) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = "Modo dependiente: impresión directa en impresora de tickets. El ticket de venta se imprime automáticamente al cobrar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            HorizontalDivider()

            PrintActionRow(
                icon = Icons.Outlined.ReceiptLong,
                title = "Reimprimir último ticket de venta",
                subtitle = if (lastSaleTicket != null) {
                    "Ticket ${lastSaleTicket.ticketNumber} · ${lastSaleTicket.paymentMethod.label}"
                } else {
                    "Realiza una venta primero"
                },
                enabled = lastSaleTicket != null,
                onClick = {
                    onDismiss()
                    onPrintLastSale()
                },
                modifier = Modifier.testTag("print_last_sale_btn")
            )

            PrintActionRow(
                icon = Icons.Outlined.Inventory2,
                title = "Imprimir inventario (ticket)",
                subtitle = "Listado de productos, existencias y precios",
                enabled = true,
                onClick = {
                    onDismiss()
                    onPrintInventoryTicket()
                },
                modifier = Modifier.testTag("print_inventory_ticket_btn")
            )

            if (isAdmin) {
                PrintActionRow(
                    icon = Icons.Outlined.PictureAsPdf,
                    title = "Exportar inventario en PDF",
                    subtitle = "Solo administrador · Documento PDF compartible",
                    enabled = true,
                    onClick = {
                        onDismiss()
                        onPrintInventoryPdf()
                    },
                    modifier = Modifier.testTag("print_inventory_pdf_btn")
                )
            }

            PrintActionRow(
                icon = Icons.Outlined.Print,
                title = "Imprimir ventas del día (ticket)",
                subtitle = "Resumen y detalle de tickets de hoy",
                enabled = true,
                onClick = {
                    onDismiss()
                    onPrintDailySalesTicket()
                },
                modifier = Modifier.testTag("print_daily_sales_ticket_btn")
            )

            if (isAdmin) {
                PrintActionRow(
                    icon = Icons.Outlined.PictureAsPdf,
                    title = "Exportar ventas del día en PDF",
                    subtitle = "Solo administrador · Reporte diario en PDF",
                    enabled = true,
                    onClick = {
                        onDismiss()
                        onPrintDailySalesPdf()
                    },
                    modifier = Modifier.testTag("print_daily_sales_pdf_btn")
                )
            }

            if (hasTodayClosure) {
                PrintActionRow(
                    icon = Icons.Outlined.CheckCircle,
                    title = "Imprimir último cierre de caja (ticket)",
                    subtitle = "Reimprimir ticket térmico del cierre de hoy",
                    enabled = true,
                    onClick = {
                        onDismiss()
                        onPrintLatestClosureTicket()
                    },
                    modifier = Modifier.testTag("print_closure_ticket_btn")
                )

                if (isAdmin) {
                    PrintActionRow(
                        icon = Icons.Outlined.PictureAsPdf,
                        title = "Exportar último cierre en PDF",
                        subtitle = "Solo administrador · Cierre completo en PDF",
                        enabled = true,
                        onClick = {
                            onDismiss()
                            onPrintLatestClosurePdf()
                        },
                        modifier = Modifier.testTag("print_closure_pdf_btn")
                    )
                }
            }
        }
    }
}

@Composable
private fun PrintActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (enabled) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (enabled) 1f else 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PrinterSettingsCard(
    isAdmin: Boolean,
    printerConfig: PrinterConfig,
    onConnectBluetooth: () -> Unit,
    onConnectWifi: () -> Unit,
    onToggleAutoPrint: (Boolean) -> Unit,
    onPrintTest: () -> Unit,
    onDisconnectPrinter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = MercaditoTokens.colors
    val isConnected = printerConfig.isPrinterConfigured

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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isConnected) ext.positiveContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(42.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = when (printerConfig.connectionType) {
                                PrinterConnectionType.BLUETOOTH -> if (isConnected) Icons.Outlined.Bluetooth else Icons.Outlined.Print
                                PrinterConnectionType.NETWORK_TCP -> if (isConnected) Icons.Outlined.Wifi else Icons.Outlined.Print
                                PrinterConnectionType.SYSTEM_PRINT -> Icons.Outlined.Print
                            },
                            contentDescription = null,
                            tint = if (isConnected) ext.positive else ext.mutedText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Impresora de tickets",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            printerConfig.connectionType == PrinterConnectionType.BLUETOOTH && isConnected ->
                                "Bluetooth: ${printerConfig.bluetoothName.ifBlank { printerConfig.bluetoothAddress }}"
                            printerConfig.connectionType == PrinterConnectionType.NETWORK_TCP && isConnected ->
                                "WiFi: ${printerConfig.tcpHost}:${printerConfig.tcpPort}"
                            else -> "Sin impresora conectada"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isConnected) ext.positive else ext.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = "Conecta una impresora térmica por Bluetooth o WiFi (TCP 9100). Al cobrar solo imprimirá o avisará si hay una impresora conectada.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onConnectBluetooth,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .testTag("settings_printer_bluetooth_btn")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(Icons.Outlined.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            "Bluetooth",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = onConnectWifi,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .testTag("settings_printer_wifi_btn")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(Icons.Outlined.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            "WiFi IP",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (isConnected) {
                if (isAdmin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Imprimir ticket al cobrar",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Ancho: ${if (printerConfig.paperWidthChars >= 42) "80 mm" else "58 mm"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText
                            )
                        }
                        Switch(
                            checked = printerConfig.autoPrintOnSale,
                            onCheckedChange = onToggleAutoPrint
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPrintTest,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_printer_test_btn")
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Prueba", maxLines = 1)
                    }
                    TextButton(
                        onClick = onDisconnectPrinter,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("settings_printer_disconnect_btn")
                    ) {
                        Text("Desconectar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun PrinterSettingsDialog(
    isAdmin: Boolean,
    currentConfig: PrinterConfig,
    pairedPrinters: List<PairedBluetoothPrinter>,
    initialMode: PrinterConnectionType? = null,
    onRequestBluetoothPermissionAndRefresh: () -> Unit,
    onSave: (PrinterConfig) -> Unit,
    onPrintTest: (PrinterConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember(currentConfig, initialMode) { mutableStateOf(initialMode ?: currentConfig.connectionType) }
    var btAddress by remember(currentConfig) { mutableStateOf(currentConfig.bluetoothAddress) }
    var btName by remember(currentConfig) { mutableStateOf(currentConfig.bluetoothName) }
    var tcpHost by remember(currentConfig) { mutableStateOf(currentConfig.tcpHost) }
    var tcpPortInput by remember(currentConfig) { mutableStateOf(currentConfig.tcpPort.toString()) }
    var is80mm by remember(currentConfig) { mutableStateOf(currentConfig.paperWidthChars >= 42) }
    var autoPrint by remember(currentConfig) { mutableStateOf(currentConfig.autoPrintOnSale) }

    fun buildConfig(): PrinterConfig = PrinterConfig(
        connectionType = mode,
        bluetoothAddress = btAddress.trim(),
        bluetoothName = btName.trim(),
        tcpHost = tcpHost.trim(),
        tcpPort = tcpPortInput.toIntOrNull()?.coerceIn(1, 65535) ?: 9100,
        paperWidthChars = if (is80mm) 48 else 32,
        autoPrintOnSale = autoPrint
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configurar impresora de tickets") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PrinterConnectionType.entries.forEach { option ->
                    val icon = when (option) {
                        PrinterConnectionType.SYSTEM_PRINT -> Icons.Outlined.Print
                        PrinterConnectionType.BLUETOOTH -> Icons.Outlined.Bluetooth
                        PrinterConnectionType.NETWORK_TCP -> Icons.Outlined.Wifi
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                mode = option
                                if (option == PrinterConnectionType.BLUETOOTH) {
                                    onRequestBluetoothPermissionAndRefresh()
                                }
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (mode == option) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (mode == option) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = mode == option, onClick = {
                                mode = option
                                if (option == PrinterConnectionType.BLUETOOTH) {
                                    onRequestBluetoothPermissionAndRefresh()
                                }
                            })
                            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = option.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (mode == PrinterConnectionType.BLUETOOTH) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Impresoras emparejadas",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onRequestBluetoothPermissionAndRefresh) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Actualizar impresoras Bluetooth")
                        }
                    }
                    if (pairedPrinters.isEmpty()) {
                        Text(
                            text = "No se encontraron dispositivos Bluetooth emparejados. Empareja tu impresora desde Ajustes de Android y pulsa actualizar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        pairedPrinters.forEach { dev ->
                            val selected = btAddress == dev.address
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        btAddress = dev.address
                                        btName = dev.name
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MercaditoTokens.colors.positive.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MercaditoTokens.colors.positive else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selected, onClick = {
                                        btAddress = dev.address
                                        btName = dev.name
                                    })
                                    Column {
                                        Text(dev.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        Text(dev.address, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                if (mode == PrinterConnectionType.NETWORK_TCP) {
                    OutlinedTextField(
                        value = tcpHost,
                        onValueChange = { tcpHost = it },
                        label = { Text("IP de la impresora") },
                        placeholder = { Text("Ej. 192.168.1.100") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tcpPortInput,
                        onValueChange = { tcpPortInput = it.filter(Char::isDigit).take(5) },
                        label = { Text("Puerto (por defecto 9100)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { is80mm = false },
                        modifier = Modifier.weight(1f),
                        border = if (!is80mm) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                    ) {
                        Text("58 mm", fontWeight = if (!is80mm) FontWeight.Bold else FontWeight.Normal)
                    }
                    OutlinedButton(
                        onClick = { is80mm = true },
                        modifier = Modifier.weight(1f),
                        border = if (is80mm) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                    ) {
                        Text("80 mm", fontWeight = if (is80mm) FontWeight.Bold else FontWeight.Normal)
                    }
                }

                if (isAdmin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Imprimir ticket al cobrar",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Opcional en perfil Administrador",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = autoPrint, onCheckedChange = { autoPrint = it })
                    }
                } else {
                    Text(
                        text = "En modo Dependiente el ticket de venta se imprime automáticamente al cobrar.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = {
                        val cfg = buildConfig()
                        onSave(cfg)
                        onPrintTest(cfg)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("print_test_ticket_btn")
                ) {
                    Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Imprimir ticket de prueba")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(buildConfig())
                    onDismiss()
                },
                modifier = Modifier.testTag("save_printer_settings_btn")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
