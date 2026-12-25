package com.amr3d.odycash.core

import com.amr3d.odycash.model.CashMove
import com.amr3d.odycash.model.Invoice
import com.amr3d.odycash.model.Shift
import java.time.Instant
import java.time.ZoneId

/** حسابات الفواتير والدرج. كل المبالغ بالقروش. */
object Ledger {
    /** الكاش الداخل للدرج من فاتورة: اللي اتدفع كاش ناقص الفكة اللي رجعت كاش. */
    fun cashIn(inv: Invoice): Long =
        inv.parts.filter { it.method == "CASH" }.sumOf { it.amount } - (if (inv.changeTo == "CASH") inv.change else 0L)

    /** صافي كل طريقة دفع (الآجل = اللي اتسجّل على العملاء). */
    fun methodTotals(invs: List<Invoice>): Map<String, Long> {
        val out = LinkedHashMap<String, Long>()
        invs.filter { !it.voided }.forEach { inv ->
            inv.parts.filter { it.method != "CREDIT" }.forEach { out[it.method] = (out[it.method] ?: 0L) + it.amount }
            if (inv.changeTo == "CASH" && inv.change > 0) out["CASH"] = (out["CASH"] ?: 0L) - inv.change
            if (inv.onCredit > 0) out["CREDIT"] = (out["CREDIT"] ?: 0L) + inv.onCredit
        }
        return out
    }

    fun expectedCash(sh: Shift, invs: List<Invoice>, moves: List<CashMove>): Long =
        sh.openingCash + invs.filter { it.shiftId == sh.id && !it.voided }.sumOf { cashIn(it) } +
            moves.filter { it.shiftId == sh.id && it.method == "CASH" }.sumOf { it.amount }

    fun sales(invs: List<Invoice>): Long = invs.filter { !it.voided }.sumOf { it.total }
    /** الربح من غير الضريبة (الضريبة مش ربح). */
    fun profit(invs: List<Invoice>): Long = invs.filter { !it.voided }.sumOf { i -> i.total - i.tax - i.lines.sumOf { it.cost } }
    fun tax(invs: List<Invoice>): Long = invs.filter { !it.voided }.sumOf { it.tax }

    fun startOfDay(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(now).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
}
