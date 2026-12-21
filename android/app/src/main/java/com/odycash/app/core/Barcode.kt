package com.odycash.app.core

/** منطق باركود نقي (بدون أندرويد) — مغطى بالاختبارات. */
object Barcode {
    /** رقم التحقق الأخير لأكواد GTIN (EAN-8 / UPC-A / EAN-13 / GTIN-14). أي طول تاني أو حروف = false. */
    fun checkDigitOk(code: String): Boolean {
        if (code.length !in intArrayOf(8, 12, 13, 14) || !code.all { it in '0'..'9' }) return false
        val d = code.map { it - '0' }
        var sum = 0
        d.dropLast(1).reversed().forEachIndexed { i, x -> sum += x * (if (i % 2 == 0) 3 else 1) }
        return (10 - sum % 10) % 10 == d.last()
    }
}

/**
 * يقبل القراءة بس لو نفس الرقم اتقرا [required] مرات ورا بعض خلال [windowMs]،
 * وما يقبلش نفس الرقم تاني قبل [cooldownMs] (عشان الصنف الواحد ما يتسجلش مرتين بالغلط).
 */
class ScanConfirmer(
    private val required: Int = 2,
    private val windowMs: Long = 1500,
    private val cooldownMs: Long = 1500,
) {
    private var cand: String? = null
    private var count = 0
    private var lastSeenAt = 0L
    private var lastAccepted: String? = null
    private var lastAcceptedAt = 0L

    fun feed(code: String, nowMs: Long): Boolean {
        if (code == lastAccepted && nowMs - lastAcceptedAt < cooldownMs) {
            lastAcceptedAt = nowMs // لسه ماسك نفس الصنف: ما نعيدوش
            return false
        }
        if (code == cand && nowMs - lastSeenAt <= windowMs) count++ else { cand = code; count = 1 }
        lastSeenAt = nowMs
        if (count >= required) {
            lastAccepted = code; lastAcceptedAt = nowMs; cand = null; count = 0
            return true
        }
        return false
    }
}
