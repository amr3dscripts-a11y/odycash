package com.amr3d.odycash.core

import com.amr3d.odycash.model.TaxConfig

/** الضريبة على الفاتورة. exclusive: بتتضاف فوق مجموع الأصناف. inclusive: مضمّنة في الأسعار (بنطلّع حصتها بس). كله بالقروش. */
object Tax {
    data class Result(val subtotal: Long, val tax: Long, val total: Long)

    fun calc(subtotal: Long, cfg: TaxConfig): Result {
        if (!cfg.enabled || cfg.bp <= 0 || subtotal <= 0) return Result(subtotal, 0, subtotal)
        return if (cfg.inclusive) Result(subtotal, (subtotal * cfg.bp + (10_000 + cfg.bp) / 2) / (10_000 + cfg.bp), subtotal)
        else { val t = (subtotal * cfg.bp + 5_000) / 10_000; Result(subtotal, t, subtotal + t) }
    }
    fun pctText(bp: Int): String = java.math.BigDecimal(bp).movePointLeft(2).stripTrailingZeros().toPlainString()
    fun parseBp(s: String): Int? = s.trim().replace(',', '.').toBigDecimalOrNull()?.movePointRight(2)?.toInt()?.takeIf { it in 1..9999 }
}
