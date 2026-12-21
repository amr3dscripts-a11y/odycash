package com.odycash.app

import com.odycash.app.core.Calc
import java.util.Locale
import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** على موبايل لغته عربية، الدقايق كانت بتطلع بأرقام هندية والساعة بأرقام لاتينية. كل الأرقام لازم تفضل لاتينية. */
class DigitsTest {
    private val cairo = TimeZone.getTimeZone("Africa/Cairo")
    // 2026-12-03 03:05 بتوقيت القاهرة (+02:00)
    private val ts = java.time.OffsetDateTime.parse("2026-12-03T03:05:00+02:00").toInstant().toEpochMilli()

    private fun <T> withLocale(l: Locale, f: () -> T): T {
        val old = Locale.getDefault(); Locale.setDefault(l)
        try { return f() } finally { Locale.setDefault(old) }
    }

    @Test fun clockIsLatinOnArabicLocale() {
        for (l in listOf(Locale("ar", "EG"), Locale("ar"), Locale("fa", "IR"), Locale.US)) {
            withLocale(l) {
                assertEquals("3:05 ص", Calc.formatClock(ts, cairo))
                assertEquals("3 ديسمبر، 3:05 ص", Calc.formatDateTime(ts, cairo))
                assertEquals("2026-12", Calc.monthKey(ts, cairo))
            }
        }
    }

    @Test fun noNonAsciiDigits() {
        withLocale(Locale("ar", "EG")) {
            for (s in listOf(Calc.formatClock(ts, cairo), Calc.formatDateTime(ts, cairo), Calc.monthKey(ts, cairo), Calc.formatAmount(1234567), Calc.formatMonth(ts, cairo))) {
                assertTrue(s.none { Character.isDigit(it) && it !in '0'..'9' }, "غير لاتيني: $s")
            }
        }
    }
}
