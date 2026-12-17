package com.amr3d.odycash.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.*
import androidx.compose.ui.unit.dp
import com.amr3d.odycash.core.*
import com.amr3d.odycash.model.BusinessType
import java.math.BigDecimal

private fun qtyText(l: PricedLine): String {
    val w = DemoData.byId[l.line.item.id]?.byWeight == true
    val q = l.line.qtyMilli
    return if (!w) "${q / 1000}" else if (q < 1000) "$q جرام" else "${BigDecimal(q).movePointLeft(3).stripTrailingZeros().toPlainString()} كيلو"
}

@Composable
fun SaleScreen(activity: BusinessType) {
    val p = LocalPal.current
    val lines = remember { mutableStateListOf<Line>() }
    var q by remember { mutableStateOf("") }
    var weighing by remember { mutableStateOf<Product?>(null) }
    var paying by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<String?>(null) }
    val engine = remember { PricingEngine(DemoData.offers) }
    val totals = engine.price(lines.toList())

    fun add(pr: Product, box: Boolean = false) {
        if (pr.out) return
        if (pr.byWeight) { weighing = pr; return }
        val item = if (box) Item(pr.item.id + "-box", "${pr.item.name} (علبة ${pr.boxSize})", pr.boxPrice) else pr.item
        val i = lines.indexOfFirst { it.item.id == item.id }
        if (i >= 0) lines[i] = lines[i].copy(qtyMilli = lines[i].qtyMilli + 1000) else lines.add(Line(item, 1000))
        done = null
    }
    fun search() {
        val hit = DemoData.products.firstOrNull { it.barcode == q.trim() || it.item.name.contains(q.trim()) }
        if (hit != null) add(hit); q = ""
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().onPreviewKeyEvent {
                if (it.key == Key.Enter && it.type == KeyEventType.KeyUp) { search(); true } else false
            }, singleLine = true, placeholder = { T("امسح الباركود أو اكتب الاسم ثم Enter (جرّب 6223)", 20, color = p.ink2) })
            Card(Modifier.fillMaxWidth().weight(1f)) {
                T("الأصناف", 16, color = p.ink2); Spacer(Modifier.height(8.dp))
                LazyVerticalGrid(GridCells.Adaptive(150.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(DemoData.products) { pr ->
                        Surface(color = p.card2, shape = RoundedCornerShape(18.dp), border = BorderStroke(2.dp, p.line), modifier = Modifier.clickable(enabled = !pr.out) { add(pr) }) {
                            Column(Modifier.padding(12.dp).heightIn(min = 76.dp)) {
                                T(pr.item.name, 18, true)
                                T(if (pr.out) "خلص" else Money.fmt(pr.item.price) + if (pr.byWeight) " / كيلو" else "", 15, color = p.ink2)
                                if (pr.boxSize > 0 && !pr.out) OBtn("علبة ${pr.boxSize}", false, Modifier.padding(top = 6.dp)) { add(pr, box = true) }
                            }
                        }
                    }
                }
            }
        }
        Card(Modifier.width(380.dp).fillMaxHeight()) {
            T("الفاتورة", 22, true); Spacer(Modifier.height(6.dp))
            LazyColumn(Modifier.weight(1f)) {
                items(totals.lines.size) { i ->
                    val l = totals.lines[i]
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T(l.line.item.name, 17, true)
                            T(qtyText(l) + if (l.offerPct > 0) "  •  عرض ${l.offerPct}٪ (كان ${Money.fmt(Money.lineTotal(l.original, l.line.qtyMilli))})" else "", 14, color = p.ink2)
                        }
                        T(Money.fmt(l.total), 17, true)
                        OBtn("✕", false, Modifier.padding(start = 8.dp)) { lines.removeAt(i) }
                    }
                    HorizontalDivider(color = p.line)
                }
            }
            done?.let { T(it, 17, true, p.ok) }
            T("المطلوب  ${Money.fmt(totals.total)}", 26, true, modifier = Modifier.padding(vertical = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OBtn("مسح", false, Modifier.weight(1f)) { lines.clear() }
                OBtn("دفع", true, Modifier.weight(2f)) { if (lines.isNotEmpty()) paying = true }
            }
        }
    }
    weighing?.let { pr -> WeightDialog(pr, { weighing = null }) { qty -> lines.add(Line(pr.item, qty)); weighing = null; done = null } }
    if (paying) PayDialog(activity, totals.total, { paying = false }) { lines.clear(); paying = false; done = "تمت العملية بنجاح" }
}

