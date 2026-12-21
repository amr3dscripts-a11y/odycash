package com.odycash.app.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Base64

/**
 * قراءة تاريخ انتهاء اشتراك برنامج الكمبيوتر من كود التفعيل المحفوظ في النسخة الاحتياطية (lic_code).
 * للعرض فقط: لا يتحقق من صحة الكود ولا من الجهاز، ولا فيه أي منطق تفعيل.
 */
object LicenseInfo {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val EPOCH: LocalDate = LocalDate.of(2026, 1, 1)
    private const val DEMO_DAYS = 7L

    /** تاريخ الانتهاء من الكود القصير (XXXX-XXXX) أو الطويل، أو من بداية التجربة (+7 أيام). null لو مش معروف. */
    fun expiry(code: String?, demoStart: String?): LocalDate? {
        val c = code?.trim().orEmpty()
        if (c.isNotEmpty()) decode(c)?.let { return it }
        val d = runCatching { LocalDate.parse(demoStart?.trim().orEmpty()) }.getOrNull()
        return d?.plusDays(DEMO_DAYS)
    }

    private fun decode(code: String): LocalDate? = runCatching {
        if (code.contains('.')) {
            val text = String(Base64.getUrlDecoder().decode(code.substringBefore('.')), Charsets.UTF_8)
            val parts = text.split('|')
            LocalDate.parse(parts[2])
        } else {
            val clean = code.uppercase().filter { it.isLetterOrDigit() }
            if (clean.length != 8) return@runCatching null
            var bits = 0L
            for (ch in clean) {
                val v = ALPHABET.indexOf(ch)
                if (v < 0) return@runCatching null
                bits = (bits shl 5) or v.toLong()
            }
            EPOCH.plusDays(((bits ushr 28) and 0xFFF))
        }
    }.getOrNull()

    /** الأيام المتبقية من النهارده (سالب = منتهي). */
    fun daysLeft(expiry: LocalDate, today: LocalDate = LocalDate.now()): Long = ChronoUnit.DAYS.between(today, expiry)
}
