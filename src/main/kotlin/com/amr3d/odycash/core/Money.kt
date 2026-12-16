package com.amr3d.odycash.core

/** كل المبالغ بالقروش (Long)، والكميات بالألف (جرام/مل/سم). مفيش Double في الحسابات. */
object Money {
    fun fmt(p: Long): String = "${p / 100}.${(p % 100).toString().padStart(2, '0')} ج.م"
    /** إجمالي السطر = السعر × الكمية (الكمية بالألف). */
    fun lineTotal(unitPrice: Long, qtyMilli: Long): Long = (unitPrice * qtyMilli + 500) / 1000
    /** نسبة بالـ basis points (١٢٪ = 1200). */
    fun pct(amount: Long, bps: Int): Long = (amount * bps + 5000) / 10000
    /** الكمية (بالألف) اللي بتساوي مبلغ معيّن، لو الزبون قال "بـ ٦٠ جنيه جبنة". */
    fun qtyForAmount(unitPrice: Long, amount: Long): Long = (amount * 1000 + unitPrice / 2) / unitPrice
    /** توزيع بالتناسب: المجموع بالظبط يساوي total، وآخر نصيب بياخد فرق القروش. */
    fun allocate(total: Long, weights: List<Long>): List<Long> {
        require(weights.isNotEmpty())
        val sum = weights.sum()
        if (sum == 0L) return splitEqual(total, weights.size)
        val shares = weights.map { total * it / sum }.toMutableList()
        shares[shares.lastIndex] += total - shares.sum()
        return shares
    }
    fun splitEqual(total: Long, n: Int): List<Long> {
        require(n > 0)
        val shares = MutableList(n) { total / n }
        shares[n - 1] += total - shares.sum()
        return shares
    }
}
