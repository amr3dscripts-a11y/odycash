package com.amr3d.odycash

import com.amr3d.odycash.data.AppData
import com.amr3d.odycash.data.Loaded
import com.amr3d.odycash.data.Store
import com.amr3d.odycash.model.StockItem
import java.nio.file.Files
import kotlin.test.*

class TransferTest {
    private fun model(shop: Long, wh: Long): AppModel {
        val store = Store(Files.createTempDirectory("ody-t").toFile())
        val item = StockItem(id = "a", name = "لبن", price = 4500, qtyMilli = shop, warehouseMilli = wh)
        return AppModel(store, Loaded(AppData(items = listOf(item)), false))
    }
    @Test fun cannotMoveMoreThanShopHas() {
        val m = model(10_000, 50_000)
        assertFalse(m.transfer("a", 15_000, toShop = false))
        assertEquals(10_000, m.data.items[0].qtyMilli); assertEquals(50_000, m.data.items[0].warehouseMilli)
    }
    @Test fun cannotMoveMoreThanWarehouseHas() {
        val m = model(10_000, 5_000)
        assertFalse(m.transfer("a", 6_000, toShop = true))
        assertEquals(10_000, m.data.items[0].qtyMilli); assertEquals(5_000, m.data.items[0].warehouseMilli)
    }
    @Test fun validMoveKeepsTotal() {
        val m = model(10_000, 5_000)
        assertTrue(m.transfer("a", 4_000, toShop = false))
        assertEquals(6_000, m.data.items[0].qtyMilli); assertEquals(9_000, m.data.items[0].warehouseMilli)
        assertEquals(15_000, m.data.items[0].qtyMilli + m.data.items[0].warehouseMilli)
    }
    @Test fun zeroOrNegativeRejected() {
        val m = model(10_000, 5_000)
        assertFalse(m.transfer("a", 0, toShop = true)); assertFalse(m.transfer("a", -1_000, toShop = false))
    }
}
