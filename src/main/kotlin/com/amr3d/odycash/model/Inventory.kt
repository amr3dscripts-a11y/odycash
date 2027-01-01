package com.amr3d.odycash.model

import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode

/** طبقة تكلفة داخلية: كل استلام بياخد سعره. البيع بيخصم من الأقدم أولًا. المستخدم مابيشوفهاش. */
@Serializable
data class CostLayer(val at: Long, val qtyMilli: Long, val costTotal: Long)

/** صنف في المخزون. المبالغ بالقروش، والكميات بالألف من الوحدة. qtyMilli = رصيد المحل، warehouseMilli = رصيد المخزن. */
@Serializable
data class StockItem(
    val id: String, val name: String, val group: String = "", val unit: String = "قطعة", val barcode: String = "",
    val cost: Long = 0, val price: Long = 0, val qtyMilli: Long = 0, val minMilli: Long = 0,
    val boxQty: Int = 0, val boxPrice: Long = 0, val warehouseMilli: Long = 0, val layers: List<CostLayer> = emptyList(),
    /** كود الميزان (٥ أرقام) للأصناف اللي بتتباع بباركود الميزان. */
    val plu: String = "",
)

/**
 * خلص فعلًا: رصيد المحل صفر أو أقل.
 * (رصيد المخزن مش داخل هنا — ده قرار منفصل لسه مستني رد عمرو.)
 */
val StockItem.isOut: Boolean get() = qtyMilli <= 0

/**
 * قرب يخلص: لسه فيه رصيد، **وفيه حد أدنى متسجّل**، والرصيد ≤ الحد.
 * قبل كده العدّاد فوق كان بيستخدم شرط تاني (min>0 && qty<=min) فكان بيخلط اللي خلص
 * باللي قرب يخلص، وكان بيطنّش الأصناف اللي خلصت ومفيهاش حد أدنى — فكان بيقول ٣ وفيه ٦.
 */
val StockItem.isLow: Boolean get() = !isOut && minMilli > 0 && qtyMilli <= minMilli

@Serializable
data class Supplier(val id: String, val name: String, val phone: String = "", val owed: Long = 0)
@Serializable
data class PurchaseLine(val itemId: String, val name: String, val qtyMilli: Long, val costTotal: Long, val toWarehouse: Boolean = false)
@Serializable
data class Purchase(val id: String, val at: Long, val supplierId: String, val supplierName: String, val lines: List<PurchaseLine>, val total: Long, val paid: Long)
/** المزايا الاختيارية: بتتقفل افتراضيًا وتتفتح من الإعداد السريع أو الإعدادات. */
@Serializable
data class Features(val warehouse: Boolean = false, val credit: Boolean = false)
/** سجل الاستثناءات: مين عمل إيه وامتى. */
@Serializable
data class LogEntry(val at: Long, val who: String, val text: String)

object Inv {
    fun fmtQty(unit: String, q: Long): String = if (unit == "قطعة") "${q / 1000} قطعة"
        else BigDecimal(q).movePointLeft(3).stripTrailingZeros().toPlainString() + " " + unit
    /** "٥ علب و٣ قطع" للصنف اللي له علبة. */
    fun fmtShop(i: StockItem, q: Long): String {
        if (i.unit != "قطعة" || i.boxQty <= 1) return fmtQty(i.unit, q)
        val pieces = q / 1000; val b = pieces / i.boxQty; val r = pieces % i.boxQty
        return if (b == 0L) "$r قطعة" else if (r == 0L) "$b علبة" else "$b علبة و$r قطعة"
    }
    fun parse(s: String, places: Int): Long? = runCatching {
        BigDecimal(s.trim().replace(',', '.')).movePointRight(places).setScale(0, RoundingMode.HALF_UP).toLong()
    }.getOrNull()
    fun text(v: Long, places: Int): String = BigDecimal(v).movePointLeft(places).stripTrailingZeros().toPlainString()
    /** خصم الكمية المباعة من الطبقات، الأقدم أولًا. */
    fun consume(layers: List<CostLayer>, qty: Long): List<CostLayer> {
        var left = qty; val out = mutableListOf<CostLayer>()
        for (l in layers) {
            if (left <= 0) out += l
            else if (l.qtyMilli <= left) left -= l.qtyMilli
            else { val used = l.costTotal * left / l.qtyMilli; out += CostLayer(l.at, l.qtyMilli - left, l.costTotal - used); left = 0 }
        }
        return out
    }
    /** زي consume بس بترجّع كمان تكلفة الكمية المباعة. اللي مالوش طبقة بيتحسب بآخر سعر تكلفة. */
    fun consumeCost(layers: List<CostLayer>, qty: Long, fallbackUnitCost: Long): Pair<List<CostLayer>, Long> {
        var left = qty; var cost = 0L; val out = mutableListOf<CostLayer>()
        for (l in layers) {
            if (left <= 0) out += l
            else if (l.qtyMilli <= left) { left -= l.qtyMilli; cost += l.costTotal }
            else { val used = l.costTotal * left / l.qtyMilli; cost += used; out += CostLayer(l.at, l.qtyMilli - left, l.costTotal - used); left = 0 }
        }
        if (left > 0) cost += (fallbackUnitCost * left + 500) / 1000
        return out to cost
    }
    fun sample(): List<StockItem> = SampleCatalog.super_.map {
        StockItem(it.item.id, it.item.name, if (it.weighed) "خضار ولحوم" else "عام", if (it.weighed) "كيلو" else "قطعة", it.barcode,
            it.item.price * 7 / 10, it.item.price, if (it.outOfStock) 0 else if (it.weighed) 20000 else 24000, if (it.weighed) 3000 else 6000)
    }
}
