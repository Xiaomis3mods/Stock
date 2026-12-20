package com.example.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Egg
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val spanishLocale = Locale("es", "MX")

    fun currency(amount: Double, symbol: String): String {
        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        val sign = if (amount < 0) "-" else ""
        val code = if (symbol.uppercase(Locale.US) == "USD") "USD" else "CUP"
        return "$sign${formatter.format(kotlin.math.abs(amount))} $code"
    }

    fun quantity(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }

    fun percent(value: Double): String {
        return String.format(Locale.US, "%.0f%%", value)
    }

    fun dateKeyToDisplay(dateKey: String, todayKey: String): String {
        val date = parseDateKey(dateKey) ?: return dateKey
        val formatted = SimpleDateFormat("EEE, d MMM yyyy", spanishLocale).format(date)
            .replace(".", "")
            .replaceFirstChar { it.titlecase(spanishLocale) }
        return if (dateKey == todayKey) "Hoy · $formatted" else formatted
    }

    fun dateKeyToFullSpanish(dateKey: String): String {
        val date = parseDateKey(dateKey) ?: return dateKey
        return SimpleDateFormat("d 'de' MMMM 'de' yyyy", spanishLocale).format(date)
    }

    fun dateKeyToShortDay(dateKey: String): String {
        val date = parseDateKey(dateKey) ?: return dateKey
        return SimpleDateFormat("EEE", spanishLocale).format(date)
            .replace(".", "")
            .take(3)
            .replaceFirstChar { it.titlecase(spanishLocale) }
    }

    fun timeOnly(timestamp: Long): String {
        return SimpleDateFormat("HH:mm", Locale.US).format(Date(timestamp))
    }

    fun parseDateKey(dateKey: String): Date? {
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
        }.getOrNull()
    }

    fun shiftDateKey(dateKey: String, daysDelta: Int): String {
        val date = parseDateKey(dateKey) ?: Date()
        val cal = Calendar.getInstance().apply {
            time = date
            add(Calendar.DAY_OF_YEAR, daysDelta)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun dateKeyFromMillis(millis: Long): String {
        // DatePicker returns UTC midnight; map UTC date parts cleanly.
        val calUtc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = millis
        }
        val year = calUtc.get(Calendar.YEAR)
        val month = calUtc.get(Calendar.MONTH) + 1
        val day = calUtc.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun millisFromDateKey(dateKey: String): Long {
        val parts = dateKey.split("-")
        if (parts.size != 3) return System.currentTimeMillis()
        val calUtc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        }
        return calUtc.timeInMillis
    }

    fun lastNDates(endDateKey: String, count: Int): List<String> {
        return ((count - 1) downTo 0).map { offset ->
            shiftDateKey(endDateKey, -offset)
        }
    }

    fun parseDecimalInput(raw: String): Double? {
        val normalized = raw.trim().replace(",", ".")
        if (normalized.isEmpty()) return null
        return normalized.toDoubleOrNull()
    }
}

data class CategoryVisual(
    val icon: ImageVector,
    val tint: Color
)

fun categoryVisual(category: String): CategoryVisual {
    return when (category) {
        "Frutas" -> CategoryVisual(Icons.Rounded.Eco, Color(0xFF1E4E8C))
        "Verduras" -> CategoryVisual(Icons.Rounded.Inventory2, Color(0xFF0B6E75))
        "Lácteos" -> CategoryVisual(Icons.Rounded.Egg, Color(0xFF2B6CB0))
        "Abarrotes" -> CategoryVisual(Icons.Rounded.LocalGroceryStore, Color(0xFF0F2C59))
        "Carnes" -> CategoryVisual(Icons.Rounded.SetMeal, Color(0xFF9F3128))
        "Panadería" -> CategoryVisual(Icons.Rounded.BakeryDining, Color(0xFF3E608C))
        "Bebidas" -> CategoryVisual(Icons.Rounded.LocalBar, Color(0xFF0E7490))
        "Limpieza" -> CategoryVisual(Icons.Rounded.CleaningServices, Color(0xFF3B5998))
        "Otros" -> CategoryVisual(Icons.Rounded.Category, Color(0xFF52647D))
        else -> CategoryVisual(Icons.Rounded.ShoppingCart, Color(0xFF0F2C59))
    }
}
