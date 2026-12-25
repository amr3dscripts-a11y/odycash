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

import com.amr3d.odycash.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString

// ================= مرتجع مورد =================
@Composable
fun SupplierReturnScreen(model: AppModel) {
    val wh = model.data.features.warehouse
    var sup by remember { mutableStateOf<Supplier?>(null) }
    var item by remember { mutableStateOf<StockItem?>(null) }
    var qty by remember { mutableStateOf("") }
    var credit by remember { mutableStateOf("") }
    var warehouse by remember { mutableStateOf(false) }
    var cashBack by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf("") }
    ScreenBox("مرتجع مورد") {
        CardBox {
            Text("المورد:", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { model.data.suppliers.forEach { s -> FilterChip(sup?.id == s.id, { sup = s }, { Text(s.name) }) } }
            if (model.data.suppliers.isEmpty()) Text("ضيف مورد الأول من «الموردين»")
            val it0 = item
            if (it0 == null) ItemSearch(model) { item = it; credit = "" } else Row(verticalAlignment = Alignment.CenterVertically) { Text("${it0.name} · المتاح ${Inv.fmtShop(it0, if (warehouse) it0.warehouseMilli else it0.qtyMilli)}", Modifier.weight(1f), fontWeight = FontWeight.Bold); TextButton({ item = null }) { Text("غيّر") } }
            if (wh) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(!warehouse, { warehouse = false }, { Text("من المحل") }); FilterChip(warehouse, { warehouse = true }, { Text("من المخزن") }) }
            OutlinedTextField(qty, { qty = it }, label = { Text("الكمية المرتجعة") }, singleLine = true)
            val q = parseQty(qty)
            val suggested = if (it0 != null && q != null) Money.fmt(it0.cost * q / 1000) else ""
            OutlinedTextField(credit, { credit = it }, label = { Text("قيمة المرتجع" + if (suggested.isNotBlank()) " (بسعر الشراء: $suggested)" else "") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(!cashBack, { cashBack = false }, { Text("يتخصم من حسابه") }); FilterChip(cashBack, { cashBack = true }, { Text("رجّع كاش للدرج") }) }
            Button({
                val c = if (credit.isBlank() && it0 != null && q != null) it0.cost * q / 1000 else parseMoney(credit)
                if (sup != null && it0 != null && q != null && c != null && model.supplierReturn(sup!!.id, it0.id, warehouse, q, c, cashBack)) { done = "اتسجّل المرتجع"; item = null; qty = ""; credit = "" }
            }, enabled = sup != null && item != null && parseQty(qty) != null) { Text("تسجيل المرتجع") }
            if (done.isNotBlank()) Text(done, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            ErrorLine(model)
        }
        Text("آخر المرتجعات", fontWeight = FontWeight.Bold)
        CardBox(Modifier.weight(1f)) {
            val l = model.data.log.filter { it.text.startsWith("مرتجع للمورد") }.reversed().take(50)
            if (l.isEmpty()) Text("لسه مفيش")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) { items(l) { e -> Text("${fmtTime(e.at)} · ${e.who}", style = MaterialTheme.typography.bodySmall); Text(e.text); HorizontalDivider() } }
        }
    }
}

// ================= المشتريات =================
@Composable
fun PurchasesScreen(model: AppModel) {
    var sup by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<Purchase?>(null) }
    val list = model.data.purchases.reversed().filter { sup.isBlank() || it.supplierId == sup }
    open?.let { p -> AlertDialog({ open = null }, title = { Text("مشتريات ${p.supplierName} - ${fmtTime(p.at)}") }, text = { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        p.lines.forEach { l -> Text("${l.name} × ${Inv.text(l.qtyMilli, 3)} = ${Money.fmt(l.costTotal)}" + if (l.toWarehouse) " (للمخزن)" else "") }
        HorizontalDivider(); Text("الإجمالي ${Money.fmt(p.total)} · المدفوع ${Money.fmt(p.paid)} · الباقي ${Money.fmt(p.total - p.paid)}", fontWeight = FontWeight.Bold) } },
        confirmButton = { TextButton({ open = null }) { Text("إغلاق") } }) }
    ScreenBox("المشتريات") {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(sup.isBlank(), { sup = "" }, { Text("كل الموردين") }); model.data.suppliers.forEach { s -> FilterChip(sup == s.id, { sup = s.id }, { Text(s.name) }) } }
        Text("إجمالي: ${Money.fmt(list.sumOf { it.total })} · الباقي علينا: ${Money.fmt(list.sumOf { it.total - it.paid })}", fontWeight = FontWeight.Bold)
        CardBox(Modifier.weight(1f)) {
            if (list.isEmpty()) Text("مفيش مشتريات")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) { items(list, key = { it.id }) { p ->
                Row(Modifier.fillMaxWidth().clickable { open = p }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(p.supplierName, fontWeight = FontWeight.Bold); Text("${fmtTime(p.at)} · ${p.lines.size} صنف", style = MaterialTheme.typography.bodySmall) }
                    Column { Text(Money.fmt(p.total), fontWeight = FontWeight.Bold); if (p.total > p.paid) Text("باقي ${Money.fmt(p.total - p.paid)}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
                HorizontalDivider() } }
        }
    }
}

