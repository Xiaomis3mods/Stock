package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PosAccount
import com.example.data.PosAccountKind
import com.example.data.ProductEntity
import com.example.ui.MercaditoUiState
import com.example.ui.components.EmptyMarketState
import com.example.ui.components.PosAccountDetailsDialog
import com.example.ui.components.PosAccountsStrip
import com.example.ui.theme.MercaditoTokens
import com.example.util.FormatUtils
import com.example.util.categoryVisual

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(
    state: MercaditoUiState,
    isAdmin: Boolean,
    activeUserName: String,
    cartQuantities: Map<Long, Double>,
    cartDiscount: Double,
    cartNote: String,
    selectedCategory: String,
    searchQuery: String,
    sortByPrice: Boolean,
    onCategorySelect: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleSort: () -> Unit,
    onProductTap: (ProductEntity) -> Unit,
    onAdjustCartQty: (ProductEntity, Double) -> Unit,
    onRemoveFromCart: (Long) -> Unit,
    onSetDiscount: (Double) -> Unit,
    onSetNote: (String) -> Unit,
    onClearCart: () -> Unit,
    onCheckout: () -> Unit,
    onAddNewProduct: () -> Unit,
    onOpenCashRegister: (openingCash: Double, note: String) -> Unit,
    onOpenCashClosure: () -> Unit,
    onLogout: () -> Unit,
    paymentMethod: com.example.data.PaymentMethod = com.example.data.PaymentMethod.CASH,
    splitCashInput: String = "",
    splitTransferInput: String = "",
    cashTenderedInput: String = "",
    onSelectPaymentMethod: (com.example.data.PaymentMethod) -> Unit = {},
    onSplitCashChanged: (String) -> Unit = {},
    onSplitTransferChanged: (String) -> Unit = {},
    onCashTenderedChanged: (String) -> Unit = {},
    onOpenPrintMenu: () -> Unit = {},
    posAccounts: List<PosAccount> = emptyList(),
    activePosAccountId: String? = null,
    onSelectPosAccount: (String?) -> Unit = {},
    onCreatePosAccount: (PosAccountKind) -> Unit = {},
    onDeletePosAccount: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val sym = state.settings.currencySymbol
    val ext = MercaditoTokens.colors
    val isRegisterOpen = state.isCashRegisterOpen
    val activeSession = state.activeCashSession
    val storeModeEnabled = state.settings.storeModeEnabled
    val restaurantModeEnabled = state.settings.restaurantModeEnabled
    val multiAccountEnabled = storeModeEnabled || restaurantModeEnabled
    val productsById = remember(state.products) { state.products.associateBy { it.id } }
    val activeAccount = remember(posAccounts, activePosAccountId, multiAccountEnabled) {
        if (!multiAccountEnabled || activePosAccountId == null) null
        else posAccounts.firstOrNull { it.id == activePosAccountId }
    }
    val timeFmt = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.US) }

    var showMobileTicketSheet by remember { mutableStateOf(false) }
    var showDiscountDialog by remember { mutableStateOf(false) }
    var showCancelSaleDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showOpenRegisterDialog by remember { mutableStateOf(false) }
    var showAccountDetailDialog by remember { mutableStateOf(false) }

    val cartLines = remember(productsById, cartQuantities) {
        cartQuantities.entries.mapNotNull { (id, qty) ->
            productsById[id]?.let { it to qty }
        }
    }
    val rawSubtotal = cartLines.sumOf { (p, q) -> p.salePrice * q }
    val safeDiscount = cartDiscount.coerceIn(0.0, rawSubtotal)
    val finalTotal = (rawSubtotal - safeDiscount).coerceAtLeast(0.0)
    val estimatedCost = cartLines.sumOf { (p, q) -> p.costPrice * q }
    val estimatedProfit = finalTotal - estimatedCost
    val totalUnitsInCart = cartLines.sumOf { it.second }

    val visibleProducts = remember(state.products, selectedCategory, searchQuery, sortByPrice) {
        val filtered = state.products.filter { p ->
            val matchCat = selectedCategory == "Todas" || p.category == selectedCategory
            val matchQuery = searchQuery.isBlank() ||
                p.name.contains(searchQuery, ignoreCase = true) ||
                p.category.contains(searchQuery, ignoreCase = true)
            matchCat && matchQuery
        }
        if (sortByPrice) filtered.sortedBy { it.salePrice }
        else filtered.sortedBy { it.name.lowercase() }
    }
    val categories = listOf("Todas") + state.categoryNames

    if (showDiscountDialog) {
        var discountInput by remember {
            mutableStateOf(if (cartDiscount > 0) FormatUtils.quantity(cartDiscount) else "")
        }
        var noteInput by remember { mutableStateOf(cartNote) }
        AlertDialog(
            onDismissRequest = { showDiscountDialog = false },
            title = { Text(if (isAdmin) "Descuento y nota del ticket" else "Nota del ticket") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isAdmin) {
                        OutlinedTextField(
                            value = discountInput,
                            onValueChange = { discountInput = it },
                            label = { Text("Descuento ($sym)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Cliente o nota (opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isAdmin) {
                            val parsed = FormatUtils.parseDecimalInput(discountInput) ?: 0.0
                            onSetDiscount(parsed)
                        }
                        onSetNote(noteInput)
                        showDiscountDialog = false
                    }
                ) { Text("Aplicar") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscountDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("¿Cerrar sesión?") },
            text = {
                Text("Hay productos en el ticket actual. Si sales ahora, el ticket pendiente se cancelará sin descontar inventario.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.merma, contentColor = Color.White)
                ) { Text("Salir") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showAccountDetailDialog && activeAccount != null) {
        PosAccountDetailsDialog(
            account = activeAccount,
            productsById = productsById,
            currencySymbol = sym,
            isAdmin = isAdmin,
            isRegisterOpen = isRegisterOpen,
            onDeleteAccount = {
                onDeletePosAccount(activeAccount.id)
                showAccountDetailDialog = false
                showMobileTicketSheet = false
            },
            onCheckoutAccount = {
                showAccountDetailDialog = false
                showMobileTicketSheet = false
                onCheckout()
            },
            onDismiss = { showAccountDetailDialog = false }
        )
    }

    if (showCancelSaleDialog) {
        val targetAcc = activeAccount
        AlertDialog(
            onDismissRequest = { showCancelSaleDialog = false },
            title = {
                Text(
                    if (targetAcc != null) "¿Eliminar / cancelar ${targetAcc.name}?"
                    else "¿Cancelar venta actual?"
                )
            },
            text = {
                Text(
                    if (targetAcc != null) {
                        "Se eliminará la cuenta de ${targetAcc.name} (${cartLines.size} producto(s), ${FormatUtils.currency(finalTotal, sym)}) sin descontar existencias del inventario."
                    } else {
                        "Se vaciará el ticket con ${cartLines.size} producto(s) (${FormatUtils.currency(finalTotal, sym)}) sin descontar existencias del inventario."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (targetAcc != null) onDeletePosAccount(targetAcc.id) else onClearCart()
                        showCancelSaleDialog = false
                        showMobileTicketSheet = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.merma,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_cancel_sale_button")
                ) {
                    Text(if (targetAcc != null) "Eliminar cuenta" else "Cancelar venta")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelSaleDialog = false }) {
                    Text("Seguir vendiendo")
                }
            }
        )
    }

    if (showOpenRegisterDialog) {
        var openingInput by remember { mutableStateOf("") }
        var noteInput by remember { mutableStateOf("") }
        val nowFormatted = remember {
            java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.US).format(java.util.Date())
        }
        AlertDialog(
            onDismissRequest = { showOpenRegisterDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = ext.positive)
                    Text("Abrir Caja")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Responsable: $activeUserName\nFecha y hora: $nowFormatted",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                    Text(
                        text = "Al abrir la caja quedará registrada la hora de inicio para el control del administrador y podrás comenzar a cobrar ventas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = openingInput,
                        onValueChange = { openingInput = it },
                        label = { Text("Fondo inicial en caja ($sym)") },
                        placeholder = { Text("0.00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_register_cash_input")
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Observación (opcional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_register_note_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val openingCash = (FormatUtils.parseDecimalInput(openingInput) ?: 0.0).coerceAtLeast(0.0)
                        onOpenCashRegister(openingCash, noteInput)
                        showOpenRegisterDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.positive, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_open_register_button")
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Abrir Caja", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showOpenRegisterDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showMobileTicketSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMobileTicketSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            TicketPanelContent(
                cartLines = cartLines,
                rawSubtotal = rawSubtotal,
                discount = safeDiscount,
                total = finalTotal,
                estimatedProfit = estimatedProfit,
                currencySymbol = sym,
                note = cartNote,
                compact = false,
                isAdmin = isAdmin,
                isRegisterOpen = isRegisterOpen,
                paymentMethod = paymentMethod,
                splitCashInput = splitCashInput,
                splitTransferInput = splitTransferInput,
                cashTenderedInput = cashTenderedInput,
                onSelectPaymentMethod = onSelectPaymentMethod,
                onSplitCashChanged = onSplitCashChanged,
                onSplitTransferChanged = onSplitTransferChanged,
                onCashTenderedChanged = onCashTenderedChanged,
                onAdjustQty = onAdjustCartQty,
                onRemove = onRemoveFromCart,
                onOpenDiscount = { showDiscountDialog = true },
                onRequestCancel = { showCancelSaleDialog = true },
                onOpenCashRegister = {
                    showMobileTicketSheet = false
                    showOpenRegisterDialog = true
                },
                onCheckout = {
                    onCheckout()
                    showMobileTicketSheet = false
                },
                activeAccount = activeAccount,
                accountsStrip = if (multiAccountEnabled) {
                    {
                        PosAccountsStrip(
                            storeModeEnabled = storeModeEnabled,
                            restaurantModeEnabled = restaurantModeEnabled,
                            accounts = posAccounts,
                            activeAccountId = activePosAccountId,
                            productsById = productsById,
                            currencySymbol = sym,
                            compact = true,
                            onSelectAccount = onSelectPosAccount,
                            onCreateAccount = onCreatePosAccount
                        )
                    }
                } else null,
                onConsultAccount = if (activeAccount != null) { { showAccountDetailDialog = true } } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isTerminalWide = maxWidth >= 640.dp || maxWidth > maxHeight
        val isShortHeight = maxHeight < 480.dp

        if (isTerminalWide) {
            val ticketWidth = when {
                maxWidth < 720.dp -> 244.dp
                maxWidth < 920.dp -> 278.dp
                else -> 312.dp
            }
            val categoryWidth = when {
                maxWidth < 720.dp -> 100.dp
                maxWidth < 920.dp -> 122.dp
                else -> 148.dp
            }
            val gridColumns = when {
                maxWidth >= 1040.dp -> 4
                maxWidth >= 760.dp -> 3
                else -> 2
            }

            // 3-pane Touch POS layout occupying full width on landscape phones, tablets and laptops
            Row(modifier = Modifier.fillMaxSize()) {
                // LEFT PANE: Active Ticket / Cart
                TicketPanelContent(
                    cartLines = cartLines,
                    rawSubtotal = rawSubtotal,
                    discount = safeDiscount,
                    total = finalTotal,
                    estimatedProfit = estimatedProfit,
                    currencySymbol = sym,
                    note = cartNote,
                    compact = isShortHeight,
                    isAdmin = isAdmin,
                    isRegisterOpen = isRegisterOpen,
                    paymentMethod = paymentMethod,
                    splitCashInput = splitCashInput,
                    splitTransferInput = splitTransferInput,
                    cashTenderedInput = cashTenderedInput,
                    onSelectPaymentMethod = onSelectPaymentMethod,
                    onSplitCashChanged = onSplitCashChanged,
                    onSplitTransferChanged = onSplitTransferChanged,
                    onCashTenderedChanged = onCashTenderedChanged,
                    onAdjustQty = onAdjustCartQty,
                    onRemove = onRemoveFromCart,
                    onOpenDiscount = { showDiscountDialog = true },
                    onRequestCancel = { showCancelSaleDialog = true },
                    onOpenCashRegister = { showOpenRegisterDialog = true },
                    onCheckout = onCheckout,
                    activeAccount = activeAccount,
                    accountsStrip = if (multiAccountEnabled) {
                        {
                            PosAccountsStrip(
                                storeModeEnabled = storeModeEnabled,
                                restaurantModeEnabled = restaurantModeEnabled,
                                accounts = posAccounts,
                                activeAccountId = activePosAccountId,
                                productsById = productsById,
                                currencySymbol = sym,
                                compact = isShortHeight,
                                onSelectAccount = onSelectPosAccount,
                                onCreateAccount = onCreatePosAccount
                            )
                        }
                    } else null,
                    onConsultAccount = if (activeAccount != null) { { showAccountDetailDialog = true } } else null,
                    modifier = Modifier
                        .width(ticketWidth)
                        .fillMaxHeight()
                        .background(ext.cardSurface)
                )
                VerticalDivider(color = ext.cardBorder)

                // MIDDLE PANE: Vertical Category Buttons + Cash Closure + Logout
                Column(
                    modifier = Modifier
                        .width(categoryWidth)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "CATEGORÍAS",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(categories) { cat ->
                            val selected = selectedCategory == cat
                            Surface(
                                onClick = { onCategorySelect(cat) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else ext.cardSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Text(
                                        text = cat,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        onClick = onOpenPrintMenu,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pos_print_menu_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Print,
                                contentDescription = "Imprimir",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Imprimir",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            if (isRegisterOpen) onOpenCashClosure() else showOpenRegisterDialog = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isRegisterOpen) MaterialTheme.colorScheme.primaryContainer else ext.positive,
                        border = BorderStroke(
                            1.dp,
                            if (isRegisterOpen) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else ext.positive
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag(if (isRegisterOpen) "pos_cash_closure_button" else "pos_open_register_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Icon(
                                if (isRegisterOpen) Icons.Rounded.AssignmentTurnedIn else Icons.Rounded.LockOpen,
                                contentDescription = if (isRegisterOpen) "Cerrar caja" else "Abrir Caja",
                                tint = if (isRegisterOpen) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isRegisterOpen) "Cerrar caja" else "Abrir Caja",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isRegisterOpen) MaterialTheme.colorScheme.primary else Color.White,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            if (cartLines.isNotEmpty()) showLogoutDialog = true else onLogout()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pos_logout_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Salir",
                                tint = ext.mutedText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Salir",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
                VerticalDivider(color = ext.cardBorder)

                // RIGHT PANE: Search + Tile Grid
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 10.dp, vertical = if (isShortHeight) 8.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosTopBar(
                        searchQuery = searchQuery,
                        sortByPrice = sortByPrice,
                        onSearchChange = onSearchChange,
                        onToggleSort = onToggleSort
                    )
                    if (!isRegisterOpen) {
                        ClosedRegisterBanner(
                            onOpenClick = { showOpenRegisterDialog = true }
                        )
                    }
                    PosProductGrid(
                        products = visibleProducts,
                        hasAnyProducts = state.products.isNotEmpty(),
                        cartQuantities = cartQuantities,
                        currencySymbol = sym,
                        columns = gridColumns,
                        compactTile = isShortHeight,
                        isAdmin = isAdmin,
                        onProductTap = { prod ->
                            if (isRegisterOpen) onProductTap(prod) else showOpenRegisterDialog = true
                        },
                        onAddNewProduct = onAddNewProduct,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            // PHONE COMPACT POS: Header + Search + Horizontal Category Chips + 2-col Tile Grid + Bottom Ticket Bar
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.cardSurface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                            Text(
                                text = "Caja · ${state.settings.businessName}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(if (isAdmin) "Admin: $activeUserName" else "Dependiente: $activeUserName")
                                    if (activeSession != null) {
                                        append(" · Abierta ")
                                        append(timeFmt.format(java.util.Date(activeSession.openedAt)))
                                    } else {
                                        append(" · Caja cerrada")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isRegisterOpen) ext.positive else ext.merma,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = onOpenPrintMenu,
                                modifier = Modifier.testTag("pos_print_menu_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Print,
                                    contentDescription = "Imprimir tickets y reportes",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Surface(
                                onClick = {
                                    if (isRegisterOpen) onOpenCashClosure() else showOpenRegisterDialog = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isRegisterOpen) MaterialTheme.colorScheme.primaryContainer else ext.positive,
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(vertical = 5.dp)
                                    .testTag(if (isRegisterOpen) "pos_cash_closure_button" else "pos_open_register_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        if (isRegisterOpen) Icons.Rounded.AssignmentTurnedIn else Icons.Rounded.LockOpen,
                                        contentDescription = if (isRegisterOpen) "Cerrar caja" else "Abrir Caja",
                                        tint = if (isRegisterOpen) MaterialTheme.colorScheme.primary else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isRegisterOpen) "Cerrar caja" else "Abrir Caja",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isRegisterOpen) MaterialTheme.colorScheme.primary else Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    if (cartLines.isNotEmpty()) showLogoutDialog = true else onLogout()
                                },
                                modifier = Modifier.testTag("pos_logout_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = "Cambiar usuario / Salir",
                                    tint = ext.mutedText
                                )
                            }
                        }
                    }

                    PosTopBar(
                        searchQuery = searchQuery,
                        sortByPrice = sortByPrice,
                        onSearchChange = onSearchChange,
                        onToggleSort = onToggleSort
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            val selected = selectedCategory == cat
                            FilterChip(
                                selected = selected,
                                onClick = { onCategorySelect(cat) },
                                label = { Text(cat) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
                if (multiAccountEnabled) {
                    PosAccountsStrip(
                        storeModeEnabled = storeModeEnabled,
                        restaurantModeEnabled = restaurantModeEnabled,
                        accounts = posAccounts,
                        activeAccountId = activePosAccountId,
                        productsById = productsById,
                        currencySymbol = sym,
                        compact = true,
                        onSelectAccount = onSelectPosAccount,
                        onCreateAccount = onCreatePosAccount
                    )
                } else {
                    HorizontalDivider(color = ext.cardBorder)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isRegisterOpen) {
                        ClosedRegisterBanner(
                            onOpenClick = { showOpenRegisterDialog = true }
                        )
                    }
                    PosProductGrid(
                        products = visibleProducts,
                        hasAnyProducts = state.products.isNotEmpty(),
                        cartQuantities = cartQuantities,
                        currencySymbol = sym,
                        columns = 2,
                        compactTile = false,
                        isAdmin = isAdmin,
                        onProductTap = { prod ->
                            if (isRegisterOpen) onProductTap(prod) else showOpenRegisterDialog = true
                        },
                        onAddNewProduct = onAddNewProduct,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }

                // Persistent Sticky Bottom Ticket Bar
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { showMobileTicketSheet = true },
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pos_open_ticket_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ReceiptLong,
                                    contentDescription = "Ver ticket",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = buildString {
                                            if (activeAccount != null) {
                                                append(activeAccount.name)
                                                append(" · ")
                                            }
                                            if (cartLines.isEmpty()) append("Vacío")
                                            else append("${cartLines.size} prod. (${FormatUtils.quantity(totalUnitsInCart)} u.)")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.86f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = FormatUtils.currency(finalTotal, sym),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (cartLines.isNotEmpty()) {
                            Surface(
                                onClick = { showCancelSaleDialog = true },
                                color = ext.merma.copy(alpha = 0.92f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .size(50.dp)
                                    .testTag("pos_cancel_sale_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Cancelar venta",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                        if (isRegisterOpen) {
                            Button(
                                onClick = { showMobileTicketSheet = true },
                                enabled = cartLines.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = MaterialTheme.colorScheme.primary,
                                    disabledContainerColor = Color.White.copy(alpha = 0.25f),
                                    disabledContentColor = Color.White.copy(alpha = 0.7f)
                                ),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("pos_checkout_button")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Cobrar", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        } else {
                            Button(
                                onClick = { showOpenRegisterDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ext.positive,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("pos_checkout_open_register_button")
                            ) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Abrir Caja", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClosedRegisterBanner(
    onOpenClick: () -> Unit
) {
    val ext = MercaditoTokens.colors
    Surface(
        onClick = onOpenClick,
        shape = RoundedCornerShape(12.dp),
        color = ext.mermaContainer,
        border = BorderStroke(1.dp, ext.merma.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("closed_register_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = ext.merma,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Caja cerrada",
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.onMermaContainer,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "Pulsa \"Abrir Caja\" para registrar el inicio y volver a vender.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.onMermaContainer.copy(alpha = 0.85f),
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun PosTopBar(
    searchQuery: String,
    sortByPrice: Boolean,
    onSearchChange: (String) -> Unit,
    onToggleSort: () -> Unit
) {
    val ext = MercaditoTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Buscar producto...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Limpiar")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedContainerColor = ext.cardSurface,
                unfocusedBorderColor = ext.cardBorder
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("pos_search_input")
        )
        Surface(
            onClick = onToggleSort,
            shape = RoundedCornerShape(12.dp),
            color = if (sortByPrice) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, ext.cardBorder),
            modifier = Modifier
                .height(54.dp)
                .testTag("pos_sort_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    Icons.Rounded.SortByAlpha,
                    contentDescription = "Ordenar productos",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (sortByPrice) "Precio" else "A-Z",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PosProductGrid(
    products: List<ProductEntity>,
    hasAnyProducts: Boolean,
    cartQuantities: Map<Long, Double>,
    currencySymbol: String,
    columns: Int,
    compactTile: Boolean,
    isAdmin: Boolean,
    onProductTap: (ProductEntity) -> Unit,
    onAddNewProduct: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (products.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            EmptyMarketState(
                title = if (!hasAnyProducts) "Sin productos disponibles" else "Sin productos en esta vista",
                subtitle = if (!hasAnyProducts) {
                    if (isAdmin) "Una vez añadidos, aparecerán aquí como botones grandes para cobrar con un solo toque."
                    else "Pide al administrador que añada productos al inventario."
                } else {
                    "Prueba otra categoría o limpia la búsqueda."
                },
                actionLabel = if (!hasAnyProducts && isAdmin) "Añadir producto" else null,
                onAction = if (!hasAnyProducts && isAdmin) onAddNewProduct else null
            )
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
        modifier = modifier
    ) {
        items(products, key = { it.id }) { product ->
            PosProductTile(
                product = product,
                qtyInCart = cartQuantities[product.id] ?: 0.0,
                currencySymbol = currencySymbol,
                compact = compactTile,
                onClick = { onProductTap(product) }
            )
        }
    }
}

@Composable
private fun PosProductTile(
    product: ProductEntity,
    qtyInCart: Double,
    currencySymbol: String,
    compact: Boolean,
    onClick: () -> Unit
) {
    val ext = MercaditoTokens.colors
    val visual = categoryVisual(product.category)
    val inCart = qtyInCart > 0.0
    val outOfStock = product.isOutOfStock

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = ext.cardSurface,
        border = BorderStroke(
            width = if (inCart) 2.5.dp else 1.dp,
            color = when {
                inCart -> MaterialTheme.colorScheme.primary
                outOfStock -> ext.merma.copy(alpha = 0.45f)
                else -> ext.cardBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 128.dp else 152.dp)
            .testTag("pos_tile_${product.id}")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top area: real product photo edge-to-edge (with subtle scrim) or category gradient,
            // preserving the exact same title, cart badge, and stock pill layout.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val gradientBackground: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = if (outOfStock) {
                                        listOf(Color(0xFF8C97A6), Color(0xFF647182))
                                    } else {
                                        listOf(visual.tint, visual.tint.copy(alpha = 0.82f))
                                    }
                                )
                            )
                    ) {
                        Icon(
                            imageVector = visual.icon,
                            contentDescription = product.category,
                            tint = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier
                                .size(if (compact) 36.dp else 44.dp)
                                .align(Alignment.BottomEnd)
                                .padding(end = 10.dp, bottom = 8.dp)
                        )
                    }
                }

                if (product.imageFileName.isNotBlank()) {
                    com.example.ui.components.ProductPhotoOrFallback(
                        fileName = product.imageFileName,
                        imageUpdatedAt = product.imageUpdatedAt,
                        contentDescription = product.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        fallback = gradientBackground
                    )
                    // Subtle top/bottom scrim so white title and stock pill remain crisp over any photo
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.56f),
                                        Color.Black.copy(alpha = 0.10f),
                                        Color.Black.copy(alpha = 0.54f)
                                    )
                                )
                            )
                    )
                } else {
                    gradientBackground()
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(end = if (inCart) 30.dp else 0.dp)
                    )
                    if (inCart) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = FormatUtils.quantity(qtyInCart),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    // Stock badge in its own clean pill so it never collides with the price
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    outOfStock -> ext.merma.copy(alpha = 0.88f)
                                    product.isLowStock -> ext.warning.copy(alpha = 0.90f)
                                    product.imageFileName.isNotBlank() -> Color.Black.copy(alpha = 0.58f)
                                    else -> Color.Black.copy(alpha = 0.26f)
                                }
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (outOfStock) "Agotado"
                            else "${FormatUtils.quantity(product.stock)} ${product.unit}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            // Full-width crisp white price footer (same style for photo & non-photo tiles)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.cardSurface)
                    .padding(horizontal = 10.dp, vertical = if (compact) 6.dp else 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = FormatUtils.currency(product.salePrice, currencySymbol),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TicketPanelContent(
    cartLines: List<Pair<ProductEntity, Double>>,
    rawSubtotal: Double,
    discount: Double,
    total: Double,
    estimatedProfit: Double,
    currencySymbol: String,
    note: String,
    compact: Boolean,
    isAdmin: Boolean,
    isRegisterOpen: Boolean,
    paymentMethod: com.example.data.PaymentMethod,
    splitCashInput: String,
    splitTransferInput: String,
    cashTenderedInput: String,
    onSelectPaymentMethod: (com.example.data.PaymentMethod) -> Unit,
    onSplitCashChanged: (String) -> Unit,
    onSplitTransferChanged: (String) -> Unit,
    onCashTenderedChanged: (String) -> Unit,
    onAdjustQty: (ProductEntity, Double) -> Unit,
    onRemove: (Long) -> Unit,
    onOpenDiscount: () -> Unit,
    onRequestCancel: () -> Unit,
    onOpenCashRegister: () -> Unit,
    onCheckout: () -> Unit,
    activeAccount: PosAccount? = null,
    accountsStrip: (@Composable () -> Unit)? = null,
    onConsultAccount: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = MercaditoTokens.colors
    Column(modifier = modifier) {
        // Navy POS ticket header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primary)
                .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Column {
                    Text(
                        text = activeAccount?.name ?: "Ticket actual",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (note.isNotBlank()) {
                        Text(
                            text = note,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (activeAccount != null) {
                        Text(
                            text = activeAccount.kind.singularLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (activeAccount != null && onConsultAccount != null) {
                    IconButton(
                        onClick = onConsultAccount,
                        modifier = Modifier.testTag("pos_consult_account_button")
                    ) {
                        Icon(
                            Icons.Rounded.Visibility,
                            contentDescription = "Consultar cuenta",
                            tint = Color.White
                        )
                    }
                }
                if (cartLines.isNotEmpty() || activeAccount != null) {
                    IconButton(onClick = onRequestCancel) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = if (activeAccount != null) "Eliminar cuenta" else "Cancelar venta",
                            tint = Color.White
                        )
                    }
                }
            }
        }
        accountsStrip?.invoke()

        // Scrollable ticket body: keeps items, payment selector, discount/note, and cancel always accessible
        // even on short landscape phone screens while pinning TOTAL + COBRAR VENTA at the bottom.
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = if (compact) 4.dp else 6.dp)
        ) {
            if (cartLines.isEmpty()) {
                item(key = "empty_ticket") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (compact) 12.dp else 20.dp,
                                vertical = if (compact) 12.dp else 28.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.PointOfSale,
                            contentDescription = null,
                            tint = ext.mutedText.copy(alpha = 0.5f),
                            modifier = Modifier.size(if (compact) 28.dp else 44.dp)
                        )
                        Text(
                            text = "Sin artículos todavía",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        if (!compact) {
                            Text(
                                text = "Toca cualquier producto para añadirlo al ticket.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(cartLines, key = { it.first.id }) { (product, qty) ->
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${FormatUtils.quantity(qty)} × ${FormatUtils.currency(product.salePrice, currencySymbol)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = FormatUtils.currency(product.salePrice * qty, currencySymbol),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onAdjustQty(product, -1.0) }) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Restar 1", modifier = Modifier.size(18.dp))
                                }
                                Text(
                                    text = FormatUtils.quantity(qty),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(onClick = { onAdjustQty(product, 1.0) }) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Sumar 1", modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = { onRemove(product.id) }) {
                                Icon(
                                    Icons.Rounded.Clear,
                                    contentDescription = "Quitar artículo",
                                    tint = ext.merma,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = ext.cardBorder)
                    }
                }
            }

            if (compact) {
                if (isRegisterOpen) {
                    item(key = "compact_payment_controls") {
                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                            com.example.ui.components.PaymentControlsPanel(
                                total = total,
                                currencySymbol = currencySymbol,
                                paymentMethod = paymentMethod,
                                splitCashInput = splitCashInput,
                                splitTransferInput = splitTransferInput,
                                onSelectMethod = onSelectPaymentMethod,
                                onCashSplitChanged = onSplitCashChanged,
                                onTransferSplitChanged = onSplitTransferChanged
                            )
                        }
                    }
                }
                item(key = "compact_discount_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onOpenDiscount,
                            shape = RoundedCornerShape(10.dp),
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    if (isAdmin) Icons.Rounded.Percent else Icons.Rounded.EditNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = when {
                                        !isAdmin -> if (note.isNotBlank()) "Editar nota" else "Nota"
                                        discount > 0 -> "-${FormatUtils.currency(discount, currencySymbol)}"
                                        else -> "Desc./Nota"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = FormatUtils.currency(rawSubtotal, currencySymbol),
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (cartLines.isNotEmpty()) {
                    item(key = "compact_cancel_row") {
                        OutlinedButton(
                            onClick = onRequestCancel,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ext.merma.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.merma),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .height(48.dp)
                                .testTag("ticket_cancel_sale_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cancelar venta", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Fixed bottom summary: always shows full TOTAL and COBRAR VENTA on landscape and portrait
        HorizontalDivider(color = ext.cardBorder)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 10.dp, vertical = if (compact) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
        ) {
            if (!compact) {
                if (isRegisterOpen) {
                    com.example.ui.components.PaymentControlsPanel(
                        total = total,
                        currencySymbol = currencySymbol,
                        paymentMethod = paymentMethod,
                        splitCashInput = splitCashInput,
                        splitTransferInput = splitTransferInput,
                        onSelectMethod = onSelectPaymentMethod,
                        onCashSplitChanged = onSplitCashChanged,
                        onTransferSplitChanged = onSplitTransferChanged
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onOpenDiscount,
                        shape = RoundedCornerShape(10.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                if (isAdmin) Icons.Rounded.Percent else Icons.Rounded.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    !isAdmin -> if (note.isNotBlank()) "Editar nota" else "Nota"
                                    discount > 0 -> "-${FormatUtils.currency(discount, currencySymbol)}"
                                    else -> "Desc./Nota"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = FormatUtils.currency(rawSubtotal, currencySymbol),
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.mutedText,
                        maxLines = 1
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text("TOTAL", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                    if (isAdmin && cartLines.isNotEmpty() && !compact) {
                        Text(
                            text = "Ganancia: ${FormatUtils.currency(estimatedProfit, currencySymbol)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.positive,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = FormatUtils.currency(total, currencySymbol),
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isRegisterOpen) {
                Button(
                    onClick = onCheckout,
                    enabled = cartLines.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ticket_checkout_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("COBRAR VENTA", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Button(
                    onClick = onOpenCashRegister,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.positive,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ticket_open_register_button")
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ABRIR CAJA", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (!compact && cartLines.isNotEmpty()) {
                OutlinedButton(
                    onClick = onRequestCancel,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ext.merma.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.merma),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ticket_cancel_sale_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cancelar venta", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}
