package com.odycash.app

import com.odycash.app.core.CInvLine
import com.odycash.app.core.CasherkParser
import com.odycash.app.core.CountApply
import com.odycash.app.core.StocktakeCount
import com.odycash.app.core.StocktakeDraft
import com.odycash.app.core.StocktakeDraftLine
import com.odycash.app.core.StocktakeLine
import com.odycash.app.core.Units
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UnitsTest {
    private val summary = """{"schemaVersion":1,"generatedAt":"2026-12-03T03:00:00+02:00","shopName":"x","caps":["scale.v1"],
      "stock":[
        {"id":"k","name":"سكر","qty":18.5,"unit":"كيلو","scale":1000},
        {"id":"m","name":"كابل","qty":2.5,"unitWord":"متر","scale":100},
        {"id":"m2","name":"سلك","qty":0.35,"unitWord":"متر"},
        {"id":"p","name":"شاي","qty":14,"perPack":12},
        {"id":"c","name":"ورق","qty":3,"perPack":1}]}"""

    @Test
    fun parsesUnitsAndCaps() {
        val s = assertNotNull(CasherkParser.parse(summary))
        assertTrue(s.supportsScale)
        val (k, m, m2, p, c) = s.stock
        assertEquals("18.5 كيلو", k.qtyText()); assertEquals(1000, k.scale); assertTrue(k.scaleExplicit)
        assertEquals("2.5 متر", m.qtyText()); assertEquals(100, m.scale)
        assertEquals("35 سم", m2.qtyText()); assertFalse(m2.scaleExplicit)
        assertEquals(100, m2.scale)
        assertEquals("1 علبة + 2 قطعة", p.qtyText()); assertFalse(p.isMeasured)
        assertEquals("3", c.qtyText())
    }

    @Test
    fun oldSummaryHasNoCaps() {
        val s = assertNotNull(CasherkParser.parse("""{"schemaVersion":1,"generatedAt":"2026-12-03T03:00:00+02:00","stock":[]}"""))
        assertFalse(s.supportsScale)
    }

    @Test
    fun baseUnitConversion() {
        assertEquals(250L, Units.toBase(2.5, 100))
        assertEquals(35L, Units.toBase(0.35, 100))
        assertEquals(1L, Units.toBase(0.01, 100))
        assertEquals(18500L, Units.toBase(18.5, 1000))
        assertEquals(2L, Units.toBase(2.0, 1))
        assertNull(Units.toBase(1.234, 100))
        assertNull(Units.toBase(-1.0, 100))
        assertEquals(2.5, Units.fromBase(250, 100))
    }

    @Test
    fun invoiceLinesMeterAndCm() {
        val m = CInvLine("كابل", 2.5, "scale", 40.0, "scale", "متر")
        assertEquals("2.5 متر", m.qtyText); assertEquals("سعر المتر", m.priceWord)
        val c = CInvLine("كابل", 0.35, "scale", 40.0, "scale", "متر")
        assertEquals("35 سم", c.qtyText)
        assertEquals("18.5 كيلو", CInvLine("سكر", 18.5, "scale", 30.0, "scale", "كيلو").qtyText)
        assertEquals("2 علبة", CInvLine("x", 2.0, "pack", 1.0, "pack").qtyText)
        assertEquals("3", CInvLine("x", 3.0, "piece", 1.0, "piece").qtyText)
    }

    private fun count(vararg l: StocktakeLine) = StocktakeCount.newCount("full", "wh", "t", "amr").copy(lines = l.toList(), status = "submitted")

    @Test
    fun countAppliesIntegerBaseUnitsAndKeepsCountedAt() {
        val m = StocktakeLine("1", "m", "كابل", "", 2.5, 1.0, "", "متر", 100, true, "2026-12-03T03:10:00+02:00")
        val cm = StocktakeLine("2", "m", "كابل", "", 0.35, 1.0, "", "متر", 100, true, "2026-12-03T03:11:00+02:00")
        val k = StocktakeLine("3", "k", "سكر", "", 18.5, 1.0, "", "كيلو", 1000, true, "2026-12-03T03:12:00+02:00")
        val p = StocktakeLine("4", "p", "شاي", "", 26.0, 12.0, "")
        val c = count(m, cm, k, p)
        val o = JSONObject(c.toJson().toString())
        assertEquals("2026-12-03T03:10:00+02:00", o.getJSONArray("lines").getJSONObject(0).getString("countedAt"))
        assertEquals(250, o.getJSONArray("lines").getJSONObject(0).getInt("countedBase"))
        assertEquals(2.5, o.getJSONArray("lines").getJSONObject(0).getDouble("countedQty"))
        assertFalse(o.getJSONArray("lines").getJSONObject(3).has("countedAt"))
        val back = StocktakeCount.parse(o)
        assertEquals("2026-12-03T03:11:00+02:00", back.lines[1].countedAt)
        assertEquals(35L, back.lines[1].countedBase)

        val a = JSONObject(CountApply.new(c, "amr", emptyMap(), useBase = true).toJson().toString()).getJSONObject("apply")
        assertEquals(250, a.getInt("1")); assertEquals(35, a.getInt("2")); assertEquals(18500, a.getInt("3"))
        assertEquals("250", a.get("1").toString())
        assertEquals(26.0, a.getDouble("4"))
        assertEquals("26", a.get("4").toString())
        val bu = JSONObject(CountApply.new(c, "amr", emptyMap(), useBase = true).toJson().toString()).getJSONArray("baseUnits")
        assertEquals(listOf("1", "2", "3", "4"), (0 until bu.length()).map { bu.getString(it) })
        // old Windows (no scale.v1): same numbers as before, in the big unit
        val old = JSONObject(CountApply.new(c, "amr", emptyMap(), useBase = false).toJson().toString())
        assertEquals(2.5, old.getJSONObject("apply").getDouble("1"))
        assertFalse(old.has("baseUnits"))
        // manager override
        val ov = JSONObject(CountApply.new(c, "amr", mapOf("1" to 3.25), useBase = true).toJson().toString()).getJSONObject("apply")
        assertEquals(325, ov.getInt("1"))
    }

    @Test
    fun draftKeepsUnitAndCountedAt() {
        val d = StocktakeDraft("full", "wh", "n", "amr", listOf(StocktakeDraftLine("m", "كابل", "", 1.0, 2.5, "متر", 100, true, "2026-12-03T03:10:00+02:00")))
        val back = StocktakeDraft.parse(d.toJson().toString())!!
        assertEquals("متر", back.lines[0].unitWord); assertEquals(100, back.lines[0].scale)
        assertEquals("2026-12-03T03:10:00+02:00", back.lines[0].countedAt)
        // old draft without the fields still loads
        val old = StocktakeDraft.parse("""{"kind":"full","place":"wh","name":"n","countedBy":"a","lines":[{"name":"x","barcode":"","perPack":1,"qty":3}]}""")!!
        assertEquals("", old.lines[0].countedAt); assertEquals(1, old.lines[0].scale)
    }
}
