package com.odycash.app.core

/**
 * مولّد نقش Code128-C (أرقام بس، كل رقمين = رمز واحد) بدون أي مكتبات خارجية.
 * بيرجّع قائمة عرض الوحدات (Modules) بالتبادل بار/مسافة بدءًا ببار — جاهزة للرسم.
 * باركود العميل عندنا: 8 أرقام بتبدأ بـ 99 وكاشيرك على الويندوز هو اللي بيولّده (الأندرويد بيعرض بس).
 */
object Code128C {

    /** عرض الوحدات للرقم المطلوب، أو null لو المدخل مش أرقام زوجية العدد. */
    fun widths(digits: String): List<Int>? {
        val d = digits
        if (d.isEmpty() || !d.all { it in '0'..'9' } || d.length % 2 != 0) return null
        val values = mutableListOf(START_C)
        var i = 0
        while (i + 1 < d.length) {
            values.add(d.substring(i, i + 2).toInt())
            i += 2
        }
        var checksum = values[0]
        for (k in 1 until values.size) checksum += values[k] * k
        values.add(checksum % 103)
        values.add(STOP)
        val out = ArrayList<Int>(values.size * 6 + 1)
        for (v in values) for (w in TABLE[v]) out.add(w)
        return out
    }

    /** رقم رمز الـ checksum المتوقع للرقم ده (للاختبار والتحقق). */
    fun checksumSymbol(digits: String): Int? {
        val d = digits
        if (d.isEmpty() || !d.all { it in '0'..'9' } || d.length % 2 != 0) return null
        var sum = START_C
        var pos = 1
        var i = 0
        while (i + 1 < d.length) {
            sum += d.substring(i, i + 2).toInt() * pos
            pos++
            i += 2
        }
        return sum % 103
    }

    private const val START_C = 105
    private const val STOP = 106

    /** جدول أنماط Code128 القياسي: كل رمز 3 أزواج (بار/مسافة)، والوقف ٧ قيم. */
    private val TABLE: List<List<Int>> = listOf(
        listOf(2,1,2,2,2,2), listOf(2,2,2,1,2,2), listOf(2,2,2,2,2,1), listOf(1,2,1,2,2,3),
        listOf(1,2,1,3,2,2), listOf(1,3,1,2,2,2), listOf(1,2,2,2,1,3), listOf(1,2,2,3,1,2),
        listOf(1,3,2,2,1,2), listOf(2,2,1,2,1,3), listOf(2,2,1,3,1,2), listOf(2,3,1,2,1,2),
        listOf(1,1,2,2,3,2), listOf(1,2,2,1,3,2), listOf(1,2,2,2,3,1), listOf(1,1,3,2,2,2),
        listOf(1,2,3,1,2,2), listOf(1,2,3,2,2,1), listOf(2,2,3,2,1,1), listOf(2,2,1,1,3,2),
        listOf(2,2,1,2,3,1), listOf(2,1,3,2,1,2), listOf(2,2,3,1,1,2), listOf(3,1,2,1,3,1),
        listOf(3,1,1,2,2,2), listOf(3,2,1,1,2,2), listOf(3,2,1,2,2,1), listOf(3,1,2,2,1,2),
        listOf(3,2,2,1,1,2), listOf(3,2,2,2,1,1), listOf(2,1,2,1,2,3), listOf(2,1,2,3,2,1),
        listOf(2,3,2,1,2,1), listOf(1,1,1,3,2,3), listOf(1,3,1,1,2,3), listOf(1,3,1,3,2,1),
        listOf(1,1,2,3,1,3), listOf(1,3,2,1,1,3), listOf(1,3,2,3,1,1), listOf(2,1,1,3,1,3),
        listOf(2,3,1,1,1,3), listOf(2,3,1,3,1,1), listOf(1,1,2,1,3,3), listOf(1,1,2,3,3,1),
        listOf(1,3,2,1,3,1), listOf(1,1,3,1,2,3), listOf(1,1,3,3,2,1), listOf(1,3,3,1,2,1),
        listOf(3,1,3,1,2,1), listOf(2,1,1,3,3,1), listOf(2,3,1,1,3,1), listOf(2,1,3,1,1,3),
        listOf(2,1,3,3,1,1), listOf(2,1,3,1,3,1), listOf(3,1,1,1,2,3), listOf(3,1,1,3,2,1),
        listOf(3,3,1,1,2,1), listOf(3,1,2,1,1,3), listOf(3,1,2,3,1,1), listOf(3,3,2,1,1,1),
        listOf(3,1,4,1,1,1), listOf(2,2,1,4,1,1), listOf(4,3,1,1,1,1), listOf(1,1,1,2,2,4),
        listOf(1,1,1,4,2,2), listOf(1,2,1,1,2,4), listOf(1,2,1,4,2,1), listOf(1,4,1,1,2,2),
        listOf(1,4,1,2,2,1), listOf(1,1,2,2,1,4), listOf(1,1,2,4,1,2), listOf(1,2,2,1,1,4),
        listOf(1,2,2,4,1,1), listOf(1,4,2,1,1,2), listOf(1,4,2,2,1,1), listOf(2,4,1,2,1,1),
        listOf(2,2,1,1,1,4), listOf(4,1,3,1,1,1), listOf(2,4,1,1,1,2), listOf(1,3,4,1,1,1),
        listOf(1,1,1,2,4,2), listOf(1,2,1,1,4,2), listOf(1,2,1,2,4,1), listOf(1,1,4,2,1,2),
        listOf(1,2,4,1,1,2), listOf(1,2,4,2,1,1), listOf(4,1,1,2,1,2), listOf(4,2,1,1,1,2),
        listOf(4,2,1,2,1,1), listOf(2,1,2,1,4,1), listOf(2,1,4,1,2,1), listOf(4,1,2,1,2,1),
        listOf(1,1,1,1,4,3), listOf(1,1,1,3,4,1), listOf(1,3,1,1,4,1), listOf(1,1,4,1,1,3),
        listOf(1,1,4,3,1,1), listOf(4,1,1,1,1,3), listOf(4,1,1,3,1,1), listOf(1,1,3,1,4,1),
        listOf(1,1,4,1,3,1), listOf(3,1,1,1,4,1), listOf(4,1,1,1,3,1), listOf(2,1,1,4,1,2),
        listOf(2,1,1,2,1,4), listOf(2,1,1,2,3,2),
        // رمز الوقف (106): ٧ قيم
        listOf(2,3,3,1,1,1,2),
    )

    init {
        require(TABLE.size == 107) { "Code128 table must have 107 symbols" }
    }
}
