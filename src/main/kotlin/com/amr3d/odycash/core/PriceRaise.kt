package com.amr3d.odycash.core

import com.amr3d.odycash.model.StockItem

/** رفع (أو خفض) الأسعار بنسبة. step = التقريب بالقروش (مثلاً 25 = لأقرب ربع جنيه، 1 = من غير تقريب). */
object PriceRaise {
    data class Change(val item: StockItem, val newPrice: Long, val newBoxPrice: Long)

    fun round(v: Double, step: Long): Long { val s = step.coerceAtLeast(1); return Math.round(v / s) * s }

    fun calc(items: List<StockItem>, pct: Double, group: String, step: Long): List<Change> =
        items.filter { group.isBlank() || it.group == group }.mapNotNull { i ->
            val np = round(i.price * (1 + pct / 100.0), step).coerceAtLeast(1)
            val nb = if (i.boxQty > 1 && i.boxPrice > 0) round(i.boxPrice * (1 + pct / 100.0), step).coerceAtLeast(1) else i.boxPrice
            if (np == i.price && nb == i.boxPrice) null else Change(i, np, nb)
        }
}
