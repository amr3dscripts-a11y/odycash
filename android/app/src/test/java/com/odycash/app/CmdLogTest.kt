package com.odycash.app

import com.odycash.app.core.CasherkHeartbeat
import com.odycash.app.core.CmdBuilder
import com.odycash.app.core.CmdGate
import com.odycash.app.core.CmdLog
import com.odycash.app.core.CmdLogEntry
import com.odycash.app.core.CmdReply
import com.odycash.app.core.cmdNow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CmdLogTest {
    private val now = 10_000_000_000L
    private val hb = CasherkHeartbeat(now - 60_000, "1", setOf("cmd.v1"))

    @Test fun roundTripAndReplies() {
        val l = listOf(CmdLogEntry("a", "price.set", "سعر", now - 1000), CmdLogEntry("b", "item.upsert", "صنف", now - 2000), CmdLogEntry("c", "price.set", "x", now - 3000, "applied"))
        assertEquals(l, CmdLog.parse(CmdLog.toJson(l)))
        val out = CmdLog.applyReplies(l, listOf(CmdReply("a", "applied", "", ""), CmdReply("c", "rejected", "late", "")), now)
        assertEquals("applied", out[0].status)
        assertEquals("sent", out[1].status)
        assertEquals("applied", out[2].status) // already decided stays
        val rej = CmdLog.applyReplies(l, listOf(CmdReply("b", "rejected", "السعر أقل من الشراء", "")), now)[1]
        assertEquals("rejected", rej.status); assertTrue(CmdLog.rejectedText(rej).contains("السعر أقل"))
    }

    @Test fun expiresAfter24h() {
        val old = CmdLogEntry("o", "price.set", "x", now - CmdLog.EXPIRE_MS - 1)
        assertEquals("expired", CmdLog.applyReplies(listOf(old), emptyList(), now)[0].status)
        assertEquals("sent", CmdLog.applyReplies(listOf(old.copy(sentAtMs = now - 1000)), emptyList(), now)[0].status)
    }

    @Test fun gate() {
        assertNotNull(CmdGate.blockReason(false, hb, now))
        assertNotNull(CmdGate.blockReason(true, null, now))
        assertNotNull(CmdGate.blockReason(true, CasherkHeartbeat(now - 60_000, "1", setOf("scale.v1")), now))
        assertNotNull(CmdGate.blockReason(true, CasherkHeartbeat(now - 10 * 60_000, "1", setOf("cmd.v1")), now))
        assertNull(CmdGate.blockReason(true, hb, now))
    }

    @Test fun tsAndBuilders() {
        val ts = cmdNow(java.time.OffsetDateTime.parse("2026-12-03T05:00:00.987+02:00").toInstant().toEpochMilli())
        assertEquals("2026-12-03T05:00:00+02:00", ts)
        val byId = CmdBuilder.priceSet("c", "b", ts, "", 5.0, id = "it-9").getJSONObject("body")
        assertEquals("it-9", byId.getString("id")); assertTrue(!byId.has("barcode")); assertEquals("5.00", byId.getString("sellPrice"))
        val it = CmdBuilder.itemUpsert("c", "b", ts, "555", "قماش", 30.0, unitWord = "متر", perPack = 1, qtyBase = 250).getJSONObject("body")
        assertEquals("250", it.getString("qty")); assertTrue(!it.has("scale")); assertEquals("متر", it.getString("unitWord"))
    }
}
