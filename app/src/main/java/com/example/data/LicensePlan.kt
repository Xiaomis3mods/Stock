package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LicensePlan(
    val code: String,
    val label: String,
    val shortLabel: String,
    val durationMillis: Long?
) {
    HOUR_1("1h", "1 hora", "1h", 1L * 60L * 60L * 1000L),
    HOUR_5("5h", "5 horas", "5h", 5L * 60L * 60L * 1000L),
    HOUR_12("12h", "12 horas", "12h", 12L * 60L * 60L * 1000L),
    HOUR_24("24h", "24 horas (1 día)", "1 día", 24L * 60L * 60L * 1000L),
    DAYS_15("15d", "15 días", "15 días", 15L * 24L * 60L * 60L * 1000L),
    MONTH_1("1m", "1 mes", "1 mes", 30L * 24L * 60L * 60L * 1000L),
    MONTHS_3("3m", "3 meses", "3 meses", 90L * 24L * 60L * 60L * 1000L),
    MONTHS_6("6m", "6 meses", "6 meses", 180L * 24L * 60L * 60L * 1000L),
    YEAR_1("1y", "1 año", "1 año", 365L * 24L * 60L * 60L * 1000L),
    PRO("pro", "Licencia Pro (sin caducidad)", "Pro", null);

    val isPro: Boolean get() = durationMillis == null

    fun computeExpiresAt(activatedAtMillis: Long): Long? {
        return durationMillis?.let { activatedAtMillis + it }
    }

    companion object {
        fun fromCodeOrName(raw: String?): LicensePlan {
            if (raw.isNullOrBlank()) return PRO
            return entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.code.equals(raw, ignoreCase = true)
            } ?: PRO
        }
    }
}

object LicenseFormatter {
    fun formatRemaining(remainingMillis: Long?): String {
        if (remainingMillis == null) return "Sin fecha de caducidad"
        if (remainingMillis <= 0L) return "Vencida"

        val totalSeconds = remainingMillis / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L

        return when {
            days > 0L -> "${days}d ${hours}h ${minutes}m"
            hours > 0L -> "${hours}h ${minutes}m ${seconds.toString().padStart(2, '0')}s"
            minutes > 0L -> "${minutes}m ${seconds.toString().padStart(2, '0')}s"
            else -> "${seconds}s"
        }
    }

    fun formatDateTime(millis: Long?): String {
        if (millis == null || millis <= 0L) return "—"
        return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(millis))
    }
}
