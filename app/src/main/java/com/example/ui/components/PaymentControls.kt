package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PaymentMethod
import com.example.ui.theme.MercaditoTokens
import com.example.util.FormatUtils

/**
 * Compact payment method selector + bidirectional cash/transfer split + cash tendered & change calculator.
 * Designed to sit right above the COBRAR VENTA button in both wide POS and mobile checkout sheets.
 */
@Composable
fun PaymentControlsPanel(
    total: Double,
    currencySymbol: String,
    paymentMethod: PaymentMethod,
    splitCashInput: String,
    splitTransferInput: String,
    cashTenderedInput: String,
    onSelectMethod: (PaymentMethod) -> Unit,
    onCashSplitChanged: (String) -> Unit,
    onTransferSplitChanged: (String) -> Unit,
    onTenderedChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val parsedTransfer = splitTransferInput.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    val parsedCash = splitCashInput.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0

    val effectiveCash = when (paymentMethod) {
        PaymentMethod.CASH -> total
        PaymentMethod.TRANSFER -> if (splitTransferInput.isBlank()) 0.0 else (total - parsedTransfer.coerceIn(0.0, total)).coerceAtLeast(0.0)
        PaymentMethod.MIXED -> {
            if (splitTransferInput.isNotBlank()) (total - parsedTransfer.coerceIn(0.0, total)).coerceAtLeast(0.0)
            else parsedCash.coerceIn(0.0, total)
        }
    }
    val effectiveTransfer = (total - effectiveCash).coerceAtLeast(0.0)

    val tendered = cashTenderedInput.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
    val showTenderedRow = paymentMethod != PaymentMethod.TRANSFER || effectiveCash > 0.004
    val changeDue = if (tendered != null) tendered - effectiveCash else null

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Forma de pago",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Selector: Efectivo / Transferencia / Mixto
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PaymentMethodButton(
                    label = "Efectivo",
                    icon = Icons.Outlined.Payments,
                    selected = paymentMethod == PaymentMethod.CASH,
                    onClick = { onSelectMethod(PaymentMethod.CASH) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pay_method_cash")
                )
                PaymentMethodButton(
                    label = "Transf.",
                    icon = Icons.Outlined.AccountBalance,
                    selected = paymentMethod == PaymentMethod.TRANSFER,
                    onClick = { onSelectMethod(PaymentMethod.TRANSFER) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pay_method_transfer")
                )
                PaymentMethodButton(
                    label = "Mixto",
                    icon = Icons.Outlined.SwapHoriz,
                    selected = paymentMethod == PaymentMethod.MIXED,
                    onClick = { onSelectMethod(PaymentMethod.MIXED) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pay_method_mixed")
                )
            }

            // Bidirectional split inputs when Transferencia or Mixto is active
            AnimatedVisibility(visible = paymentMethod == PaymentMethod.TRANSFER || paymentMethod == PaymentMethod.MIXED) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = splitTransferInput,
                            onValueChange = onTransferSplitChanged,
                            label = { Text("Transferencia ($currencySymbol)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            placeholder = { Text(formatShortNum(effectiveTransfer)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("split_transfer_input")
                        )
                        OutlinedTextField(
                            value = splitCashInput,
                            onValueChange = onCashSplitChanged,
                            label = { Text("Efectivo ($currencySymbol)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            placeholder = { Text(formatShortNum(effectiveCash)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("split_cash_input")
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Transf: ${FormatUtils.currency(effectiveTransfer, currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Efect: ${FormatUtils.currency(effectiveCash, currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // Cash tendered (billete) + live Change (cambio) calculation
            AnimatedVisibility(visible = showTenderedRow && total > 0.0) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = cashTenderedInput,
                        onValueChange = onTenderedChanged,
                        label = {
                            Text(
                                if (paymentMethod == PaymentMethod.MIXED || effectiveCash < total - 0.01) {
                                    "Billete / recibido efectivo ($currencySymbol)"
                                } else {
                                    "¿Con cuánto paga el cliente? ($currencySymbol)"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        placeholder = { Text("Ej. ${formatShortNum(effectiveCash)}") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cash_tendered_input")
                    )

                    if (changeDue != null) {
                        val isShort = changeDue < -0.004
                        val positiveColor = MercaditoTokens.colors.positive
                        val bg = if (isShort) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            positiveColor.copy(alpha = 0.14f)
                        }
                        val fg = if (isShort) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            positiveColor
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = bg,
                            border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isShort) "Falta por cobrar:" else "Cambio a devolver:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = fg
                                )
                                Text(
                                    text = FormatUtils.currency(kotlin.math.abs(changeDue), currencySymbol),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = fg
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentMethodButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val border = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = container,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = content,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatShortNum(value: Double): String {
    return if (kotlin.math.abs(value - kotlin.math.round(value)) < 0.005) {
        kotlin.math.round(value).toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", value)
    }
}
