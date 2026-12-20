package com.example.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BusinessSettings(
    val businessName: String = "Mi Mercado",
    val businessType: String = "Mercado / Agro",
    val ownerName: String = "",
    val phone: String = "",
    val address: String = "",
    val currencySymbol: String = "CUP",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isInitialSetupDone: Boolean = false
)

class SettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("mercadito_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<BusinessSettings> = _settings.asStateFlow()

    private fun normalizeCurrency(raw: String?): String {
        val code = raw.orEmpty().trim().uppercase(Locale.US)
        return if (code in MarketCatalog.currencies) code else "CUP"
    }

    private fun readThemeMode(raw: String?): ThemeMode {
        return runCatching { ThemeMode.valueOf(raw.orEmpty()) }.getOrDefault(ThemeMode.SYSTEM)
    }

    private fun readSettings(): BusinessSettings {
        val normalizedCurrency = normalizeCurrency(prefs.getString("currency_symbol", "CUP"))
        return BusinessSettings(
            businessName = prefs.getString("business_name", "Mi Mercado").orEmpty().ifBlank { "Mi Mercado" },
            businessType = prefs.getString("business_type", "Mercado / Agro").orEmpty().ifBlank { "Mercado / Agro" },
            ownerName = prefs.getString("owner_name", "").orEmpty(),
            phone = prefs.getString("phone", "").orEmpty(),
            address = prefs.getString("address", "").orEmpty(),
            currencySymbol = normalizedCurrency,
            themeMode = readThemeMode(prefs.getString("theme_mode", ThemeMode.SYSTEM.name)),
            isInitialSetupDone = prefs.getBoolean("initial_setup_done", false)
        )
    }

    fun updateSettings(updated: BusinessSettings) {
        val clean = updated.copy(
            businessName = updated.businessName.trim().ifBlank { "Mi Mercado" },
            businessType = updated.businessType.trim().ifBlank { "Mercado / Agro" },
            ownerName = updated.ownerName.trim(),
            phone = updated.phone.trim(),
            address = updated.address.trim(),
            currencySymbol = normalizeCurrency(updated.currencySymbol)
        )
        prefs.edit()
            .putString("business_name", clean.businessName)
            .putString("business_type", clean.businessType)
            .putString("owner_name", clean.ownerName)
            .putString("phone", clean.phone)
            .putString("address", clean.address)
            .putString("currency_symbol", clean.currencySymbol)
            .putString("theme_mode", clean.themeMode.name)
            .putBoolean("initial_setup_done", clean.isInitialSetupDone)
            .apply()
        _settings.value = clean
    }

    fun completeInitialSetup(updated: BusinessSettings) {
        updateSettings(updated.copy(isInitialSetupDone = true))
    }

    fun updateThemeMode(mode: ThemeMode) {
        updateSettings(_settings.value.copy(themeMode = mode))
    }

    fun updateCurrency(currency: String) {
        updateSettings(_settings.value.copy(currencySymbol = currency))
    }

    fun verifyAdminPassword(candidate: String): Boolean {
        return runCatching {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val inputHash = digest.digest(candidate.toByteArray(Charsets.UTF_8))
            val expectedHash = hexToBytes(ADMIN_PASSWORD_SHA256)
            java.security.MessageDigest.isEqual(inputHash, expectedHash)
        }.getOrDefault(false)
    }

    private fun hexToBytes(hex: String): ByteArray {
        val len = hex.length
        val out = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            out[i / 2] = ((Character.digit(hex[i], 16) shl 4) + Character.digit(hex[i + 1], 16)).toByte()
            i += 2
        }
        return out
    }

    companion object {
        // SHA-256 digest of the local administrator activation key
        private const val ADMIN_PASSWORD_SHA256 =
            "27274b5895cccc89f0bb9f7ae71a30881a5ae137ee382358da345cd4774297cc"
    }
}

sealed interface OperationResult {
    data class Success(val message: String) : OperationResult
    data class Error(val message: String) : OperationResult
}

