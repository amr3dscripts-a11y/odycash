package com.amr3d.odycash.model

import kotlinx.serialization.Serializable

/** سطر فاتورة مبيعات. qtyMilli = الكمية زي ما اتباعت (علبة أو قطعة)، وbaseMilli = اللي اتخصم من الرصيد بالقطعة، وcost = تكلفتها. */
@Serializable
data class SaleLine(val itemId: String, val name: String, val qtyMilli: Long, val unit: Long, val total: Long, val cost: Long,
    val offerPct: Int = 0, val baseMilli: Long = qtyMilli, val box: Boolean = false)

/** جزء دفع: method = اسم طريقة الدفع (CASH / VODAFONE_CASH / INSTAPAY / VISA / CREDIT). */
@Serializable
data class PayPart(val method: String, val amount: Long)

@Serializable
data class Invoice(val id: String, val no: Int, val at: Long, val cashier: String, val shiftId: String, val lines: List<SaleLine>,
    val total: Long, val parts: List<PayPart>, val change: Long = 0, val changeTo: String = "CASH", val customerId: String = "",
    val onCredit: Long = 0, val note: String = "", val voided: Boolean = false, val voidedBy: String = "", val voidReason: String = "",
    /** الضريبة اللي جوّه total (مضافة أو مضمّنة). */
    val tax: Long = 0, val taxInclusive: Boolean = false)

@Serializable
data class Shift(val id: String, val employee: String, val openedAt: Long, val openingCash: Long, val closedAt: Long = 0,
    val countedCash: Long = 0, val expectedCash: Long = 0, val note: String = "")

/** حركة فلوس: kind = collect (تحصيل من عميل) / supplier (سداد مورد) / expense (مصروف) / in / out (إدخال وسحب يدوي). amount بالإشارة (+ داخل / − خارج). */
@Serializable
data class CashMove(val id: String, val at: Long, val shiftId: String, val kind: String, val method: String = "CASH", val amount: Long,
    val who: String, val ref: String = "", val note: String = "")

/** balance موجب = العميل عليه فلوس (آجل). سالب = له رصيد عندنا. */
@Serializable
data class Customer(val id: String, val name: String, val phone: String = "", val barcode: String = "", val balance: Long = 0, val limit: Long = 0)

/** role = owner / manager / cashier. perms = صلاحيات إضافية للكاشير: price, receive, refund, reports, stock. */
@Serializable
data class Employee(val id: String, val name: String, val code: String = "", val role: String = "cashier", val perms: Set<String> = emptySet())

object Perms {
    val all = listOf("refund" to "إلغاء الفواتير", "price" to "تعديل الأسعار والعروض", "receive" to "الاستلام والموردين", "stock" to "تعديل المخزون والجرد", "reports" to "التقارير والأرباح")
}
