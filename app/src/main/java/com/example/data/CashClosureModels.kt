package com.example.data

import org.json.JSONArray
import org.json.JSONObject

data class ClosureProductLine(
    val productName: String,
    val category: String,
    val unit: String,
    val quantity: Double,
    val totalAmount: Double,
    val totalCost: Double = 0.0
)

data class ClosureCategoryLine(
    val category: String,
    val units: Double,
    val totalAmount: Double
)

data class CashClosurePreview(
    val dateKey: String,
    val startedAt: Long,
    val endedAt: Long,
    val hasPreviousClosureToday: Boolean,
    val saleTicketsCount: Int,
    val saleItemsCount: Int,
    val unitsSold: Double,
    val totalSales: Double,
    val totalCost: Double,
    val totalShrinkage: Double,
    val netProfit: Double,
    val fullDayTotalSales: Double,
    val openingCash: Double = 0.0,
    val productBreakdown: List<ClosureProductLine>,
    val categoryBreakdown: List<ClosureCategoryLine>
)

object CashClosureCodec {
    fun encodeBreakdown(items: List<ClosureProductLine>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("name", item.productName)
                    put("category", item.category)
                    put("unit", item.unit)
                    put("qty", item.quantity)
                    put("amount", item.totalAmount)
                    put("cost", item.totalCost)
                }
            )
        }
        return arr.toString()
    }

    fun decodeBreakdown(json: String): List<ClosureProductLine> {
        return runCatching {
            val arr = JSONArray(json)
            val list = mutableListOf<ClosureProductLine>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    ClosureProductLine(
                        productName = obj.optString("name", "Producto"),
                        category = obj.optString("category", "Otros"),
                        unit = obj.optString("unit", "u"),
                        quantity = obj.optDouble("qty", 0.0),
                        totalAmount = obj.optDouble("amount", 0.0),
                        totalCost = obj.optDouble("cost", 0.0)
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}
