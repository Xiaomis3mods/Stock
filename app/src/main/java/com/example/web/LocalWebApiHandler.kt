package com.example.web

import android.content.Context
import android.util.Base64
import com.example.data.BackupManager
import com.example.data.BusinessSettings
import com.example.data.CashClosureCodec
import com.example.data.CashClosureEntity
import com.example.data.CategoryEntity
import com.example.data.ClosureProductLine
import com.example.data.LicensePlan
import com.example.data.MarketCatalog
import com.example.data.MarketRepository
import com.example.data.MovementEntity
import com.example.data.MovementType
import com.example.data.OperationResult
import com.example.data.PaymentMethod
import com.example.data.PosAccountKind
import com.example.data.PosAccountsManager
import com.example.data.ProductEntity
import com.example.data.SettingsRepository
import com.example.data.ThemeMode
import com.example.data.UnitEntity
import com.example.data.UserEntity
import com.example.data.UserRole
import com.example.util.FormatUtils
import com.example.util.ProductPhotoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID

class LocalWebApiHandler(
    private val context: Context,
    private val repository: MarketRepository,
    private val settingsRepository: SettingsRepository,
    private val posAccountsManager: PosAccountsManager,
    private val onDataMutated: (Boolean) -> Unit
) {
    private val appContext = context.applicationContext

    suspend fun handle(req: HttpRequest, server: LocalWebServerManager): HttpResponse {
        val path = req.path
        val method = req.method

        // Public endpoints (needed before login)
        if (path == "/api/login-users" && method == "GET") {
            return handleLoginUsers()
        }
        if (path == "/api/login" && method == "POST") {
            return handleLogin(req, server)
        }

        // All other /api/* endpoints strictly require a valid Bearer session token
        val token = LocalWebServerManager.extractBearerToken(req)
        val session = server.findSession(token)
            ?: return HttpResponse.jsonError(401, "Sesión expirada o no válida. Inicia sesión de nuevo.")

        // Re-verify active user status against Room DB
        val liveUser = withContext(Dispatchers.IO) {
            repository.users.first().firstOrNull { it.id == session.userId && it.isActive }
        }
        if (liveUser == null) {
            server.invalidateSession(session.token)
            return HttpResponse.jsonError(401, "Este usuario fue desactivado o eliminado.")
        }

        if (path == "/api/logout" && method == "POST") {
            server.invalidateSession(session.token)
            val clearCookie = "${LocalWebServerManager.PHOTO_COOKIE_NAME}=; Path=/api/photos; Max-Age=0; HttpOnly; SameSite=Lax"
            return HttpResponse.json(200, JSONObject().put("ok", true), mapOf("Set-Cookie" to clearCookie))
        }

        if (path == "/api/state" && method == "GET") {
            return handleGetState(req, server, liveUser)
        }

        if (path == "/api/sales" && method == "POST") {
            return handleCreateSale(req, liveUser)
        }

        if (path == "/api/register/open" && method == "POST") {
            return handleOpenRegister(req, liveUser)
        }

        if (path == "/api/register/close" && method == "POST") {
            return handleCloseRegister(req, liveUser)
        }

        if (path == "/api/pos-accounts" && method == "POST") {
            return handleCreatePosAccount(req)
        }
        if (path.startsWith("/api/pos-accounts/") && method == "PUT") {
            val id = path.removePrefix("/api/pos-accounts/").trim()
            if (id.isBlank()) return HttpResponse.jsonError(400, "ID de cuenta inválido.")
            return handleUpdatePosAccount(id, req, liveUser)
        }
        if (path.startsWith("/api/pos-accounts/") && method == "DELETE") {
            val id = path.removePrefix("/api/pos-accounts/").trim()
            if (id.isBlank()) return HttpResponse.jsonError(400, "ID de cuenta inválido.")
            return handleDeletePosAccount(id)
        }

        // Everything below is strictly ADMIN-only
        if (liveUser.role != UserRole.ADMIN) {
            return HttpResponse.jsonError(403, "Acción reservada solo para el administrador.")
        }

        return when {
            path == "/api/products" && method == "POST" -> handleCreateProduct(req)
            path.startsWith("/api/products/") && method == "PUT" -> {
                val id = path.removePrefix("/api/products/").toLongOrNull()
                    ?: return HttpResponse.jsonError(400, "ID de producto inválido.")
                handleUpdateProduct(id, req)
            }
            path.startsWith("/api/products/") && method == "DELETE" -> {
                val id = path.removePrefix("/api/products/").toLongOrNull()
                    ?: return HttpResponse.jsonError(400, "ID de producto inválido.")
                handleDeleteProduct(id)
            }
            path == "/api/movements" && method == "POST" -> handleCreateMovement(req, liveUser)
            path.startsWith("/api/movements/") && method == "DELETE" -> {
                val id = path.removePrefix("/api/movements/").toLongOrNull()
                    ?: return HttpResponse.jsonError(400, "ID de movimiento inválido.")
                handleUndoMovement(id)
            }
            path == "/api/categories" && method == "POST" -> handleCreateCategory(req)
            path.startsWith("/api/categories/") && method == "PUT" -> {
                val id = path.removePrefix("/api/categories/").toLongOrNull()
                    ?: return HttpResponse.jsonError(400, "ID de categoría inválido.")
                handleRenameCategory(id, req)
            }
            path.startsWith("/api/categories/") && method == "DELETE" -> {
                val id = path.removePrefix("/api/categories/").toLongOrNull()
                    ?: return HttpResponse.jsonError(400, "ID de categoría inválido.")
                handleDeleteCategory(id)
            }
            path == "/api/units" && method == "POST" -> handleCreateUnit(req)
            path.startsWith("/api/units/") && method == "PUT" -> {
                val id = path.removePrefix("/api/units/").toLongOrNull()
                    ?: return HttpResponse.jsonError(400, "ID de unidad inválido.")
                handleRenameUnit(id, req)
            }
            path.startsWith("/api/units/") && method == "DELETE" -> {
                val id = path.removePrefix("/api/units/").toLongOrNull()
                    ?: return HttpResponse.jsonError(400, "ID de unidad inválido.")
                handleDeleteUnit(id)
            }
            path == "/api/users" && method == "POST" -> handleCreateUser(req)
            path.startsWith("/api/users/") && method == "PUT" -> {
                val id = path.removePrefix("/api/users/").toLongOrNull()
                    ?: return HttpResponse.jsonError(400, "ID de usuario inválido.")
                handleUpdateUser(id, req)
            }
            path.startsWith("/api/users/") && method == "DELETE" -> {
                val id = path.removePrefix("/api/users/").toLongOrNull()
                    ?: return HttpResponse.jsonError(400, "ID de usuario inválido.")
                handleDeleteUser(id, liveUser)
            }
            path == "/api/business" && method == "PUT" -> handleUpdateBusiness(req)
            path == "/api/settings/appearance" && method == "PUT" -> handleUpdateAppearance(req)
            path == "/api/license/renew" && method == "POST" -> handleRenewLicense(req)
            path == "/api/developer/verify" && method == "POST" -> handleVerifyDeveloper(req)
            path == "/api/developer/modes" && method == "PUT" -> handleUpdateDeveloperModes(req)
            path == "/api/backup" && method == "GET" -> handleExportBackup()
            path == "/api/maintenance/clear-movements" && method == "POST" -> handleClearMovements()
            path == "/api/maintenance/reset-all" && method == "POST" -> handleResetAll()
            else -> HttpResponse.jsonError(404, "Endpoint no encontrado.")
        }
    }

    private suspend fun handleLoginUsers(): HttpResponse {
        val settings = settingsRepository.settings.value
        val activeUsers = withContext(Dispatchers.IO) {
            repository.users.first().filter { it.isActive }
        }
        val usersArray = JSONArray()
        activeUsers.forEach { u ->
            usersArray.put(
                JSONObject()
                    .put("username", u.username)
                    .put("displayName", u.displayName)
                    .put("role", u.role.name)
            )
        }
        val body = JSONObject()
            .put("businessName", settings.businessName)
            .put("businessType", settings.businessType)
            .put("themeMode", settings.themeMode.name)
            .put("users", usersArray)
        return HttpResponse.json(200, body)
    }

    private suspend fun handleLogin(req: HttpRequest, server: LocalWebServerManager): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        val username = json.optString("username", "").trim()
        val password = json.optString("password", "")
        val result = withContext(Dispatchers.IO) {
            repository.authenticate(username, password)
        }
        return result.fold(
            onSuccess = { user ->
                val session = server.createSession(user.id, user.username, user.displayName, user.role)
                val cookieVal = "${LocalWebServerManager.PHOTO_COOKIE_NAME}=${session.token}; Path=/api/photos; Max-Age=86400; HttpOnly; SameSite=Lax"
                val resp = JSONObject()
                    .put("token", session.token)
                    .put(
                        "user",
                        JSONObject()
                            .put("id", user.id)
                            .put("username", user.username)
                            .put("displayName", user.displayName)
                            .put("role", user.role.name)
                    )
                HttpResponse.json(200, resp, mapOf("Set-Cookie" to cookieVal))
            },
            onFailure = { err ->
                HttpResponse.jsonError(401, err.message ?: "Usuario o contraseña incorrectos.")
            }
        )
    }

    private suspend fun handleGetState(
        req: HttpRequest,
        server: LocalWebServerManager,
        liveUser: UserEntity
    ): HttpResponse {
        val currentVersion = server.currentDataVersion()
        val clientVersion = req.queryParams["version"]?.toLongOrNull() ?: -1L
        val todayKey = MarketRepository.todayDateKey()
        val requestedDate = req.queryParams["date"]
            ?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
            ?: todayKey
        val clientDate = req.queryParams["lastDate"].orEmpty()

        if (clientVersion == currentVersion && (clientDate.isBlank() || clientDate == requestedDate)) {
            return HttpResponse.json(
                200,
                JSONObject()
                    .put("unchanged", true)
                    .put("version", currentVersion)
                    .put("nowMillis", System.currentTimeMillis())
            )
        }

        val isAdmin = liveUser.role == UserRole.ADMIN
        val settings = settingsRepository.settings.value
        val now = System.currentTimeMillis()

        val categories = withContext(Dispatchers.IO) { repository.categories.first() }
        val units = withContext(Dispatchers.IO) { repository.units.first() }
        val products = withContext(Dispatchers.IO) { repository.products.first() }
        val sessions = withContext(Dispatchers.IO) { repository.cashRegisterSessions.first() }
        val activeSession = sessions.firstOrNull { it.isOpen }
        val movements = withContext(Dispatchers.IO) { repository.allMovements.first() }
        val closures = withContext(Dispatchers.IO) { repository.cashClosures.first() }

        val root = JSONObject()
            .put("unchanged", false)
            .put("version", currentVersion)
            .put("nowMillis", now)
            .put("todayKey", todayKey)
            .put("selectedDateKey", requestedDate)
            .put(
                "currentUser",
                JSONObject()
                    .put("id", liveUser.id)
                    .put("username", liveUser.username)
                    .put("displayName", liveUser.displayName)
                    .put("role", liveUser.role.name)
            )
            .put("settings", serializeSettings(settings, now))
            .put("categories", JSONArray().apply {
                categories.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) }
            })
            .put("units", JSONArray().apply {
                units.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) }
            })
            .put("products", JSONArray().apply {
                products.forEach { put(serializeProduct(it, includeCost = isAdmin)) }
            })
            .put("posAccounts", posAccountsManager.toJsonArray(products.associateBy { it.id }))
            .put("activeCashSession", activeSession?.let { serializeSession(it) } ?: JSONObject.NULL)
            .put("shiftPreview", buildClosurePreviewJson(todayKey, activeSession, movements, closures))
            .put("licensePlans", JSONArray().apply {
                LicensePlan.entries.forEach { plan ->
                    put(
                        JSONObject()
                            .put("code", plan.code)
                            .put("name", plan.name)
                            .put("label", plan.label)
                            .put("shortLabel", plan.shortLabel)
                            .put("isPro", plan.isPro)
                    )
                }
            })

        if (isAdmin) {
            val users = withContext(Dispatchers.IO) { repository.users.first() }
            val todayMovs = movements.filter { it.dateKey == todayKey }
            val selectedMovs = movements.filter { it.dateKey == requestedDate }
            val last7Keys = FormatUtils.lastNDates(requestedDate, 7)

            root.put("users", JSONArray().apply {
                users.forEach { u ->
                    put(
                        JSONObject()
                            .put("id", u.id)
                            .put("username", u.username)
                            .put("displayName", u.displayName)
                            .put("role", u.role.name)
                            .put("isActive", u.isActive)
                    )
                }
            })
            root.put("todaySummary", buildSummaryJson(todayKey, todayMovs))
            root.put("todayMovements", JSONArray().apply {
                todayMovs.sortedByDescending { it.timestamp }.take(40).forEach { put(serializeMovement(it)) }
            })
            root.put("selectedDaySummary", buildSummaryJson(requestedDate, selectedMovs))
            root.put("selectedDayMovements", JSONArray().apply {
                selectedMovs.sortedByDescending { it.timestamp }.forEach { put(serializeMovement(it)) }
            })
            root.put("selectedDayShrinkageByReason", buildShrinkageByReasonJson(selectedMovs))
            root.put("selectedDayTopProducts", buildTopProductsJson(selectedMovs))
            root.put("weeklyTrend", JSONArray().apply {
                last7Keys.forEach { key ->
                    val s = buildSummary(key, movements.filter { it.dateKey == key })
                    put(
                        JSONObject()
                            .put("dateKey", key)
                            .put("label", FormatUtils.dateKeyToShortDay(key))
                            .put("sales", s.salesRevenue)
                            .put("netProfit", s.netProfit)
                            .put("shrinkage", s.shrinkageCost)
                    )
                }
            })
            root.put("overview", buildOverviewJson(products, movements))
            root.put("cashClosures", JSONArray().apply {
                closures.sortedByDescending { it.closedAt }.forEach { put(serializeClosure(it)) }
            })
            root.put("selectedDayClosures", JSONArray().apply {
                closures.filter { it.dateKey == requestedDate }.sortedByDescending { it.closedAt }.forEach { put(serializeClosure(it)) }
            })
            root.put("selectedDaySessions", JSONArray().apply {
                sessions.filter { s ->
                    s.dateKey == requestedDate ||
                        (s.closedAt != null && MarketRepository.todayDateKey(s.closedAt) == requestedDate)
                }.sortedByDescending { it.openedAt }.forEach { put(serializeSession(it)) }
            })
            root.put("shrinkageReasons", JSONArray(MarketCatalog.shrinkageReasons))
            root.put("reduceReasons", JSONArray(MarketCatalog.reduceReasons))
            root.put("businessTypes", JSONArray(MarketCatalog.businessTypes))
        }

        return HttpResponse.json(200, root)
    }

    private suspend fun handleCreateSale(req: HttpRequest, user: UserEntity): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos de venta inválidos.")
        val activeSession = withContext(Dispatchers.IO) {
            repository.cashRegisterSessions.first().firstOrNull { it.isOpen }
        } ?: return HttpResponse.jsonError(400, "La caja está cerrada. Abre la caja antes de cobrar.")

        val itemsArr = json.optJSONArray("items") ?: return HttpResponse.jsonError(400, "El ticket está vacío.")
        val items = mutableListOf<Pair<Long, Double>>()
        for (i in 0 until itemsArr.length()) {
            val itemObj = itemsArr.optJSONObject(i) ?: continue
            val pid = itemObj.optLong("productId", -1L)
            val qty = itemObj.optDouble("quantity", 0.0)
            if (pid > 0L && qty.isFinite() && qty > 0.0) {
                items.add(pid to qty)
            }
        }
        if (items.isEmpty()) return HttpResponse.jsonError(400, "No hay productos válidos en el ticket.")

        val productsById = withContext(Dispatchers.IO) { repository.products.first().associateBy { it.id } }
        val subtotal = items.sumOf { (pid, qty) -> (productsById[pid]?.salePrice ?: 0.0) * qty }
        val requestedDiscount = json.optDouble("discountAmount", 0.0).takeIf { it.isFinite() } ?: 0.0
        val discount = if (user.role == UserRole.ADMIN) requestedDiscount.coerceIn(0.0, subtotal) else 0.0
        val finalTotal = (subtotal - discount).coerceAtLeast(0.0)
        val discountFactor = if (subtotal > 0.0) (subtotal - discount) / subtotal else 1.0

        val rawMethod = runCatching {
            PaymentMethod.valueOf(json.optString("paymentMethod", PaymentMethod.CASH.name).uppercase(Locale.US))
        }.getOrDefault(PaymentMethod.CASH)

        val (cashPortion, transferPortion) = when (rawMethod) {
            PaymentMethod.CASH -> finalTotal to 0.0
            PaymentMethod.TRANSFER -> 0.0 to finalTotal
            PaymentMethod.MIXED -> {
                val transfer = json.optDouble("transferAmount", 0.0).takeIf { it.isFinite() }?.coerceIn(0.0, finalTotal) ?: 0.0
                val cash = (finalTotal - transfer).coerceAtLeast(0.0)
                cash to transfer
            }
        }
        val effectiveMethod = when {
            transferPortion <= 0.004 -> PaymentMethod.CASH
            cashPortion <= 0.004 -> PaymentMethod.TRANSFER
            else -> PaymentMethod.MIXED
        }
        val accountId = json.optString("accountId", "").trim().takeIf { it.isNotBlank() }
        val account = accountId?.let { posAccountsManager.getAccount(it) }
        val rawNote = json.optString("note", "").trim().take(200)
        val note = if (account != null) {
            val prefix = "[${account.name}]"
            if (rawNote.startsWith(prefix)) rawNote else listOf(prefix, rawNote).filter { it.isNotBlank() }.joinToString(" ")
        } else {
            rawNote
        }
        val saleTs = System.currentTimeMillis()
        val result = withContext(Dispatchers.IO) {
            repository.recordCartSale(
                items = items,
                discountAmount = discount,
                note = note,
                dateKey = MarketRepository.todayDateKey(saleTs),
                performedBy = user.displayName,
                paymentMethod = effectiveMethod,
                cashAmount = cashPortion,
                transferAmount = transferPortion,
                saleTimestamp = saleTs
            )
        }
        return when (result) {
            is OperationResult.Success -> {
                if (accountId != null) {
                    posAccountsManager.deleteAccount(accountId)
                }
                onDataMutated(true)
                val ticketItems = JSONArray()
                items.forEach { (pid, qty) ->
                    val p = productsById[pid] ?: return@forEach
                    val effPrice = p.salePrice * discountFactor
                    ticketItems.put(
                        JSONObject()
                            .put("name", p.name)
                            .put("unit", p.unit)
                            .put("quantity", qty)
                            .put("unitPrice", effPrice)
                            .put("lineTotal", effPrice * qty)
                    )
                }
                val ticket = JSONObject()
                    .put("ticketNumber", "#${(saleTs % 100000L).toString().padStart(5, '0')}")
                    .put("timestamp", saleTs)
                    .put("cashierName", user.displayName)
                    .put("subtotal", subtotal)
                    .put("discountAmount", discount)
                    .put("total", finalTotal)
                    .put("paymentMethod", effectiveMethod.name)
                    .put("paymentMethodLabel", effectiveMethod.label)
                    .put("cashAmount", cashPortion)
                    .put("transferAmount", transferPortion)
                    .put("note", note)
                    .put("items", ticketItems)
                HttpResponse.json(200, JSONObject().put("message", result.message).put("ticket", ticket).put("sessionId", activeSession.id))
            }
            is OperationResult.Error -> HttpResponse.jsonError(400, result.message)
        }
    }

    private suspend fun handleOpenRegister(req: HttpRequest, user: UserEntity): HttpResponse {
        val json = parseBody(req) ?: JSONObject()
        val openingCash = json.optDouble("openingCash", 0.0).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
        val note = json.optString("note", "").trim().take(200)
        val res = withContext(Dispatchers.IO) { repository.openCashRegister(user, openingCash, note) }
        return res.fold(
            onSuccess = { session ->
                onDataMutated(true)
                HttpResponse.json(200, JSONObject().put("message", "Caja abierta.").put("session", serializeSession(session)))
            },
            onFailure = { HttpResponse.jsonError(400, it.message ?: "No se pudo abrir la caja.") }
        )
    }

    private suspend fun handleCloseRegister(req: HttpRequest, user: UserEntity): HttpResponse {
        val json = parseBody(req) ?: JSONObject()
        val todayKey = MarketRepository.todayDateKey()
        val activeSession = withContext(Dispatchers.IO) { repository.cashRegisterSessions.first().firstOrNull { it.isOpen } }
        val allMovs = withContext(Dispatchers.IO) { repository.allMovements.first() }
        val closures = withContext(Dispatchers.IO) { repository.cashClosures.first() }

        val todayClosures = closures.filter { it.dateKey == todayKey }
        val lastClosureAt = todayClosures.maxOfOrNull { it.closedAt }
        val startedAt = activeSession?.openedAt ?: lastClosureAt ?: FormatUtils.millisFromDateKey(todayKey)
        val now = System.currentTimeMillis()
        val windowMovs = if (activeSession != null) {
            allMovs.filter { it.timestamp >= activeSession.openedAt }
        } else if (lastClosureAt != null) {
            allMovs.filter { it.dateKey == todayKey && it.timestamp > lastClosureAt }
        } else {
            allMovs.filter { it.dateKey == todayKey }
        }

        val sales = windowMovs.filter { it.type == MovementType.SALE }
        val shrinkage = windowMovs.filter { it.type == MovementType.SHRINKAGE }
        val totalSales = sales.sumOf { it.totalAmount }
        val totalCost = sales.sumOf { it.quantity * it.unitCost }
        val totalShrinkage = shrinkage.sumOf { it.totalAmount }
        val netProfit = (totalSales - totalCost) - totalShrinkage
        val cashSales = sales.sumOf { if (it.cashAmount > 0.0 || it.transferAmount > 0.0) it.cashAmount else it.totalAmount }
        val openingCash = json.optDouble("openingCash", activeSession?.openingCash ?: 0.0)
            .takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: (activeSession?.openingCash ?: 0.0)
        val expected = openingCash + cashSales
        val counted = if (json.has("countedCash") && !json.isNull("countedCash")) {
            json.optDouble("countedCash", 0.0).takeIf { it.isFinite() && it >= 0.0 }
        } else null
        val diff = if (counted != null) counted - expected else 0.0
        val note = json.optString("note", "").trim().take(250)

        val productLines = sales.groupBy { Triple(it.productName, it.category, it.unit) }
            .map { (k, list) ->
                ClosureProductLine(k.first, k.second, k.third, list.sumOf { it.quantity }, list.sumOf { it.totalAmount }, list.sumOf { it.quantity * it.unitCost })
            }.sortedByDescending { it.totalAmount }

        val entity = CashClosureEntity(
            dateKey = todayKey,
            startedAt = startedAt,
            closedAt = now,
            closedByUserId = user.id,
            closedByName = user.displayName,
            openingCash = openingCash,
            totalSales = totalSales,
            totalCost = totalCost,
            totalShrinkage = totalShrinkage,
            netProfit = netProfit,
            saleTicketsCount = sales.map { it.timestamp }.distinct().size,
            saleItemsCount = sales.size,
            unitsSold = sales.sumOf { it.quantity },
            expectedCash = expected,
            countedCash = counted,
            difference = diff,
            breakdownJson = CashClosureCodec.encodeBreakdown(productLines),
            note = note
        )
        val saved = withContext(Dispatchers.IO) { repository.saveCashClosure(entity, user) }
        onDataMutated(true)
        return HttpResponse.json(200, JSONObject().put("message", "Cierre de caja guardado.").put("closure", serializeClosure(saved)))
    }

    private suspend fun handleCreateProduct(req: HttpRequest): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        val name = json.optString("name", "").trim()
        val category = json.optString("category", "Otros").trim().ifBlank { "Otros" }
        val unit = json.optString("unit", "pza").trim().ifBlank { "pza" }
        val cost = json.optDouble("costPrice", -1.0)
        val sale = json.optDouble("salePrice", -1.0)
        val stock = json.optDouble("stock", 0.0)
        val minStock = json.optDouble("minStock", 0.0)
        val notes = json.optString("notes", "").trim()
        if (!cost.isFinite() || !sale.isFinite() || !stock.isFinite() || !minStock.isFinite()) {
            return HttpResponse.jsonError(400, "Revisa los valores numéricos del producto.")
        }
        val photoBase64 = json.optString("photoBase64", "")
        var savedPhoto = ""
        var photoTs = 0L
        if (photoBase64.isNotBlank()) {
            saveBase64Photo(photoBase64).onSuccess {
                savedPhoto = it
                photoTs = System.currentTimeMillis()
            }.onFailure {
                return HttpResponse.jsonError(400, it.message ?: "No se pudo guardar la imagen.")
            }
        }
        val res = withContext(Dispatchers.IO) {
            repository.addProduct(name, category, unit, cost, sale, stock, minStock, notes, savedPhoto, photoTs)
        }
        return opResponse(res, notifySync = true)
    }

    private suspend fun handleUpdateProduct(id: Long, req: HttpRequest): HttpResponse {
        val existing = withContext(Dispatchers.IO) { repository.products.first().firstOrNull { it.id == id } }
            ?: return HttpResponse.jsonError(404, "Producto no encontrado.")
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        val removePhoto = json.optBoolean("removePhoto", false)
        val photoBase64 = json.optString("photoBase64", "")
        var imageFileName = existing.imageFileName
        var imageUpdatedAt = existing.imageUpdatedAt
        if (removePhoto) {
            imageFileName = ""
            imageUpdatedAt = System.currentTimeMillis()
        } else if (photoBase64.isNotBlank()) {
            saveBase64Photo(photoBase64).onSuccess {
                imageFileName = it
                imageUpdatedAt = System.currentTimeMillis()
            }.onFailure {
                return HttpResponse.jsonError(400, it.message ?: "No se pudo guardar la imagen.")
            }
        }
        val cost = json.optDouble("costPrice", existing.costPrice)
        val sale = json.optDouble("salePrice", existing.salePrice)
        val minStock = json.optDouble("minStock", existing.minStock)
        if (!cost.isFinite() || !sale.isFinite() || !minStock.isFinite()) {
            return HttpResponse.jsonError(400, "Valores numéricos inválidos.")
        }
        val updated = existing.copy(
            name = json.optString("name", existing.name).trim(),
            category = json.optString("category", existing.category).trim().ifBlank { existing.category },
            unit = json.optString("unit", existing.unit).trim().ifBlank { existing.unit },
            costPrice = cost,
            salePrice = sale,
            minStock = minStock,
            notes = json.optString("notes", existing.notes).trim(),
            imageFileName = imageFileName,
            imageUpdatedAt = imageUpdatedAt
        )
        val res = withContext(Dispatchers.IO) { repository.updateProduct(updated) }
        return opResponse(res, notifySync = true)
    }

    private suspend fun handleDeleteProduct(id: Long): HttpResponse {
        val existing = withContext(Dispatchers.IO) { repository.products.first().firstOrNull { it.id == id } }
            ?: return HttpResponse.jsonError(404, "Producto no encontrado.")
        val res = withContext(Dispatchers.IO) { repository.deleteProduct(existing, appContext) }
        return opResponse(res, notifySync = true)
    }

    private suspend fun handleCreateMovement(req: HttpRequest, user: UserEntity): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        val productId = json.optLong("productId", -1L)
        val type = runCatching {
            MovementType.valueOf(json.optString("type", "").uppercase(Locale.US))
        }.getOrNull() ?: return HttpResponse.jsonError(400, "Tipo de movimiento inválido.")
        val qty = json.optDouble("quantity", 0.0)
        if (!qty.isFinite() || qty <= 0.0) return HttpResponse.jsonError(400, "La cantidad debe ser mayor a cero.")
        val customPrice = if (json.has("customUnitPrice") && !json.isNull("customUnitPrice")) {
            json.optDouble("customUnitPrice").takeIf { it.isFinite() && it >= 0.0 }
        } else null
        val reason = json.optString("reason", "").trim()
        val dateKey = json.optString("dateKey", MarketRepository.todayDateKey())
            .takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: MarketRepository.todayDateKey()
        val res = withContext(Dispatchers.IO) {
            repository.recordMovement(
                productId = productId,
                type = type,
                quantity = qty,
                customUnitPrice = customPrice,
                reason = reason,
                dateKey = dateKey,
                performedBy = user.displayName
            )
        }
        return opResponse(res, notifySync = true)
    }

    private suspend fun handleUndoMovement(id: Long): HttpResponse {
        val mov = withContext(Dispatchers.IO) { repository.allMovements.first().firstOrNull { it.id == id } }
            ?: return HttpResponse.jsonError(404, "Movimiento no encontrado.")
        val res = withContext(Dispatchers.IO) { repository.undoMovement(mov) }
        return opResponse(res, notifySync = true)
    }

    private suspend fun handleCreateCategory(req: HttpRequest): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        return opResponse(withContext(Dispatchers.IO) { repository.addCategory(json.optString("name", "")) }, true)
    }

    private suspend fun handleRenameCategory(id: Long, req: HttpRequest): HttpResponse {
        val cat = withContext(Dispatchers.IO) { repository.categories.first().firstOrNull { it.id == id } }
            ?: return HttpResponse.jsonError(404, "Categoría no encontrada.")
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        return opResponse(withContext(Dispatchers.IO) { repository.renameCategory(cat, json.optString("name", "")) }, true)
    }

    private suspend fun handleDeleteCategory(id: Long): HttpResponse {
        val cat = withContext(Dispatchers.IO) { repository.categories.first().firstOrNull { it.id == id } }
            ?: return HttpResponse.jsonError(404, "Categoría no encontrada.")
        return opResponse(withContext(Dispatchers.IO) { repository.deleteCategory(cat) }, true)
    }

    private suspend fun handleCreateUnit(req: HttpRequest): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        return opResponse(withContext(Dispatchers.IO) { repository.addUnit(json.optString("name", "")) }, true)
    }

    private suspend fun handleRenameUnit(id: Long, req: HttpRequest): HttpResponse {
        val unit = withContext(Dispatchers.IO) { repository.units.first().firstOrNull { it.id == id } }
            ?: return HttpResponse.jsonError(404, "Unidad no encontrada.")
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        return opResponse(withContext(Dispatchers.IO) { repository.renameUnit(unit, json.optString("name", "")) }, true)
    }

    private suspend fun handleDeleteUnit(id: Long): HttpResponse {
        val unit = withContext(Dispatchers.IO) { repository.units.first().firstOrNull { it.id == id } }
            ?: return HttpResponse.jsonError(404, "Unidad no encontrada.")
        return opResponse(withContext(Dispatchers.IO) { repository.deleteUnit(unit) }, true)
    }

    private suspend fun handleCreateUser(req: HttpRequest): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        val res = withContext(Dispatchers.IO) {
            repository.createUser(
                username = json.optString("username", ""),
                displayName = json.optString("displayName", ""),
                rawPassword = json.optString("password", ""),
                role = UserRole.CASHIER
            )
        }
        return res.fold(
            onSuccess = {
                onDataMutated(true)
                HttpResponse.json(200, JSONObject().put("message", "Dependiente \"${it.displayName}\" creado."))
            },
            onFailure = { HttpResponse.jsonError(400, it.message ?: "No se pudo crear el usuario.") }
        )
    }

    private suspend fun handleUpdateUser(id: Long, req: HttpRequest): HttpResponse {
        val target = withContext(Dispatchers.IO) { repository.users.first().firstOrNull { it.id == id } }
            ?: return HttpResponse.jsonError(404, "Usuario no encontrado.")
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        val newPassword = json.optString("newPassword", "").takeIf { it.isNotBlank() }
        val res = withContext(Dispatchers.IO) {
            repository.updateUserProfile(
                user = target,
                newDisplayName = json.optString("displayName", target.displayName),
                newPassword = newPassword,
                isActive = json.optBoolean("isActive", target.isActive)
            )
        }
        return opResponse(res, notifySync = true)
    }

    private suspend fun handleDeleteUser(id: Long, actingAdmin: UserEntity): HttpResponse {
        val target = withContext(Dispatchers.IO) { repository.users.first().firstOrNull { it.id == id } }
            ?: return HttpResponse.jsonError(404, "Usuario no encontrado.")
        if (target.id == actingAdmin.id) {
            return HttpResponse.jsonError(400, "No puedes eliminar tu propio perfil activo.")
        }
        return opResponse(withContext(Dispatchers.IO) { repository.deleteUser(target) }, true)
    }

    private suspend fun handleUpdateBusiness(req: HttpRequest): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        val cur = settingsRepository.settings.value
        settingsRepository.updateSettings(
            cur.copy(
                businessName = json.optString("businessName", cur.businessName),
                businessType = json.optString("businessType", cur.businessType),
                ownerName = json.optString("ownerName", cur.ownerName),
                phone = json.optString("phone", cur.phone),
                address = json.optString("address", cur.address)
            ),
            bumpBusinessTimestamp = true
        )
        onDataMutated(true)
        return HttpResponse.json(200, JSONObject().put("message", "Datos del negocio actualizados."))
    }

    private suspend fun handleUpdateAppearance(req: HttpRequest): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        if (json.has("themeMode")) {
            val mode = runCatching { ThemeMode.valueOf(json.optString("themeMode").uppercase(Locale.US)) }
                .getOrNull() ?: return HttpResponse.jsonError(400, "Tema inválido.")
            settingsRepository.updateThemeMode(mode)
        }
        var changedCurrency = false
        if (json.has("currencySymbol")) {
            val code = json.optString("currencySymbol").trim().uppercase(Locale.US)
            if (code in MarketCatalog.currencies) {
                settingsRepository.updateCurrency(code)
                changedCurrency = true
            }
        }
        onDataMutated(changedCurrency)
        return HttpResponse.json(200, JSONObject().put("message", "Apariencia actualizada."))
    }

    private suspend fun handleRenewLicense(req: HttpRequest): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        val masterPassword = json.optString("masterPassword", "")
        if (!settingsRepository.verifyAdminPassword(masterPassword)) {
            return HttpResponse.jsonError(403, "Contraseña maestra incorrecta. Solo el dueño puede renovar la licencia.")
        }
        if (json.has("customDays") && !json.isNull("customDays")) {
            val days = json.optInt("customDays", -1)
            if (!settingsRepository.renewLicenseAddDays(days)) {
                return HttpResponse.jsonError(400, "Introduce una cantidad válida de días entre 1 y 36500.")
            }
            onDataMutated(false)
            return HttpResponse.json(200, JSONObject().put("message", "Licencia actualizada (+$days día(s))."))
        }
        val plan = LicensePlan.fromCodeOrName(json.optString("plan", ""))
        settingsRepository.renewLicense(plan)
        onDataMutated(false)
        return HttpResponse.json(200, JSONObject().put("message", "Licencia renovada: ${plan.label}."))
    }

    private fun handleVerifyDeveloper(req: HttpRequest): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        val masterPassword = json.optString("masterPassword", "")
        if (!settingsRepository.verifyAdminPassword(masterPassword)) {
            return HttpResponse.jsonError(403, "Contraseña maestra incorrecta. Solo el dueño puede acceder a Desarrollador.")
        }
        val s = settingsRepository.settings.value
        return HttpResponse.json(
            200,
            JSONObject()
                .put("ok", true)
                .put("storeModeEnabled", s.storeModeEnabled)
                .put("restaurantModeEnabled", s.restaurantModeEnabled)
        )
    }

    private fun handleUpdateDeveloperModes(req: HttpRequest): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        val masterPassword = json.optString("masterPassword", "")
        if (!settingsRepository.verifyAdminPassword(masterPassword)) {
            return HttpResponse.jsonError(403, "Contraseña maestra incorrecta. Solo el dueño puede modificar estos ajustes.")
        }
        val storeEnabled = json.optBoolean("storeModeEnabled", false)
        val restaurantEnabled = json.optBoolean("restaurantModeEnabled", false)
        settingsRepository.setDeveloperModes(storeEnabled, restaurantEnabled)
        onDataMutated(false)
        val label = when {
            storeEnabled && restaurantEnabled -> "Modo Tienda + Modo Restaurante"
            storeEnabled -> "Modo Tienda"
            restaurantEnabled -> "Modo Restaurante"
            else -> "Modo Estándar"
        }
        return HttpResponse.json(200, JSONObject().put("message", "Configuración de Desarrollador guardada: $label."))
    }

    private suspend fun handleCreatePosAccount(req: HttpRequest): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        val kind = PosAccountKind.fromCode(json.optString("kind", PosAccountKind.CLIENT.code))
        val settings = settingsRepository.settings.value
        val allowed = (kind == PosAccountKind.CLIENT && settings.storeModeEnabled) ||
            (kind == PosAccountKind.TABLE && settings.restaurantModeEnabled)
        if (!allowed) {
            return HttpResponse.jsonError(400, "El modo ${kind.singularLabel} no está habilitado.")
        }
        val customName = json.optString("name", "").trim()
        val created = posAccountsManager.createAccount(kind, customName)
        onDataMutated(false)
        val productsById = withContext(Dispatchers.IO) { repository.products.first().associateBy { it.id } }
        val resp = JSONObject()
            .put("message", "${created.name} abierto.")
            .put("accountId", created.id)
            .put("posAccounts", posAccountsManager.toJsonArray(productsById))
        return HttpResponse.json(200, resp)
    }

    private suspend fun handleUpdatePosAccount(id: String, req: HttpRequest, user: UserEntity): HttpResponse {
        val json = parseBody(req) ?: return HttpResponse.jsonError(400, "Datos inválidos.")
        val existing = posAccountsManager.getAccount(id)
            ?: return HttpResponse.jsonError(404, "La cuenta ya no existe.")
        val items: Map<Long, Double>? = if (json.has("items") && !json.isNull("items")) {
            val map = linkedMapOf<Long, Double>()
            val arr = json.optJSONArray("items")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val pid = obj.optLong("productId", -1L)
                    val qty = obj.optDouble("quantity", 0.0)
                    if (pid > 0L && qty.isFinite() && qty > 0.0001) map[pid] = qty
                }
            }
            map
        } else null

        val nextDiscount: Double? = if (json.has("discount") && user.role == UserRole.ADMIN) {
            json.optDouble("discount", 0.0).takeIf { it.isFinite() }?.coerceAtLeast(0.0)
        } else null

        val nextNote: String? = if (json.has("note")) json.optString("note", "").take(200) else null
        val nextName: String? = if (json.has("name")) json.optString("name", "").trim().take(40) else null
        val nextPaymentMethod: PaymentMethod? = if (json.has("paymentMethod")) {
            runCatching {
                PaymentMethod.valueOf(json.optString("paymentMethod", existing.paymentMethod.name).uppercase(Locale.US))
            }.getOrNull()
        } else null
        val nextTransfer = if (json.has("splitTransferInput")) json.optString("splitTransferInput", "") else null
        val nextCash = if (json.has("splitCashInput")) json.optString("splitCashInput", "") else null

        posAccountsManager.updateAccount(
            id = id,
            items = items,
            name = nextName,
            discount = nextDiscount,
            note = nextNote,
            paymentMethod = nextPaymentMethod,
            splitTransferInput = nextTransfer,
            splitCashInput = nextCash
        )
        onDataMutated(false)
        return HttpResponse.json(200, JSONObject().put("ok", true))
    }

    private fun handleDeletePosAccount(id: String): HttpResponse {
        val target = posAccountsManager.getAccount(id)
        val removed = posAccountsManager.deleteAccount(id)
        if (!removed) {
            return HttpResponse.jsonError(404, "La cuenta ya no existe.")
        }
        onDataMutated(false)
        return HttpResponse.json(200, JSONObject().put("message", "${target?.name ?: "Cuenta"} eliminada."))
    }

    private suspend fun handleExportBackup(): HttpResponse {
        val jsonStr = withContext(Dispatchers.IO) {
            val payload = repository.buildBackupPayload(settingsRepository.settings.value, appContext, includePhotos = true)
            BackupManager.exportToJson(payload)
        }
        val fileName = BackupManager.suggestedFileName()
        return HttpResponse.bytes(
            statusCode = 200,
            contentType = "application/json; charset=utf-8",
            data = jsonStr.toByteArray(Charsets.UTF_8),
            extraHeaders = mapOf("Content-Disposition" to "attachment; filename=\"$fileName\"")
        )
    }

    private suspend fun handleClearMovements(): HttpResponse {
        return opResponse(withContext(Dispatchers.IO) { repository.clearAllMovements() }, true)
    }

    private suspend fun handleResetAll(): HttpResponse {
        return opResponse(withContext(Dispatchers.IO) { repository.resetAllData() }, true)
    }

    private fun saveBase64Photo(rawDataOrBase64: String): Result<String> = runCatching {
        val cleanB64 = if (rawDataOrBase64.contains(",")) rawDataOrBase64.substringAfter(",") else rawDataOrBase64
        val bytes = Base64.decode(cleanB64.trim(), Base64.DEFAULT)
        require(bytes.isNotEmpty() && bytes.size <= 4 * 1024 * 1024) { "La imagen debe pesar menos de 4 MB." }
        val tmpDir = File(appContext.cacheDir, "web_uploads").apply { mkdirs() }
        val tmpFile = File(tmpDir, "upload_${UUID.randomUUID()}.img")
        tmpFile.writeBytes(bytes)
        ProductPhotoManager.savePhotoFromFile(appContext, tmpFile).getOrElse {
            runCatching { tmpFile.delete() }
            throw it
        }
    }

    private fun opResponse(result: OperationResult, notifySync: Boolean): HttpResponse {
        return when (result) {
            is OperationResult.Success -> {
                onDataMutated(notifySync)
                HttpResponse.json(200, JSONObject().put("message", result.message))
            }
            is OperationResult.Error -> HttpResponse.jsonError(400, result.message)
        }
    }

    private fun parseBody(req: HttpRequest): JSONObject? {
        return runCatching { JSONObject(req.bodyText().ifBlank { "{}" }) }.getOrNull()
    }

    private fun serializeSettings(s: BusinessSettings, now: Long): JSONObject {
        return JSONObject()
            .put("businessName", s.businessName)
            .put("businessType", s.businessType)
            .put("ownerName", s.ownerName)
            .put("phone", s.phone)
            .put("address", s.address)
            .put("currencySymbol", s.currencySymbol)
            .put("themeMode", s.themeMode.name)
            .put("licensePlanCode", s.licensePlan.code)
            .put("licensePlanLabel", s.licenseDisplayLabel)
            .put("licenseCustomLabel", s.licenseCustomLabel)
            .put("licenseIsPro", s.licensePlan.isPro || s.licenseExpiresAt == null)
            .put("licenseExpiresAt", s.licenseExpiresAt ?: JSONObject.NULL)
            .put("licenseRemainingMillis", s.remainingLicenseMillis(now) ?: JSONObject.NULL)
            .put("storeModeEnabled", s.storeModeEnabled)
            .put("restaurantModeEnabled", s.restaurantModeEnabled)
    }

    private fun serializeProduct(p: ProductEntity, includeCost: Boolean): JSONObject {
        return JSONObject()
            .put("id", p.id)
            .put("name", p.name)
            .put("category", p.category)
            .put("unit", p.unit)
            .put("salePrice", p.salePrice)
            .put("stock", p.stock)
            .put("minStock", p.minStock)
            .put("notes", p.notes)
            .put("imageFileName", p.imageFileName)
            .put("isLowStock", p.isLowStock)
            .put("isOutOfStock", p.isOutOfStock)
            .apply {
                if (includeCost) {
                    put("costPrice", p.costPrice)
                    put("unitProfit", p.unitProfit)
                    put("marginPercent", p.marginPercent)
                    put("stockCostValue", p.stockCostValue)
                    put("stockSaleValue", p.stockSaleValue)
                }
            }
    }

    private fun serializeMovement(m: MovementEntity): JSONObject {
        return JSONObject()
            .put("id", m.id)
            .put("productId", m.productId ?: JSONObject.NULL)
            .put("productName", m.productName)
            .put("category", m.category)
            .put("unit", m.unit)
            .put("type", m.type.name)
            .put("typeLabel", m.type.label)
            .put("typeBadge", m.type.badge)
            .put("isOutgoing", m.type.isOutgoing)
            .put("quantity", m.quantity)
            .put("unitCost", m.unitCost)
            .put("unitPrice", m.unitPrice)
            .put("totalAmount", m.totalAmount)
            .put("profit", m.profit)
            .put("reason", m.reason)
            .put("dateKey", m.dateKey)
            .put("timestamp", m.timestamp)
            .put("performedBy", m.performedBy)
            .put("paymentMethod", m.paymentMethod.name)
            .put("paymentMethodLabel", m.paymentMethod.label)
            .put("cashAmount", m.cashAmount)
            .put("transferAmount", m.transferAmount)
    }

    private fun serializeSession(s: com.example.data.CashRegisterSessionEntity): JSONObject {
        return JSONObject()
            .put("id", s.id)
            .put("dateKey", s.dateKey)
            .put("openedAt", s.openedAt)
            .put("openedByName", s.openedByName)
            .put("openedByRole", s.openedByRole.name)
            .put("openingCash", s.openingCash)
            .put("openingNote", s.openingNote)
            .put("isOpen", s.isOpen)
            .put("closedAt", s.closedAt ?: JSONObject.NULL)
            .put("closedByName", s.closedByName)
            .put("totalSales", s.totalSales)
            .put("expectedCash", s.expectedCash)
            .put("countedCash", s.countedCash ?: JSONObject.NULL)
            .put("difference", s.difference)
            .put("closingNote", s.closingNote)
    }

    private fun serializeClosure(c: CashClosureEntity): JSONObject {
        val lines = JSONArray()
        CashClosureCodec.decodeBreakdown(c.breakdownJson).forEach { l ->
            lines.put(
                JSONObject()
                    .put("productName", l.productName)
                    .put("category", l.category)
                    .put("unit", l.unit)
                    .put("quantity", l.quantity)
                    .put("totalAmount", l.totalAmount)
                    .put("totalCost", l.totalCost)
            )
        }
        return JSONObject()
            .put("id", c.id)
            .put("dateKey", c.dateKey)
            .put("startedAt", c.startedAt)
            .put("closedAt", c.closedAt)
            .put("closedByName", c.closedByName)
            .put("openingCash", c.openingCash)
            .put("totalSales", c.totalSales)
            .put("totalCost", c.totalCost)
            .put("totalShrinkage", c.totalShrinkage)
            .put("netProfit", c.netProfit)
            .put("saleTicketsCount", c.saleTicketsCount)
            .put("saleItemsCount", c.saleItemsCount)
            .put("unitsSold", c.unitsSold)
            .put("expectedCash", c.expectedCash)
            .put("countedCash", c.countedCash ?: JSONObject.NULL)
            .put("difference", c.difference)
            .put("note", c.note)
            .put("productBreakdown", lines)
    }

    private fun buildClosurePreviewJson(
        todayKey: String,
        activeSession: com.example.data.CashRegisterSessionEntity?,
        allMovs: List<MovementEntity>,
        closures: List<CashClosureEntity>
    ): JSONObject {
        val todayClosures = closures.filter { it.dateKey == todayKey }
        val lastClosureAt = todayClosures.maxOfOrNull { it.closedAt }
        val startedAt = activeSession?.openedAt ?: lastClosureAt ?: FormatUtils.millisFromDateKey(todayKey)
        val windowMovs = if (activeSession != null) {
            allMovs.filter { it.timestamp >= activeSession.openedAt }
        } else if (lastClosureAt != null) {
            allMovs.filter { it.dateKey == todayKey && it.timestamp > lastClosureAt }
        } else {
            allMovs.filter { it.dateKey == todayKey }
        }
        val sales = windowMovs.filter { it.type == MovementType.SALE }
        val shrinkage = windowMovs.filter { it.type == MovementType.SHRINKAGE }
        val totalSales = sales.sumOf { it.totalAmount }
        val cashSales = sales.sumOf { if (it.cashAmount > 0.0 || it.transferAmount > 0.0) it.cashAmount else it.totalAmount }
        val transferSales = sales.sumOf { it.transferAmount }
        val openingCash = activeSession?.openingCash ?: 0.0
        return JSONObject()
            .put("startedAt", startedAt)
            .put("openingCash", openingCash)
            .put("totalSales", totalSales)
            .put("cashSales", cashSales)
            .put("transferSales", transferSales)
            .put("expectedCash", openingCash + cashSales)
            .put("saleTicketsCount", sales.map { it.timestamp }.distinct().size)
            .put("saleItemsCount", sales.size)
            .put("unitsSold", sales.sumOf { it.quantity })
            .put("totalShrinkage", shrinkage.sumOf { it.totalAmount })
    }

    private data class SummaryCalc(
        val salesRevenue: Double,
        val cogs: Double,
        val grossProfit: Double,
        val shrinkageCost: Double,
        val shrinkageUnits: Double,
        val netProfit: Double,
        val restockCost: Double,
        val saleCount: Int,
        val shrinkageCount: Int,
        val movementCount: Int,
        val cashSales: Double,
        val transferSales: Double
    )

    private fun buildSummary(dateKey: String, movements: List<MovementEntity>): SummaryCalc {
        var sales = 0.0; var cogs = 0.0; var shrink = 0.0; var shrinkUnits = 0.0
        var restock = 0.0; var saleCount = 0; var shrinkCount = 0; var cash = 0.0; var transfer = 0.0
        movements.forEach { m ->
            when (m.type) {
                MovementType.SALE -> {
                    sales += m.totalAmount; cogs += m.quantity * m.unitCost; saleCount++
                    cash += if (m.cashAmount > 0.0 || m.transferAmount > 0.0) m.cashAmount else m.totalAmount
                    transfer += m.transferAmount
                }
                MovementType.SHRINKAGE -> { shrink += m.totalAmount; shrinkUnits += m.quantity; shrinkCount++ }
                MovementType.RESTOCK -> restock += m.totalAmount
                else -> Unit
            }
        }
        val gross = sales - cogs
        return SummaryCalc(sales, cogs, gross, shrink, shrinkUnits, gross - shrink, restock, saleCount, shrinkCount, movements.size, cash, transfer)
    }

    private fun buildSummaryJson(dateKey: String, movements: List<MovementEntity>): JSONObject {
        val s = buildSummary(dateKey, movements)
        return JSONObject()
            .put("dateKey", dateKey)
            .put("salesRevenue", s.salesRevenue)
            .put("costOfGoodsSold", s.cogs)
            .put("grossProfit", s.grossProfit)
            .put("shrinkageCost", s.shrinkageCost)
            .put("shrinkageUnits", s.shrinkageUnits)
            .put("netProfit", s.netProfit)
            .put("restockCost", s.restockCost)
            .put("saleCount", s.saleCount)
            .put("shrinkageCount", s.shrinkageCount)
            .put("movementCount", s.movementCount)
            .put("cashSales", s.cashSales)
            .put("transferSales", s.transferSales)
            .put("profitMarginPercent", if (s.salesRevenue > 0.0) (s.netProfit / s.salesRevenue) * 100.0 else 0.0)
    }

    private fun buildShrinkageByReasonJson(movements: List<MovementEntity>): JSONArray {
        val mermas = movements.filter { it.type == MovementType.SHRINKAGE }
        val total = mermas.sumOf { it.totalAmount }.coerceAtLeast(0.01)
        val arr = JSONArray()
        mermas.groupBy { it.reason.ifBlank { "Sin motivo" } }
            .map { (reason, list) -> Triple(reason, list.sumOf { it.totalAmount }, list.size to list.sumOf { it.quantity }) }
            .sortedByDescending { it.second }
            .forEach { (reason, cost, meta) ->
                arr.put(JSONObject().put("reason", reason).put("cost", cost).put("count", meta.first).put("quantity", meta.second).put("share", (cost / total).coerceIn(0.0, 1.0)))
            }
        return arr
    }

    private fun buildTopProductsJson(movements: List<MovementEntity>): JSONArray {
        val arr = JSONArray()
        movements.filter { it.type == MovementType.SALE }
            .groupBy { it.productName to it.unit }
            .map { (k, list) -> JSONObject().put("productName", k.first).put("unit", k.second).put("quantity", list.sumOf { it.quantity }).put("revenue", list.sumOf { it.totalAmount }).put("profit", list.sumOf { it.profit }) }
            .sortedByDescending { it.optDouble("revenue", 0.0) }
            .take(5)
            .forEach { arr.put(it) }
        return arr
    }

    private fun buildOverviewJson(products: List<ProductEntity>, movements: List<MovementEntity>): JSONObject {
        val invCost = products.sumOf { it.stockCostValue }
        val invSale = products.sumOf { it.stockSaleValue }
        val sales = movements.filter { it.type == MovementType.SALE }
        val lifeSales = sales.sumOf { it.totalAmount }
        val lifeCogs = sales.sumOf { it.quantity * it.unitCost }
        val lifeShrink = movements.filter { it.type == MovementType.SHRINKAGE }.sumOf { it.totalAmount }
        return JSONObject()
            .put("productCount", products.size)
            .put("totalUnits", products.sumOf { it.stock })
            .put("inventoryCostValue", invCost)
            .put("inventorySaleValue", invSale)
            .put("potentialProfit", invSale - invCost)
            .put("lowStockCount", products.count { it.isLowStock })
            .put("outOfStockCount", products.count { it.isOutOfStock })
            .put("lifetimeSales", lifeSales)
            .put("lifetimeShrinkage", lifeShrink)
            .put("lifetimeNetProfit", (lifeSales - lifeCogs) - lifeShrink)
            .put("totalMovementCount", movements.size)
    }
}