class MarketRepository(
    private val database: MercaditoDatabase
) {
    private val categoryDao = database.categoryDao()
    private val unitDao = database.unitDao()
    private val productDao = database.productDao()
    private val movementDao = database.movementDao()
    private val userDao = database.userDao()
    private val cashClosureDao = database.cashClosureDao()
    private val cashRegisterSessionDao = database.cashRegisterSessionDao()

    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val units: Flow<List<UnitEntity>> = unitDao.observeAll()
    val products: Flow<List<ProductEntity>> = productDao.observeAll()
    val allMovements: Flow<List<MovementEntity>> = movementDao.observeAll()
    val users: Flow<List<UserEntity>> = userDao.observeAll()
    val cashClosures: Flow<List<CashClosureEntity>> = cashClosureDao.observeAll()
    val cashRegisterSessions: Flow<List<CashRegisterSessionEntity>> = cashRegisterSessionDao.observeAll()

    suspend fun ensureDefaultCategoriesIfEmpty() {
        if (categoryDao.getAll().isEmpty()) {
            categoryDao.insertAll(MarketCatalog.categories.map { CategoryEntity(name = it) })
        }
    }

    suspend fun ensureDefaultUnitsIfEmpty() {
        if (unitDao.getAll().isEmpty()) {
            unitDao.insertAll(MarketCatalog.units.map { UnitEntity(name = it) })
        }
    }

    suspend fun addUnit(name: String): OperationResult {
        val clean = name.trim()
        if (clean.isBlank()) return OperationResult.Error("Escribe el nombre o abreviatura de la unidad.")
        val existing = unitDao.getByName(clean)
        if (existing != null) return OperationResult.Error("La unidad \"$clean\" ya existe.")
        unitDao.insert(UnitEntity(name = clean))
        return OperationResult.Success("Unidad \"$clean\" agregada.")
    }

    suspend fun renameUnit(unit: UnitEntity, newName: String): OperationResult {
        val clean = newName.trim()
        if (clean.isBlank()) return OperationResult.Error("El nombre de la unidad no puede estar vacío.")
        val existing = unitDao.getByName(clean)
        if (existing != null && existing.id != unit.id) {
            return OperationResult.Error("Ya existe otra unidad llamada \"$clean\".")
        }
        database.withTransaction {
            unitDao.update(unit.copy(name = clean))
            productDao.renameUnit(unit.name, clean)
            movementDao.renameUnit(unit.name, clean)
        }
        return OperationResult.Success("Unidad actualizada a \"$clean\".")
    }

    suspend fun deleteUnit(unit: UnitEntity): OperationResult {
        if (unitDao.getAll().size <= 1) {
            return OperationResult.Error("Debe existir al menos una unidad de medida.")
        }
        unitDao.delete(unit)
        return OperationResult.Success("Unidad \"${unit.name}\" eliminada.")
    }

    suspend fun addCategory(name: String): OperationResult {
        val clean = name.trim()
        if (clean.isBlank()) return OperationResult.Error("Escribe el nombre de la categoría.")
        val existing = categoryDao.getByName(clean)
        if (existing != null) return OperationResult.Error("La categoría \"$clean\" ya existe.")
        categoryDao.insert(CategoryEntity(name = clean))
        return OperationResult.Success("Categoría \"$clean\" agregada.")
    }

    suspend fun renameCategory(category: CategoryEntity, newName: String): OperationResult {
        val clean = newName.trim()
        if (clean.isBlank()) return OperationResult.Error("El nombre no puede estar vacío.")
        val existing = categoryDao.getByName(clean)
        if (existing != null && existing.id != category.id) {
            return OperationResult.Error("Ya existe otra categoría llamada \"$clean\".")
        }
        database.withTransaction {
            categoryDao.update(category.copy(name = clean))
            productDao.renameCategory(category.name, clean)
            movementDao.renameCategory(category.name, clean)
        }
        return OperationResult.Success("Categoría actualizada a \"$clean\".")
    }

    suspend fun deleteCategory(category: CategoryEntity): OperationResult {
        categoryDao.delete(category)
        return OperationResult.Success("Categoría \"${category.name}\" eliminada.")
    }

    suspend fun addProduct(
        name: String,
        category: String,
        unit: String,
        costPrice: Double,
        salePrice: Double,
        initialStock: Double,
        minStock: Double,
        notes: String
    ): OperationResult {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return OperationResult.Error("Escribe el nombre del producto.")
        if (costPrice < 0.0 || salePrice < 0.0) return OperationResult.Error("Los precios no pueden ser negativos.")
        if (initialStock < 0.0 || minStock < 0.0) return OperationResult.Error("Las cantidades no pueden ser negativas.")

        return database.withTransaction {
            val now = System.currentTimeMillis()
            val productId = productDao.insert(
                ProductEntity(
                    name = cleanName,
                    category = category,
                    unit = unit,
                    costPrice = costPrice,
                    salePrice = salePrice,
                    stock = initialStock,
                    minStock = minStock,
                    notes = notes.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            )
            if (initialStock > 0.0) {
                movementDao.insert(
                    MovementEntity(
                        productId = productId,
                        productName = cleanName,
                        category = category,
                        unit = unit,
                        type = MovementType.RESTOCK,
                        quantity = initialStock,
                        unitCost = costPrice,
                        unitPrice = salePrice,
                        totalAmount = initialStock * costPrice,
                        profit = 0.0,
                        reason = "Stock inicial",
                        dateKey = todayDateKey(now),
                        timestamp = now
                    )
                )
            }
            OperationResult.Success("Producto \"$cleanName\" guardado.")
        }
    }

    suspend fun updateProduct(product: ProductEntity): OperationResult {
        val cleanName = product.name.trim()
        if (cleanName.isBlank()) return OperationResult.Error("Escribe el nombre del producto.")
        if (product.costPrice < 0.0 || product.salePrice < 0.0) {
            return OperationResult.Error("Los precios no pueden ser negativos.")
        }
        if (product.minStock < 0.0) {
            return OperationResult.Error("El stock mínimo no puede ser negativo.")
        }
        productDao.update(
            product.copy(
                name = cleanName,
                notes = product.notes.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
        return OperationResult.Success("Producto actualizado.")
    }

    suspend fun deleteProduct(product: ProductEntity): OperationResult {
        productDao.delete(product)
        return OperationResult.Success("Producto eliminado del catálogo.")
    }

    suspend fun recordMovement(
        productId: Long,
        type: MovementType,
        quantity: Double,
        customUnitPrice: Double? = null,
        reason: String = "",
        dateKey: String = todayDateKey(),
        performedBy: String = ""
    ): OperationResult {
        if (quantity <= 0.0) {
            return OperationResult.Error("La cantidad debe ser mayor a cero.")
        }
        val cleanReason = reason.trim()
        if (type == MovementType.SHRINKAGE && cleanReason.isBlank()) {
            return OperationResult.Error("Selecciona o escribe el motivo de la merma.")
        }

        return database.withTransaction {
            val product = productDao.getById(productId)
                ?: return@withTransaction OperationResult.Error("El producto ya no existe.")

            val newStock = if (type.isOutgoing) product.stock - quantity else product.stock + quantity
            if (newStock < -0.0001) {
                return@withTransaction OperationResult.Error(
                    "Stock insuficiente. Disponible: ${formatQty(product.stock)} ${product.unit}."
                )
            }
            val safeStock = if (newStock < 0.0) 0.0 else newStock

            val effectiveSalePrice = when (type) {
                MovementType.SALE -> (customUnitPrice ?: product.salePrice).coerceAtLeast(0.0)
                else -> product.salePrice
            }
            val totalAmount = when (type) {
                MovementType.SALE -> quantity * effectiveSalePrice
                else -> quantity * product.costPrice
            }
            val profit = when (type) {
                MovementType.SALE -> (effectiveSalePrice - product.costPrice) * quantity
                MovementType.SHRINKAGE -> -(quantity * product.costPrice)
                else -> 0.0
            }

            val now = System.currentTimeMillis()
            productDao.update(product.copy(stock = safeStock, updatedAt = now))
            movementDao.insert(
                MovementEntity(
                    productId = product.id,
                    productName = product.name,
                    category = product.category,
                    unit = product.unit,
                    type = type,
                    quantity = quantity,
                    unitCost = product.costPrice,
                    unitPrice = if (type == MovementType.SALE) effectiveSalePrice else 0.0,
                    totalAmount = totalAmount,
                    profit = profit,
                    reason = cleanReason,
                    dateKey = dateKey,
                    timestamp = now,
                    performedBy = performedBy.trim()
                )
            )
            val label = when (type) {
                MovementType.SALE -> "Venta registrada"
                MovementType.RESTOCK -> "Entrada registrada"
                MovementType.ADJUSTMENT_OUT -> "Rebaja registrada"
                MovementType.SHRINKAGE -> "Merma registrada"
                MovementType.ADJUSTMENT_IN -> "Ajuste registrado"
            }
            OperationResult.Success("$label: ${formatQty(quantity)} ${product.unit} de ${product.name}.")
        }
    }

    suspend fun recordCartSale(
        items: List<Pair<Long, Double>>,
        discountAmount: Double = 0.0,
        note: String = "",
        dateKey: String = todayDateKey(),
        performedBy: String = ""
    ): OperationResult {
        if (items.isEmpty()) return OperationResult.Error("El ticket está vacío.")

        return database.withTransaction {
            val loaded = mutableListOf<Pair<ProductEntity, Double>>()
            for ((productId, qty) in items) {
                if (qty <= 0.0) continue
                val product = productDao.getById(productId)
                    ?: return@withTransaction OperationResult.Error("Uno de los productos ya no existe.")
                if (product.stock + 0.0001 < qty) {
                    return@withTransaction OperationResult.Error(
                        "Stock insuficiente de ${product.name}. Disponible: ${formatQty(product.stock)} ${product.unit}."
                    )
                }
                loaded.add(product to qty)
            }
            if (loaded.isEmpty()) return@withTransaction OperationResult.Error("No hay cantidades válidas para cobrar.")

            val rawSubtotal = loaded.sumOf { (p, qty) -> p.salePrice * qty }
            val safeDiscount = discountAmount.coerceIn(0.0, rawSubtotal)
            val discountFactor = if (rawSubtotal > 0.0) (rawSubtotal - safeDiscount) / rawSubtotal else 1.0

            val now = System.currentTimeMillis()
            val cleanNote = note.trim()
            val finalReason = buildString {
                if (cleanNote.isNotBlank()) append(cleanNote)
                if (safeDiscount > 0.0) {
                    if (isNotEmpty()) append(" · ")
                    append("Descuento ticket")
                }
            }

            loaded.forEach { (product, qty) ->
                val newStock = (product.stock - qty).coerceAtLeast(0.0)
                val effectiveUnitPrice = product.salePrice * discountFactor
                val totalAmount = effectiveUnitPrice * qty
                val profit = (effectiveUnitPrice - product.costPrice) * qty
                productDao.update(product.copy(stock = newStock, updatedAt = now))
                movementDao.insert(
                    MovementEntity(
                        productId = product.id,
                        productName = product.name,
                        category = product.category,
                        unit = product.unit,
                        type = MovementType.SALE,
                        quantity = qty,
                        unitCost = product.costPrice,
                        unitPrice = effectiveUnitPrice,
                        totalAmount = totalAmount,
                        profit = profit,
                        reason = finalReason,
                        dateKey = dateKey,
                        timestamp = now,
                        performedBy = performedBy.trim()
                    )
                )
            }
            val finalTotal = (rawSubtotal - safeDiscount).coerceAtLeast(0.0)
            OperationResult.Success(
                "Venta cobrada: ${loaded.size} producto(s) · ${String.format(Locale.US, "%.2f", finalTotal)}"
            )
        }
    }

    suspend fun undoMovement(movement: MovementEntity): OperationResult {
        return database.withTransaction {
            val product = movement.productId?.let { productDao.getById(it) }
            if (product != null) {
                val revertedStock = if (movement.type.isOutgoing) {
                    product.stock + movement.quantity
                } else {
                    (product.stock - movement.quantity).coerceAtLeast(0.0)
                }
                productDao.update(product.copy(stock = revertedStock, updatedAt = System.currentTimeMillis()))
            }
            movementDao.delete(movement)
            OperationResult.Success("Movimiento revertido y eliminado.")
        }
    }

    suspend fun createUser(
        username: String,
        displayName: String,
        rawPassword: String,
        role: UserRole
    ): Result<UserEntity> = runCatching {
        val cleanUser = username.trim().lowercase(Locale.US)
        val cleanName = displayName.trim().ifBlank { username.trim() }
        require(cleanUser.length >= 3) { "El usuario debe tener al menos 3 caracteres." }
        require(!cleanUser.contains(' ')) { "El usuario no puede contener espacios." }
        require(rawPassword.length >= 4) { "La contraseña debe tener al menos 4 caracteres." }
        require(userDao.getByUsername(cleanUser) == null) { "Ya existe un perfil con el usuario \"$cleanUser\"." }
        val hash = com.example.util.PasswordHasher.hashPassword(rawPassword)
        val entity = UserEntity(
            username = cleanUser,
            displayName = cleanName,
            role = role,
            passwordHash = hash,
            isActive = true,
            createdAt = System.currentTimeMillis()
        )
        val id = userDao.insert(entity)
        entity.copy(id = id)
    }

    suspend fun authenticate(username: String, rawPassword: String): Result<UserEntity> = runCatching {
        val cleanUser = username.trim().lowercase(Locale.US)
        require(cleanUser.isNotBlank()) { "Ingresa tu usuario." }
        require(rawPassword.isNotBlank()) { "Ingresa tu contraseña." }
        val user = userDao.getByUsername(cleanUser)
            ?: error("Usuario o contraseña incorrectos.")
        if (!com.example.util.PasswordHasher.verifyPassword(rawPassword, user.passwordHash)) {
            error("Usuario o contraseña incorrectos.")
        }
        if (!user.isActive) {
            error("Este perfil está desactivado. Contacta al administrador.")
        }
        user
    }

    suspend fun updateUserProfile(
        user: UserEntity,
        newDisplayName: String,
        newPassword: String?,
        isActive: Boolean
    ): OperationResult {
        val cleanName = newDisplayName.trim()
        if (cleanName.isBlank()) return OperationResult.Error("El nombre no puede estar vacío.")
        if (!isActive && user.role == UserRole.ADMIN) {
            val activeAdmins = userDao.countActiveAdmins()
            if (activeAdmins <= 1 && user.isActive) {
                return OperationResult.Error("Debe existir al menos un administrador activo.")
            }
        }
        val finalHash = if (!newPassword.isNullOrBlank()) {
            if (newPassword.length < 4) {
                return OperationResult.Error("La nueva contraseña debe tener al menos 4 caracteres.")
            }
            com.example.util.PasswordHasher.hashPassword(newPassword)
        } else {
            user.passwordHash
        }
        userDao.update(
            user.copy(
                displayName = cleanName,
                passwordHash = finalHash,
                isActive = isActive
            )
        )
        return OperationResult.Success("Perfil \"$cleanName\" actualizado.")
    }

    suspend fun deleteUser(user: UserEntity): OperationResult {
        if (user.role == UserRole.ADMIN) {
            val activeAdmins = userDao.countActiveAdmins()
            if (activeAdmins <= 1 && user.isActive) {
                return OperationResult.Error("No puedes eliminar el único administrador activo.")
            }
        }
        userDao.delete(user)
        return OperationResult.Success("Perfil \"${user.displayName}\" eliminado.")
    }

    suspend fun openCashRegister(
        user: UserEntity?,
        openingCash: Double,
        note: String
    ): Result<CashRegisterSessionEntity> = runCatching {
        database.withTransaction {
            val active = cashRegisterSessionDao.getActiveSession()
            if (active != null) {
                return@withTransaction active
            }
            val now = System.currentTimeMillis()
            val entity = CashRegisterSessionEntity(
                dateKey = todayDateKey(now),
                openedAt = now,
                openedByUserId = user?.id,
                openedByName = user?.displayName.orEmpty().ifBlank { "Usuario" },
                openedByRole = user?.role ?: UserRole.CASHIER,
                openingCash = openingCash.coerceAtLeast(0.0),
                openingNote = note.trim(),
                isOpen = true
            )
            val id = cashRegisterSessionDao.insert(entity)
            entity.copy(id = id)
        }
    }

    suspend fun saveCashClosure(
        closure: CashClosureEntity,
        closingUser: UserEntity?
    ): CashClosureEntity {
        return database.withTransaction {
            val id = cashClosureDao.insert(closure)
            val savedClosure = closure.copy(id = id)
            val active = cashRegisterSessionDao.getActiveSession()
            if (active != null) {
                cashRegisterSessionDao.update(
                    active.copy(
                        isOpen = false,
                        closedAt = savedClosure.closedAt,
                        closedByUserId = closingUser?.id,
                        closedByName = savedClosure.closedByName,
                        closedByRole = closingUser?.role ?: UserRole.CASHIER,
                        closureId = savedClosure.id,
                        totalSales = savedClosure.totalSales,
                        expectedCash = savedClosure.expectedCash,
                        countedCash = savedClosure.countedCash,
                        difference = savedClosure.difference,
                        closingNote = savedClosure.note
                    )
                )
            } else {
                // Record a self-contained closed session so the open/close log stays complete
                cashRegisterSessionDao.insert(
                    CashRegisterSessionEntity(
                        dateKey = savedClosure.dateKey,
                        openedAt = savedClosure.startedAt,
                        openedByUserId = closingUser?.id,
                        openedByName = savedClosure.closedByName,
                        openedByRole = closingUser?.role ?: UserRole.CASHIER,
                        openingCash = savedClosure.openingCash,
                        isOpen = false,
                        closedAt = savedClosure.closedAt,
                        closedByUserId = closingUser?.id,
                        closedByName = savedClosure.closedByName,
                        closedByRole = closingUser?.role ?: UserRole.CASHIER,
                        closureId = savedClosure.id,
                        totalSales = savedClosure.totalSales,
                        expectedCash = savedClosure.expectedCash,
                        countedCash = savedClosure.countedCash,
                        difference = savedClosure.difference,
                        closingNote = savedClosure.note
                    )
                )
            }
            savedClosure
        }
    }

    suspend fun buildBackupPayload(settings: BusinessSettings): BackupPayload {
        return BackupPayload(
            schemaVersion = 3,
            exportedAt = System.currentTimeMillis(),
            settings = settings,
            categories = categoryDao.getAll(),
            products = productDao.getAll(),
            movements = movementDao.getAll(),
            users = userDao.getAll(),
            cashClosures = cashClosureDao.getAll(),
            units = unitDao.getAll(),
            cashRegisterSessions = cashRegisterSessionDao.getAll()
        )
    }

    suspend fun restoreBackupPayload(
        payload: BackupPayload,
        settingsRepository: SettingsRepository
    ): OperationResult {
        database.withTransaction {
            movementDao.deleteAll()
            productDao.deleteAll()
            categoryDao.deleteAll()
            unitDao.deleteAll()
            cashClosureDao.deleteAll()
            cashRegisterSessionDao.deleteAll()

            val categoriesToInsert = if (payload.categories.isNotEmpty()) {
                payload.categories
            } else {
                MarketCatalog.categories.map { CategoryEntity(name = it) }
            }
            categoryDao.insertAll(categoriesToInsert)

            val unitsToInsert = if (payload.units.isNotEmpty()) {
                payload.units
            } else {
                MarketCatalog.units.map { UnitEntity(name = it) }
            }
            unitDao.insertAll(unitsToInsert)

            if (payload.products.isNotEmpty()) {
                productDao.insertAll(payload.products)
            }
            if (payload.movements.isNotEmpty()) {
                movementDao.insertAll(payload.movements)
            }
            if (payload.cashClosures.isNotEmpty()) {
                cashClosureDao.insertAll(payload.cashClosures)
            }
            if (payload.cashRegisterSessions.isNotEmpty()) {
                cashRegisterSessionDao.insertAll(payload.cashRegisterSessions)
            }
            if (payload.users.isNotEmpty()) {
                userDao.deleteAll()
                userDao.insertAll(payload.users)
            }
        }
        settingsRepository.updateSettings(payload.settings)
        return OperationResult.Success(
            "Copia restaurada: ${payload.products.size} producto(s), ${payload.movements.size} movimiento(s)."
        )
    }

    suspend fun clearAllMovements(): OperationResult {
        database.withTransaction {
            movementDao.deleteAll()
            cashClosureDao.deleteAll()
            cashRegisterSessionDao.deleteAll()
        }
        return OperationResult.Success("Historial de movimientos, cierres y turnos borrado.")
    }

    suspend fun resetAllData(): OperationResult {
        database.withTransaction {
            movementDao.deleteAll()
            cashClosureDao.deleteAll()
            cashRegisterSessionDao.deleteAll()
            productDao.deleteAll()
            categoryDao.deleteAll()
            unitDao.deleteAll()
            categoryDao.insertAll(MarketCatalog.categories.map { CategoryEntity(name = it) })
            unitDao.insertAll(MarketCatalog.units.map { UnitEntity(name = it) })
        }
        return OperationResult.Success("Todos los datos locales fueron eliminados.")
    }

    companion object {
        fun todayDateKey(timeMillis: Long = System.currentTimeMillis()): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMillis))
        }

        private fun formatQty(value: Double): String {
            return if (value % 1.0 == 0.0) value.toLong().toString()
            else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }
}
