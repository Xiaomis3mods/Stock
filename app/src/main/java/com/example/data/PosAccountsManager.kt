package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

enum class PosAccountKind(
    val code: String,
    val singularLabel: String,
    val pluralLabel: String
) {
    CLIENT("CLIENT", "Cliente", "Clientes"),
    TABLE("TABLE", "Mesa", "Mesas");

    companion object {
        fun fromCode(raw: String?): PosAccountKind {
            return entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: CLIENT
        }
    }
}

data class PosAccount(
    val id: String,
    val kind: PosAccountKind,
    val number: Int,
    val name: String,
    val items: Map<Long, Double> = emptyMap(),
    val discount: Double = 0.0,
    val note: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val splitTransferInput: String = "",
    val splitCashInput: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val itemCount: Int get() = items.size
    val totalUnits: Double get() = items.values.sum()

    fun subtotal(productsById: Map<Long, ProductEntity>): Double {
        return items.entries.sumOf { (id, qty) ->
            (productsById[id]?.salePrice ?: 0.0) * qty
        }
    }

    fun total(productsById: Map<Long, ProductEntity>): Double {
        val sub = subtotal(productsById)
        val disc = discount.coerceIn(0.0, sub)
        return (sub - disc).coerceAtLeast(0.0)
    }
}

/**
 * Thread-safe persistent store for concurrent open POS accounts (Clientes / Mesas),
 * shared in real time between Android UI and the embedded local web server.
 * Stored in SharedPreferences so existing Room schemas remain untouched.
 */
