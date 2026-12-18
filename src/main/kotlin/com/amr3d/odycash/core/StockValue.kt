package com.amr3d.odycash.core

import com.amr3d.odycash.model.StockItem

data class StockValue(val shopCost: Long, val warehouseCost: Long, val shopSale: Long, val warehouseSale: Long) {
    val cost get() = shopCost + warehouseCost
    val sale get() = shopSale + warehouseSale
    val profit get() = sale - cost
}

object StockValues {
    /** قيمة البضاعة: الكمية (بالألف) × سعر الوحدة. الرصيد السالب (بيع قبل الرصيد) مابيتحسبش. */
    fun of(items: List<StockItem>): StockValue {
        var sc = 0L; var wc = 0L; var ss = 0L; var ws = 0L
        for (i in items) {
            val s = i.qtyMilli.coerceAtLeast(0); val w = i.warehouseMilli.coerceAtLeast(0)
            sc += Money.lineTotal(i.cost, s); wc += Money.lineTotal(i.cost, w)
            ss += Money.lineTotal(i.price, s); ws += Money.lineTotal(i.price, w)
        }
        return StockValue(sc, wc, ss, ws)
    }
}