// ================= طلبات التوريد =================
@Composable
fun SupplyOrdersScreen(model: AppModel) {
    val clip = LocalClipboardManager.current
    var supplier by remember { mutableStateOf("") }
    val lines = remember { mutableStateListOf<Pair<String, String>>() }
    var copied by remember { mutableStateOf("") }
    fun text(name: String, ls: List<OrderLine>) = "طلب توريد - ${model.data.shopName.ifBlank { "المحل" }} - ${fmtDay(System.currentTimeMillis())}" + (if (name.isBlank()) "" else "\nالمورد: $name") + "\n" + ls.joinToString("\n") { "- ${it.name}: ${Inv.text(it.qtyMilli, 3)}" }
    ScreenBox("طلبات التوريد") {
        CardBox {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(supplier, { supplier = it }, label = { Text("اسم المورد") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedButton({
                    model.data.items.filter { it.minMilli > 0 && it.qtyMilli <= it.minMilli }.forEach { i -> if (lines.none { it.first == i.id }) lines.add(i.id to Inv.text((i.minMilli * 2 - i.qtyMilli).coerceAtLeast(1000), 3)) }
                }) { Text("اقترح من النواقص") }
            }
            ItemSearch(model, "ضيف صنف للطلب") { i -> if (lines.none { it.first == i.id }) lines.add(i.id to "1") }
            lines.forEachIndexed { idx, (id, q) -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(model.data.items.firstOrNull { it.id == id }?.name ?: "؟", Modifier.weight(1f))
                OutlinedTextField(q, { lines[idx] = id to it }, singleLine = true, modifier = Modifier.width(110.dp)); TextButton({ lines.removeAt(idx) }) { Text("شيل") } } }
            val ol = lines.mapNotNull { (id, q) -> val i = model.data.items.firstOrNull { it.id == id }; val v = parseQty(q); if (i != null && v != null && v > 0) OrderLine(id, i.name, v) else null }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ model.saveSupplyOrder(SupplyOrder("so${System.currentTimeMillis()}", System.currentTimeMillis(), supplier.trim(), ol)); lines.clear() }, enabled = ol.isNotEmpty()) { Text("حفظ الطلب") }
                OutlinedButton({ clip.setText(AnnotatedString(text(supplier.trim(), ol))); copied = "اتنسخ، الصقه في واتساب" }, enabled = ol.isNotEmpty()) { Text("نسخ للواتساب") }
                if (copied.isNotBlank()) Text(copied, color = MaterialTheme.colorScheme.primary)
            }
        }
        Text("الطلبات المحفوظة", fontWeight = FontWeight.Bold)
        CardBox(Modifier.weight(1f)) {
            if (model.data.supplyOrders.isEmpty()) Text("مفيش طلبات")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(model.data.supplyOrders.reversed(), key = { it.id }) { o ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(1f)) { Text("${o.supplierName.ifBlank { "من غير مورد" }} - ${o.lines.size} صنف" + if (o.sent) " (اتبعت)" else "", fontWeight = FontWeight.Bold); Text(fmtTime(o.at) + " · " + o.lines.joinToString("، ") { it.name }, style = MaterialTheme.typography.bodySmall) }
                    OutlinedButton({ clip.setText(AnnotatedString(text(o.supplierName, o.lines))); model.saveSupplyOrder(o.copy(sent = true)) }) { Text("نسخ وتعليم اتبعت") }
                    TextButton({ model.deleteSupplyOrder(o.id) }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
                }
                HorizontalDivider() } }
        }
    }
}

