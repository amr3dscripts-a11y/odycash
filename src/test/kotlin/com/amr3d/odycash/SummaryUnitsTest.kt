package com.amr3d.odycash

import com.amr3d.odycash.core.SummaryBuilder
import com.amr3d.odycash.data.AppData
import com.amr3d.odycash.model.Features
import com.amr3d.odycash.model.StockItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** كتلة الوحدات في الملخص اللي الموبايل بيقراها (cap units.v1): الكمبيوتر هو مصدر الإعدادات. */
class SummaryUnitsTest {
    private fun summary(d: AppData) = Json.parseToJsonElement(SummaryBuilder.full(d, 1_700_000_000_000)).jsonObject

    @Test fun superMarketPublishesItsUnits() {
        val o = summary(AppData(activityId = "super", shopName = "محل"))
        val caps = o["caps"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertTrue("units.v1" in caps, caps.toString())
        val units = assertNotNull(o["units"]).jsonObject
        val enabled = units["enabled"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertTrue("piece" in enabled, enabled.toString())
        assertTrue("kg" in enabled, enabled.toString())
        assertTrue("l" in enabled, enabled.toString())
        assertEquals("1000", units["scale"]!!.jsonObject["kg"]!!.jsonPrimitive.content)
        assertEquals("100", units["scale"]!!.jsonObject["m"]!!.jsonPrimitive.content)
        assertEquals("false", units["warehouse"]!!.jsonPrimitive.content)
    }

    @Test fun warehouseFlagFollowsTheShopSetting() {
        val o = summary(AppData(activityId = "super", features = Features(warehouse = true)))
        assertEquals("true", o["units"]!!.jsonObject["warehouse"]!!.jsonPrimitive.content)
        val caps = o["caps"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertTrue("warehouse" in caps)
    }

    @Test fun emptyShopPublishesAnExplicitEmptyBlock() {
        // نشاط مش معروف ومفيش أصناف: الكتلة موجودة بس فاضية، مش غايبة
        val o = summary(AppData(activityId = "", items = emptyList()))
        val units = assertNotNull(o["units"]).jsonObject
        assertEquals(0, units["enabled"]!!.jsonArray.size)
        val caps = o["caps"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertTrue("units.v1" in caps)
    }

    @Test fun unitUsedByAnItemIsEnabledEvenIfTheActivityDoesNotListIt() {
        val o = summary(AppData(activityId = "rest", items = listOf(StockItem(id = "a", name = "سلك", unit = "متر", qtyMilli = 1000))))
        val enabled = o["units"]!!.jsonObject["enabled"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertTrue("m" in enabled, enabled.toString())
    }

    @Test fun boxAndSessionWordsAreNotPhoneUnits() {
        assertEquals("", SummaryBuilder.unitKey("علبة"))
        assertEquals("", SummaryBuilder.unitKey("جلسة"))
        assertEquals("", SummaryBuilder.unitKey("جرام"))
        assertEquals("kg", SummaryBuilder.unitKey("كيلو"))
    }
}
