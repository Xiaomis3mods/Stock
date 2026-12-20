package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupPayload(
    val schemaVersion: Int,
    val exportedAt: Long,
    val settings: BusinessSettings,
    val categories: List<CategoryEntity>,
    val products: List<ProductEntity>,
    val movements: List<MovementEntity>,
    val users: List<UserEntity> = emptyList(),
    val cashClosures: List<CashClosureEntity> = emptyList(),
    val units: List<UnitEntity> = emptyList(),
    val cashRegisterSessions: List<CashRegisterSessionEntity> = emptyList(),
    val tombstones: List<SyncTombstoneEntity> = emptyList(),
    val productPhotos: Map<String, String> = emptyMap()
)

object BackupManager {
    private const val FORMAT_ID = "mercadito_local_backup"
    private const val CURRENT_SCHEMA_VERSION = 4

    fun suggestedFileName(timeMillis: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date(timeMillis))
        return "respaldo_mercadito_$stamp.json"
    }

    fun exportToJson(payload: BackupPayload): String {
        val root = JSONObject().apply {
            put("format", FORMAT_ID)
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("exportedAt", payload.exportedAt)

            put(
                "settings",
                JSONObject().apply {
                    put("businessName", payload.settings.businessName)
                    put("businessType", payload.settings.businessType)
                    put("ownerName", payload.settings.ownerName)
                    put("phone", payload.settings.phone)
                    put("address", payload.settings.address)
                    put("currencySymbol", payload.settings.currencySymbol)
                    put("themeMode", payload.settings.themeMode.name)
                    put("businessUpdatedAt", payload.settings.businessUpdatedAt)
                }
            )

            put(
                "categories",
                JSONArray().apply {
                    payload.categories.forEach { cat ->
                        put(
                            JSONObject().apply {
                                put("id", cat.id)
                                put("name", cat.name)
                            }
                        )
                    }
                }
            )

            put(
                "products",
                JSONArray().apply {
                    payload.products.forEach { p ->
                        put(
                            JSONObject().apply {
                                put("id", p.id)
                                put("name", p.name)
                                put("category", p.category)
                                put("unit", p.unit)
                                put("costPrice", p.costPrice)
                                put("salePrice", p.salePrice)
                                put("stock", p.stock)
                                put("minStock", p.minStock)
                                put("notes", p.notes)
                                put("createdAt", p.createdAt)
                                put("updatedAt", p.updatedAt)
                                put("imageFileName", p.imageFileName)
                                put("imageUpdatedAt", p.imageUpdatedAt)
                                put("syncKey", p.syncKey)
                            }
                        )
                    }
                }
            )

            put(
                "movements",
                JSONArray().apply {
                    payload.movements.forEach { m ->
                        put(
                            JSONObject().apply {
                                put("id", m.id)
                                if (m.productId != null) put("productId", m.productId) else put("productId", JSONObject.NULL)
                                put("productName", m.productName)
                                put("category", m.category)
                                put("unit", m.unit)
                                put("type", m.type.name)
                                put("quantity", m.quantity)
                                put("unitCost", m.unitCost)
                                put("unitPrice", m.unitPrice)
                                put("totalAmount", m.totalAmount)
                                put("profit", m.profit)
                                put("reason", m.reason)
                                put("dateKey", m.dateKey)
                                put("timestamp", m.timestamp)
                                put("performedBy", m.performedBy)
                                put("paymentMethod", m.paymentMethod.name)
                                put("cashAmount", m.cashAmount)
                                put("transferAmount", m.transferAmount)
                                if (m.tenderedAmount != null) put("tenderedAmount", m.tenderedAmount) else put("tenderedAmount", JSONObject.NULL)
                                put("changeAmount", m.changeAmount)
                            }
                        )
                    }
                }
            )

            put(
                "users",
                JSONArray().apply {
                    payload.users.forEach { u ->
                        put(
                            JSONObject().apply {
                                put("id", u.id)
                                put("username", u.username)
                                put("displayName", u.displayName)
                                put("role", u.role.name)
                                put("passwordHash", u.passwordHash)
                                put("isActive", u.isActive)
                                put("createdAt", u.createdAt)
                                put("updatedAt", u.updatedAt)
                            }
                        )
                    }
                }
            )

            put(
                "cashClosures",
                JSONArray().apply {
                    payload.cashClosures.forEach { c ->
                        put(
                            JSONObject().apply {
                                put("id", c.id)
                                put("dateKey", c.dateKey)
                                put("startedAt", c.startedAt)
                                put("closedAt", c.closedAt)
                                if (c.closedByUserId != null) put("closedByUserId", c.closedByUserId) else put("closedByUserId", JSONObject.NULL)
                                put("closedByName", c.closedByName)
                                put("openingCash", c.openingCash)
                                put("totalSales", c.totalSales)
                                put("totalCost", c.totalCost)
                                put("totalShrinkage", c.totalShrinkage)
                                put("netProfit", c.netProfit)
                                put("saleTicketsCount", c.saleTicketsCount)
                                put("saleItemsCount", c.saleItemsCount)
                                put("unitsSold", c.unitsSold)
                                put("expectedCash", c.expectedCash)
                                if (c.countedCash != null) put("countedCash", c.countedCash) else put("countedCash", JSONObject.NULL)
                                put("difference", c.difference)
                                put("breakdownJson", c.breakdownJson)
                                put("note", c.note)
                            }
                        )
                    }
                }
            )

            put(
                "units",
                JSONArray().apply {
                    payload.units.forEach { u ->
                        put(
                            JSONObject().apply {
                                put("id", u.id)
                                put("name", u.name)
                            }
                        )
                    }
                }
            )

            put(
                "cashRegisterSessions",
                JSONArray().apply {
                    payload.cashRegisterSessions.forEach { s ->
                        put(
                            JSONObject().apply {
                                put("id", s.id)
                                put("dateKey", s.dateKey)
                                put("openedAt", s.openedAt)
                                if (s.openedByUserId != null) put("openedByUserId", s.openedByUserId) else put("openedByUserId", JSONObject.NULL)
                                put("openedByName", s.openedByName)
                                put("openedByRole", s.openedByRole.name)
                                put("openingCash", s.openingCash)
                                put("openingNote", s.openingNote)
                                put("isOpen", s.isOpen)
                                if (s.closedAt != null) put("closedAt", s.closedAt) else put("closedAt", JSONObject.NULL)
                                if (s.closedByUserId != null) put("closedByUserId", s.closedByUserId) else put("closedByUserId", JSONObject.NULL)
                                put("closedByName", s.closedByName)
                                if (s.closedByRole != null) put("closedByRole", s.closedByRole.name) else put("closedByRole", JSONObject.NULL)
                                if (s.closureId != null) put("closureId", s.closureId) else put("closureId", JSONObject.NULL)
                                put("totalSales", s.totalSales)
                                put("expectedCash", s.expectedCash)
                                if (s.countedCash != null) put("countedCash", s.countedCash) else put("countedCash", JSONObject.NULL)
                                put("difference", s.difference)
                                put("closingNote", s.closingNote)
                            }
                        )
                    }
                }
            )

            if (payload.tombstones.isNotEmpty()) {
                put(
                    "tombstones",
                    JSONArray().apply {
                        payload.tombstones.forEach { t ->
                            put(
                                JSONObject().apply {
                                    put("syncKey", t.syncKey)
                                    put("entityType", t.entityType)
                                    put("deletedAt", t.deletedAt)
                                }
                            )
                        }
                    }
                )
            }

            if (payload.productPhotos.isNotEmpty()) {
                put(
                    "productPhotos",
                    JSONObject().apply {
                        payload.productPhotos.forEach { (name, b64) ->
                            put(name, b64)
                        }
                    }
                )
            }
        }
        return root.toString()
    }

    fun writeBackupToCache(context: Context, jsonContent: String): File {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val file = File(dir, suggestedFileName())
        file.writeText(jsonContent, Charsets.UTF_8)
        return file
    }

    fun parseFromJson(rawJson: String): Result<BackupPayload> = runCatching {
        val root = JSONObject(rawJson)
        val format = root.optString("format")
        require(format == FORMAT_ID) {
            "El archivo seleccionado no es una copia de seguridad válida de Mercadito."
        }
        val schemaVersion = root.optInt("schemaVersion", 0)
        require(schemaVersion in 1..CURRENT_SCHEMA_VERSION) {
            "La versión de la copia de seguridad no es compatible."
        }

        val settingsObj = root.optJSONObject("settings") ?: JSONObject()
        val rawCurrency = settingsObj.optString("currencySymbol", "CUP").uppercase(Locale.US)
        val currency = if (rawCurrency in MarketCatalog.currencies) rawCurrency else "CUP"
        val themeMode = runCatching {
            ThemeMode.valueOf(settingsObj.optString("themeMode", ThemeMode.SYSTEM.name))
        }.getOrDefault(ThemeMode.SYSTEM)

        val settings = BusinessSettings(
            businessName = settingsObj.optString("businessName", "Mi Mercado").trim().ifBlank { "Mi Mercado" },
            businessType = settingsObj.optString("businessType", "Mercado / Agro").trim().ifBlank { "Mercado / Agro" },
            ownerName = settingsObj.optString("ownerName", "").trim(),
            phone = settingsObj.optString("phone", "").trim(),
            address = settingsObj.optString("address", "").trim(),
            currencySymbol = currency,
            themeMode = themeMode,
            isInitialSetupDone = true,
            businessUpdatedAt = settingsObj.optLong("businessUpdatedAt", 0L)
        )

        val categoriesJson = root.optJSONArray("categories") ?: JSONArray()
        val categories = mutableListOf<CategoryEntity>()
        val seenCategoryNames = mutableSetOf<String>()
        for (i in 0 until categoriesJson.length()) {
            val obj = categoriesJson.getJSONObject(i)
            val name = obj.optString("name").trim()
            if (name.isNotBlank() && seenCategoryNames.add(name.lowercase(Locale.US))) {
                categories.add(CategoryEntity(id = obj.optLong("id", 0L), name = name))
            }
        }

        val productsJson = root.optJSONArray("products") ?: JSONArray()
        val products = mutableListOf<ProductEntity>()
        val validProductIds = mutableSetOf<Long>()
        for (i in 0 until productsJson.length()) {
            val obj = productsJson.getJSONObject(i)
            val id = obj.optLong("id", (i + 1).toLong())
            val name = obj.optString("name").trim()
            if (name.isBlank()) continue
            val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            val updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            val product = ProductEntity(
                id = id,
                name = name,
                category = obj.optString("category", "Otros").trim().ifBlank { "Otros" },
                unit = obj.optString("unit", "pza").trim().ifBlank { "pza" },
                costPrice = obj.optDouble("costPrice", 0.0).coerceAtLeast(0.0),
                salePrice = obj.optDouble("salePrice", 0.0).coerceAtLeast(0.0),
                stock = obj.optDouble("stock", 0.0).coerceAtLeast(0.0),
                minStock = obj.optDouble("minStock", 0.0).coerceAtLeast(0.0),
                notes = obj.optString("notes", "").trim(),
                createdAt = createdAt,
                updatedAt = updatedAt,
                imageFileName = obj.optString("imageFileName", "").trim(),
                imageUpdatedAt = obj.optLong("imageUpdatedAt", 0L),
                syncKey = obj.optString("syncKey", "").trim()
            )
            products.add(product)
            validProductIds.add(id)
        }

        val movementsJson = root.optJSONArray("movements") ?: JSONArray()
        val movements = mutableListOf<MovementEntity>()
        for (i in 0 until movementsJson.length()) {
            val obj = movementsJson.getJSONObject(i)
            val rawPid = if (obj.isNull("productId")) null else obj.optLong("productId")
            val safeProductId = if (rawPid != null && rawPid in validProductIds) rawPid else null
            val type = runCatching {
                MovementType.valueOf(obj.optString("type", MovementType.ADJUSTMENT_OUT.name))
            }.getOrDefault(MovementType.ADJUSTMENT_OUT)
            val ts = obj.optLong("timestamp", System.currentTimeMillis())
            val totalAmount = obj.optDouble("totalAmount", 0.0).coerceAtLeast(0.0)
            val paymentMethod = runCatching {
                PaymentMethod.valueOf(obj.optString("paymentMethod", PaymentMethod.CASH.name))
            }.getOrDefault(PaymentMethod.CASH)
            val hasCashField = obj.has("cashAmount")
            val hasTransferField = obj.has("transferAmount")
            val rawCash = if (hasCashField) obj.optDouble("cashAmount", 0.0).coerceAtLeast(0.0) else {
                if (type == MovementType.SALE && paymentMethod != PaymentMethod.TRANSFER) totalAmount else 0.0
            }
            val rawTransfer = if (hasTransferField) obj.optDouble("transferAmount", 0.0).coerceAtLeast(0.0) else {
                if (type == MovementType.SALE && paymentMethod == PaymentMethod.TRANSFER) totalAmount else 0.0
            }
            val tendered = if (obj.has("tenderedAmount") && !obj.isNull("tenderedAmount")) {
                obj.optDouble("tenderedAmount", 0.0).coerceAtLeast(0.0)
            } else {
                null
            }
            movements.add(
                MovementEntity(
                    id = obj.optLong("id", (i + 1).toLong()),
                    productId = safeProductId,
                    productName = obj.optString("productName", "Producto").trim().ifBlank { "Producto" },
                    category = obj.optString("category", "Otros").trim().ifBlank { "Otros" },
                    unit = obj.optString("unit", "pza").trim().ifBlank { "pza" },
                    type = type,
                    quantity = obj.optDouble("quantity", 0.0).coerceAtLeast(0.0),
                    unitCost = obj.optDouble("unitCost", 0.0).coerceAtLeast(0.0),
                    unitPrice = obj.optDouble("unitPrice", 0.0).coerceAtLeast(0.0),
                    totalAmount = totalAmount,
                    profit = obj.optDouble("profit", 0.0),
                    reason = obj.optString("reason", "").trim(),
                    dateKey = obj.optString("dateKey", MarketRepository.todayDateKey(ts)),
                    timestamp = ts,
                    performedBy = obj.optString("performedBy", "").trim(),
                    paymentMethod = paymentMethod,
                    cashAmount = rawCash,
                    transferAmount = rawTransfer,
                    tenderedAmount = tendered,
                    changeAmount = obj.optDouble("changeAmount", 0.0).coerceAtLeast(0.0)
                )
            )
        }

        val usersJson = root.optJSONArray("users") ?: JSONArray()
        val users = mutableListOf<UserEntity>()
        val seenUsernames = mutableSetOf<String>()
        for (i in 0 until usersJson.length()) {
            val obj = usersJson.getJSONObject(i)
            val uname = obj.optString("username").trim().lowercase(Locale.US)
            val hash = obj.optString("passwordHash")
            if (uname.isNotBlank() && hash.isNotBlank() && seenUsernames.add(uname)) {
                val role = runCatching {
                    UserRole.valueOf(obj.optString("role", UserRole.CASHIER.name))
                }.getOrDefault(UserRole.CASHIER)
                val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                users.add(
                    UserEntity(
                        id = obj.optLong("id", (i + 1).toLong()),
                        username = uname,
                        displayName = obj.optString("displayName", uname).trim().ifBlank { uname },
                        role = role,
                        passwordHash = hash,
                        isActive = obj.optBoolean("isActive", true),
                        createdAt = createdAt,
                        updatedAt = obj.optLong("updatedAt", createdAt)
                    )
                )
            }
        }

        val closuresJson = root.optJSONArray("cashClosures") ?: JSONArray()
        val closures = mutableListOf<CashClosureEntity>()
        for (i in 0 until closuresJson.length()) {
            val obj = closuresJson.getJSONObject(i)
            val closedAt = obj.optLong("closedAt", System.currentTimeMillis())
            val rawUid = if (obj.isNull("closedByUserId")) null else obj.optLong("closedByUserId")
            val rawCounted = if (obj.isNull("countedCash")) null else obj.optDouble("countedCash")
            closures.add(
                CashClosureEntity(
                    id = obj.optLong("id", (i + 1).toLong()),
                    dateKey = obj.optString("dateKey", MarketRepository.todayDateKey(closedAt)),
                    startedAt = obj.optLong("startedAt", closedAt),
                    closedAt = closedAt,
                    closedByUserId = rawUid,
                    closedByName = obj.optString("closedByName", ""),
                    openingCash = obj.optDouble("openingCash", 0.0).coerceAtLeast(0.0),
                    totalSales = obj.optDouble("totalSales", 0.0).coerceAtLeast(0.0),
                    totalCost = obj.optDouble("totalCost", 0.0).coerceAtLeast(0.0),
                    totalShrinkage = obj.optDouble("totalShrinkage", 0.0).coerceAtLeast(0.0),
                    netProfit = obj.optDouble("netProfit", 0.0),
                    saleTicketsCount = obj.optInt("saleTicketsCount", 0).coerceAtLeast(0),
                    saleItemsCount = obj.optInt("saleItemsCount", 0).coerceAtLeast(0),
                    unitsSold = obj.optDouble("unitsSold", 0.0).coerceAtLeast(0.0),
                    expectedCash = obj.optDouble("expectedCash", 0.0),
                    countedCash = rawCounted,
                    difference = obj.optDouble("difference", 0.0),
                    breakdownJson = obj.optString("breakdownJson", "[]"),
                    note = obj.optString("note", "")
                )
            )
        }

        val unitsJson = root.optJSONArray("units") ?: JSONArray()
        val units = mutableListOf<UnitEntity>()
        val seenUnitNames = mutableSetOf<String>()
        for (i in 0 until unitsJson.length()) {
            val obj = unitsJson.getJSONObject(i)
            val name = obj.optString("name").trim()
            if (name.isNotBlank() && seenUnitNames.add(name.lowercase(Locale.US))) {
                units.add(UnitEntity(id = obj.optLong("id", 0L), name = name))
            }
        }

        val sessionsJson = root.optJSONArray("cashRegisterSessions") ?: JSONArray()
        val sessions = mutableListOf<CashRegisterSessionEntity>()
        for (i in 0 until sessionsJson.length()) {
            val obj = sessionsJson.getJSONObject(i)
            val openedAt = obj.optLong("openedAt", System.currentTimeMillis())
            val openedRole = runCatching {
                UserRole.valueOf(obj.optString("openedByRole", UserRole.CASHIER.name))
            }.getOrDefault(UserRole.CASHIER)
            val closedRole = if (obj.isNull("closedByRole")) null else runCatching {
                UserRole.valueOf(obj.optString("closedByRole"))
            }.getOrNull()
            sessions.add(
                CashRegisterSessionEntity(
                    id = obj.optLong("id", (i + 1).toLong()),
                    dateKey = obj.optString("dateKey", MarketRepository.todayDateKey(openedAt)),
                    openedAt = openedAt,
                    openedByUserId = if (obj.isNull("openedByUserId")) null else obj.optLong("openedByUserId"),
                    openedByName = obj.optString("openedByName", ""),
                    openedByRole = openedRole,
                    openingCash = obj.optDouble("openingCash", 0.0).coerceAtLeast(0.0),
                    openingNote = obj.optString("openingNote", ""),
                    isOpen = obj.optBoolean("isOpen", false),
                    closedAt = if (obj.isNull("closedAt")) null else obj.optLong("closedAt"),
                    closedByUserId = if (obj.isNull("closedByUserId")) null else obj.optLong("closedByUserId"),
                    closedByName = obj.optString("closedByName", ""),
                    closedByRole = closedRole,
                    closureId = if (obj.isNull("closureId")) null else obj.optLong("closureId"),
                    totalSales = obj.optDouble("totalSales", 0.0).coerceAtLeast(0.0),
                    expectedCash = obj.optDouble("expectedCash", 0.0),
                    countedCash = if (obj.isNull("countedCash")) null else obj.optDouble("countedCash"),
                    difference = obj.optDouble("difference", 0.0),
                    closingNote = obj.optString("closingNote", "")
                )
            )
        }

        val tombstonesJson = root.optJSONArray("tombstones") ?: JSONArray()
        val tombstones = mutableListOf<SyncTombstoneEntity>()
        for (i in 0 until tombstonesJson.length()) {
            val obj = tombstonesJson.getJSONObject(i)
            val key = obj.optString("syncKey").trim()
            val entityType = obj.optString("entityType").trim()
            val deletedAt = obj.optLong("deletedAt", 0L)
            if (key.isNotBlank() && entityType.isNotBlank()) {
                tombstones.add(
                    SyncTombstoneEntity(
                        syncKey = key,
                        entityType = entityType,
                        deletedAt = deletedAt
                    )
                )
            }
        }

        val photosObj = root.optJSONObject("productPhotos")
        val photosMap = linkedMapOf<String, String>()
        if (photosObj != null) {
            val keys = photosObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = photosObj.optString(k, "")
                if (k.isNotBlank() && v.isNotBlank()) {
                    photosMap[k] = v
                }
            }
        }

        BackupPayload(
            schemaVersion = schemaVersion,
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
            settings = settings,
            categories = categories,
            products = products,
            movements = movements,
            users = users,
            cashClosures = closures,
            units = units,
            cashRegisterSessions = sessions,
            tombstones = tombstones,
            productPhotos = photosMap
        )
    }
}
