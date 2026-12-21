package com.odycash.app.core

import java.util.Calendar
import java.util.TimeZone

/** تنسيق الأرقام والتواريخ للعرض. */
object Calc {

    const val DEFAULT_DAILY_LIMIT = 60_000L
    const val DEFAULT_MAX_BALANCE = 100_000L

    /** نفس القيم الافتراضية في تطبيق الكمبيوتر لو الإعدادات مش موجودة في القاعدة. */
    fun monthKey(now: Long, tz: TimeZone = TimeZone.getDefault()): String {
        val c = Calendar.getInstance(tz)
        c.timeInMillis = now
        return String.format(java.util.Locale.US, "%04d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
    }

    fun formatAmount(v: Long): String {
        val neg = v < 0
        val digits = kotlin.math.abs(v).toString()
        val grouped = digits.reversed().chunked(3).joinToString(",") { it }.reversed()
        return (if (neg) "-" else "") + grouped
    }

    private val arabicMonths = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
    )

    /** «24 نوفمبر 2026» */
    fun formatDate(ts: Long, tz: TimeZone = TimeZone.getDefault()): String {
        val c = Calendar.getInstance(tz)
        c.timeInMillis = ts
        return "${c.get(Calendar.DAY_OF_MONTH)} ${arabicMonths[c.get(Calendar.MONTH)]} ${c.get(Calendar.YEAR)}"
    }

    /** «7:20 ص» — الوقت فقط، لسطر الحالة في الشريط العلوي. */
    fun formatClock(ts: Long, tz: TimeZone = TimeZone.getDefault()): String {
        val c = Calendar.getInstance(tz)
        c.timeInMillis = ts
        val h24 = c.get(Calendar.HOUR_OF_DAY)
        val suffix = if (h24 < 12) "ص" else "م"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return "$h12:${String.format(java.util.Locale.US, "%02d", c.get(Calendar.MINUTE))} $suffix"
    }

    /** «24 نوفمبر، 2:05 م» */
    fun formatDateTime(ts: Long, tz: TimeZone = TimeZone.getDefault()): String {
        val c = Calendar.getInstance(tz)
        c.timeInMillis = ts
        val h24 = c.get(Calendar.HOUR_OF_DAY)
        val suffix = if (h24 < 12) "ص" else "م"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        val min = String.format(java.util.Locale.US, "%02d", c.get(Calendar.MINUTE))
        return "${c.get(Calendar.DAY_OF_MONTH)} ${arabicMonths[c.get(Calendar.MONTH)]}، $h12:$min $suffix"
    }

    /** «نوفمبر 2026» — عنوان ملخص الشهر. */
    fun formatMonth(now: Long, tz: TimeZone = TimeZone.getDefault()): String {
        val c = Calendar.getInstance(tz)
        c.timeInMillis = now
        return "${arabicMonths[c.get(Calendar.MONTH)]} ${c.get(Calendar.YEAR)}"
    }
}