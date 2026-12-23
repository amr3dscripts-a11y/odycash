package com.amr3d.odycash

import com.amr3d.odycash.core.*
import com.amr3d.odycash.data.AppData
import com.amr3d.odycash.data.Loaded
import com.amr3d.odycash.data.Store
import com.amr3d.odycash.model.*
import java.nio.file.Files
import kotlin.test.*

class OpsTest {
    private val milk = StockItem(id = "a", name = "لبن", group = "ألبان", barcode = "111", price = 1000, cost = 600, qtyMilli = 10_000, layers = listOf(CostLayer(0, 10_000, 6000)))
    private val cheese = StockItem(id = "b", name = "جبنة", group = "ألبان", unit = "كيلو", barcode = "222", plu = "12345", price = 8000, cost = 5000, qtyMilli = 20_000, layers = listOf(CostLayer(0, 20_000, 100_000)))
    private fun model(data: AppData = AppData(items = listOf(milk, cheese))) = AppModel(Store(Files.createTempDirectory("ody-o").toFile()), Loaded(data, false))

    @Test fun offersExpandGroupsAndBoxes() {
        val m = model(); assertTrue(m.saveOffer(OfferDef("o1", "عرض ألبان", 10, groups = setOf("ألبان"))))
        val r = m.offerRules().single(); assertEquals(10, r.pct); assertTrue("a" in r.itemIds && "b#box" in r.itemIds)
        assertFalse(m.saveOffer(OfferDef("o2", "فاضي", 10)))
        val totals = PricingEngine(m.offerRules()).price(listOf(Line(Item("a", "لبن", 1000), 1000)))
        assertEquals(900, totals.total)
    }
    @Test fun scaleBarcodeByWeightAndByPrice() {
        val m = model()
        val (i, q) = m.scaleParse("2123450025007")!!   // 12345 + 00250 جرام
        assertEquals("b", i.id); assertEquals(250, q)
        assertNull(m.scaleParse("2999990025007")); assertNull(m.scaleParse("6221234567890"))
        m.setScaleMode("price")
        assertEquals(500, m.scaleParse("2123450400001")!!.second) // 4.00 جنيه على سعر 80 = نص كيلو
    }
    @Test fun heldInvoicesReserveStock() {
        val m = model(); m.cart.add(Line(Item("a", "لبن", 1000), 3000)); m.holdCart()
        assertEquals(3000, m.reservedMilli("a")); assertEquals(0, m.reservedMilli("b"))
    }
    @Test fun countsAdjustStockAndCostLayers() {
        val m = model(); assertTrue(m.applyCounts(mapOf("a" to 12_000), false, "جرد"))
        assertEquals(12_000, m.data.items.first { it.id == "a" }.qtyMilli); assertEquals(12_000, m.data.items.first { it.id == "a" }.layers.sumOf { it.qtyMilli })
        assertTrue(m.applyCounts(mapOf("a" to 4_000), false, ""))
        assertEquals(4_000, m.data.items.first { it.id == "a" }.layers.sumOf { it.qtyMilli })
        assertTrue(m.data.log.any { it.text.contains("جرد لبن") })
    }
    @Test fun wasteRecordsCostAndReducesStock() {
        val m = model(); assertTrue(m.recordWaste("a", 2000, false, "انتهت الصلاحية"))
        assertEquals(8_000, m.data.items.first { it.id == "a" }.qtyMilli); assertEquals(1200, m.data.waste.single().cost)
        assertFalse(m.recordWaste("a", 99_000, false, "x")); assertFalse(m.recordWaste("a", 1000, false, ""))
    }
    @Test fun priceRaiseRoundsToStep() {
        val ch = PriceRaise.calc(listOf(milk.copy(boxQty = 6, boxPrice = 5400)), 10.0, "ألبان", 25)
        assertEquals(1100, ch.single().newPrice); assertEquals(5950, ch.single().newBoxPrice)  // 5940 → أقرب ربع جنيه
        assertTrue(PriceRaise.calc(listOf(milk), 10.0, "لحوم", 25).isEmpty())
        val m = model(); assertTrue(m.raisePrices(PriceRaise.calc(m.data.items, 10.0, "", 25), "10٪")); assertEquals(1100, m.data.items.first { it.id == "a" }.price)
    }
    @Test fun productionConsumesIngredientsAndCostsOutput() {
        val pie = StockItem(id = "p", name = "فطيرة", price = 3000)
        val m = model(AppData(items = listOf(milk, cheese, pie)))
        assertTrue(m.saveRecipe(Recipe("r1", "فطيرة", "p", 10_000, listOf(RecipeLine("a", 2000), RecipeLine("b", 1000)))))
        assertTrue(m.produce("r1", 2))
        val p = m.data.items.first { it.id == "p" }; assertEquals(20_000, p.qtyMilli)
        assertEquals(2400 + 10_000, p.layers.single().costTotal) // 4 لبن (2400) + 2 كيلو جبنة (10000)
        assertEquals(6_000, m.data.items.first { it.id == "a" }.qtyMilli)
        assertFalse(m.produce("r1", 50)); assertFalse(m.saveRecipe(Recipe("r2", "x", "a", 1000, listOf(RecipeLine("a", 1000)))))
    }
    @Test fun supplierReturnReducesStockAndDebtOrReturnsCash() {
        val data = AppData(items = listOf(milk), suppliers = listOf(Supplier("s1", "مورد", owed = 5000)))
        val m = model(data)
        assertTrue(m.supplierReturn("s1", "a", false, 2000, 1200, false))
        assertEquals(8_000, m.data.items.single().qtyMilli); assertEquals(3800, m.data.suppliers.single().owed)
        assertFalse(m.supplierReturn("s1", "a", false, 1000, 600, true)) // من غير وردية
        m.openShift(1000); assertTrue(m.supplierReturn("s1", "a", false, 1000, 600, true))
        assertEquals(1600, m.drawerCash()); assertEquals(3800, m.data.suppliers.single().owed)
        assertFalse(m.supplierReturn("s1", "a", false, 99_000, 1, false))
    }
    @Test fun chequesAdjustBalancesAndBounceRestores() {
        val data = AppData(customers = listOf(Customer("c1", "أحمد", balance = 5000)), suppliers = listOf(Supplier("s1", "مورد", owed = 7000)))
        val m = model(data)
        assertTrue(m.addCheque(Cheque("q1", true, "أحمد", "c1", "100", amount = 3000, dueAt = 0)))
        assertEquals(2000, m.data.customers.single().balance)
        assertTrue(m.setChequeStatus("q1", "bounced")); assertEquals(5000, m.data.customers.single().balance)
        assertFalse(m.setChequeStatus("q1", "cleared"))
        assertTrue(m.addCheque(Cheque("q2", false, "مورد", "s1", "200", amount = 2000, dueAt = 0)))
        assertEquals(5000, m.data.suppliers.single().owed); assertTrue(m.setChequeStatus("q2", "cleared")); assertEquals(5000, m.data.suppliers.single().owed)
        assertFalse(m.addCheque(Cheque("q3", true, "x", amount = 0, number = "1", dueAt = 0)))
    }
    @Test fun partialReturnsRefundExactlyAndRestoreStock() {
        val m = model(AppData(items = listOf(milk), customers = listOf(Customer("c1", "منى"))))
        m.openShift(0)
        val t = PricingEngine().price(listOf(Line(Item("a", "لبن", 1000), 3000)))
        val inv = m.completeSale(t, listOf(Tender(Method.CASH, 1000)), ChangeTo.CASH, "c1")!!    // 3000 فاتورة، 1000 كاش، 2000 آجل
        assertEquals(7_000, m.data.items.single().qtyMilli)
        val r1 = m.returnSale(inv.id, mapOf(0 to 1000L), "CASH")!!
        assertEquals(1000, r1.amount); assertEquals(8_000, m.data.items.single().qtyMilli); assertEquals(0, m.drawerCash())
        assertNull(m.returnSale(inv.id, mapOf(0 to 5000L), "CASH"))
        val r2 = m.returnSale(inv.id, mapOf(0 to 2000L), "CUSTOMER")!!
        assertEquals(2000, r2.amount); assertEquals(10_000, m.data.items.single().qtyMilli); assertEquals(0, m.data.customers.single().balance)
        assertNull(m.returnSale(inv.id, mapOf(0 to 1L), "CASH"))
    }
    @Test fun deliveryFeeBooksOnceAsExpense() {
        val m = model(); m.openShift(5000)
        assertTrue(m.addDelivery(Delivery("d1", "i1", 1, 0, "عميل", "010", "شارع ١", fee = 1500, courier = "سعيد")))
        assertTrue(m.setDeliveryStatus("d1", "out")); assertEquals(5000, m.drawerCash())
        assertTrue(m.setDeliveryStatus("d1", "done")); assertEquals(3500, m.drawerCash())
        assertTrue(m.setDeliveryStatus("d1", "done")); assertEquals(3500, m.drawerCash())
    }
}
