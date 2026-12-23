package com.amr3d.odycash.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amr3d.odycash.AppModel
import com.amr3d.odycash.core.Ledger
import com.amr3d.odycash.core.Money
import com.amr3d.odycash.model.*

@Composable
fun CustomersScreen(model: AppModel) {
    var q by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Customer?>(null) }
    var adding by remember { mutableStateOf(false) }
    var collecting by remember { mutableStateOf<Customer?>(null) }
    var statement by remember { mutableStateOf<Customer?>(null) }
    var needShift by remember { mutableStateOf(false) }
    val list = model.data.customers.filter { q.isBlank() || it.name.contains(q.trim()) || it.phone.contains(q.trim()) || it.barcode == q.trim() }
    if (adding || editing != null) CustomerForm(model, editing) { adding = false; editing = null }
    collecting?.let { c -> CollectDialog(model, c) { collecting = null } }
    statement?.let { c -> StatementDialog(model, c) { statement = null } }
    ScreenBox("العملاء والآجل", actions = { Button({ adding = true }) { Text("+ عميل جديد") } }) {
        ErrorLine(model)
        OutlinedTextField(q, { q = it }, label = { Text("دوّر بالاسم أو التليفون أو الباركود") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Stat("إجمالي الآجل على العملاء", Money.fmt(model.data.customers.filter { it.balance > 0 }.sumOf { it.balance }))
            Stat("عدد العملاء", model.data.customers.size.toString())
        }
        CardBox(Modifier.weight(1f)) {
            if (list.isEmpty()) Text("مفيش عملاء. ضيف عميل علشان تبيع آجل.")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.id }) { c ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name, fontWeight = FontWeight.Bold)
                            Text(listOf(c.phone, c.barcode).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "-" }, style = MaterialTheme.typography.bodySmall)
                        }
                        val over = c.limit > 0 && c.balance > c.limit
                        Text(if (c.balance > 0) "عليه ${Money.fmt(c.balance)}" else if (c.balance < 0) "له ${Money.fmt(-c.balance)}" else "مفيش رصيد",
                            fontWeight = FontWeight.Bold, color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        Button({ collecting = c }, enabled = c.balance > 0) { Text("تحصيل") }
                        OutlinedButton({ statement = c }) { Text("كشف") }
                        TextButton({ editing = c }) { Text("تعديل") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun CustomerForm(model: AppModel, c: Customer?, onClose: () -> Unit) {
    var name by remember { mutableStateOf(c?.name ?: "") }
    var phone by remember { mutableStateOf(c?.phone ?: "") }
    var barcode by remember { mutableStateOf(c?.barcode ?: "") }
    var limit by remember { mutableStateOf(c?.limit?.let { if (it > 0) Inv.text(it, 2) else "" } ?: "") }
    AlertDialog(onClose, title = { Text(if (c == null) "عميل جديد" else "تعديل العميل") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, singleLine = true)
            OutlinedTextField(phone, { phone = it }, label = { Text("التليفون") }, singleLine = true)
            OutlinedTextField(barcode, { barcode = it }, label = { Text("باركود الكارت (اختياري)") }, singleLine = true)
            OutlinedTextField(limit, { limit = it }, label = { Text("سقف الآجل (تنبيه بس، اختياري)") }, singleLine = true)
            ErrorLine(model)
        }
    }, confirmButton = {
        Button({
            val lim = if (limit.isBlank()) 0L else parseMoney(limit) ?: -1L
            if (lim >= 0) {
                val ok = if (c == null) model.addCustomer(name, phone, barcode, lim) != null else model.editCustomer(c.copy(name = name.trim(), phone = phone.trim(), barcode = barcode.trim(), limit = lim))
                if (ok) onClose()
            }
        }, enabled = name.isNotBlank()) { Text("حفظ") }
    }, dismissButton = {
        Row {
            if (c != null) TextButton({ if (model.deleteCustomer(c.id)) onClose() }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            TextButton(onClose) { Text("إلغاء") }
        }
    })
}

@Composable
private fun CollectDialog(model: AppModel, c: Customer, onClose: () -> Unit) {
    var amt by remember { mutableStateOf(Inv.text(c.balance, 2)) }
    var method by remember { mutableStateOf("CASH") }
    val v = parseMoney(amt)
    AlertDialog(onClose, title = { Text("تحصيل من ${c.name}") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("عليه: ${Money.fmt(c.balance)}")
            OutlinedTextField(amt, { amt = it }, label = { Text("المبلغ المحصّل (كامل أو جزء)") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("CASH", "VODAFONE_CASH", "INSTAPAY", "VISA").forEach { m -> FilterChip(method == m, { method = m }, { Text(methodLabels.getValue(m)) }) }
            }
            if (v != null && v > 0) Text(if (v > c.balance) "هيبقى له رصيد ${Money.fmt(v - c.balance)}" else "هيفضل عليه ${Money.fmt(c.balance - v)}")
            ErrorLine(model)
        }
    }, confirmButton = { Button({ if (v != null && v > 0 && model.collect(c.id, v, method)) onClose() }, enabled = v != null && v > 0) { Text("تأكيد التحصيل") } },
        dismissButton = { TextButton(onClose) { Text("إلغاء") } })
}

@Composable
private fun StatementDialog(model: AppModel, c: Customer, onClose: () -> Unit) {
    data class Row2(val at: Long, val text: String, val amount: Long)
    val rows = (model.data.invoices.filter { it.customerId == c.id && !it.voided && (it.onCredit > 0 || it.changeTo == "CUSTOMER_CREDIT") }.map {
        Row2(it.at, "فاتورة ${it.no}", it.onCredit - (if (it.changeTo == "CUSTOMER_CREDIT") it.change else 0L))
    } + model.data.moves.filter { it.kind == "collect" && it.ref == c.id }.map { Row2(it.at, "تحصيل (${methodLabels[it.method] ?: it.method})", -it.amount) }).sortedByDescending { it.at }
    AlertDialog(onClose, title = { Text("كشف حساب ${c.name}") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("الرصيد الحالي: " + if (c.balance > 0) "عليه ${Money.fmt(c.balance)}" else if (c.balance < 0) "له ${Money.fmt(-c.balance)}" else "صفر", fontWeight = FontWeight.Bold)
            HorizontalDivider()
            if (rows.isEmpty()) Text("مفيش حركات")
            LazyColumn(Modifier.heightIn(max = 320.dp)) { items(rows) { r -> Row(Modifier.fillMaxWidth()) { Text("${fmtTime(r.at)}  ${r.text}", Modifier.weight(1f), fontSize = 14.sp); Text((if (r.amount > 0) "+" else "") + Money.fmt(r.amount), fontWeight = FontWeight.Bold) } } }
        }
    }, confirmButton = { TextButton(onClose) { Text("إغلاق") } })
}
