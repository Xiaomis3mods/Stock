package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.PaymentMethod
import com.example.util.FormatUtils

/**
 * Compact, collapsible payment method selector defaulting to Efectivo (CASH).
 * Only reveals Efectivo / Transferencia / Mixto options when the user taps the selector button.
 * Adapts automatically for narrow landscape POS ticket panes so labels and inputs never clip.
 */
@Composable
fun PaymentControlsPanel(
    total: Double,
    currencySymbol: String,
    paymentMethod: PaymentMethod,
    splitCashInput: String,
    splitTransferInput: String,
    onSelectMethod: (PaymentMethod) -> Unit,
    onCashSplitChanged: (String) -> Unit,
    onTransferSplitChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(paymentMethod != PaymentMethod.CASH) }

    LaunchedEffect(total, paymentMethod) {
        if (total <= 0.0 && paymentMethod == PaymentMethod.CASH) {
            expanded = false
        } else if (paymentMethod != PaymentMethod.CASH) {
            expanded = true
        }
    }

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

    val methodIcon = when (paymentMethod) {
        PaymentMethod.CASH -> Icons.Outlined.Payments
        PaymentMethod.TRANSFER -> Icons.Outlined.AccountBalance
        PaymentMethod.MIXED -> Icons.Outlined.SwapHoriz
    }
    val methodSummary = when (paymentMethod) {
        PaymentMethod.CASH -> "Pago: Efectivo"
        PaymentMethod.TRANSFER -> if (effectiveCash > 0.004) {
            "Pago: Mixto (T/E)"
        } else {
            "Pago: Transferencia"
        }
        PaymentMethod.MIXED -> "Pago: Mixto"
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isNarrow = maxWidth < 270.dp

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Always-compact trigger button (defaults to Efectivo; tap to choose Efectivo / Transferencia / Mixto)
            Surface(
                onClick = { expanded = !expanded },
                shape = RoundedCornerShape(12.dp),
                color = if (paymentMethod == PaymentMethod.CASH && !expanded) {
                    MaterialTheme.colorScheme.surface
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (paymentMethod == PaymentMethod.CASH && !expanded) {
                        MaterialTheme.colorScheme.outlineVariant
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("payment_method_toggle_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = methodIcon,
                            contentDescription = methodSummary,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = methodSummary,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (!isNarrow) {
                            Text(
                                text = if (expanded) "Ocultar" else "Cambiar",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (expanded) "Ocultar formas de pago" else "Cambiar forma de pago",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Expandable selector: Efectivo / Transferencia / Mixto
            AnimatedVisibility(visible = expanded) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PaymentMethodButton(
                                label = "Efectivo",
                                icon = Icons.Outlined.Payments,
                                selected = paymentMethod == PaymentMethod.CASH,
                                stacked = isNarrow,
                                onClick = { onSelectMethod(PaymentMethod.CASH) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pay_method_cash")
                            )
                            PaymentMethodButton(
                                label = "Transf.",
                                icon = Icons.Outlined.AccountBalance,
                                selected = paymentMethod == PaymentMethod.TRANSFER,
                                stacked = isNarrow,
                                onClick = { onSelectMethod(PaymentMethod.TRANSFER) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pay_method_transfer")
                            )
                            PaymentMethodButton(
                                label = "Mixto",
                                icon = Icons.Outlined.SwapHoriz,
                                selected = paymentMethod == PaymentMethod.MIXED,
                                stacked = isNarrow,
                                onClick = { onSelectMethod(PaymentMethod.MIXED) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pay_method_mixed")
                            )
                        }

                        // Bidirectional split inputs when Transferencia or Mixto is active
                        AnimatedVisibility(visible = paymentMethod == PaymentMethod.TRANSFER || paymentMethod == PaymentMethod.MIXED) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (isNarrow) {
                                    // Stack vertically in narrow landscape ticket panes so digits and labels stay fully readable
                                    OutlinedTextField(
                                        value = splitTransferInput,
                                        onValueChange = onTransferSplitChanged,
                                        label = { Text("Transferencia ($currencySymbol)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        placeholder = { Text(formatShortNum(effectiveTransfer)) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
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
                                            .fillMaxWidth()
                                            .testTag("split_cash_input")
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = splitTransferInput,
                                            onValueChange = onTransferSplitChanged,
                                            label = { Text("Transf. ($currencySymbol)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                ) {
                                    if (isNarrow) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Transf: ${FormatUtils.currency(effectiveTransfer, currencySymbol)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Efect: ${FormatUtils.currency(effectiveCash, currencySymbol)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else {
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
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Efect: ${FormatUtils.currency(effectiveCash, currencySymbol)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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

@Composable
private fun PaymentMethodButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    stacked: Boolean,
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
        if (stacked) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = content,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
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
}

private fun formatShortNum(value: Double): String {
    return if (kotlin.math.abs(value - kotlin.math.round(value)) < 0.005) {
        kotlin.math.round(value).toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", value)
    }
}
