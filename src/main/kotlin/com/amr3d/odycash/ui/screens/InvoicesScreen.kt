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
import com.amr3d.odycash.print.Printing

@Composable
fun InvoicesScreen(model: AppModel) {
    var q by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    val names = model.data.customers.associate { it.id to it.name }
    val list = model.data.invoices.reversed().filter { q.isBlank() || it.no.toString() == q.trim() || (names[it.customerId] ?: "").contains(q.trim()) || it.cashier.contains(q.trim()) }.take(200)
    open?.let { id -> model.data.invoices.firstOrNull { it.id == id }?.let { InvoiceDetail(model, it, names[it.customerId]) { open = null } } }
    ScreenBox("الفواتير") {
        OutlinedTextField(q, { q = it }, label = { Text("دوّر برقم الفاتورة أو اسم العميل أو الكاشير") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        CardBox(Modifier.weight(1f)) {
            if (list.isEmpty()) Text("مفيش فواتير")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(list, key = { it.id }) { i ->
                    Row(Modifier.fillMaxWidth().clickable { open = i.id }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("فاتورة ${i.no}" + if (i.voided) " (ملغية)" else "", fontWeight = FontWeight.Bold, color = if (i.voided) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                            Text("${fmtTime(i.at)} · ${i.cashier}" + (names[i.customerId]?.let { " · $it" } ?: "") + " · ${i.lines.size} صنف", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(Money.fmt(i.total), fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun InvoiceDetail(model: AppModel, inv: Invoice, customer: String?, onClose: () -> Unit) {
    var voiding by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    if (voiding) {
        AlertDialog({ voiding = false }, title = { Text("إلغاء فاتورة ${inv.no}") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الأصناف هترجع للرصيد، والفلوس والآجل هيتعدّلوا.")
                OutlinedTextField(reason, { reason = it }, label = { Text("سبب الإلغاء") }, singleLine = true)
                ErrorLine(model)
            }
        }, confirmButton = { Button({ if (reason.isNotBlank() && model.voidInvoice(inv.id, reason.trim())) { voiding = false; onClose() } }, enabled = reason.isNotBlank()) { Text("إلغاء الفاتورة") } },
            dismissButton = { TextButton({ voiding = false }) { Text("رجوع") } })
    }
    AlertDialog(onClose, title = { Text("فاتورة ${inv.no}" + if (inv.voided) " (ملغية)" else "") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${fmtTime(inv.at)} · ${inv.cashier}" + (customer?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall)
            inv.lines.forEach { l -> Text("${l.name}  ×${Inv.text(l.qtyMilli, 3)}  =  ${Money.fmt(l.total)}" + if (l.offerPct > 0) "  (عرض ${l.offerPct}٪)" else "") }
            HorizontalDivider()
            if (inv.tax > 0) Text((if (inv.taxInclusive) "شامل ضريبة: " else "الضريبة: ") + Money.fmt(inv.tax))
            Text("الإجمالي: ${Money.fmt(inv.total)}", fontWeight = FontWeight.Bold)
            inv.parts.forEach { p -> Text("${methodLabels[p.method] ?: p.method}: ${Money.fmt(p.amount)}") }
            if (inv.onCredit > 0) Text("آجل على العميل: ${Money.fmt(inv.onCredit)}")
            if (inv.change > 0) Text("الباقي: ${Money.fmt(inv.change)} (${when (inv.changeTo) { "CUSTOMER_CREDIT" -> "رصيد للعميل"; "HELD" -> "معلّق"; else -> "رجع كاش" }})")
            if (inv.note.isNotBlank()) Text("ملاحظة: ${inv.note}")
            if (inv.voided) Text("اتلغت بواسطة ${inv.voidedBy}: ${inv.voidReason}", color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = { Row { TextButton({ Printing.printInvoice(model, inv) }) { Text("طباعة") }; TextButton(onClose) { Text("إغلاق") } } },
        dismissButton = { if (!inv.voided && model.can("refund")) TextButton({ voiding = true }) { Text("إلغاء الفاتورة", color = MaterialTheme.colorScheme.error) } })
}
