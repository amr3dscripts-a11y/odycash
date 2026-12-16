package com.amr3d.odycash.core

enum class Method { CASH, VODAFONE_CASH, INSTAPAY, VISA, CREDIT }
enum class ChangeTo { CASH, CUSTOMER_CREDIT, HELD }
data class Tender(val method: Method, val amount: Long)
data class Settlement(val due: Long, val paid: Long, val change: Long, val onCredit: Long, val changeTo: ChangeTo?) {
    val needsCustomer get() = onCredit > 0 || changeTo == ChangeTo.CUSTOMER_CREDIT
}

object Payments {
    /** الدفع المقسّم: اللي ما اتدفعش بيروح آجل، والزيادة بتبقى فكة بالقرش والكاشير يحدد مصيرها. */
    fun settle(due: Long, tenders: List<Tender>, changeTo: ChangeTo = ChangeTo.CASH): Settlement {
        val paid = tenders.filter { it.method != Method.CREDIT }.sumOf { it.amount }
        val change = (paid - due).coerceAtLeast(0)
        val onCredit = (due - paid).coerceAtLeast(0)
        return Settlement(due, paid, change, onCredit, if (change > 0) changeTo else null)
    }
}
