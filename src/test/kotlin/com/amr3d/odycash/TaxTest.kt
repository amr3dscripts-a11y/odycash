package com.amr3d.odycash

import com.amr3d.odycash.core.*
import com.amr3d.odycash.data.AppData
import com.amr3d.odycash.data.Loaded
import com.amr3d.odycash.data.Store
import com.amr3d.odycash.model.*
import java.nio.file.Files
import kotlin.test.*

class TaxTest {
    @Test fun exclusiveAddsOnTop() { val r = Tax.calc(10_000, TaxConfig(true, 1400, false)); assertEquals(1400, r.tax); assertEquals(11_400, r.total) }
    @Test fun inclusiveOnlyExtractsTheShare() { val r = Tax.calc(11_400, TaxConfig(true, 1400, true)); assertEquals(1400, r.tax); assertEquals(11_400, r.total) }
    @Test fun disabledOrZeroDoesNothing() { assertEquals(0, Tax.calc(10_000, TaxConfig(false, 1400)).tax); assertEquals(10_000, Tax.calc(10_000, TaxConfig(true, 0)).total) }
    @Test fun parsesPercent() { assertEquals(1400, Tax.parseBp("14")); assertEquals(1450, Tax.parseBp("14.5")); assertNull(Tax.parseBp("0")); assertNull(Tax.parseBp("abc")); assertEquals("14", Tax.pctText(1400)) }

    private val milk = StockItem(id = "a", name = "لبن", price = 1000, cost = 600, qtyMilli = 10_000, layers = listOf(CostLayer(0, 10_000, 6000)))
    private fun model(tax: TaxConfig) = AppModel(Store(Files.createTempDirectory("ody-t").toFile()), Loaded(AppData(items = listOf(milk), tax = tax), false))
    private fun totals(q: Long) = PricingEngine().price(listOf(Line(Item("a", "لبن", 1000), q)))

    @Test fun exclusiveSaleChargesTaxAndProfitExcludesIt() {
        val m = model(TaxConfig(true, 1400, false)); m.openShift(0)
        val i = m.completeSale(totals(10_000), listOf(Tender(Method.CASH, 11_400)), ChangeTo.CASH)!!
        assertEquals(11_400, i.total); assertEquals(1400, i.tax); assertEquals(11_400, m.drawerCash())
        assertEquals(4000, Ledger.profit(m.data.invoices))   // 10000 - 6000، من غير الضريبة
        assertEquals(1400, Ledger.tax(m.data.invoices))
    }
    @Test fun inclusiveSaleKeepsPriceAndExtractsTax() {
        val m = model(TaxConfig(true, 1400, true)); m.openShift(0)
        val i = m.completeSale(totals(10_000), listOf(Tender(Method.CASH, 10_000)), ChangeTo.CASH)!!
        assertEquals(10_000, i.total); assertEquals(1228, i.tax); assertTrue(i.taxInclusive)
    }
    @Test fun returnRefundsTheTaxShareToo() {
        val m = model(TaxConfig(true, 1400, false)); m.openShift(0)
        val i = m.completeSale(totals(10_000), listOf(Tender(Method.CASH, 11_400)), ChangeTo.CASH)!!
        val r = m.returnSale(i.id, mapOf(0 to 5_000L), "CASH")!!
        assertEquals(5_700, r.amount); assertEquals(700, r.tax); assertEquals(5_700, m.drawerCash())
        val r2 = m.returnSale(i.id, mapOf(0 to 5_000L), "CASH")!!
        assertEquals(5_700, r2.amount); assertEquals(0, m.drawerCash())
    }
    @Test fun noTaxByDefault() {
        val m = model(TaxConfig()); m.openShift(0)
        val i = m.completeSale(totals(1_000), listOf(Tender(Method.CASH, 1_000)), ChangeTo.CASH)!!
        assertEquals(0, i.tax); assertEquals(1_000, i.total)
    }
}
