package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BackupManager
import com.example.data.BackupPayload
import com.example.data.BusinessSettings
import com.example.data.CashClosureCodec
import com.example.data.CashClosureEntity
import com.example.data.CashClosurePreview
import com.example.data.CashRegisterSessionEntity
import com.example.data.CategoryEntity
import com.example.data.ClosureCategoryLine
import com.example.data.ClosureProductLine
import com.example.data.LicensePlan
import com.example.data.MarketCatalog
import com.example.data.MarketRepository
import com.example.data.MercaditoDatabase
import com.example.data.MovementEntity
import com.example.data.MovementType
import com.example.data.OperationResult
import com.example.data.PaymentMethod
import com.example.data.PosAccount
import com.example.data.PosAccountKind
import com.example.data.PosAccountsManager
import com.example.data.ProductEntity
import com.example.data.SettingsRepository
import com.example.data.ThemeMode
import com.example.data.UnitEntity
import com.example.data.UserEntity
import com.example.data.UserRole
import com.example.pdf.PdfReportGenerator
import com.example.printing.PairedBluetoothPrinter
import com.example.printing.PrintResult
import com.example.printing.PrinterConfig
import com.example.printing.PrinterPreferences
import com.example.printing.SaleTicketData
import com.example.printing.SaleTicketItem
import com.example.printing.TicketFormatter
import com.example.printing.TicketPrinterManager
import com.example.sync.DirectLinkUiState
import com.example.sync.DiscoveredPeer
import com.example.sync.LocalWifiSyncManager
import com.example.sync.SyncUiState
import com.example.sync.WifiDirectAndHotspotManager
import com.example.util.FormatUtils
import com.example.web.LocalWebApiHandler
import com.example.web.LocalWebServerManager
import com.example.web.WebServerUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DailySummary(
    val dateKey: String = MarketRepository.todayDateKey(),
    val salesRevenue: Double = 0.0,
    val costOfGoodsSold: Double = 0.0,
    val grossProfit: Double = 0.0,
    val shrinkageCost: Double = 0.0,
    val shrinkageUnits: Double = 0.0,
    val netProfit: Double = 0.0,
    val restockCost: Double = 0.0,
    val saleCount: Int = 0,
    val shrinkageCount: Int = 0,
    val movementCount: Int = 0,
    val cashSales: Double = 0.0,
    val transferSales: Double = 0.0
) {
    val profitMarginPercent: Double
        get() = if (salesRevenue > 0.0) (netProfit / salesRevenue) * 100.0 else 0.0
}

data class DailyTrendPoint(
    val dateKey: String,
    val label: String,
    val sales: Double,
    val netProfit: Double,
    val shrinkage: Double
)

data class ReasonBreakdown(
    val reason: String,
    val cost: Double,
    val quantity: Double,
    val count: Int,
    val share: Float
)

data class TopProductSale(
    val productName: String,
    val unit: String,
    val quantity: Double,
    val revenue: Double,
    val profit: Double
)

data class BusinessOverview(
    val productCount: Int = 0,
    val totalUnits: Double = 0.0,
    val inventoryCostValue: Double = 0.0,
    val inventorySaleValue: Double = 0.0,
    val potentialProfit: Double = 0.0,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0,
    val lifetimeSales: Double = 0.0,
    val lifetimeShrinkage: Double = 0.0,
    val lifetimeNetProfit: Double = 0.0,
    val totalMovementCount: Int = 0
)

data class MercaditoUiState(
    val settings: BusinessSettings = BusinessSettings(),
    val categories: List<CategoryEntity> = emptyList(),
    val units: List<UnitEntity> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val lowStockProducts: List<ProductEntity> = emptyList(),
    val todayKey: String = MarketRepository.todayDateKey(),
    val selectedDateKey: String = MarketRepository.todayDateKey(),
    val todaySummary: DailySummary = DailySummary(),
    val todayMovements: List<MovementEntity> = emptyList(),
    val selectedDaySummary: DailySummary = DailySummary(),
    val selectedDayMovements: List<MovementEntity> = emptyList(),
    val selectedDayShrinkageByReason: List<ReasonBreakdown> = emptyList(),
    val selectedDayTopProducts: List<TopProductSale> = emptyList(),
    val weeklyTrend: List<DailyTrendPoint> = emptyList(),
    val overview: BusinessOverview = BusinessOverview(),
    val searchQuery: String = "",
    val selectedCategory: String = "Todas",
    val onlyLowStock: Boolean = false,
    val reportMovementFilter: MovementType? = null,
    val reportSearchQuery: String = "",
    val users: List<UserEntity> = emptyList(),
    val usersLoaded: Boolean = false,
    val currentUser: UserEntity? = null,
    val cashClosures: List<CashClosureEntity> = emptyList(),
    val selectedDayClosures: List<CashClosureEntity> = emptyList(),
    val cashRegisterSessions: List<CashRegisterSessionEntity> = emptyList(),
    val selectedDaySessions: List<CashRegisterSessionEntity> = emptyList(),
    val activeCashSession: CashRegisterSessionEntity? = null
) {
    val isAdmin: Boolean get() = currentUser?.role == UserRole.ADMIN
    val isCashRegisterOpen: Boolean get() = activeCashSession != null
    val hasAdminUser: Boolean get() = users.any { it.role == UserRole.ADMIN && it.isActive }
    val categoryNames: List<String>
        get() = if (categories.isNotEmpty()) categories.map { it.name } else MarketCatalog.categories
    val unitNames: List<String>
        get() = if (units.isNotEmpty()) units.map { it.name } else MarketCatalog.units

    val filteredProducts: List<ProductEntity>
        get() = products.filter { product ->
            val matchesQuery = searchQuery.isBlank() ||
                product.name.contains(searchQuery, ignoreCase = true) ||
                product.category.contains(searchQuery, ignoreCase = true)
            val matchesCategory = selectedCategory == "Todas" || product.category == selectedCategory
            val matchesLowStock = !onlyLowStock || product.isLowStock
            matchesQuery && matchesCategory && matchesLowStock
        }

    val filteredReportMovements: List<MovementEntity>
        get() = selectedDayMovements.filter { movement ->
            val matchesType = reportMovementFilter == null || movement.type == reportMovementFilter
            val matchesQuery = reportSearchQuery.isBlank() ||
                movement.productName.contains(reportSearchQuery, ignoreCase = true) ||
                movement.reason.contains(reportSearchQuery, ignoreCase = true) ||
                movement.category.contains(reportSearchQuery, ignoreCase = true) ||
                movement.type.label.contains(reportSearchQuery, ignoreCase = true)
            matchesType && matchesQuery
        }
}

sealed interface UiEvent {
    data class Snackbar(val message: String, val isError: Boolean = false) : UiEvent
    data class SharePdf(val file: File, val title: String) : UiEvent
    data class ShareBackup(val file: File, val title: String) : UiEvent
    data class SaveBackupReady(val json: String, val suggestedFileName: String) : UiEvent
    data class RestorePreviewReady(val payload: BackupPayload) : UiEvent
}

class MercaditoViewModel(application: Application) : AndroidViewModel(application) {
    private val database = MercaditoDatabase.getInstance(application)
    private val repository = MarketRepository(database)
    private val settingsRepository = SettingsRepository(application)
    private val printerPreferences = PrinterPreferences(application)

    private val syncManager = LocalWifiSyncManager(
        context = application,
        businessNameProvider = { settingsRepository.settings.value.businessName },
        snapshotBuilder = {
            val currentSettings = settingsRepository.settings.value
            val payload = repository.buildBackupPayload(
                settings = currentSettings,
                context = getApplication(),
                includePhotos = true
            )
            BackupManager.exportToJson(payload) to currentSettings.businessUpdatedAt
        },
        snapshotApplier = { payloadJson, remoteBusinessUpdatedAt ->
            val parsed = BackupManager.parseFromJson(payloadJson).getOrNull()
                ?: return@LocalWifiSyncManager false
            repository.mergeSyncPayload(
                payload = parsed,
                settingsRepository = settingsRepository,
                remoteBusinessUpdatedAt = remoteBusinessUpdatedAt,
                context = getApplication()
            )
        },
        onEventMessage = { message, isError ->
            emitSnackbar(message, isError)
        }
    )
    val syncState: StateFlow<SyncUiState> = syncManager.state

