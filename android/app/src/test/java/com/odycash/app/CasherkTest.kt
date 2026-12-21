package com.odycash.app

import com.odycash.app.core.CasherkParser
import com.odycash.app.core.PurchaseOrder
import com.odycash.app.core.fmtEgp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CasherkTest {
    private val summary = """{"schemaVersion":1,"generatedAt":"2026-11-30T20:40:00+02:00","shopName":"x",
      "today":{"sales":5240.5,"invoices":38},
      "stock":[{"id":"it-1","name":"شاي","qty":14,"perPack":12,"lowStock":true,"sellPrice":18,"packSellPrice":200,"packBuyPrice":180},{"id":"it-2","name":"سكر","qty":42.5}],
      "shifts":[{"id":"s1","employee":"منى","start":"2026-11-30T09:00:00+02:00","end":null}],
      "future_field":{"a":1}}"""

    @Test
    fun parsesSummaryLeniently() {
        val s = assertNotNull(CasherkParser.parse(summary))
        assertEquals(5240.5, s.today.sales)
        assertEquals(2, s.stock.size)
        assertEquals(1, s.lowStock.size)
        assertEquals("1 علبة + 2 قطعة", s.stock[0].qtyText())
        assertEquals(1, s.stock[1].perPack)
        assertEquals(null, s.shifts[0].end)
        assertNotNull(s.generatedAtMs)
        assertTrue(s.deliveries.isEmpty())
    }

    @Test
    fun badJsonGivesNull() {
        assertEquals(null, CasherkParser.parse("not json"))
    }

    @Test
    fun formatsMoney() {
        assertEquals("1,200", fmtEgp(1200.0))
        assertEquals("12.50", fmtEgp(12.5))
        assertEquals("-0.50", fmtEgp(-0.5))
    }

    @Test
    fun poKeepsUnknownFieldsOnSave() {
        val raw = """{"id":"abc","rev":2,"status":"sent","appliedAt":"2026-01-01","supplier":{"id":"s","name":"n","phone":"1","extra":true},
          "lines":[{"lineId":"l1","name":"a","unit":"pack","orderedQty":5,"expectedPackBuyPrice":10,"perPack":12,"appliedQty":3,"cashew":1}]}"""
        val po = assertNotNull(PurchaseOrder.parse(raw, "drive1"))
        val out = po.copy(status = "partial", rev = 3).toJson()
        assertEquals("2026-01-01", out.getString("appliedAt"))
        assertEquals(true, out.getJSONObject("supplier").getBoolean("extra"))
        val l = out.getJSONArray("lines").getJSONObject(0)
        assertEquals(1, l.getInt("cashew"))
        assertEquals(3.0, l.getDouble("appliedQty"))
        assertEquals("partial", out.getString("status"))
        assertEquals(3, out.getInt("rev"))
    }
}
