package com.amr3d.odycash.model

import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode

/** صنف في المخزون. المبالغ بالقروش، والكميات بالألف من الوحدة (قطعة ×١٠٠٠، كيلو = جرام). */
@Serializable
data class StockItem(
    val id: String, val name: String, val group: String = "", val unit: String = "قطعة", val barcode: String = "",
    val cost: Long = 0, val price: Long = 0, val qtyMilli: Long = 0, val minMilli: Long = 0,
)

/** سجل الاستثناءات: مين عمل إيه وامتى. */
@Serializable
data class LogEntry(val at: Long, val who: String, val text: String)

object Inv {
    fun fmtQty(unit: String, q: Long): String = if (unit == "قطعة") "${q / 1000} قطعة"
        else BigDecimal(q).movePointLeft(3).stripTrailingZeros().toPlainString() + " " + unit
    fun parse(s: String, places: Int): Long? = runCatching {
        BigDecimal(s.trim().replace(',', '.')).movePointRight(places).setScale(0, RoundingMode.HALF_UP).toLong()
    }.getOrNull()
    fun text(v: Long, places: Int): String = BigDecimal(v).movePointLeft(places).stripTrailingZeros().toPlainString()
    fun sample(): List<StockItem> = SampleCatalog.super_.map {
        StockItem(it.item.id, it.item.name, if (it.weighed) "خضار ولحوم" else "عام", if (it.weighed) "كيلو" else "قطعة", it.barcode,
            it.item.price * 7 / 10, it.item.price, if (it.outOfStock) 0 else if (it.weighed) 20000 else 24000, if (it.weighed) 3000 else 6000)
    }
}
