package com.odycash.app.core

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * وحدات القياس: كيلو (أساسها جرام)، لتر (أساسه مللي)، متر (أساسه سم، يعني المتر = 100 سم).
 * الكمية على الشاشة بالوحدة الكبيرة (2.5 متر)، والمتبعت لكاشيرك رقم صحيح بالوحدة الأساسية (250 سم).
 * العلبة والقطعة scale = 1.
 */
object Units {
    const val NEEDS_UPDATE = "حدّث Odycash على الكمبيوتر الأول (الصنف ده بالوزن/القياس ومحتاج نسخة جديدة)."

    private val KILO = setOf("كيلو", "كجم", "kg")
    private val LITER = setOf("لتر", "l")
    private val METER = setOf("متر", "m")

    private fun norm(word: String) = word.trim().lowercase()

    fun isMeasured(word: String): Boolean = norm(word).let { it in KILO || it in LITER || it in METER }
    fun isMeter(word: String): Boolean = norm(word) in METER

    /** الكلمة المعروضة (اسم الوحدة الكبيرة): كيلو / لتر / متر، أو الكلمة زي ما جت من كاشيرك. */
    fun display(word: String): String = norm(word).let {
        when {
            it in KILO -> "كيلو"
            it in LITER -> "لتر"
            it in METER -> "متر"
            else -> word.trim()
        }
    }

    /** المقياس الافتراضي لو كاشيرك ما بعتش scale (للعرض بس، مش للإرسال). */
    fun defaultScale(word: String): Int = norm(word).let {
        when {
            it in KILO || it in LITER -> 1000
            it in METER -> 100
            else -> 1
        }
    }

    fun baseWord(word: String): String = norm(word).let {
        when {
            it in KILO -> "جرام"
            it in LITER -> "مللي"
            it in METER -> "سم"
            else -> "قطعة"
        }
    }

    /** الكمية بالوحدة الأساسية كرقم صحيح. null لو سالبة أو فيها كسر أصغر من الوحدة الأساسية (مثلًا 1.234 متر). */
    fun toBase(qty: Double, scale: Int): Long? {
        if (qty.isNaN() || qty.isInfinite() || qty < 0 || scale < 1) return null
        val x = qty * scale
        val r = x.roundToLong()
        return if (abs(x - r) <= 1e-6 * maxOf(1.0, abs(x))) r else null
    }

    fun fromBase(base: Long, scale: Int): Double = if (scale < 1) base.toDouble() else base.toDouble() / scale

    /** نص الكمية: المتر الأقل من متر بالسنتيمتر ("35 سم")، والباقي بالوحدة الكبيرة ("2.5 متر"، "18.5 كيلو"). */
    fun fmtMeasure(qty: Double, word: String): String {
        if (isMeter(word)) {
            val cm = qty * 100
            if (qty > 0 && cm < 100 - 0.0005) return fmtQty(cm) + " سم"
        }
        return fmtQty(qty) + " " + display(word)
    }
}
