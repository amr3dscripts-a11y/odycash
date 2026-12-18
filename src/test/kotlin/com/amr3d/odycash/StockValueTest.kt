package com.amr3d.odycash

import com.amr3d.odycash.core.StockValues
import com.amr3d.odycash.model.StockItem
import kotlin.test.*

class StockValueTest {
    @Test fun sumsCostAndSaleForShopAndWarehouse() {
        val a = StockItem(id = "a", name = "لبن", cost = 3000, price = 4500, qtyMilli = 10_000, warehouseMilli = 20_000)
        val b = StockItem(id = "b", name = "جبنة", unit = "كيلو", cost = 20000, price = 32000, qtyMilli = 2_500)
        val v = StockValues.of(listOf(a, b))
        assertEquals(30_000 + 50_000, v.shopCost); assertEquals(60_000, v.warehouseCost)
        assertEquals(45_000 + 80_000, v.shopSale); assertEquals(90_000, v.warehouseSale)
        assertEquals(190_000, v.cost); assertEquals(215_000, v.sale); assertEquals(25_000, v.profit)
    }
    @Test fun negativeBalanceIgnored() {
        val a = StockItem(id = "a", name = "x", cost = 1000, price = 2000, qtyMilli = -5_000)
        assertEquals(0, StockValues.of(listOf(a)).cost)
    }
}
