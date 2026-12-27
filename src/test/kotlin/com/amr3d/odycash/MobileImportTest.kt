package com.amr3d.odycash

import com.amr3d.odycash.core.MobileImport
import com.amr3d.odycash.data.AppData
import com.amr3d.odycash.data.Loaded
import com.amr3d.odycash.data.Store
import com.amr3d.odycash.model.StockItem
import java.nio.file.Files
import kotlin.test.*

class MobileImportTest {
    private fun json(id: String, name: String, bc: String, extra: String = "") =
        """{"schemaVersion":1,"id":"$id","name":"$name","barcode":"$bc","status":"submitted","qty":10,"sellPrice":12.5,"buyPrice":8$extra}"""
    private fun model(vararg items: StockItem) = AppModel(Store(Files.createTempDirectory("ody-m").toFile()), Loaded(AppData(items = items.toList()), false))

    @Test fun parsesQtyAndPrices() {
        val r = MobileImport.parse(json("abc123456", "عصير", "6221"))!!
        val i = MobileImport.toItem(r, 1L)
        assertEquals(1250, i.price); assertEquals(800, i.cost); assertEquals(10_000, i.qtyMilli)
        assertEquals(8000, i.layers.single().costTotal)
    }
    @Test fun ignoresBrokenOrProcessed() {
        assertNull(MobileImport.parse("not json"))
        assertNull(MobileImport.parse("""{"id":"x","name":"a","status":"added"}"""))
        assertNull(MobileImport.parse("""{"id":"","name":"a"}"""))
    }
    @Test fun approveAddsNewAndSkipsExistingBarcode() {
        val m = model(StockItem(id = "old", name = "لبن", barcode = "111", qtyMilli = 5000))
        val a = MobileImport.parse(json("id-aaaaaa", "جديد", "222"))!!
        val b = MobileImport.parse(json("id-bbbbbb", "لبن تاني", "111"))!!
        assertEquals(2, m.addToInbox(listOf(a, b)))
        val r = m.approveRequests(setOf(a.id, b.id))
        assertEquals(1, r.added); assertEquals(1, r.duplicates)
        assertEquals(2, m.data.items.size); assertEquals(5000, m.data.items.first { it.id == "old" }.qtyMilli)
        assertTrue(m.data.inbox.isEmpty())
    }
    @Test fun warehousePlaceGoesToWarehouseOnlyWhenFeatureIsOn() {
        val on = AppModel(Store(Files.createTempDirectory("ody-w").toFile()), Loaded(AppData(features = com.amr3d.odycash.model.Features(warehouse = true)), false))
        val off = model()
        val r = MobileImport.parse(json("id-dddddd", "مخزني", "444", ",\"place\":\"warehouse\""))!!
        on.addToInbox(listOf(r)); on.approveRequests(setOf(r.id))
        assertEquals(10_000, on.data.items.single().warehouseMilli); assertEquals(0, on.data.items.single().qtyMilli)
        off.addToInbox(listOf(r)); off.approveRequests(setOf(r.id))
        assertEquals(10_000, off.data.items.single().qtyMilli); assertEquals(0, off.data.items.single().warehouseMilli)
    }
    @Test fun editedRequestIsWhatGetsApproved() {
        val m = model()
        val r = MobileImport.parse(json("id-eeeeee", "اسم غلط", "555"))!!
        m.addToInbox(listOf(r))
        m.editRequest(r.copy(name = "الاسم الصح", sell = "20", qty = "3"))
        m.approveRequests(setOf(r.id))
        val i = m.data.items.single(); assertEquals("الاسم الصح", i.name); assertEquals(2000, i.price); assertEquals(3000, i.qtyMilli)
    }
    @Test fun sameRequestIsNotImportedTwice() {
        val m = model()
        val a = MobileImport.parse(json("id-cccccc", "صنف", "333"))!!
        assertEquals(1, m.addToInbox(listOf(a)))
        m.approveRequests(setOf(a.id))
        assertEquals(0, m.addToInbox(listOf(a)))
        assertEquals(1, m.data.items.size)
    }

    @Test fun kiloItemsAndBoxesKeepTheirShape() {
        val kg = MobileImport.parse("""{"id":"k-111111","name":"جبنة","barcode":"","status":"submitted","unit":"كيلو","qty":2.5,"sellPrice":80,"buyPrice":50,"plu":"12345"}""")!!
        val k = MobileImport.toItem(kg, 1L)
        assertEquals("كيلو", k.unit); assertEquals(2500, k.qtyMilli); assertEquals(8000, k.price); assertEquals(5000, k.cost); assertEquals("12345", k.plu)
        val bx = MobileImport.parse("""{"id":"b-222222","name":"عصير","barcode":"622","status":"submitted","qty":24,"boxQty":12,"boxSellPrice":120,"boxBuyPrice":96}""")!!
        val b = MobileImport.toItem(bx, 1L)
        assertEquals("قطعة", b.unit); assertEquals(12, b.boxQty); assertEquals(12_000, b.boxPrice)
        assertEquals(1000, b.price); assertEquals(800, b.cost); assertEquals(24_000, b.qtyMilli); assertEquals(19_200, b.layers.single().costTotal)
    }
    @Test fun kiloFromTheNewPhoneArrivesInBigUnits() {
        // التطبيق الجديد بيبعت الكمية بالوحدة الأساسية (٢٥٠٠ جرام) + unitWord + scale
        val r = MobileImport.parse("""{"id":"k-444444","name":"سكر","status":"submitted","qty":2500,"unitWord":"كيلو","unit":"كيلو","scale":1000,"sellPrice":30,"buyPrice":25}""")!!
        assertEquals("2.5", r.qty); assertEquals("كيلو", r.unit)
        val i = MobileImport.toItem(r, 1L)
        assertEquals("كيلو", i.unit); assertEquals(2500, i.qtyMilli); assertEquals(3000, i.price); assertEquals(2500, i.cost)
        // متر: ٣٥ سم = ٠.٣٥ متر
        val m = MobileImport.parse("""{"id":"m-555555","name":"سلك","status":"submitted","qty":35,"unitWord":"متر","scale":100}""")!!
        assertEquals("0.35", m.qty); assertEquals(350, MobileImport.toItem(m, 1L).qtyMilli)
        // والطلب القديم اللي مفيهوش scale بيتقرا زي ما هو
        val old = MobileImport.parse("""{"id":"o-666666","name":"جبنة","status":"submitted","qty":2.5,"unit":"كيلو"}""")!!
        assertEquals("2.5", old.qty); assertEquals(2500, MobileImport.toItem(old, 1L).qtyMilli)
    }

    @Test fun duplicateScaleCodeIsDroppedOnApprove() {
        val m = model(StockItem(id = "old", name = "زبدة", unit = "كيلو", plu = "12345", qtyMilli = 1000))
        val r = MobileImport.parse("""{"id":"k-333333","name":"جبنة","status":"submitted","unit":"كيلو","qty":1,"sellPrice":10,"plu":"12345"}""")!!
        m.addToInbox(listOf(r)); m.approveRequests(setOf(r.id))
        assertEquals("", m.data.items.first { it.id != "old" }.plu); assertEquals("12345", m.data.items.first { it.id == "old" }.plu)
    }
}