    private val directSyncManager = WifiDirectAndHotspotManager(
        context = application,
        onDirectLinkReady = { hostOrLocalIp, isHost ->
            if (syncManager.state.value.enabled) {
                syncManager.onDirectLinkEstablished(hostOrLocalIp, isHost)
            }
        },
        onHotspotStopped = {
            syncManager.stopDirectLinkSync()
            syncManager.refreshLocalIp()
        },
        onEventMessage = { message, isError ->
            emitSnackbar(message, isError)
        }
    )
    val directSyncState: StateFlow<DirectLinkUiState> = directSyncManager.state

    private var webServerManagerRef: LocalWebServerManager? = null
    private val posAccountsManager = PosAccountsManager(application) {
        webServerManagerRef?.bumpDataVersion()
    }
    val posAccounts: StateFlow<List<PosAccount>> = posAccountsManager.accounts
    private val _activePosAccountId = MutableStateFlow<String?>(null)
    val activePosAccountId: StateFlow<String?> = _activePosAccountId.asStateFlow()

    private val webApiHandler: LocalWebApiHandler = LocalWebApiHandler(
        context = application,
        repository = repository,
        settingsRepository = settingsRepository,
        posAccountsManager = posAccountsManager,
        onDataMutated = { notifyWifiPeers ->
            webServerManagerRef?.bumpDataVersion()
            if (notifyWifiPeers) syncManager.notifyLocalDataChanged()
        }
    )
    private val webServerManager: LocalWebServerManager = LocalWebServerManager(
        context = application,
        apiHandler = webApiHandler,
        onEventMessage = { message, isError ->
            emitSnackbar(message, isError)
        }
    ).also { webServerManagerRef = it }
    val webServerState: StateFlow<WebServerUiState> = webServerManager.state

    private val _selectedDateKey = MutableStateFlow(MarketRepository.todayDateKey())
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow("Todas")
    private val _onlyLowStock = MutableStateFlow(false)
    private val _reportMovementFilter = MutableStateFlow<MovementType?>(null)
    private val _reportSearchQuery = MutableStateFlow("")

    private val _cartQuantities = MutableStateFlow<Map<Long, Double>>(emptyMap())
    private val _cartDiscount = MutableStateFlow(0.0)
    private val _cartNote = MutableStateFlow("")
    private val _posPendingMultiplier = MutableStateFlow(1.0)
    private val _posCategory = MutableStateFlow("Todas")
    private val _posSearch = MutableStateFlow("")
    private val _posSortByPrice = MutableStateFlow(false)

    val cartQuantities: StateFlow<Map<Long, Double>> = _cartQuantities.asStateFlow()
    val cartDiscount: StateFlow<Double> = _cartDiscount.asStateFlow()
    val cartNote: StateFlow<String> = _cartNote.asStateFlow()
    val posPendingMultiplier: StateFlow<Double> = _posPendingMultiplier.asStateFlow()
    val posCategory: StateFlow<String> = _posCategory.asStateFlow()
    val posSearch: StateFlow<String> = _posSearch.asStateFlow()
    val posSortByPrice: StateFlow<Boolean> = _posSortByPrice.asStateFlow()

    // Payment method & split / tender / change state
    private val _paymentMethod = MutableStateFlow(PaymentMethod.CASH)
    private val _splitCashInput = MutableStateFlow("")
    private val _splitTransferInput = MutableStateFlow("")
    private val _cashTenderedInput = MutableStateFlow("")
    private val _lastSaleTicket = MutableStateFlow<SaleTicketData?>(null)

    val paymentMethod: StateFlow<PaymentMethod> = _paymentMethod.asStateFlow()
    val splitCashInput: StateFlow<String> = _splitCashInput.asStateFlow()
    val splitTransferInput: StateFlow<String> = _splitTransferInput.asStateFlow()
    val cashTenderedInput: StateFlow<String> = _cashTenderedInput.asStateFlow()
    val lastSaleTicket: StateFlow<SaleTicketData?> = _lastSaleTicket.asStateFlow()

    // Printer config state
    private val _printerConfig = MutableStateFlow(printerPreferences.load())
    private val _pairedPrinters = MutableStateFlow<List<PairedBluetoothPrinter>>(emptyList())

