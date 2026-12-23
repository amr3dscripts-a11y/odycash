package com.amr3d.odycash

import com.amr3d.odycash.core.*
import com.amr3d.odycash.data.AppData
import com.amr3d.odycash.data.Loaded
import com.amr3d.odycash.data.Store
import com.amr3d.odycash.model.*
import java.nio.file.Files
import kotlin.test.*

class LedgerTest {
    private val milk = StockItem(id = "a", name = "لبن", barcode = "111", price = 1000, cost = 600, qtyMilli = 10_000, layers = listOf(CostLayer(0, 10_000, 6000)))
    private fun model(vararg extra: Customer, items: List<StockItem> = listOf(milk), codes: Boolean = false) = AppModel(
        Store(Files.createTempDirectory("ody-l").toFile()),
        Loaded(AppData(items = items, customers = extra.toList(), ownerCode = if (codes) "1234" else ""), false))
    private fun sale(m: AppModel, qty: Long, vararg t: Tender, ct: ChangeTo = ChangeTo.CASH, cid: String = ""): Invoice? =
        m.completeSale(PricingEngine().price(listOf(Line(Item("a", "لبن", 1000), qty))), t.toList(), ct, cid)

    @Test fun noShiftNoSale() {
        val m = model(); assertNull(sale(m, 2000, Tender(Method.CASH, 2000))); assertEquals(10_000, m.data.items.single().qtyMilli)
    }
    @Test fun cashSaleRecordsStockCostAndDrawer() {
        val m = model(); m.openShift(100_000)
        val i = sale(m, 2000, Tender(Method.CASH, 2000))!!
        assertEquals(8_000, m.data.items.single().qtyMilli); assertEquals(1200, i.lines.single().cost)
        assertEquals(102_000, m.drawerCash()); assertEquals(800, Ledger.profit(m.data.invoices)); assertEquals(1, i.no)
    }
    @Test fun creditSaleAndCollection() {
        val c = Customer("c1", "أحمد"); val m = model(c); m.openShift(0)
        assertNull(sale(m, 2000, Tender(Method.CASH, 500))) // آجل من غير عميل
        val i = sale(m, 2000, Tender(Method.CASH, 500), cid = "c1")!!
        assertEquals(1500, i.onCredit); assertEquals(1500, m.data.customers.single().balance)
        assertEquals(500, m.drawerCash())
        assertTrue(m.collect("c1", 1000, "CASH")); assertEquals(500, m.data.customers.single().balance); assertEquals(1500, m.drawerCash())
        assertTrue(m.collect("c1", 500, "VISA")); assertEquals(0, m.data.customers.single().balance); assertEquals(1500, m.drawerCash())
    }
    @Test fun changeToCustomerCreditAndHeldChange() {
        val c = Customer("c1", "منى"); val m = model(c); m.openShift(0)
        val i = sale(m, 2000, Tender(Method.CASH, 2500), ct = ChangeTo.CUSTOMER_CREDIT, cid = "c1")!!
        assertEquals(500, i.change); assertEquals(-500, m.data.customers.single().balance); assertEquals(2500, m.drawerCash())
        val j = sale(m, 1000, Tender(Method.CASH, 1200), ct = ChangeTo.CASH)!!
        assertEquals(200, j.change); assertEquals(2500 + 1000, m.drawerCash())
    }
    @Test fun voidRestoresStockAndCustomer() {
        val c = Customer("c1", "أحمد"); val m = model(c); m.openShift(0)
        val i = sale(m, 3000, Tender(Method.CASH, 1000), cid = "c1")!!
        assertEquals(7_000, m.data.items.single().qtyMilli); assertEquals(2000, m.data.customers.single().balance)
        assertTrue(m.voidInvoice(i.id, "غلطة"))
        assertEquals(10_000, m.data.items.single().qtyMilli); assertEquals(0, m.data.customers.single().balance)
        assertEquals(0, m.drawerCash()); assertFalse(m.voidInvoice(i.id, "تاني"))
    }
    @Test fun boxLinesDeductPieces() {
        val boxed = milk.copy(boxQty = 6, boxPrice = 5400)
        val m = model(items = listOf(boxed)); m.openShift(0)
        val t = PricingEngine().price(listOf(Line(Item("a#box", "لبن علبة", 5400), 1000)))
        val i = m.completeSale(t, listOf(Tender(Method.CASH, 5400)), ChangeTo.CASH)!!
        assertEquals(4_000, m.data.items.single().qtyMilli); assertEquals(6_000, i.lines.single().baseMilli); assertEquals(3600, i.lines.single().cost)
    }
    @Test fun closeShiftComparesWithExpected() {
        val m = model(); m.openShift(10_000); sale(m, 1000, Tender(Method.CASH, 1000))
        assertTrue(m.addExpense("إيجار", 500, "", true)); assertEquals(10_500, m.drawerCash())
        val s = m.closeShift(10_000)!!
        assertEquals(10_500, s.expectedCash); assertEquals(10_000, s.countedCash)
        assertTrue(m.data.log.any { it.text.contains("فرق في الدرج") }); assertNull(m.currentShift)
    }
    @Test fun supplierPaymentFromDrawer() {
        val m = AppModel(Store(Files.createTempDirectory("ody-s").toFile()), Loaded(AppData(suppliers = listOf(Supplier("s1", "مورد", owed = 5000))), false))
        assertFalse(m.paySupplier("s1", 1000, fromDrawer = true)) // من غير وردية
        m.openShift(10_000); assertTrue(m.paySupplier("s1", 1000, fromDrawer = true))
        assertEquals(4000, m.data.suppliers.single().owed); assertEquals(9_000, m.drawerCash())
        assertTrue(m.paySupplier("s1", 500)); assertEquals(9_000, m.drawerCash())
    }
    @Test fun loginAndPermissions() {
        val m = model(codes = true); assertTrue(m.needsLogin)
        assertFalse(m.login("0000")); assertTrue(m.login("1234")); assertTrue(m.can("admin")); assertFalse(m.needsLogin)
        assertTrue(m.saveEmployee(Employee("e1", "سعيد", "55", "cashier", setOf("refund"))))
        m.logout(); assertTrue(m.login("55"))
        assertTrue(m.can("refund")); assertFalse(m.can("reports")); assertFalse(m.can("admin"))
        assertFalse(m.saveEmployee(Employee("e2", "تاني", "55")))
    }
}
