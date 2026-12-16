package com.amr3d.odycash

import com.amr3d.odycash.core.*
import com.amr3d.odycash.data.*
import java.nio.file.Files
import kotlin.test.*

class CoreTest {
    @Test fun allocateSumsExactly() {
        val s = Money.allocate(1000, listOf(333, 333, 334)); assertEquals(1000, s.sum())
        assertEquals(listOf(1666L, 1666L, 1668L), Money.splitEqual(5000, 3))
    }
    @Test fun weightByAmountAndByWeight() {
        assertEquals(188, Money.qtyForAmount(32000, 6000))           // ٦٠ جنيه جبنة = ٠٫١٨٨ كيلو
        assertEquals(24000, Money.lineTotal(32000, 750))              // ٧٥٠ جرام = ٢٤٠ جنيه
    }
    @Test fun offerAppliesAutomatically() {
        val milk = Item("m", "لبن", 4500)
        val t = PricingEngine(listOf(OfferRule(setOf("m"), 10))).price(listOf(Line(milk, 2000)))
        assertEquals(8100, t.total); assertEquals(4500, t.lines[0].original)
    }
    @Test fun serviceChargeIsOptional() {
        val x = Item("x", "x", 10000); val e = PricingEngine(serviceBps = 1200)
        assertEquals(11200, e.price(listOf(Line(x))).total)
        assertEquals(10000, e.price(listOf(Line(x)), serviceOn = false).total)
    }
    @Test fun controllersAndSegments() {
        assertEquals(2000, Sessions.rate(2, 2000, 3000)); assertEquals(3000, Sessions.rate(3, 2000, 3000))
        assertEquals(2500, Sessions.cost(listOf(Segment(30, 2000), Segment(30, 3000))))
        assertEquals(listOf(1666L, 1666L, 1668L), Sessions.playerShares(5000, 3))
    }
    @Test fun settlement() {
        val a = Payments.settle(5000, listOf(Tender(Method.CASH, 10000)), ChangeTo.CUSTOMER_CREDIT)
        assertEquals(5000, a.change); assertTrue(a.needsCustomer)
        val b = Payments.settle(5000, listOf(Tender(Method.CASH, 3000)))
        assertEquals(2000, b.onCredit); assertTrue(b.needsCustomer)
    }
    @Test fun storeRecoversFromCorruptMain() {
        val dir = Files.createTempDirectory("ody").toFile(); val s = Store(dir)
        s.save(AppData(shopName = "A")).getOrThrow(); s.save(AppData(shopName = "B")).getOrThrow()
        assertEquals("B", s.load().data.shopName)
        java.io.File(dir, "data.json").writeText("{ broken")
        val l = s.load(); assertTrue(l.restoredFromBackup); assertEquals("A", l.data.shopName)
    }
}
