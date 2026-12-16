package com.amr3d.odycash.core

data class Item(val id: String, val name: String, val price: Long)
/** عرض بيحطه المدير على أصناف معينة، وبينزل لوحده لما الصنف يدخل الفاتورة. */
data class OfferRule(val itemIds: Set<String>, val pct: Int)
data class Line(val item: Item, val qtyMilli: Long = 1000)
data class PricedLine(val line: Line, val original: Long, val unit: Long, val total: Long, val offerPct: Int)
data class Totals(val lines: List<PricedLine>, val sub: Long, val service: Long, val total: Long)

class PricingEngine(private val offers: List<OfferRule> = emptyList(), private val serviceBps: Int = 0) {
    fun price(lines: List<Line>, serviceOn: Boolean = serviceBps > 0): Totals {
        val priced = lines.map { l ->
            val best = offers.filter { l.item.id in it.itemIds }.maxOfOrNull { it.pct } ?: 0
            val unit = l.item.price - Money.pct(l.item.price, best * 100)
            PricedLine(l, l.item.price, unit, Money.lineTotal(unit, l.qtyMilli), best)
        }
        val sub = priced.sumOf { it.total }
        val service = if (serviceOn) Money.pct(sub, serviceBps) else 0L
        return Totals(priced, sub, service, sub + service)
    }
}
