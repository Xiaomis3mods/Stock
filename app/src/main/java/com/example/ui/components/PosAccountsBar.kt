package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PosAccount
import com.example.data.PosAccountKind
import com.example.data.ProductEntity
import com.example.ui.theme.MercaditoTokens
import com.example.util.FormatUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PosAccountsStrip(
    storeModeEnabled: Boolean,
    restaurantModeEnabled: Boolean,
    accounts: List<PosAccount>,
    activeAccountId: String?,
    productsById: Map<Long, ProductEntity>,
    currencySymbol: String,
    compact: Boolean = false,
    onSelectAccount: (String?) -> Unit,
    onCreateAccount: (PosAccountKind) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!storeModeEnabled && !restaurantModeEnabled) return
    val ext = MercaditoTokens.colors
    val visibleAccounts = remember(accounts, storeModeEnabled, restaurantModeEnabled) {
        accounts.filter {
            (it.kind == PosAccountKind.CLIENT && storeModeEnabled) ||
                (it.kind == PosAccountKind.TABLE && restaurantModeEnabled)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = if (compact) 4.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Direct ticket chip
                AccountChip(
                    label = "Ticket",
                    amountText = null,
                    icon = Icons.Rounded.ReceiptLong,
                    selected = activeAccountId == null,
                    onClick = { onSelectAccount(null) },
                    testTag = "pos_account_direct_chip"
                )

                // Active open accounts (Clientes / Mesas)
                visibleAccounts.forEach { acc ->
                    val total = acc.total(productsById)
                    val chipIcon = if (acc.kind == PosAccountKind.TABLE) {
                        Icons.Rounded.Restaurant
                    } else {
                        Icons.Rounded.Person
                    }
                    AccountChip(
                        label = acc.name,
                        amountText = if (acc.items.isNotEmpty()) FormatUtils.currency(total, currencySymbol) else null,
                        icon = chipIcon,
                        selected = activeAccountId == acc.id,
                        onClick = { onSelectAccount(acc.id) },
                        testTag = "pos_account_chip_${acc.id}"
                    )
                }

                // Quick add buttons
                if (storeModeEnabled) {
                    AddAccountChip(
                        label = "Cliente",
                        onClick = { onCreateAccount(PosAccountKind.CLIENT) },
                        testTag = "pos_add_client_button"
                    )
                }
                if (restaurantModeEnabled) {
                    AddAccountChip(
                        label = "Mesa",
                        onClick = { onCreateAccount(PosAccountKind.TABLE) },
                        testTag = "pos_add_table_button"
                    )
                }
            }
            HorizontalDivider(color = ext.cardBorder)
        }
    }
}

@Composable
private fun AccountChip(
    label: String,
    amountText: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val ext = MercaditoTokens.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else ext.cardSurface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (amountText != null) {
                    Text(
                        text = amountText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        } else {
                            ext.mutedText
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun AddAccountChip(
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Agregar $label",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun PosAccountDetailsDialog(
    account: PosAccount,
    productsById: Map<Long, ProductEntity>,
    currencySymbol: String,
    isAdmin: Boolean,
    isRegisterOpen: Boolean,
    onDeleteAccount: () -> Unit,
    onCheckoutAccount: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = MercaditoTokens.colors
    val timeFmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US) }
    val subtotal = account.subtotal(productsById)
    val safeDiscount = if (isAdmin) account.discount.coerceIn(0.0, subtotal) else 0.0
    val total = (subtotal - safeDiscount).coerceAtLeast(0.0)
    val lines = remember(account.items, productsById) {
        account.items.entries.mapNotNull { (pid, qty) ->
            productsById[pid]?.let { it to qty }
        }
    }
    val kindIcon = if (account.kind == PosAccountKind.TABLE) Icons.Rounded.Restaurant else Icons.Rounded.Person

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = kindIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Cuenta · ${account.name}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = account.kind.singularLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText
                            )
                            Text(
                                text = "Abierta: ${timeFmt.format(Date(account.createdAt))}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${lines.size} prod.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                if (lines.isEmpty()) {
                    Text(
                        text = "Esta cuenta todavía no tiene productos cargados.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        lines.forEachIndexed { idx, (product, qty) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${FormatUtils.quantity(qty)} ${product.unit} × ${FormatUtils.currency(product.salePrice, currencySymbol)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.mutedText
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = FormatUtils.currency(product.salePrice * qty, currencySymbol),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (idx < lines.lastIndex) {
                                HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.6f))
                            }
                        }
                    }
                }

                if (account.note.isNotBlank()) {
                    Text(
                        text = "Nota: ${account.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                }

                HorizontalDivider(color = ext.cardBorder)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Subtotal", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                    Text(FormatUtils.currency(subtotal, currencySymbol), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                }
                if (safeDiscount > 0.004) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Descuento", style = MaterialTheme.typography.bodySmall, color = ext.merma)
                        Text("-${FormatUtils.currency(safeDiscount, currencySymbol)}", style = MaterialTheme.typography.bodySmall, color = ext.merma, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Total de la cuenta", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = FormatUtils.currency(total, currencySymbol),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(Modifier.height(2.dp))
                OutlinedButton(
                    onClick = onDeleteAccount,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ext.merma),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.merma),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("pos_account_detail_delete_button")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Eliminar / Cancelar ${account.kind.singularLabel.lowercase(Locale.US)}",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onCheckoutAccount,
                enabled = isRegisterOpen && lines.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("pos_account_detail_checkout_button")
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Cobrar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("pos_account_detail_close_button")
            ) {
                Text("Cerrar")
            }
        }
    )
}
