package com.odycash.app

import com.odycash.app.core.CasherkHeartbeat
import com.odycash.app.core.ageMinutes
import com.odycash.app.core.pcStale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * «الكمبيوتر واقف؟» — القرار ده هو اللي بيمنع إن أرقام النهاردة تبان حقيقية وهي وقفة.
 * ويندوز بيرفع نبضة كل ٦٠ ثانية، فسكوت أكتر من ١٠ دقايق = مش بيرفع.
 */
class PcFreshnessTest {

    private fun hb(ageMin: Long, now: Long = 1_800_000_000_000L) =
        CasherkHeartbeat(tsMs = now - ageMin * 60_000L, version = "odycash-0.1.0", caps = emptySet())

    @Test
    fun freshHeartbeatIsNotStale() {
        val now = 1_800_000_000_000L
        assertFalse(hb(1, now).pcStale(now))
        assertFalse(hb(9, now).pcStale(now))
    }

    @Test
    fun tenMinutesOfSilenceIsStale() {
        val now = 1_800_000_000_000L
        assertTrue(hb(11, now).pcStale(now))
        assertTrue(hb(22, now).pcStale(now))
    }

    @Test
    fun noHeartbeatAtAllMakesNoClaim() {
        val none: CasherkHeartbeat? = null
        assertFalse(none.pcStale(1_800_000_000_000L))
        assertEquals(null, none.ageMinutes(1_800_000_000_000L))
    }

    @Test
    fun ageIsInMinutes() {
        val now = 1_800_000_000_000L
        assertEquals(22L, hb(22, now).ageMinutes(now))
        assertEquals(0L, hb(0, now).ageMinutes(now))
    }

    @Test
    fun heartbeatWithNoTimestampIsNotStale() {
        val now = 1_800_000_000_000L
        assertFalse(CasherkHeartbeat(tsMs = null, version = "", caps = emptySet()).pcStale(now))
    }
}