@Composable
private fun WeightDialog(pr: Product, onCancel: () -> Unit, onOk: (Long) -> Unit) {
    val p = LocalPal.current
    var grams by remember { mutableStateOf(false) }
    var w by remember { mutableStateOf("") }
    var money by remember { mutableStateOf("") }
    val price = pr.item.price
    val qty: Long = money.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }?.let { Money.qtyForAmount(price, it.multiply(BigDecimal(100)).toLong()) }
        ?: w.toBigDecimalOrNull()?.let { if (grams) it.toLong() else it.multiply(BigDecimal(1000)).toLong() } ?: 0L
    AlertDialog(onDismissRequest = onCancel, containerColor = p.card,
        title = { T("${pr.item.name} - ${Money.fmt(price)} للكيلو", 20, true) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { OBtn("كيلو", !grams) { grams = false }; OBtn("جرام", grams) { grams = true } }
                OutlinedTextField(w, { w = it; money = "" }, label = { T(if (grams) "الوزن بالجرام" else "الوزن بالكيلو", 15) }, singleLine = true)
                OutlinedTextField(money, { money = it; w = "" }, label = { T("أو المبلغ بالجنيه", 15) }, singleLine = true)
                if (qty > 0) T(if (qty >= 1000) "= $qty جرام (${BigDecimal(qty).movePointLeft(3).stripTrailingZeros().toPlainString()} كيلو) - ${Money.fmt(Money.lineTotal(price, qty))}" else "= $qty جرام - ${Money.fmt(Money.lineTotal(price, qty))}", 16, color = p.ink2)
            }
        },
        confirmButton = { OBtn("أضف") { if (qty > 0) onOk(qty) } }, dismissButton = { OBtn("إلغاء", false) { onCancel() } })
}

@Composable
private fun PayDialog(activity: BusinessType, total: Long, onCancel: () -> Unit, onOk: () -> Unit) {
    val p = LocalPal.current
    var method by remember { mutableStateOf(activity.payMethods.first()) }
    var changeTo by remember { mutableStateOf(ChangeTo.CASH) }
    var paid by remember { mutableStateOf(BigDecimal(total).movePointLeft(2).toPlainString()) }
    val paidP = paid.toBigDecimalOrNull()?.multiply(BigDecimal(100))?.toLong() ?: 0L
    val s = Payments.settle(total, if (method == Method.CREDIT) emptyList() else listOf(Tender(method, paidP)), changeTo)
    val names = mapOf(Method.CASH to "كاش", Method.VODAFONE_CASH to "فودافون كاش", Method.INSTAPAY to "إنستاباي", Method.VISA to "فيزا", Method.CREDIT to "آجل")
    AlertDialog(onDismissRequest = onCancel, containerColor = p.card, title = { T("الدفع - ${Money.fmt(total)}", 22, true) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { activity.payMethods.forEach { m -> OBtn(names[m]!!, m == method) { method = m } } }
                if (method != Method.CREDIT) OutlinedTextField(paid, { paid = it }, label = { T("المدفوع", 15) }, singleLine = true)
                if (s.change > 0) {
                    T("الباقي ${Money.fmt(s.change)} - يروح فين؟", 17, true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OBtn("يرجع كاش", changeTo == ChangeTo.CASH) { changeTo = ChangeTo.CASH }
                        OBtn("رصيد للعميل", changeTo == ChangeTo.CUSTOMER_CREDIT) { changeTo = ChangeTo.CUSTOMER_CREDIT }
                        OBtn("يفضل معلّق", changeTo == ChangeTo.HELD) { changeTo = ChangeTo.HELD }
                    }
                }
                if (s.onCredit > 0) T("الناقص ${Money.fmt(s.onCredit)} هيتسجل آجل على عميل (اختيار العميل في المرحلة الجاية).", 15, color = p.ink2)
            }
        },
        confirmButton = { OBtn("تأكيد") { onOk() } }, dismissButton = { OBtn("رجوع", false) { onCancel() } })
}
