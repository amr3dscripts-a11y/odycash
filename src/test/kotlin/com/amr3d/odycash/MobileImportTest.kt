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
}
