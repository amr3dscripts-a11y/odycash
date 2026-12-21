package com.odycash.app

import com.odycash.app.core.CasherkHeartbeat
import com.odycash.app.core.CmdPairing
import com.odycash.app.core.CmdReply
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CmdPairingTest {
    private val key = ByteArray(32) { (it * 7 + 3).toByte() }

    @Test fun typedCodeRoundTrip() {
        val code = CmdPairing.group4(CmdPairing.encode32(key))
        assertEquals(52, code.replace("-", "").length)
        assertContentEquals(key, CmdPairing.parse(code)!!.bytes)
        assertContentEquals(key, CmdPairing.parse(code.lowercase().replace("-", " "))!!.bytes)
        assertContentEquals(key, CmdPairing.parse("  $code\n")!!.bytes)
    }

    @Test fun qrTextParses() {
        val b64 = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(key)
        val k = CmdPairing.parse("casherk-pair|$b64|shop-1")!!
        assertContentEquals(key, k.bytes); assertEquals("shop-1", k.shopId)
    }

    @Test fun badInputRejected() {
        assertNull(CmdPairing.parse(""))
        assertNull(CmdPairing.parse("ABCD-EFGH"))
        assertNull(CmdPairing.parse("!!!!"))
        assertNull(CmdPairing.parse("casherk-pair|AAAA|x"))
        assertNull(CmdPairing.parse(CmdPairing.encode32(key) + "AAAA"))
    }

    @Test fun replyAndHeartbeat() {
        val r = CmdReply.parse("""{"schemaVersion":"1","cmdId":"c1","status":"rejected","reason":"stale ts","ts":"2026-12-03T04:00:00+02:00"}""")!!
        assertFalse(r.applied); assertEquals("stale ts", r.reason)
        assertTrue(CmdReply.parse("""{"cmdId":"c2","status":"applied"}""")!!.applied)
        assertNull(CmdReply.parse("""{"cmdId":"c2","status":"maybe"}"""))
        assertNull(CmdReply.parse("nope"))
        val h = CasherkHeartbeat.parse("""{"schemaVersion":"1","ts":"2026-12-03T04:00:00+02:00","version":"2.1","caps":["scale.v1","cmd.v1"]}""")!!
        assertTrue(h.supportsCmd)
        val t = assertNotNull(h.tsMs)
        assertTrue(h.isFresh(t + 60_000)); assertFalse(h.isFresh(t + 6 * 60_000)); assertFalse(h.isFresh(t - 5 * 60_000))
        assertFalse(CasherkHeartbeat.parse("""{"ts":"2026-12-03T04:00:00+02:00","caps":["scale.v1"]}""")!!.supportsCmd)
    }

    @Test fun lastSeenText() {
        val t = java.time.OffsetDateTime.parse("2026-12-03T04:00:00+02:00").toInstant().toEpochMilli()
        val h = CasherkHeartbeat(t, "2.1", setOf("cmd.v1"))
        assertEquals("شغّال دلوقتي", h.statusText(t + 30_000))
        assertEquals("آخر ظهور: من 12 دقيقة", h.statusText(t + 12 * 60_000))
        assertEquals("آخر ظهور: النهاردة الساعة 04:00", h.statusText(t + 3 * 3_600_000))
        assertEquals("آخر ظهور: إمبارح الساعة 04:00", h.statusText(t + 26 * 3_600_000))
        assertEquals("آخر ظهور: 3/12 04:00", h.statusText(t + 72 * 3_600_000))
        assertEquals("آخر ظهور: مش معروف", CasherkHeartbeat(null, "", emptySet()).statusText(t))
    }
}
