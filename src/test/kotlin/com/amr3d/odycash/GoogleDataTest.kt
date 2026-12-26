package com.amr3d.odycash

import com.amr3d.odycash.core.MobileImport
import com.amr3d.odycash.core.SummaryBuilder
import com.amr3d.odycash.model.StockItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.OffsetDateTime
import kotlin.test.*

class GoogleDataTest {
    @Test fun summaryHasWhatThePhoneReads() {
        val items = listOf(
            StockItem(id = "a", name = "لبن", barcode = "111", price = 1250, qtyMilli = 5000, boxQty = 12, boxPrice = 14000, minMilli = 6000),
            StockItem(id = "b", name = "سكر", barcode = "222", unit = "كيلو", price = 3000, qtyMilli = 2500),
        )
        val o = Json.parseToJsonElement(SummaryBuilder.summary(items, "2026-12-23T10:00:00+02:00", "2026-12-23")).jsonObject
        assertEquals("1", o["schemaVersion"]!!.jsonPrimitive.content)
        assertNotNull(OffsetDateTime.parse(o["generatedAt"]!!.jsonPrimitive.content))
        val s = o["stock"]!!.jsonArray
        val a = s[0].jsonObject
        assertEquals(5.0, a["qty"]!!.jsonPrimitive.content.toDouble()); assertEquals(12.5, a["sellPrice"]!!.jsonPrimitive.content.toDouble())
        assertEquals("12", a["perPack"]!!.jsonPrimitive.content); assertEquals("true", a["lowStock"]!!.jsonPrimitive.content)
        assertNull(a["unitWord"])
        val b = s[1].jsonObject
        assertEquals("كيلو", b["unitWord"]!!.jsonPrimitive.content); assertEquals(2.5, b["qty"]!!.jsonPrimitive.content.toDouble())
    }
    @Test fun heartbeatIsParsable() {
        val o = Json.parseToJsonElement(SummaryBuilder.heartbeat("2026-12-23T10:00:00+02:00", "v")).jsonObject
        assertEquals("v", o["version"]!!.jsonPrimitive.content)
        assertNotNull(OffsetDateTime.parse(o["ts"]!!.jsonPrimitive.content))
    }
    @Test fun statusRewriteKeepsTheRest() {
        val src = """{"schemaVersion":1,"id":"x1","name":"عصير","barcode":"6221","status":"submitted","rev":1,"qty":10}"""
        val out = Json.parseToJsonElement(MobileImport.withStatus(src, "added", "2026-12-23T10:00:00+02:00")).jsonObject
        assertEquals("added", out["status"]!!.jsonPrimitive.content); assertEquals("2", out["rev"]!!.jsonPrimitive.content)
        assertEquals("عصير", out["name"]!!.jsonPrimitive.content); assertEquals("10", out["qty"]!!.jsonPrimitive.content)
        assertNull(MobileImport.parse(MobileImport.withStatus(src, "added", "t")))
    }

    @Test fun fullSummaryCarriesEverythingThePhoneShows() {
        val milk = StockItem(id = "a", name = "لبن", barcode = "111", price = 1000, cost = 600, qtyMilli = 10_000, layers = listOf(com.amr3d.odycash.model.CostLayer(0, 10_000, 6000)))
        val m = AppModel(com.amr3d.odycash.data.Store(java.nio.file.Files.createTempDirectory("ody-f").toFile()),
            com.amr3d.odycash.data.Loaded(com.amr3d.odycash.data.AppData(items = listOf(milk), customers = listOf(com.amr3d.odycash.model.Customer("c1", "منى")),
                suppliers = listOf(com.amr3d.odycash.model.Supplier("s1", "مورد", owed = 5000))), false))
        m.openShift(10_000)
        val t = com.amr3d.odycash.core.PricingEngine().price(listOf(com.amr3d.odycash.core.Line(com.amr3d.odycash.core.Item("a", "لبن", 1000), 3000)))
        m.completeSale(t, listOf(com.amr3d.odycash.core.Tender(com.amr3d.odycash.core.Method.CASH, 1000)), com.amr3d.odycash.core.ChangeTo.CASH, "c1")
        m.addExpense("إيجار", 500, "شهر", true)
        val o = Json.parseToJsonElement(SummaryBuilder.full(m.data, System.currentTimeMillis())).jsonObject
        val today = o["today"]!!.jsonObject
        assertEquals(30.0, today["sales"]!!.jsonPrimitive.content.toDouble()); assertEquals(10.0, today["cash"]!!.jsonPrimitive.content.toDouble())
        assertEquals(20.0, today["credit"]!!.jsonPrimitive.content.toDouble()); assertEquals("1", today["invoices"]!!.jsonPrimitive.content)
        val inv = o["invoices"]!!.jsonArray.single().jsonObject
        assertEquals("credit", inv["payment"]!!.jsonPrimitive.content); assertEquals("منى", inv["customer"]!!.jsonPrimitive.content); assertEquals(20.0, inv["remaining"]!!.jsonPrimitive.content.toDouble())
        assertEquals("لبن", inv["lines"]!!.jsonArray.single().jsonObject["name"]!!.jsonPrimitive.content)
        val sh = o["shifts"]!!.jsonArray.single().jsonObject
        assertEquals("null", sh["end"].toString()); assertEquals(105.0, sh["cashExpected"]!!.jsonPrimitive.content.toDouble())
        assertEquals(5.0, o["expenses"]!!.jsonArray.single().jsonObject["amount"]!!.jsonPrimitive.content.toDouble())
        assertEquals(20.0, o["customers"]!!.jsonArray.single().jsonObject["debt"]!!.jsonPrimitive.content.toDouble())
        assertEquals(50.0, o["suppliers"]!!.jsonArray.single().jsonObject["owed"]!!.jsonPrimitive.content.toDouble())
        assertEquals(1, o["stock"]!!.jsonArray.size); assertNotNull(OffsetDateTime.parse(o["generatedAt"]!!.jsonPrimitive.content))
        assertEquals(1, o["daily"]!!.jsonArray.size)
    }
}
