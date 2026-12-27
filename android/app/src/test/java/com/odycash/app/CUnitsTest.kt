package com.odycash.app

import com.odycash.app.core.CUnits
import com.odycash.app.core.CasherkParser
import com.odycash.app.core.Units
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** كتلة الوحدات في الملخص (cap units.v1): المفعّل، المخزن، والمقياس. */
class CUnitsTest {
    private val withUnits = """{"schemaVersion":1,"generatedAt":"2026-12-26T02:00:00+02:00","shopName":"x",
      "caps":["scale.v1","units.v1","warehouse"],
      "units":{"enabled":["piece","kg"],"warehouse":true,"scale":{"piece":1,"kg":1000,"l":1000,"m":100}},
      "stock":[]}"""

    @Test
    fun parsesUnitsBlockAndGates() {
        val s = assertNotNull(CasherkParser.parse(withUnits))
        assertTrue(s.unitsReady)
        assertTrue(s.warehouseAvailable)
        assertEquals(listOf("piece", "kg"), s.registerUnits)
        val u = assertNotNull(s.units)
        assertEquals(1000, u.scaleOf("kg"))
        assertEquals(1, u.scaleOf("piece"))
        assertEquals("كيلو", u.label("kg"))
        assertEquals("قطعة", u.label("piece"))
        assertEquals("جرام", u.baseLabel("kg"))
        assertEquals("سم", u.baseLabel("m"))
    }

    @Test
    fun oldSummaryWithoutCapIsNotReady() {
        val s = assertNotNull(CasherkParser.parse("""{"schemaVersion":1,"generatedAt":"2026-12-03T03:00:00+02:00","caps":["scale.v1"],"stock":[]}"""))
        assertFalse(s.unitsReady)
        assertFalse(s.warehouseAvailable)
        // من غير الـcap: القطعة بس، مفيش تخمين لوحدات الوزن
        assertEquals(listOf("piece"), s.registerUnits)
    }

    @Test
    fun capWithoutBlockIsNotReady() {
        // كاشيرك قال إنه بيدعم units.v1 بس الكتلة نفسها مش موجودة → بنعتبرها قديمة
        val s = assertNotNull(CasherkParser.parse("""{"schemaVersion":1,"generatedAt":"2026-12-26T02:00:00+02:00","caps":["units.v1"],"stock":[]}"""))
        assertFalse(s.unitsReady)
        assertEquals(listOf("piece"), s.registerUnits)
    }

    @Test
    fun unknownAndDuplicateUnitsAreDropped() {
        val u = assertNotNull(CUnits.parse(JSONObject("""{"enabled":["kg","carton","kg","piece","box"],"warehouse":false}""")))
        assertEquals(listOf("kg", "piece"), u.usable)
        assertFalse(u.warehouse)
    }

    @Test
    fun emptyBlockMeansPieceOnlyNotAnOldVersion() {
        // الكمبيوتر بعت الكتلة بس مفعّلش غير قطعة: منعرضش «حدّث كاشيرك»، بنسجّل قطعة بس
        val s = assertNotNull(CasherkParser.parse("""{"schemaVersion":1,"generatedAt":"2026-12-27T02:00:00+02:00","caps":["units.v1"],
          "units":{"enabled":[],"warehouse":false,"scale":{"piece":1,"kg":1000}},"stock":[]}"""))
        assertTrue(s.unitsKnown)
        assertFalse(s.unitsReady)
        assertEquals(listOf("piece"), s.registerUnits)
    }

    @Test
    fun missingBlockIsAnOldVersion() {
        // نسخة ويندوز قديمة: مفيش كتلة ولا cap → الموبايل يقول «حدّث كاشيرك»
        val s = assertNotNull(CasherkParser.parse("""{"schemaVersion":1,"generatedAt":"2026-12-27T02:00:00+02:00","caps":["warehouse"],"stock":[]}"""))
        assertFalse(s.unitsKnown)
        assertFalse(s.unitsReady)
        assertEquals(listOf("piece"), s.registerUnits)
    }

    @Test
    fun kiloEnabledFromTheComputerShowsUpOnThePhone() {
        val s = assertNotNull(CasherkParser.parse("""{"schemaVersion":1,"generatedAt":"2026-12-27T02:00:00+02:00","caps":["units.v1"],
          "units":{"enabled":["piece","kg"],"warehouse":false,"scale":{"piece":1,"kg":1000,"l":1000,"m":100}},"stock":[]}"""))
        assertTrue(s.unitsKnown)
        assertTrue(s.unitsReady)
        assertEquals(listOf("piece", "kg"), s.registerUnits)
        assertEquals(2500L, Units.toBase(2.5, s.units!!.scaleOf("kg")))   // ٢.٥ كجم → ٢٥٠٠ جم
    }

    @Test
    fun warehouseComesFromBlockEvenWithoutCap() {
        val s = assertNotNull(CasherkParser.parse("""{"schemaVersion":1,"generatedAt":"2026-12-26T02:00:00+02:00","caps":["units.v1"],
          "units":{"enabled":["piece"],"warehouse":true},"stock":[]}"""))
        assertTrue(s.warehouseAvailable)
        assertTrue(s.unitsReady)
    }

    @Test
    fun scaleFallsBackToKnownDefault() {
        val u = assertNotNull(CUnits.parse(JSONObject("""{"enabled":["kg","m"],"scale":{"m":100}}""")))
        assertEquals(1000, u.scaleOf("kg"))   // مش موجودة في الكتلة → الافتراضي المعروف
        assertEquals(100, u.scaleOf("m"))
        val bad = assertNotNull(CUnits.parse(JSONObject("""{"enabled":["kg"],"scale":{"kg":0}}""")))
        assertEquals(1000, bad.scaleOf("kg")) // مقياس غلط بيتجاهل
    }

    @Test
    fun baseQuantityUsesUnitScale() {
        val u = assertNotNull(CUnits.parse(JSONObject("""{"enabled":["piece","kg","l","m"]}""")))
        assertEquals(2500L, Units.toBase(2.5, u.scaleOf("kg")))
        assertEquals(750L, Units.toBase(0.75, u.scaleOf("l")))
        assertEquals(35L, Units.toBase(0.35, u.scaleOf("m")))
        assertEquals(3L, Units.toBase(3.0, u.scaleOf("piece")))
        assertNull(Units.toBase(1.234, u.scaleOf("m")))  // أصغر من السنتيمتر
        assertNull(Units.toBase(2.5, u.scaleOf("piece"))) // نص قطعة
    }
}