class PosAccountsManager(
    context: Context,
    private val onAccountsChanged: () -> Unit = {}
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val _accounts = MutableStateFlow(loadAccountsLocked())
    val accounts: StateFlow<List<PosAccount>> = _accounts.asStateFlow()

    fun setOnAccountsChangedListener(listener: () -> Unit) {
        synchronized(lock) {
            onChangedCallback = listener
        }
    }

    private var onChangedCallback: () -> Unit = onAccountsChanged

    fun getAccount(id: String): PosAccount? = synchronized(lock) {
        _accounts.value.firstOrNull { it.id == id }
    }

    fun createAccount(kind: PosAccountKind, customName: String = ""): PosAccount {
        val created = synchronized(lock) {
            val current = _accounts.value.toMutableList()
            val usedNumbers = current.filter { it.kind == kind }.map { it.number }.toSet()
            var nextNum = 1
            while (nextNum in usedNumbers) nextNum++
            val cleanName = customName.trim().take(40).ifBlank { "${kind.singularLabel} $nextNum" }
            val now = System.currentTimeMillis()
            val acc = PosAccount(
                id = "${kind.code.lowercase(Locale.US)}_${UUID.randomUUID().toString().take(8)}",
                kind = kind,
                number = nextNum,
                name = cleanName,
                createdAt = now,
                updatedAt = now
            )
            current.add(acc)
            persistLocked(current)
            acc
        }
        notifyChanged()
        return created
    }

    fun updateItems(id: String, items: Map<Long, Double>): PosAccount? {
        val cleanItems = items.filter { (pid, qty) -> pid > 0L && qty.isFinite() && qty > 0.0001 }
        var updated: PosAccount? = null
        synchronized(lock) {
            val current = _accounts.value.toMutableList()
            val idx = current.indexOfFirst { it.id == id }
            if (idx < 0) return null
            val next = current[idx].copy(items = cleanItems, updatedAt = System.currentTimeMillis())
            current[idx] = next
            persistLocked(current)
            updated = next
        }
        notifyChanged()
        return updated
    }

    fun updateAccount(
        id: String,
        items: Map<Long, Double>? = null,
        name: String? = null,
        discount: Double? = null,
        note: String? = null,
        paymentMethod: PaymentMethod? = null,
        splitTransferInput: String? = null,
        splitCashInput: String? = null
    ): PosAccount? {
        var updated: PosAccount? = null
        synchronized(lock) {
            val current = _accounts.value.toMutableList()
            val idx = current.indexOfFirst { it.id == id }
            if (idx < 0) return null
            val existing = current[idx]
            val nextItems = items?.filter { (pid, qty) -> pid > 0L && qty.isFinite() && qty > 0.0001 }
                ?: existing.items
            val nextName = name?.trim()?.take(40)?.ifBlank { existing.name } ?: existing.name
            val nextDiscount = discount?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: existing.discount
            val nextNote = note?.take(200) ?: existing.note
            val next = existing.copy(
                name = nextName,
                items = nextItems,
                discount = nextDiscount,
                note = nextNote,
                paymentMethod = paymentMethod ?: existing.paymentMethod,
                splitTransferInput = splitTransferInput ?: existing.splitTransferInput,
                splitCashInput = splitCashInput ?: existing.splitCashInput,
                updatedAt = System.currentTimeMillis()
            )
            current[idx] = next
            persistLocked(current)
            updated = next
        }
        notifyChanged()
        return updated
    }

    fun deleteAccount(id: String): Boolean {
        val removed = synchronized(lock) {
            val current = _accounts.value.toMutableList()
            val didRemove = current.removeAll { it.id == id }
            if (didRemove) {
                persistLocked(current)
            }
            didRemove
        }
        if (removed) notifyChanged()
        return removed
    }

    fun clearAllAccounts() {
        val hadAny = synchronized(lock) {
            val current = _accounts.value
            if (current.isEmpty()) false
            else {
                persistLocked(emptyList())
                true
            }
        }
        if (hadAny) notifyChanged()
    }

    fun toJsonArray(productsById: Map<Long, ProductEntity>): JSONArray {
        val snapshot = synchronized(lock) { _accounts.value }
        return JSONArray().apply {
            snapshot.forEach { acc ->
                val sub = acc.subtotal(productsById)
                val disc = acc.discount.coerceIn(0.0, sub)
                val total = (sub - disc).coerceAtLeast(0.0)
                val itemsArr = JSONArray()
                acc.items.entries.forEach { (pid, qty) ->
                    val prod = productsById[pid]
                    itemsArr.put(
                        JSONObject()
                            .put("productId", pid)
                            .put("quantity", qty)
                            .put("name", prod?.name ?: "Producto #$pid")
                            .put("unit", prod?.unit ?: "u.")
                            .put("salePrice", prod?.salePrice ?: 0.0)
                            .put("lineTotal", (prod?.salePrice ?: 0.0) * qty)
                    )
                }
                put(
                    JSONObject()
                        .put("id", acc.id)
                        .put("kind", acc.kind.code)
                        .put("number", acc.number)
                        .put("name", acc.name)
                        .put("items", itemsArr)
                        .put("itemCount", acc.itemCount)
                        .put("totalUnits", acc.totalUnits)
                        .put("discount", disc)
                        .put("subtotal", sub)
                        .put("total", total)
                        .put("note", acc.note)
                        .put("paymentMethod", acc.paymentMethod.name)
                        .put("splitTransferInput", acc.splitTransferInput)
                        .put("splitCashInput", acc.splitCashInput)
                        .put("createdAt", acc.createdAt)
                        .put("updatedAt", acc.updatedAt)
                )
            }
        }
    }

    private fun notifyChanged() {
        val cb = synchronized(lock) { onChangedCallback }
        cb()
    }

    private fun persistLocked(list: List<PosAccount>) {
        val arr = JSONArray()
        list.forEach { acc ->
            val itemsObj = JSONObject()
            acc.items.forEach { (pid, qty) -> itemsObj.put(pid.toString(), qty) }
            arr.put(
                JSONObject()
                    .put("id", acc.id)
                    .put("kind", acc.kind.code)
                    .put("number", acc.number)
                    .put("name", acc.name)
                    .put("items", itemsObj)
                    .put("discount", acc.discount)
                    .put("note", acc.note)
                    .put("paymentMethod", acc.paymentMethod.name)
                    .put("splitTransferInput", acc.splitTransferInput)
                    .put("splitCashInput", acc.splitCashInput)
                    .put("createdAt", acc.createdAt)
                    .put("updatedAt", acc.updatedAt)
            )
        }
        prefs.edit().putString(KEY_ACCOUNTS, arr.toString()).apply()
        _accounts.value = list.toList()
    }

    private fun loadAccountsLocked(): List<PosAccount> {
        val raw = prefs.getString(KEY_ACCOUNTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val result = mutableListOf<PosAccount>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isBlank()) continue
                val kind = PosAccountKind.fromCode(obj.optString("kind"))
                val number = obj.optInt("number", i + 1).coerceAtLeast(1)
                val name = obj.optString("name").trim().ifBlank { "${kind.singularLabel} $number" }
                val itemsMap = linkedMapOf<Long, Double>()
                val itemsObj = obj.optJSONObject("items")
                if (itemsObj != null) {
                    val keys = itemsObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val pid = key.toLongOrNull() ?: continue
                        val qty = itemsObj.optDouble(key, 0.0)
                        if (pid > 0L && qty.isFinite() && qty > 0.0001) {
                            itemsMap[pid] = qty
                        }
                    }
                }
                val pm = runCatching {
                    PaymentMethod.valueOf(obj.optString("paymentMethod", PaymentMethod.CASH.name))
                }.getOrDefault(PaymentMethod.CASH)
                result.add(
                    PosAccount(
                        id = id,
                        kind = kind,
                        number = number,
                        name = name,
                        items = itemsMap,
                        discount = obj.optDouble("discount", 0.0).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0,
                        note = obj.optString("note", "").take(200),
                        paymentMethod = pm,
                        splitTransferInput = obj.optString("splitTransferInput", ""),
                        splitCashInput = obj.optString("splitCashInput", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val PREFS_NAME = "mercadito_pos_accounts"
        private const val KEY_ACCOUNTS = "open_accounts_json"
    }
}
