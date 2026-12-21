package com.odycash.app.core

/**
 * قاعدة قفلة الوردية من نسخة ويندوز 572720e (Store.kt: shiftCloseProblem):
 * فرق في الدرج أكبر من 0.004 ج.م مايعتمدش من غير سبب مكتوب من ٤ حروف على الأقل،
 * والرسالة بتقول عجز أو زيادة وبالمبلغ. نفس الأرقام ونفس النص.
 */
object ShiftClose {

    /** أقل طول مقبول لسبب الفرق. */
    const val NOTE_MIN = 4

    /** أقل فرق بيتعامل كصفر (تقريب العملة). */
    const val TOLERANCE = 0.004

    /** بيرجع رسالة المشكلة، أو null لو القفلة مسموحة. */
    fun problem(counted: Double, expected: Double, note: String?): String? {
        val variance = Math.round((counted - expected) * 100.0) / 100.0
        if (Math.abs(variance) <= TOLERANCE) return null
        val n = note?.trim().orEmpty()
        if (n.length < NOTE_MIN) {
            return "الدرج فيه " + (if (variance < 0) "عجز " else "زيادة ") + money(Math.abs(variance)) +
                " ج.م — اكتب سبب الفرق قبل ما تقفل الوردية"
        }
        return null
    }

    fun variance(counted: Double, expected: Double): Double =
        Math.round((counted - expected) * 100.0) / 100.0

    /** نفس شكل الأرقام في ويندوز: جنيه.قروش، والأرقام لاتينية. */
    fun money(v: Double): String = java.math.BigDecimal.valueOf(v)
        .setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()
}