    val printerConfig: StateFlow<PrinterConfig> = _printerConfig.asStateFlow()
    val pairedPrinters: StateFlow<List<PairedBluetoothPrinter>> = _pairedPrinters.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _busyLabel = MutableStateFlow("Procesando...")
    val busyLabel: StateFlow<String> = _busyLabel.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val _currentUser = MutableStateFlow<UserEntity?>(null)
    private val _usersLoaded = MutableStateFlow(false)
    private val _usersSnapshot = MutableStateFlow<List<UserEntity>>(emptyList())
    private val _closuresSnapshot = MutableStateFlow<List<CashClosureEntity>>(emptyList())
    private val _unitsSnapshot = MutableStateFlow<List<UnitEntity>>(emptyList())
    private val _sessionsSnapshot = MutableStateFlow<List<CashRegisterSessionEntity>>(emptyList())
    private val _allMovementsSnapshot = MutableStateFlow<List<MovementEntity>>(emptyList())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureDefaultCategoriesIfEmpty()
            repository.ensureDefaultUnitsIfEmpty()
        }
        viewModelScope.launch {
            repository.users.collect { list ->
                _usersSnapshot.value = list
                _usersLoaded.value = true
                // Keep active session synced with DB edits/deactivations
                val active = _currentUser.value
                if (active != null) {
                    val refreshed = list.firstOrNull { it.id == active.id }
                    _currentUser.value = if (refreshed != null && refreshed.isActive) refreshed else null
                }
            }
        }
        viewModelScope.launch {
            repository.cashClosures.collect { list ->
                _closuresSnapshot.value = list
            }
        }
        viewModelScope.launch {
            repository.units.collect { list ->
                _unitsSnapshot.value = list
            }
        }
        viewModelScope.launch {
            repository.cashRegisterSessions.collect { list ->
                _sessionsSnapshot.value = list
            }
        }
        viewModelScope.launch {
            repository.allMovements.collect { list ->
                _allMovementsSnapshot.value = list
            }
        }
        // Broadcast local data changes in real time to paired WiFi LAN devices & local web clients
        viewModelScope.launch {
            repository.products.drop(1).collect {
                webServerManager.bumpDataVersion()
                syncManager.notifyLocalDataChanged()
            }
        }
        viewModelScope.launch {
            repository.categories.drop(1).collect {
                webServerManager.bumpDataVersion()
                syncManager.notifyLocalDataChanged()
            }
        }
        viewModelScope.launch {
            repository.units.drop(1).collect {
                webServerManager.bumpDataVersion()
                syncManager.notifyLocalDataChanged()
            }
        }
        viewModelScope.launch {
            repository.allMovements.drop(1).collect {
                webServerManager.bumpDataVersion()
                syncManager.notifyLocalDataChanged()
            }
        }
        viewModelScope.launch {
            repository.users.drop(1).collect {
                webServerManager.bumpDataVersion()
                syncManager.notifyLocalDataChanged()
            }
        }
        viewModelScope.launch {
            repository.cashClosures.drop(1).collect {
                webServerManager.bumpDataVersion()
                syncManager.notifyLocalDataChanged()
            }
        }
        viewModelScope.launch {
            repository.cashRegisterSessions.drop(1).collect {
                webServerManager.bumpDataVersion()
                syncManager.notifyLocalDataChanged()
            }
        }
        viewModelScope.launch {
            repository.tombstones.drop(1).collect {
                webServerManager.bumpDataVersion()
                syncManager.notifyLocalDataChanged()
            }
        }
        viewModelScope.launch {
            settingsRepository.settings.drop(1).collect {
                webServerManager.bumpDataVersion()
            }
        }
        // Keep active POS account state synced in real time with Web API changes/deletions
        viewModelScope.launch {
            posAccountsManager.accounts.collect { list ->
                val activeId = _activePosAccountId.value ?: return@collect
                val matched = list.firstOrNull { it.id == activeId }
                if (matched == null) {
                    _activePosAccountId.value = null
                    applyEmptyLocalCartFields()
                } else {
                    applyAccountToLocalCartFields(matched)
                }
            }
        }
    }

    override fun onCleared() {
        webServerManager.shutdown()
        directSyncManager.shutdown()
        syncManager.shutdown()
        super.onCleared()
    }

    private val authBundle = combine(
        _usersSnapshot,
        _usersLoaded,
        _currentUser,
        _closuresSnapshot,
        _sessionsSnapshot
    ) { users, loaded, currentUser, closures, sessions ->
        AuthBundle(users, loaded, currentUser, closures, sessions)
    }

    private val filterFlow = combine(
        _searchQuery,
        _selectedCategory,
        _onlyLowStock,
        _reportMovementFilter,
        _reportSearchQuery
    ) { query, category, lowStock, movementFilter, reportQuery ->
        FilterBundle(query, category, lowStock, movementFilter, reportQuery)
    }

    private val dataFlow = combine(
        settingsRepository.settings,
        repository.categories,
        repository.products,
        repository.allMovements,
        _selectedDateKey
    ) { settings, categories, products, movements, selectedDate ->
        DataBundle(settings, categories, products, movements, selectedDate)
    }

    val uiState: StateFlow<MercaditoUiState> = combine(
        dataFlow,
        filterFlow,
        authBundle,
        _unitsSnapshot
    ) { data, filters, auth, units ->
        val todayKey = MarketRepository.todayDateKey()
        val lowStockProducts = data.products.filter { it.isLowStock }.sortedBy { it.stock }

        val todayMovements = data.movements.filter { it.dateKey == todayKey }
        val todaySummary = buildDailySummary(todayKey, todayMovements)

        val selectedMovements = data.movements.filter { it.dateKey == data.selectedDate }
        val selectedSummary = buildDailySummary(data.selectedDate, selectedMovements)

        val shrinkageByReason = buildShrinkageByReason(selectedMovements)
        val topProducts = buildTopProducts(selectedMovements)

        val last7Keys = FormatUtils.lastNDates(data.selectedDate, 7)
        val weeklyTrend = last7Keys.map { key ->
            val dayMovs = data.movements.filter { it.dateKey == key }
            val s = buildDailySummary(key, dayMovs)
            DailyTrendPoint(
                dateKey = key,
                label = FormatUtils.dateKeyToShortDay(key),
                sales = s.salesRevenue,
                netProfit = s.netProfit,
                shrinkage = s.shrinkageCost
            )
        }

        val invCost = data.products.sumOf { it.stockCostValue }
        val invSale = data.products.sumOf { it.stockSaleValue }
        val lifetimeSales = data.movements.filter { it.type == MovementType.SALE }.sumOf { it.totalAmount }
        val lifetimeCogs = data.movements.filter { it.type == MovementType.SALE }.sumOf { it.quantity * it.unitCost }
        val lifetimeShrinkage = data.movements.filter { it.type == MovementType.SHRINKAGE }.sumOf { it.totalAmount }

        MercaditoUiState(
            settings = data.settings,
            categories = data.categories,
            units = units,
            products = data.products,
            lowStockProducts = lowStockProducts,
            todayKey = todayKey,
            selectedDateKey = data.selectedDate,
            todaySummary = todaySummary,
            todayMovements = todayMovements,
            selectedDaySummary = selectedSummary,
            selectedDayMovements = selectedMovements,
            selectedDayShrinkageByReason = shrinkageByReason,
            selectedDayTopProducts = topProducts,
            weeklyTrend = weeklyTrend,
            overview = BusinessOverview(
                productCount = data.products.size,
                totalUnits = data.products.sumOf { it.stock },
                inventoryCostValue = invCost,
                inventorySaleValue = invSale,
                potentialProfit = invSale - invCost,
                lowStockCount = lowStockProducts.size,
                outOfStockCount = data.products.count { it.isOutOfStock },
                lifetimeSales = lifetimeSales,
                lifetimeShrinkage = lifetimeShrinkage,
                lifetimeNetProfit = (lifetimeSales - lifetimeCogs) - lifetimeShrinkage,
                totalMovementCount = data.movements.size
            ),
            searchQuery = filters.query,
            selectedCategory = filters.category,
            onlyLowStock = filters.lowStock,
            reportMovementFilter = filters.movementFilter,
            reportSearchQuery = filters.reportQuery,
            users = auth.users,
            usersLoaded = auth.loaded,
            currentUser = auth.currentUser,
            cashClosures = auth.closures,
            selectedDayClosures = auth.closures.filter { it.dateKey == data.selectedDate },
            cashRegisterSessions = auth.sessions,
            selectedDaySessions = auth.sessions.filter { session ->
                session.dateKey == data.selectedDate ||
                    (session.closedAt != null && MarketRepository.todayDateKey(session.closedAt) == data.selectedDate)
            },
            activeCashSession = auth.sessions.firstOrNull { it.isOpen }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MercaditoUiState(settings = settingsRepository.settings.value)
    )

    fun setSearchQuery(value: String) {
        _searchQuery.value = value
    }

    fun setSelectedCategory(category: String) {
        _selectedCategory.value = category
    }

    fun toggleOnlyLowStock(enabled: Boolean? = null) {
        _onlyLowStock.value = enabled ?: !_onlyLowStock.value
    }

    fun setSelectedDateKey(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun shiftSelectedDate(daysDelta: Int) {
        _selectedDateKey.value = FormatUtils.shiftDateKey(_selectedDateKey.value, daysDelta)
    }

    fun setReportMovementFilter(type: MovementType?) {
        _reportMovementFilter.value = type
    }

    fun setReportSearchQuery(value: String) {
        _reportSearchQuery.value = value
    }

    private fun requireAdmin(): Boolean {
        return if (uiState.value.currentUser?.role == UserRole.ADMIN) {
            true
        } else {
            emitSnackbar("Acción reservada solo para el administrador.", isError = true)
            false
        }
    }

    fun updateSettings(settings: BusinessSettings) {
        if (!requireAdmin()) return
        settingsRepository.updateSettings(settings, bumpBusinessTimestamp = true)
        syncManager.refreshBusinessIdentity()
        syncManager.notifyLocalDataChanged()
        emitSnackbar("Datos del negocio actualizados.")
    }

    fun verifyAdminPassword(candidate: String): Boolean {
        return settingsRepository.verifyAdminPassword(candidate)
    }

    fun renewLicense(plan: LicensePlan) {
        settingsRepository.renewLicense(plan)
        emitSnackbar("Licencia renovada: ${plan.label}. Tus datos se conservaron intactos.")
    }

    fun renewLicenseWithMasterKey(masterPassword: String, plan: LicensePlan): Boolean {
        if (!settingsRepository.verifyAdminPassword(masterPassword)) {
            emitSnackbar("Contraseña maestra incorrecta. Solo el dueño de la app puede renovar la licencia.", isError = true)
            return false
        }
        settingsRepository.renewLicense(plan)
        emitSnackbar("Licencia renovada: ${plan.label}. Tus datos se conservaron intactos.")
        return true
    }

    fun renewLicenseAddDaysWithMasterKey(masterPassword: String, days: Int): Boolean {
        if (!settingsRepository.verifyAdminPassword(masterPassword)) {
            emitSnackbar("Contraseña maestra incorrecta. Solo el dueño de la app puede renovar la licencia.", isError = true)
            return false
        }
        if (!settingsRepository.renewLicenseAddDays(days)) {
            emitSnackbar("Introduce una cantidad válida de días (1 a 36500).", isError = true)
            return false
        }
        emitSnackbar("Licencia actualizada (+$days día(s)). Tus datos se conservaron intactos.")
        return true
    }

    fun updateDeveloperModesWithMasterKey(
        masterPassword: String,
        storeEnabled: Boolean,
        restaurantEnabled: Boolean
    ): Boolean {
        if (!settingsRepository.verifyAdminPassword(masterPassword)) {
            emitSnackbar("Contraseña maestra incorrecta. Solo el dueño de la app puede modificar estos ajustes.", isError = true)
            return false
        }
        settingsRepository.setDeveloperModes(storeEnabled, restaurantEnabled)
        // If active account belongs to a disabled mode, fall back cleanly to direct Ticket
        val activeId = _activePosAccountId.value
        if (activeId != null) {
            val active = posAccountsManager.getAccount(activeId)
            val stillAllowed = active != null && (
                (active.kind == PosAccountKind.CLIENT && storeEnabled) ||
                    (active.kind == PosAccountKind.TABLE && restaurantEnabled)
                )
            if (!stillAllowed) {
                _activePosAccountId.value = null
                applyEmptyLocalCartFields()
            }
        }
        val modeDesc = when {
            storeEnabled && restaurantEnabled -> "Modo Tienda + Modo Restaurante"
            storeEnabled -> "Modo Tienda"
            restaurantEnabled -> "Modo Restaurante"
            else -> "Modo Estándar"
        }
        emitSnackbar("Configuración de Desarrollador guardada: $modeDesc.")
        return true
    }

    fun selectPosAccount(accountId: String?) {
        if (accountId == null) {
            _activePosAccountId.value = null
            applyEmptyLocalCartFields()
            return
        }
        val acc = posAccountsManager.getAccount(accountId) ?: return
        _activePosAccountId.value = acc.id
        applyAccountToLocalCartFields(acc)
    }

    fun createPosAccount(kind: PosAccountKind, customName: String = "") {
        val created = posAccountsManager.createAccount(kind, customName)
        _activePosAccountId.value = created.id
        applyAccountToLocalCartFields(created)
        emitSnackbar("${created.name} abierto.")
    }

    fun deletePosAccount(accountId: String) {
        val target = posAccountsManager.getAccount(accountId) ?: return
        val removed = posAccountsManager.deleteAccount(accountId)
        if (removed) {
            if (_activePosAccountId.value == accountId) {
                _activePosAccountId.value = null
                applyEmptyLocalCartFields()
            }
            emitSnackbar("${target.name} eliminado.")
        }
    }

    private fun applyEmptyLocalCartFields() {
        _cartQuantities.value = emptyMap()
        _cartDiscount.value = 0.0
        _cartNote.value = ""
        _posPendingMultiplier.value = 1.0
        _paymentMethod.value = PaymentMethod.CASH
        _splitCashInput.value = ""
        _splitTransferInput.value = ""
        _cashTenderedInput.value = ""
    }

    private fun applyAccountToLocalCartFields(account: PosAccount) {
        _cartQuantities.value = account.items
        _cartDiscount.value = account.discount
        _cartNote.value = account.note
        _posPendingMultiplier.value = 1.0
        _paymentMethod.value = account.paymentMethod
        _splitCashInput.value = account.splitCashInput
        _splitTransferInput.value = account.splitTransferInput
        _cashTenderedInput.value = ""
    }

    private fun syncCurrentCartToActiveAccount() {
        val activeId = _activePosAccountId.value ?: return
        posAccountsManager.updateAccount(
            id = activeId,
            items = _cartQuantities.value,
            discount = _cartDiscount.value,
            note = _cartNote.value,
            paymentMethod = _paymentMethod.value,
            splitTransferInput = _splitTransferInput.value,
            splitCashInput = _splitCashInput.value
        )
    }

    fun heartbeatLicense(nowMillis: Long) {
        settingsRepository.recordLicenseHeartbeat(nowMillis)
    }

    fun setWifiSyncEnabled(enabled: Boolean) {
        if (!requireAdmin()) return
        syncManager.setEnabled(enabled)
    }

    fun startWifiScan() {
        if (!requireAdmin()) return
        syncManager.startSmartScan()
    }

    fun stopWifiScan() {
        syncManager.stopSmartScan()
    }

    fun requestPairWithPeer(peer: DiscoveredPeer) {
        if (!requireAdmin()) return
        syncManager.requestPair(peer)
    }

    fun connectWifiByIp(ip: String) {
        if (!requireAdmin()) return
        syncManager.connectByIp(ip)
    }

    fun respondToPairRequest(accept: Boolean) {
        syncManager.respondToPairRequest(accept)
    }

    fun unpairPeer(deviceId: String) {
        if (!requireAdmin()) return
        syncManager.unpairPeer(deviceId)
    }

    fun syncNow() {
        if (!requireAdmin()) return
        syncManager.syncNow()
    }

    fun startHotspotSync() {
        if (!requireAdmin()) return
        if (!syncManager.state.value.enabled) {
            syncManager.setEnabled(true)
        }
        directSyncManager.startLocalHotspot()
    }

    fun stopHotspotSync() {
        if (!requireAdmin()) return
        directSyncManager.stopLocalHotspot()
    }

    fun startWifiDirectDiscovery() {
        if (!requireAdmin()) return
        if (!syncManager.state.value.enabled) {
            syncManager.setEnabled(true)
        }
        directSyncManager.startP2pDiscovery()
    }

    fun stopWifiDirectDiscovery() {
        directSyncManager.stopP2pDiscovery()
    }

    fun createWifiDirectGroup() {
        if (!requireAdmin()) return
        if (!syncManager.state.value.enabled) {
            syncManager.setEnabled(true)
        }
        directSyncManager.createP2pGroup()
    }

    fun connectWifiDirectPeer(deviceAddress: String) {
        if (!requireAdmin()) return
        if (!syncManager.state.value.enabled) {
            syncManager.setEnabled(true)
        }
        directSyncManager.connectToP2pPeer(deviceAddress)
    }

    fun disconnectWifiDirect() {
        if (!requireAdmin()) return
        directSyncManager.disconnectP2p()
    }

    fun setWebServerEnabled(enabled: Boolean) {
        if (!requireAdmin()) return
        webServerManager.setEnabled(enabled)
    }

    fun refreshWebServerIp() {
        webServerManager.refreshLocalIp()
    }

    fun completeInitialSetupWithAdmin(
        settings: BusinessSettings,
        adminUsername: String,
        adminDisplayName: String,
        adminPassword: String,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.createUser(
                    username = adminUsername,
                    displayName = adminDisplayName,
                    rawPassword = adminPassword,
                    role = UserRole.ADMIN
                )
            }
            result.onSuccess { adminUser ->
                settingsRepository.completeInitialSetup(settings)
                _currentUser.value = adminUser
            }.onFailure { err ->
                onError(err.message ?: "No se pudo crear el perfil de administrador.")
            }
        }
    }

    fun createFirstAdmin(
        adminUsername: String,
        adminDisplayName: String,
        adminPassword: String,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.createUser(
                    username = adminUsername,
                    displayName = adminDisplayName,
                    rawPassword = adminPassword,
                    role = UserRole.ADMIN
                )
            }
            result.onSuccess { adminUser ->
                _currentUser.value = adminUser
                emitSnackbar("Administrador creado correctamente.")
            }.onFailure { err ->
                onError(err.message ?: "No se pudo crear el administrador.")
            }
        }
    }

    fun login(username: String, password: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.authenticate(username, password)
            }
            result.onSuccess { user ->
                clearCart()
                _currentUser.value = user
            }.onFailure { err ->
                onError(err.message ?: "Usuario o contraseña incorrectos.")
            }
        }
    }

    fun logout() {
        clearCart()
        _currentUser.value = null
    }

    fun createCashierUser(
        username: String,
        displayName: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        if (!requireAdmin()) {
            onResult(false, "Solo el administrador puede crear perfiles.")
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.createUser(username, displayName, password, UserRole.CASHIER)
            }
            result.onSuccess { user ->
                emitSnackbar("Dependiente \"${user.displayName}\" creado.")
                onResult(true, "")
            }.onFailure { err ->
                onResult(false, err.message ?: "No se pudo crear el perfil.")
            }
        }
    }

    fun updateUserProfile(
        user: UserEntity,
        displayName: String,
        newPassword: String?,
        isActive: Boolean,
        onResult: (Boolean, String) -> Unit
    ) {
        if (!requireAdmin()) {
            onResult(false, "Solo el administrador puede modificar perfiles.")
            return
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repository.updateUserProfile(user, displayName, newPassword, isActive)
            }
            when (res) {
                is OperationResult.Success -> {
                    emitSnackbar(res.message)
                    onResult(true, "")
                }
                is OperationResult.Error -> onResult(false, res.message)
            }
        }
    }

    fun deleteUser(user: UserEntity) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { repository.deleteUser(user) }
            handleResult(res)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        if (!requireAdmin()) return
        settingsRepository.updateThemeMode(mode)
    }

    fun setCurrency(currency: String) {
        if (!requireAdmin()) return
        settingsRepository.updateCurrency(currency)
        syncManager.notifyLocalDataChanged()
        emitSnackbar("Moneda cambiada a $currency.")
    }

    fun addCategory(name: String) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            handleResult(repository.addCategory(name))
        }
    }

    fun renameCategory(category: CategoryEntity, newName: String) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            val result = repository.renameCategory(category, newName)
            if (result is OperationResult.Success && _selectedCategory.value == category.name) {
                _selectedCategory.value = newName.trim()
            }
            handleResult(result)
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            if (_selectedCategory.value == category.name) {
                _selectedCategory.value = "Todas"
            }
            handleResult(repository.deleteCategory(category))
        }
    }

    fun addUnit(name: String) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            handleResult(repository.addUnit(name))
        }
    }

    fun renameUnit(unit: UnitEntity, newName: String) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            handleResult(repository.renameUnit(unit, newName))
        }
    }

    fun deleteUnit(unit: UnitEntity) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            handleResult(repository.deleteUnit(unit))
        }
    }

    fun addProduct(
        name: String,
        category: String,
        unit: String,
        costPrice: Double,
        salePrice: Double,
        initialStock: Double,
        minStock: Double,
        notes: String,
        imageFileName: String = "",
        imageUpdatedAt: Long = 0L
    ) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            val result = repository.addProduct(
                name = name,
                category = category,
                unit = unit,
                costPrice = costPrice,
                salePrice = salePrice,
                initialStock = initialStock,
                minStock = minStock,
                notes = notes,
                imageFileName = imageFileName,
                imageUpdatedAt = imageUpdatedAt
            )
            handleResult(result)
        }
    }

    fun updateProduct(product: ProductEntity) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            handleResult(repository.updateProduct(product))
        }
    }

    fun deleteProduct(product: ProductEntity) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            handleResult(repository.deleteProduct(product, getApplication()))
        }
    }

    fun recordMovement(
        productId: Long,
        type: MovementType,
        quantity: Double,
        customUnitPrice: Double? = null,
        reason: String = "",
        dateKey: String = MarketRepository.todayDateKey()
    ) {
        if (!requireAdmin()) return
        val actor = uiState.value.currentUser?.displayName.orEmpty()
        viewModelScope.launch {
            handleResult(
                repository.recordMovement(
                    productId = productId,
                    type = type,
                    quantity = quantity,
                    customUnitPrice = customUnitPrice,
                    reason = reason,
                    dateKey = dateKey,
                    performedBy = actor
                )
            )
        }
    }

    fun undoMovement(movement: MovementEntity) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            handleResult(repository.undoMovement(movement))
        }
    }

    fun clearAllMovements() {
        if (!requireAdmin()) return
        viewModelScope.launch {
            handleResult(repository.clearAllMovements())
        }
    }

    fun resetAllData() {
        if (!requireAdmin()) return
        viewModelScope.launch {
            _selectedCategory.value = "Todas"
            handleResult(repository.resetAllData())
        }
    }

    fun prepareBackupForSave() {
        if (!requireAdmin()) return
        val currentSettings = uiState.value.settings
        viewModelScope.launch {
            _busyLabel.value = "Creando copia de seguridad..."
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = repository.buildBackupPayload(currentSettings, getApplication(), includePhotos = true)
                    BackupManager.exportToJson(payload)
                }
            }
            _isBusy.value = false
            result.onSuccess { json ->
                _events.emit(UiEvent.SaveBackupReady(json, BackupManager.suggestedFileName()))
            }.onFailure { err ->
                emitSnackbar("No se pudo crear la copia: ${err.localizedMessage ?: "error"}", isError = true)
            }
        }
    }

    fun prepareBackupForShare() {
        if (!requireAdmin()) return
        val currentSettings = uiState.value.settings
        viewModelScope.launch {
            _busyLabel.value = "Preparando copia para compartir..."
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = repository.buildBackupPayload(currentSettings, getApplication(), includePhotos = true)
                    val json = BackupManager.exportToJson(payload)
                    BackupManager.writeBackupToCache(getApplication(), json)
                }
            }
            _isBusy.value = false
            result.onSuccess { file ->
                _events.emit(UiEvent.ShareBackup(file, "Copia de seguridad Mercadito"))
            }.onFailure { err ->
                emitSnackbar("No se pudo preparar la copia: ${err.localizedMessage ?: "error"}", isError = true)
            }
        }
    }

    fun parseBackupFile(rawJson: String) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            _busyLabel.value = "Validando archivo de respaldo..."
            _isBusy.value = true
            val parsed = withContext(Dispatchers.IO) {
                BackupManager.parseFromJson(rawJson)
            }
            _isBusy.value = false
            parsed.onSuccess { payload ->
                _events.emit(UiEvent.RestorePreviewReady(payload))
            }.onFailure { err ->
                emitSnackbar(
                    err.message ?: "El archivo no es una copia de seguridad válida.",
                    isError = true
                )
            }
        }
    }

    fun confirmRestoreBackup(payload: BackupPayload) {
        if (!requireAdmin()) return
        viewModelScope.launch {
            _busyLabel.value = "Restaurando datos locales..."
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    repository.restoreBackupPayload(payload, settingsRepository, getApplication())
                }
            }
            _isBusy.value = false
            result.onSuccess { op ->
                _selectedCategory.value = "Todas"
                handleResult(op)
            }.onFailure { err ->
                emitSnackbar("Error al restaurar copia: ${err.localizedMessage ?: "error"}", isError = true)
            }
        }
    }

    fun generateDailyReportPdf(shareAfter: Boolean, onFileReady: ((File) -> Unit)? = null) {
        if (!requireAdmin()) return
        val snapshot = uiState.value
        viewModelScope.launch {
            _busyLabel.value = "Generando reporte PDF..."
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    PdfReportGenerator.generateDailyReport(
                        context = getApplication(),
                        settings = snapshot.settings,
                        summary = snapshot.selectedDaySummary,
                        movements = snapshot.selectedDayMovements,
                        shrinkageByReason = snapshot.selectedDayShrinkageByReason,
                        topProducts = snapshot.selectedDayTopProducts
                    )
                }
            }
            _isBusy.value = false
            result.onSuccess { file ->
                onFileReady?.invoke(file)
                if (shareAfter) {
                    _events.emit(
                        UiEvent.SharePdf(
                            file = file,
                            title = "Reporte diario ${snapshot.selectedDateKey}"
                        )
                    )
                }
            }.onFailure { err ->
                emitSnackbar("No se pudo generar el PDF: ${err.localizedMessage ?: "error"}", isError = true)
            }
        }
    }

    fun generateInventoryReportPdf(shareAfter: Boolean, onFileReady: ((File) -> Unit)? = null) {
        if (!requireAdmin()) return
        val snapshot = uiState.value
        viewModelScope.launch {
            _busyLabel.value = "Generando inventario PDF..."
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    PdfReportGenerator.generateInventoryReport(
                        context = getApplication(),
                        settings = snapshot.settings,
                        products = snapshot.products,
                        overview = snapshot.overview
                    )
                }
            }
            _isBusy.value = false
            result.onSuccess { file ->
                onFileReady?.invoke(file)
                if (shareAfter) {
                    _events.emit(
                        UiEvent.SharePdf(
                            file = file,
                            title = "Inventario ${snapshot.settings.businessName}"
                        )
                    )
                }
            }.onFailure { err ->
                emitSnackbar("No se pudo generar el PDF: ${err.localizedMessage ?: "error"}", isError = true)
            }
        }
    }

    fun notifyMessage(message: String, isError: Boolean = false) {
        emitSnackbar(message, isError)
    }

    private fun handleResult(result: OperationResult) {
        when (result) {
            is OperationResult.Success -> emitSnackbar(result.message, false)
            is OperationResult.Error -> emitSnackbar(result.message, true)
        }
    }

    private fun emitSnackbar(message: String, isError: Boolean = false) {
        viewModelScope.launch {
            _events.emit(UiEvent.Snackbar(message, isError))
        }
    }

    private fun buildDailySummary(dateKey: String, movements: List<MovementEntity>): DailySummary {
        var salesRevenue = 0.0
        var cogs = 0.0
        var shrinkageCost = 0.0
        var shrinkageUnits = 0.0
        var restockCost = 0.0
        var saleCount = 0
        var shrinkageCount = 0
        var cashSales = 0.0
        var transferSales = 0.0

        movements.forEach { m ->
            when (m.type) {
                MovementType.SALE -> {
                    salesRevenue += m.totalAmount
                    cogs += m.quantity * m.unitCost
                    saleCount++
                    val lineCash = if (m.cashAmount > 0.0 || m.transferAmount > 0.0) {
                        m.cashAmount
                    } else {
                        m.totalAmount
                    }
                    cashSales += lineCash
                    transferSales += m.transferAmount
                }
                MovementType.SHRINKAGE -> {
                    shrinkageCost += m.totalAmount
                    shrinkageUnits += m.quantity
                    shrinkageCount++
                }
                MovementType.RESTOCK -> {
                    restockCost += m.totalAmount
                }
                else -> Unit
            }
        }
        val grossProfit = salesRevenue - cogs
        val netProfit = grossProfit - shrinkageCost
        return DailySummary(
            dateKey = dateKey,
            salesRevenue = salesRevenue,
            costOfGoodsSold = cogs,
            grossProfit = grossProfit,
            shrinkageCost = shrinkageCost,
            shrinkageUnits = shrinkageUnits,
            netProfit = netProfit,
            restockCost = restockCost,
            saleCount = saleCount,
            shrinkageCount = shrinkageCount,
            movementCount = movements.size,
            cashSales = cashSales,
            transferSales = transferSales
        )
    }

    private fun buildShrinkageByReason(movements: List<MovementEntity>): List<ReasonBreakdown> {
        val mermas = movements.filter { it.type == MovementType.SHRINKAGE }
        if (mermas.isEmpty()) return emptyList()
        val totalCost = mermas.sumOf { it.totalAmount }.coerceAtLeast(0.01)
        return mermas
            .groupBy { it.reason.ifBlank { "Sin motivo" } }
            .map { (reason, list) ->
                val cost = list.sumOf { it.totalAmount }
                ReasonBreakdown(
                    reason = reason,
                    cost = cost,
                    quantity = list.sumOf { it.quantity },
                    count = list.size,
                    share = (cost / totalCost).toFloat().coerceIn(0f, 1f)
                )
            }
            .sortedByDescending { it.cost }
    }

    private fun buildTopProducts(movements: List<MovementEntity>): List<TopProductSale> {
        return movements
            .filter { it.type == MovementType.SALE }
            .groupBy { it.productName to it.unit }
            .map { (key, list) ->
                TopProductSale(
                    productName = key.first,
                    unit = key.second,
                    quantity = list.sumOf { it.quantity },
                    revenue = list.sumOf { it.totalAmount },
                    profit = list.sumOf { it.profit }
                )
            }
            .sortedByDescending { it.revenue }
            .take(5)
    }

    fun openCashRegister(
        openingCash: Double,
        note: String,
        onOpened: (() -> Unit)? = null
    ) {
        val user = uiState.value.currentUser
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.openCashRegister(user, openingCash, note)
            }
            result.onSuccess { session ->
                val timeText = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US)
                    .format(java.util.Date(session.openedAt))
                emitSnackbar("Caja abierta por ${session.openedByName} · $timeText")
                onOpened?.invoke()
            }.onFailure { err ->
                emitSnackbar(err.message ?: "No se pudo abrir la caja.", isError = true)
            }
        }
    }

    fun buildCurrentClosurePreview(): CashClosurePreview {
        val snapshot = uiState.value
        val todayKey = snapshot.todayKey
        val activeSession = snapshot.activeCashSession
        val todayClosures = snapshot.cashClosures.filter { it.dateKey == todayKey }
        val lastClosureAt = todayClosures.maxOfOrNull { it.closedAt }
        val startOfDayMillis = FormatUtils.millisFromDateKey(todayKey)
        val startedAt = activeSession?.openedAt ?: lastClosureAt ?: startOfDayMillis
        val now = System.currentTimeMillis()

        val todayMovs = snapshot.todayMovements
        val windowMovs = if (activeSession != null) {
            _allMovementsSnapshot.value.filter { it.timestamp >= activeSession.openedAt }
        } else if (lastClosureAt != null) {
            todayMovs.filter { it.timestamp > lastClosureAt }
        } else {
            todayMovs
        }

        val sales = windowMovs.filter { it.type == MovementType.SALE }
        val shrinkage = windowMovs.filter { it.type == MovementType.SHRINKAGE }
        val totalSales = sales.sumOf { it.totalAmount }
        val totalCost = sales.sumOf { it.quantity * it.unitCost }
        val totalShrinkage = shrinkage.sumOf { it.totalAmount }
        val netProfit = (totalSales - totalCost) - totalShrinkage
        val fullDayTotalSales = todayMovs.filter { it.type == MovementType.SALE }.sumOf { it.totalAmount }

        val productBreakdown = sales
            .groupBy { Triple(it.productName, it.category, it.unit) }
            .map { (key, list) ->
                ClosureProductLine(
                    productName = key.first,
                    category = key.second,
                    unit = key.third,
                    quantity = list.sumOf { it.quantity },
                    totalAmount = list.sumOf { it.totalAmount },
                    totalCost = list.sumOf { it.quantity * it.unitCost }
                )
            }
            .sortedByDescending { it.totalAmount }

        val categoryBreakdown = productBreakdown
            .groupBy { it.category.ifBlank { "Otros" } }
            .map { (cat, list) ->
                ClosureCategoryLine(
                    category = cat,
                    units = list.sumOf { it.quantity },
                    totalAmount = list.sumOf { it.totalAmount }
                )
            }
            .sortedByDescending { it.totalAmount }

        return CashClosurePreview(
            dateKey = todayKey,
            startedAt = startedAt,
            endedAt = now,
            hasPreviousClosureToday = lastClosureAt != null,
            saleTicketsCount = sales.map { it.timestamp }.distinct().size,
            saleItemsCount = sales.size,
            unitsSold = sales.sumOf { it.quantity },
            totalSales = totalSales,
            totalCost = totalCost,
            totalShrinkage = totalShrinkage,
            netProfit = netProfit,
            fullDayTotalSales = fullDayTotalSales,
            openingCash = activeSession?.openingCash ?: 0.0,
            productBreakdown = productBreakdown,
            categoryBreakdown = categoryBreakdown
        )
    }

    fun confirmCashClosure(
        preview: CashClosurePreview,
        openingCash: Double,
        countedCash: Double?,
        note: String,
        onSaved: (CashClosureEntity) -> Unit
    ) {
        val user = uiState.value.currentUser
        val safeOpening = openingCash.coerceAtLeast(0.0)
        // Expected physical cash in drawer only counts cash portions of sales (not transfers)
        val cashSalesInWindow = _allMovementsSnapshot.value
            .filter {
                it.type == MovementType.SALE &&
                    it.timestamp >= preview.startedAt &&
                    it.timestamp <= preview.endedAt
            }
            .sumOf { m ->
                if (m.cashAmount > 0.0 || m.transferAmount > 0.0) m.cashAmount else m.totalAmount
            }
        val expected = safeOpening + cashSalesInWindow
        val diff = if (countedCash != null) countedCash - expected else 0.0
        val entity = CashClosureEntity(
            dateKey = preview.dateKey,
            startedAt = preview.startedAt,
            closedAt = System.currentTimeMillis(),
            closedByUserId = user?.id,
            closedByName = user?.displayName.orEmpty().ifBlank { "Usuario" },
            openingCash = safeOpening,
            totalSales = preview.totalSales,
            totalCost = preview.totalCost,
            totalShrinkage = preview.totalShrinkage,
            netProfit = preview.netProfit,
            saleTicketsCount = preview.saleTicketsCount,
            saleItemsCount = preview.saleItemsCount,
            unitsSold = preview.unitsSold,
            expectedCash = expected,
            countedCash = countedCash?.coerceAtLeast(0.0),
            difference = diff,
            breakdownJson = CashClosureCodec.encodeBreakdown(preview.productBreakdown),
            note = note.trim()
        )
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { repository.saveCashClosure(entity, user) }
            clearCart()
            emitSnackbar("Cierre de caja guardado. La caja quedó cerrada.")
            onSaved(saved)
        }
    }

    fun generateCashClosurePdf(
        closure: CashClosureEntity,
        shareAfter: Boolean,
        onFileReady: ((File) -> Unit)? = null
    ) {
        // PDF export is restricted to Administrador; Dependientes/Cajeros only print thermal tickets
        if (!requireAdmin()) return
        val snapshot = uiState.value
        val includeAdmin = snapshot.isAdmin
        viewModelScope.launch {
            _busyLabel.value = "Generando PDF de cierre..."
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    PdfReportGenerator.generateCashClosureReport(
                        context = getApplication(),
                        settings = snapshot.settings,
                        closure = closure,
                        includeAdminFinancials = includeAdmin
                    )
                }
            }
            _isBusy.value = false
            result.onSuccess { file ->
                onFileReady?.invoke(file)
                if (shareAfter) {
                    _events.emit(
                        UiEvent.SharePdf(
                            file = file,
                            title = "Cierre de caja ${closure.dateKey}"
                        )
                    )
                }
            }.onFailure { err ->
                emitSnackbar("No se pudo generar el PDF de cierre: ${err.localizedMessage ?: "error"}", isError = true)
            }
        }
    }

    fun setPosPendingMultiplier(qty: Double) {
        _posPendingMultiplier.value = qty.coerceAtLeast(0.1)
    }

    fun setPosCategory(cat: String) {
        _posCategory.value = cat
    }

    fun setPosSearch(query: String) {
        _posSearch.value = query
    }

    fun togglePosSort() {
        _posSortByPrice.value = !_posSortByPrice.value
    }

    fun setCartDiscount(amount: Double) {
        if (!requireAdmin()) return
        _cartDiscount.value = amount.coerceAtLeast(0.0)
        syncCurrentCartToActiveAccount()
    }

    fun setCartNote(note: String) {
        _cartNote.value = note
        syncCurrentCartToActiveAccount()
    }

    fun addProductToCart(product: ProductEntity) {
        if (!uiState.value.isCashRegisterOpen) {
            emitSnackbar("La caja está cerrada. Pulsa \"Abrir Caja\" para comenzar a vender.", isError = true)
            return
        }
        val currentMap = _cartQuantities.value.toMutableMap()
        val currentQty = currentMap[product.id] ?: 0.0
        val nextQty = currentQty + 1.0
        if (product.stock <= 0.0) {
            emitSnackbar("${product.name} está agotado.", isError = true)
            return
        }
        if (nextQty > product.stock + 0.0001) {
            emitSnackbar(
                "Solo hay ${FormatUtils.quantity(product.stock)} ${product.unit} disponibles de ${product.name}.",
                isError = true
            )
            return
        }
        currentMap[product.id] = nextQty
        _cartQuantities.value = currentMap
        syncCurrentCartToActiveAccount()
    }

    fun adjustCartQty(product: ProductEntity, delta: Double) {
        val currentMap = _cartQuantities.value.toMutableMap()
        val currentQty = currentMap[product.id] ?: 0.0
        val nextQty = currentQty + delta
        when {
            nextQty <= 0.0001 -> currentMap.remove(product.id)
            nextQty > product.stock + 0.0001 -> {
                emitSnackbar(
                    "Stock máximo disponible: ${FormatUtils.quantity(product.stock)} ${product.unit}.",
                    isError = true
                )
                return
            }
            else -> currentMap[product.id] = nextQty
        }
        _cartQuantities.value = currentMap
        syncCurrentCartToActiveAccount()
    }

    fun removeFromCart(productId: Long) {
        val currentMap = _cartQuantities.value.toMutableMap()
        currentMap.remove(productId)
        _cartQuantities.value = currentMap
        syncCurrentCartToActiveAccount()
    }

    fun clearCart() {
        applyEmptyLocalCartFields()
        syncCurrentCartToActiveAccount()
    }

    fun currentCartTotal(): Double {
        val productsById = uiState.value.products.associateBy { it.id }
        val subtotal = _cartQuantities.value.entries.sumOf { (id, qty) ->
            (productsById[id]?.salePrice ?: 0.0) * qty
        }
        val discount = if (uiState.value.isAdmin) _cartDiscount.value.coerceIn(0.0, subtotal) else 0.0
        return (subtotal - discount).coerceAtLeast(0.0)
    }

    fun setPaymentMethod(method: PaymentMethod) {
        val total = currentCartTotal()
        _paymentMethod.value = method
        when (method) {
            PaymentMethod.CASH -> {
                _splitCashInput.value = formatPlainAmount(total)
                _splitTransferInput.value = ""
            }
            PaymentMethod.TRANSFER -> {
                _splitTransferInput.value = formatPlainAmount(total)
                _splitCashInput.value = "0"
                _cashTenderedInput.value = ""
            }
            PaymentMethod.MIXED -> {
                val existingTransfer = parseAmount(_splitTransferInput.value).coerceIn(0.0, total)
                val existingCash = (total - existingTransfer).coerceAtLeast(0.0)
                _splitTransferInput.value = if (existingTransfer > 0.0) formatPlainAmount(existingTransfer) else ""
                _splitCashInput.value = formatPlainAmount(existingCash)
            }
        }
        syncCurrentCartToActiveAccount()
    }

    fun onTransferAmountChanged(raw: String) {
        val clean = sanitizeDecimalInput(raw)
        val total = currentCartTotal()
        val transfer = parseAmount(clean).coerceIn(0.0, total)
        val cashRemainder = (total - transfer).coerceAtLeast(0.0)
        _splitTransferInput.value = if (parseAmount(clean) > total && total > 0.0) formatPlainAmount(total) else clean
        _splitCashInput.value = formatPlainAmount(cashRemainder)
        // Automatically align payment method with actual split
        _paymentMethod.value = when {
            transfer <= 0.004 -> PaymentMethod.CASH
            cashRemainder <= 0.004 -> PaymentMethod.TRANSFER
            else -> PaymentMethod.MIXED
        }
        syncCurrentCartToActiveAccount()
    }

    fun onCashSplitAmountChanged(raw: String) {
        val clean = sanitizeDecimalInput(raw)
        val total = currentCartTotal()
        val cash = parseAmount(clean).coerceIn(0.0, total)
        val transferRemainder = (total - cash).coerceAtLeast(0.0)
        _splitCashInput.value = if (parseAmount(clean) > total && total > 0.0) formatPlainAmount(total) else clean
        _splitTransferInput.value = formatPlainAmount(transferRemainder)
        _paymentMethod.value = when {
            transferRemainder <= 0.004 -> PaymentMethod.CASH
            cash <= 0.004 -> PaymentMethod.TRANSFER
            else -> PaymentMethod.MIXED
        }
        syncCurrentCartToActiveAccount()
    }

    fun onCashTenderedChanged(raw: String) {
        _cashTenderedInput.value = sanitizeDecimalInput(raw)
    }

    fun updatePrinterConfig(config: PrinterConfig) {
        printerPreferences.save(config)
        _printerConfig.value = config
        emitSnackbar("Configuración de impresora guardada.")
    }

    fun disconnectPrinter() {
        val cleared = _printerConfig.value.copy(
            connectionType = com.example.printing.PrinterConnectionType.SYSTEM_PRINT,
            bluetoothAddress = "",
            bluetoothName = "",
            tcpHost = ""
        )
        printerPreferences.save(cleared)
        _printerConfig.value = cleared
        emitSnackbar("Impresora desconectada.")
    }

    fun refreshPairedPrinters() {
        _pairedPrinters.value = TicketPrinterManager.getPairedBluetoothPrinters(getApplication())
    }

    fun printLastSaleTicket() {
        val ticket = _lastSaleTicket.value
        if (ticket == null) {
            emitSnackbar("Aún no hay un ticket de venta reciente para imprimir.", isError = true)
            return
        }
        val formatted = TicketFormatter.formatSaleTicket(
            settings = uiState.value.settings,
            ticket = ticket,
            width = _printerConfig.value.paperWidthChars
        )
        sendToPrinter(formatted)
    }

    fun printInventoryTicket() {
        val snapshot = uiState.value
        val formatted = TicketFormatter.formatInventoryTicket(
            settings = snapshot.settings,
            products = snapshot.products,
            width = _printerConfig.value.paperWidthChars
        )
        sendToPrinter(formatted)
    }

    fun printCashClosureTicket(closure: CashClosureEntity) {
        val snapshot = uiState.value
        val formatted = TicketFormatter.formatCashClosureTicket(
            settings = snapshot.settings,
            closure = closure,
            movements = _allMovementsSnapshot.value,
            width = _printerConfig.value.paperWidthChars
        )
        sendToPrinter(formatted)
    }

    fun printDailySalesTicket(dateKey: String = uiState.value.todayKey) {
        val snapshot = uiState.value
        val movs = _allMovementsSnapshot.value.filter { it.dateKey == dateKey && it.type == MovementType.SALE }
        val cashierFilter = if (snapshot.isAdmin) null else snapshot.currentUser?.displayName
        val formatted = TicketFormatter.formatDailySalesTicket(
            settings = snapshot.settings,
            dateKey = dateKey,
            salesMovements = movs,
            cashierFilter = cashierFilter,
            width = _printerConfig.value.paperWidthChars
        )
        sendToPrinter(formatted)
    }

    fun printTestTicket() {
        val formatted = TicketFormatter.formatTestTicket(
            settings = uiState.value.settings,
            config = _printerConfig.value
        )
        sendToPrinter(formatted)
    }

    private fun sendToPrinter(formatted: com.example.printing.FormattedTicket) {
        val cfg = _printerConfig.value
        viewModelScope.launch {
            val result = TicketPrinterManager.printTicket(getApplication(), cfg, formatted)
            when (result) {
                is PrintResult.Success -> emitSnackbar(result.message)
                is PrintResult.Error -> emitSnackbar(result.message, isError = true)
            }
        }
    }

    private fun sanitizeDecimalInput(raw: String): String {
        val filtered = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
        val firstDot = filtered.indexOf('.')
        return if (firstDot == -1) filtered
        else filtered.substring(0, firstDot + 1) + filtered.substring(firstDot + 1).replace(".", "")
    }

    private fun parseAmount(raw: String): Double {
        return raw.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    }

    private fun formatPlainAmount(value: Double): String {
        val safe = value.coerceAtLeast(0.0)
        return if (kotlin.math.abs(safe - kotlin.math.round(safe)) < 0.005) {
            kotlin.math.round(safe).toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", safe)
        }
    }

    fun checkoutCart(onSuccess: (() -> Unit)? = null) {
        if (!uiState.value.isCashRegisterOpen) {
            emitSnackbar("La caja está cerrada. Pulsa \"Abrir Caja\" para vender.", isError = true)
            return
        }
        val items = _cartQuantities.value.entries.map { it.key to it.value }
        if (items.isEmpty()) {
            emitSnackbar("Agrega productos al ticket antes de cobrar.", isError = true)
            return
        }

        val snapshot = uiState.value
        val productsById = snapshot.products.associateBy { it.id }
        val subtotal = items.sumOf { (id, qty) -> (productsById[id]?.salePrice ?: 0.0) * qty }
        val discount = if (snapshot.isAdmin) _cartDiscount.value.coerceIn(0.0, subtotal) else 0.0
        val finalTotal = (subtotal - discount).coerceAtLeast(0.0)
        val discountFactor = if (subtotal > 0.0) (subtotal - discount) / subtotal else 1.0

        val rawMethod = _paymentMethod.value
        val (cashPortion, transferPortion) = when (rawMethod) {
            PaymentMethod.CASH -> finalTotal to 0.0
            PaymentMethod.TRANSFER -> {
                if (_splitTransferInput.value.isBlank()) {
                    0.0 to finalTotal
                } else {
                    val t = parseAmount(_splitTransferInput.value).coerceIn(0.0, finalTotal)
                    (finalTotal - t).coerceAtLeast(0.0) to t
                }
            }
            PaymentMethod.MIXED -> {
                val t = parseAmount(_splitTransferInput.value).coerceIn(0.0, finalTotal)
                val c = if (_splitTransferInput.value.isNotBlank()) {
                    (finalTotal - t).coerceAtLeast(0.0)
                } else {
                    parseAmount(_splitCashInput.value).coerceIn(0.0, finalTotal)
                }
                val finalT = (finalTotal - c).coerceAtLeast(0.0)
                c to finalT
            }
        }
        val effectiveMethod = when {
            transferPortion <= 0.004 -> PaymentMethod.CASH
            cashPortion <= 0.004 -> PaymentMethod.TRANSFER
            else -> PaymentMethod.MIXED
        }

        val activeAccountId = _activePosAccountId.value
        val activeAccount = activeAccountId?.let { posAccountsManager.getAccount(it) }
        val rawNote = _cartNote.value.trim()
        val note = if (activeAccount != null) {
            val prefix = "[${activeAccount.name}]"
            if (rawNote.startsWith(prefix)) rawNote else listOf(prefix, rawNote).filter { it.isNotBlank() }.joinToString(" ")
        } else {
            rawNote
        }
        val sym = snapshot.settings.currencySymbol
        val actor = snapshot.currentUser?.displayName.orEmpty()
        val saleTs = System.currentTimeMillis()
        val ticketNumber = "#${(saleTs % 100000L).toString().padStart(5, '0')}"
        val ticketItems = items.mapNotNull { (pid, qty) ->
            val p = productsById[pid] ?: return@mapNotNull null
            val effPrice = p.salePrice * discountFactor
            SaleTicketItem(
                name = p.name,
                unit = p.unit,
                quantity = qty,
                unitPrice = effPrice,
                lineTotal = effPrice * qty
            )
        }

        viewModelScope.launch {
            val result = repository.recordCartSale(
                items = items,
                discountAmount = discount,
                note = note,
                dateKey = MarketRepository.todayDateKey(saleTs),
                performedBy = actor,
                paymentMethod = effectiveMethod,
                cashAmount = cashPortion,
                transferAmount = transferPortion,
                tenderedAmount = null,
                changeAmount = 0.0,
                saleTimestamp = saleTs
            )
            when (result) {
                is OperationResult.Success -> {
                    val ticketData = SaleTicketData(
                        ticketNumber = ticketNumber,
                        timestamp = saleTs,
                        cashierName = actor,
                        items = ticketItems,
                        subtotal = subtotal,
                        discountAmount = discount,
                        total = finalTotal,
                        paymentMethod = effectiveMethod,
                        cashAmount = cashPortion,
                        transferAmount = transferPortion,
                        tenderedAmount = null,
                        changeAmount = 0.0,
                        note = note.trim()
                    )
                    _lastSaleTicket.value = ticketData
                    if (activeAccountId != null) {
                        _activePosAccountId.value = null
                        applyEmptyLocalCartFields()
                        posAccountsManager.deleteAccount(activeAccountId)
                    } else {
                        clearCart()
                    }
                    emitSnackbar("${result.message} $sym")

                    // Auto-print sale ticket ONLY when a Bluetooth or Wi-Fi printer is connected/configured.
                    // Never show a print error popup when no printer is connected.
                    val cfg = _printerConfig.value
                    val autoPrintAllowed = !snapshot.isAdmin || cfg.autoPrintOnSale
                    val printerReady = TicketPrinterManager.isPrinterReadyForAutoPrint(getApplication(), cfg)
                    if (autoPrintAllowed && printerReady) {
                        val formatted = TicketFormatter.formatSaleTicket(
                            settings = snapshot.settings,
                            ticket = ticketData,
                            width = cfg.paperWidthChars
                        )
                        val printRes = TicketPrinterManager.printTicket(getApplication(), cfg, formatted)
                        if (printRes is PrintResult.Error) {
                            emitSnackbar(printRes.message, isError = true)
                        }
                    }
                    onSuccess?.invoke()
                }
                is OperationResult.Error -> emitSnackbar(result.message, isError = true)
            }
        }
    }

    private data class DataBundle(
        val settings: BusinessSettings,
        val categories: List<CategoryEntity>,
        val products: List<ProductEntity>,
        val movements: List<MovementEntity>,
        val selectedDate: String
    )

    private data class FilterBundle(
        val query: String,
        val category: String,
        val lowStock: Boolean,
        val movementFilter: MovementType?,
        val reportQuery: String
    )

    private data class AuthBundle(
        val users: List<UserEntity>,
        val loaded: Boolean,
        val currentUser: UserEntity?,
        val closures: List<CashClosureEntity>,
        val sessions: List<CashRegisterSessionEntity>
    )
}