// ================= الشيكات =================
@Composable
fun ChequesScreen(model: AppModel) {
    var incoming by remember { mutableStateOf(true) }
    var adding by remember { mutableStateOf(false) }
    if (adding) ChequeForm(model, incoming) { adding = false }
    val list = model.data.cheques.filter { it.incoming == incoming }.sortedWith(compareBy({ it.status != "pending" }, { it.dueAt }))
    ScreenBox("الشيكات", actions = { Button({ adding = true }) { Text("+ شيك") } }) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(incoming, { incoming = true }, { Text("وارد (من العملاء)") }); FilterChip(!incoming, { incoming = false }, { Text("صادر (للموردين)") }) }
        ErrorLine(model)
        Text("مستني: ${Money.fmt(list.filter { it.status == "pending" }.sumOf { it.amount })}", fontWeight = FontWeight.Bold)
        CardBox(Modifier.weight(1f)) {
            if (list.isEmpty()) Text("مفيش شيكات")
            val now = System.currentTimeMillis()
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(list, key = { it.id }) { c ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("${c.party} - ${Money.fmt(c.amount)}", fontWeight = FontWeight.Bold)
                        Text("رقم ${c.number}" + (if (c.bank.isNotBlank()) " · ${c.bank}" else "") + " · استحقاق ${fmtDay(c.dueAt)}", style = MaterialTheme.typography.bodySmall,
                            color = if (c.status == "pending" && c.dueAt <= now) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    when (c.status) {
                        "pending" -> { Button({ model.setChequeStatus(c.id, "cleared") }) { Text("اتحصّل") }; OutlinedButton({ model.setChequeStatus(c.id, "bounced") }) { Text("ارتد") } }
                        "cleared" -> Text("اتحصّل", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        else -> Text("مرتد", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
                HorizontalDivider() } }
        }
    }
}

@Composable
private fun ChequeForm(model: AppModel, incoming: Boolean, onClose: () -> Unit) {
    var partyId by remember { mutableStateOf("") }
    var party by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }
    var bank by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var due by remember { mutableStateOf(java.time.LocalDate.now().plusDays(30).toString()) }
    val dueMs = runCatching { java.time.LocalDate.parse(due.trim()).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull()
    val v = parseMoney(amount)
    AlertDialog(onClose, title = { Text(if (incoming) "شيك وارد من عميل" else "شيك صادر لمورد") }, text = { Column(Modifier.widthIn(min = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (incoming) "اختار العميل علشان الشيك يتخصم من اللي عليه:" else "اختار المورد علشان الشيك يتخصم من اللي له:", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (incoming) model.data.customers.take(8).forEach { c -> FilterChip(partyId == c.id, { partyId = c.id; party = c.name }, { Text(c.name) }) }
            else model.data.suppliers.take(8).forEach { s -> FilterChip(partyId == s.id, { partyId = s.id; party = s.name }, { Text(s.name) }) }
        }
        OutlinedTextField(party, { party = it; partyId = "" }, label = { Text("اسم صاحب الشيك") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(number, { number = it }, label = { Text("رقم الشيك") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(bank, { bank = it }, label = { Text("البنك") }, singleLine = true, modifier = Modifier.weight(1f)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(amount, { amount = it }, label = { Text("المبلغ") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(due, { due = it }, label = { Text("الاستحقاق (سنة-شهر-يوم)") }, singleLine = true, modifier = Modifier.weight(1f)) }
        if (dueMs == null) Text("تاريخ الاستحقاق مش صحيح", color = MaterialTheme.colorScheme.error)
        ErrorLine(model) } },
        confirmButton = { Button({ if (v != null && dueMs != null && model.addCheque(Cheque("q${System.currentTimeMillis()}", incoming, party.trim(), partyId, number.trim(), bank.trim(), v, dueMs))) onClose() }, enabled = v != null && dueMs != null) { Text("حفظ") } },
        dismissButton = { TextButton(onClose) { Text("إلغاء") } })
}
