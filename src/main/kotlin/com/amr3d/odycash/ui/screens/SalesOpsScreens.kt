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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.amr3d.odycash.print.Printing
import com.amr3d.odycash.google.GoogleSync
import kotlinx.coroutines.launch

// ================= المرتجعات =================
@Composable
fun ReturnsScreen(model: AppModel) {
    var q by remember { mutableStateOf("") }
    var inv by remember { mutableStateOf<Invoice?>(null) }
    val qty = remember { mutableStateMapOf<Int, String>() }
    var method by remember { mutableStateOf("CASH") }
    var done by remember { mutableStateOf("") }
    fun find() { inv = model.data.invoices.firstOrNull { it.no.toString() == q.trim() }; qty.clear(); done = if (inv == null) "مفيش فاتورة بالرقم ده" else "" }
    ScreenBox("المرتجعات والاستبدال") {
        Text("المرتجع بيرجّع الأصناف للمخزون ويرد الفلوس. الاستبدال = مرتجع + فاتورة بيع جديدة بالأصناف البديلة.", style = MaterialTheme.typography.bodySmall)
        CardBox {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(q, { q = it }, label = { Text("رقم الفاتورة") }, singleLine = true, modifier = Modifier.width(200.dp)); Button({ find() }) { Text("دوّر") } }
            val i = inv
            if (i != null) {
                val prior = model.data.returns.filter { it.invoiceId == i.id }.flatMap { it.parts }
                Text("فاتورة ${i.no} · ${fmtTime(i.at)} · ${Money.fmt(i.total)}" + if (i.voided) " (ملغية)" else "", fontWeight = FontWeight.Bold)
                i.lines.forEachIndexed { idx, l ->
                    val left = l.qtyMilli - prior.filter { it.lineIdx == idx }.sumOf { it.qtyMilli }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${l.name} · اتباع ${Inv.text(l.qtyMilli, 3)} · المتبقي للمرتجع ${Inv.text(left, 3)}", Modifier.weight(1f))
                        OutlinedTextField(qty[idx] ?: "", { qty[idx] = it }, label = { Text("كمية المرتجع") }, singleLine = true, enabled = left > 0, modifier = Modifier.width(140.dp))
                        TextButton({ qty[idx] = Inv.text(left, 3) }, enabled = left > 0) { Text("الكل") }
                    }
                }
                Text("الفلوس:", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(method == "CASH", { method = "CASH" }, { Text("كاش من الدرج") })
                    if (i.customerId.isNotBlank()) FilterChip(method == "CUSTOMER", { method = "CUSTOMER" }, { Text("على حساب العميل") })
                    FilterChip(method == "OTHER", { method = "OTHER" }, { Text("غير كاش (فيزا/محفظة)") })
                }
                Button({
                    val m = qty.mapNotNull { (k, v) -> parseQty(v)?.takeIf { it > 0 }?.let { k to it } }.toMap()
                    val r = model.returnSale(i.id, m, method)
                    if (r != null) { done = "اتسجّل المرتجع: ${Money.fmt(r.amount)}"; qty.clear() }
                }, enabled = !i.voided && qty.values.any { (parseQty(it) ?: 0L) > 0 }) { Text("تسجيل المرتجع") }
            }
            if (done.isNotBlank()) Text(done, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            ErrorLine(model)
        }
        Text("آخر المرتجعات", fontWeight = FontWeight.Bold)
        CardBox(Modifier.weight(1f)) {
            val l = model.data.returns.reversed().take(60)
            if (l.isEmpty()) Text("لسه مفيش")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) { items(l, key = { it.id }) { r ->
                Row(Modifier.fillMaxWidth()) { Column(Modifier.weight(1f)) { Text("من فاتورة ${r.no}", fontWeight = FontWeight.Bold); Text("${fmtTime(r.at)} · ${r.who} · " + when (r.method) { "CASH" -> "كاش"; "CUSTOMER" -> "على حساب العميل"; else -> "غير كاش" }, style = MaterialTheme.typography.bodySmall) }; Text(Money.fmt(r.amount), fontWeight = FontWeight.Bold) }
                HorizontalDivider() } }
        }
    }
}

// ================= التوصيل =================
@Composable
fun DeliveryScreen(model: AppModel) {
    var adding by remember { mutableStateOf(false) }
    var failing by remember { mutableStateOf<Delivery?>(null) }
    var show by remember { mutableStateOf("open") }
    if (adding) DeliveryForm(model) { adding = false }
    failing?.let { dl -> FailedDialog(model, dl) { failing = null } }
    val list = model.data.deliveries.reversed().filter { if (show == "open") it.status == "pending" || it.status == "out" else true }
    ScreenBox("التوصيل", actions = { Button({ adding = true }) { Text("+ طلب توصيل") } }) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(show == "open", { show = "open" }, { Text("المفتوحة") }); FilterChip(show == "all", { show = "all" }, { Text("الكل") }) }
        ErrorLine(model)
        CardBox(Modifier.weight(1f)) {
            if (list.isEmpty()) Text("مفيش طلبات توصيل")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(list, key = { it.id }) { dl ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("فاتورة ${dl.no} · ${dl.customer.ifBlank { "عميل" }} · ${dl.phone}", fontWeight = FontWeight.Bold)
                        Text(dl.address + (if (dl.courier.isNotBlank()) " · المندوب ${dl.courier}" else "") + (if (dl.fee > 0) " · توصيل ${Money.fmt(dl.fee)}" else ""), style = MaterialTheme.typography.bodySmall)
                    }
                    when (dl.status) {
                        "pending" -> { Button({ model.setDeliveryStatus(dl.id, "out") }) { Text("خرج") }; Button({ model.setDeliveryStatus(dl.id, "done") }) { Text("اتسلّم") }; OutlinedButton({ failing = dl }) { Text("فشل") } }
                        "out" -> { Button({ model.setDeliveryStatus(dl.id, "done") }) { Text("اتسلّم") }; OutlinedButton({ failing = dl }) { Text("فشل") } }
                        "done" -> Text("اتسلّم", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        else -> Text("فشل", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
                HorizontalDivider() } }
        }
    }
}

@Composable
private fun DeliveryForm(model: AppModel, onClose: () -> Unit) {
    var no by remember { mutableStateOf("") }
    var cust by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }; var address by remember { mutableStateOf("") }
    var fee by remember { mutableStateOf("") }; var courier by remember { mutableStateOf("") }
    val inv = model.data.invoices.firstOrNull { it.no.toString() == no.trim() && !it.voided }
    LaunchedEffect(inv?.id) { inv?.let { i -> model.data.customers.firstOrNull { it.id == i.customerId }?.let { c -> cust = c.name; if (phone.isBlank()) phone = c.phone } } }
    AlertDialog(onClose, title = { Text("طلب توصيل") }, text = { Column(Modifier.widthIn(min = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(no, { no = it }, label = { Text("رقم الفاتورة (اعمل الفاتورة الأول من البيع)") }, singleLine = true)
        if (no.isNotBlank() && inv == null) Text("مفيش فاتورة بالرقم ده", color = MaterialTheme.colorScheme.error)
        OutlinedTextField(cust, { cust = it }, label = { Text("اسم العميل") }, singleLine = true); OutlinedTextField(phone, { phone = it }, label = { Text("التليفون") }, singleLine = true)
        OutlinedTextField(address, { address = it }, label = { Text("العنوان") })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(fee, { fee = it }, label = { Text("أجرة المندوب") }, singleLine = true, modifier = Modifier.weight(1f)); OutlinedTextField(courier, { courier = it }, label = { Text("المندوب") }, singleLine = true, modifier = Modifier.weight(1f)) }
        ErrorLine(model) } },
        confirmButton = { Button({ val f = if (fee.isBlank()) 0L else parseMoney(fee); if (inv != null && f != null && model.addDelivery(Delivery("dl${System.currentTimeMillis()}", inv.id, inv.no, System.currentTimeMillis(), cust.trim(), phone.trim(), address.trim(), f, courier.trim()))) onClose() }, enabled = inv != null) { Text("حفظ") } },
        dismissButton = { TextButton(onClose) { Text("إلغاء") } })
}

/** فشل التوصيل: القرار لصاحب المحل. الأصناف ترجع للمخزون (أجهزة/ملابس/بقالة سليمة)، أو تتسجّل هالك (أكل ومشروبات). */
@Composable
private fun FailedDialog(model: AppModel, dl: Delivery, onClose: () -> Unit) {
    val inv = model.data.invoices.firstOrNull { it.id == dl.invoiceId }
    var refund by remember { mutableStateOf("CASH") }
    var msg by remember { mutableStateOf("") }
    fun all(restock: Boolean) {
        val i = inv ?: return
        if (model.returnSale(i.id, i.lines.indices.associateWith { idx -> i.lines[idx].qtyMilli - model.data.returns.filter { it.invoiceId == i.id }.flatMap { it.parts }.filter { it.lineIdx == idx }.sumOf { it.qtyMilli } }, refund, restock = restock) != null) {
            model.setDeliveryStatus(dl.id, "failed"); onClose() } else msg = model.error ?: "تعذّر"
    }
    AlertDialog(onClose, title = { Text("فشل توصيل فاتورة ${dl.no}") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("اختار اللي هيحصل للفاتورة والأصناف (القرار ليك):")
        Text("الفلوس هترجع للعميل:", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(refund == "CASH", { refund = "CASH" }, { Text("كاش من الدرج") }); if (inv?.customerId?.isNotBlank() == true) FilterChip(refund == "CUSTOMER", { refund = "CUSTOMER" }, { Text("على حساب العميل") }); FilterChip(refund == "OTHER", { refund = "OTHER" }, { Text("غير كاش") }) }
        Button({ all(true) }, Modifier.fillMaxWidth(), enabled = inv != null) { Text("رجّع الأصناف للمخزون وارجع الفلوس") }
        OutlinedButton({ all(false) }, Modifier.fillMaxWidth(), enabled = inv != null) { Text("الأصناف هالك (ارجع الفلوس بدون مخزون)") }
        OutlinedButton({ model.setDeliveryStatus(dl.id, "failed"); onClose() }, Modifier.fillMaxWidth()) { Text("سجّل الفشل بس (من غير تغيير في الفاتورة)") }
        if (msg.isNotBlank()) Text(msg, color = MaterialTheme.colorScheme.error) } },
        confirmButton = {}, dismissButton = { TextButton(onClose) { Text("إلغاء") } })
}

// ================= التقارير =================
@Composable
fun ReportsScreen(model: AppModel) {
    var days by remember { mutableStateOf(7) }
    val d = model.data; val now = System.currentTimeMillis()
    val from = if (days == 0) 0L else Ledger.startOfDay(now) - (days - 1) * 86_400_000L
    val invs = d.invoices.filter { it.at >= from }; val live = invs.filter { !it.voided }
    val rets = d.returns.filter { it.at >= from }
    val sales = Ledger.sales(live); val retAmt = rets.sumOf { it.amount }
    val retTax = rets.sumOf { it.tax }
    val gross = Ledger.profit(live) - (retAmt - retTax - rets.sumOf { it.cost })
    val waste = d.waste.filter { it.at >= from }.sumOf { it.cost }
    val exp = -d.moves.filter { it.kind == "expense" && it.at >= from }.sumOf { it.amount }
    val topItems = live.flatMap { it.lines }.groupBy { it.name }.map { (n, ls) -> Triple(n, ls.sumOf { it.qtyMilli }, ls.sumOf { it.total }) }.sortedByDescending { it.third }.take(10)
    ScreenBox("التقارير") {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(1 to "النهاردة", 7 to "٧ أيام", 30 to "٣٠ يوم", 0 to "الكل").forEach { (v, l) -> FilterChip(days == v, { days = v }, { Text(l) }) } }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardBox {
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) { Stat("المبيعات", Money.fmt(sales)); Stat("المرتجعات", Money.fmt(retAmt)); Stat("الصافي", Money.fmt(sales - retAmt)); Stat("عدد الفواتير", live.size.toString()); Stat("متوسط الفاتورة", Money.fmt(if (live.isEmpty()) 0 else sales / live.size)) }
                if (d.tax.enabled || Ledger.tax(live) > 0) Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) { Stat("الضريبة المحصّلة (بعد المرتجعات)", Money.fmt(Ledger.tax(live) - retTax)); Stat("المبيعات من غير ضريبة", Money.fmt(sales - Ledger.tax(live) - (retAmt - retTax))) }
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) { Stat("الربح (قبل المصروفات)", Money.fmt(gross)); Stat("الهالك", Money.fmt(waste)); Stat("المصروفات", Money.fmt(exp)); Stat("صافي الربح", Money.fmt(gross - waste - exp), warn = gross - waste - exp < 0) }
            }
            CardBox { Text("حسب طريقة الدفع", fontWeight = FontWeight.Bold); Ledger.methodTotals(live).forEach { (m, v) -> Text("${methodLabels[m] ?: m}: ${Money.fmt(v)}") } }
            CardBox { Text("أكتر ١٠ أصناف مبيعًا", fontWeight = FontWeight.Bold); if (topItems.isEmpty()) Text("لا يوجد"); topItems.forEach { (n, q, t) -> Row(Modifier.fillMaxWidth()) { Text("$n  ×${Inv.text(q, 3)}", Modifier.weight(1f)); Text(Money.fmt(t), fontWeight = FontWeight.Bold) } } }
            CardBox { Text("حسب الكاشير", fontWeight = FontWeight.Bold); live.groupBy { it.cashier }.forEach { (c, l) -> Row(Modifier.fillMaxWidth()) { Text("$c · ${l.size} فاتورة", Modifier.weight(1f)); Text(Money.fmt(l.sumOf { it.total }), fontWeight = FontWeight.Bold) } } }
            CardBox { Text("حسب اليوم", fontWeight = FontWeight.Bold)
                live.groupBy { fmtDay(it.at) }.toSortedMap(reverseOrder()).entries.take(31).forEach { (day, l) -> Row(Modifier.fillMaxWidth()) { Text("$day · ${l.size} فاتورة", Modifier.weight(1f)); Text(Money.fmt(l.sumOf { it.total }) + "  (ربح ${Money.fmt(Ledger.profit(l))})") } } }
        }
    }
}

// ================= النسخ الاحتياطي =================
@Composable
fun BackupScreen(model: AppModel) {
    val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<(() -> Unit)?>(null) }
    var drive by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(GoogleSync.linked) { if (GoogleSync.linked) drive = GoogleSync.listBackups().sortedByDescending { it.second } }
    confirm?.let { act -> AlertDialog({ confirm = null }, title = { Text("استرجاع نسخة") }, text = { Text("كل البيانات الحالية هتتبدّل ببيانات النسخة دي. متأكد؟") },
        confirmButton = { Button({ act(); confirm = null }) { Text("استرجع") } }, dismissButton = { TextButton({ confirm = null }) { Text("إلغاء") } }) }
    ScreenBox("النسخ الاحتياطي") {
        Text("البرنامج بيحفظ نسخ تلقائية على الجهاز مع كل حفظ، وبيرفع نسخة يومية على جوجل درايف لو الحساب مربوط.", style = MaterialTheme.typography.bodySmall)
        if (msg.isNotBlank()) Text(msg, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        ErrorLine(model)
        CardBox {
            Text("نسخة في فولدر تختاره (فلاشة أو هارد)", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({
                    val ch = javax.swing.JFileChooser().apply { fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY; dialogTitle = "اختار فولدر حفظ النسخة" }
                    if (ch.showSaveDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) msg = model.exportBackup(ch.selectedFile)?.let { "اتحفظت: ${it.absolutePath}" } ?: ""
                }) { Text("نسخة احتياطية الآن") }
                OutlinedButton({
                    val ch = javax.swing.JFileChooser().apply { fileSelectionMode = javax.swing.JFileChooser.FILES_ONLY; dialogTitle = "اختار ملف النسخة" }
                    if (ch.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) { val f = ch.selectedFile; confirm = { msg = if (model.restoreFrom(f)) "اترجعت النسخة" else "" } }
                }) { Text("استرجاع من ملف") }
            }
        }
        CardBox {
            Text("جوجل درايف", fontWeight = FontWeight.Bold)
            if (!GoogleSync.linked) Text("اربط حساب جوجل من الإعدادات الأول.")
            else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button({ scope.launch { msg = GoogleSync.backupNow(model); drive = GoogleSync.listBackups().sortedByDescending { it.second } } }) { Text("ارفع نسخة دلوقتي") }
                    Text("آخر نسخة تلقائية: ${model.data.lastBackupDay.ifBlank { "لسه" }}", style = MaterialTheme.typography.bodySmall)
                }
                drive.forEach { (id, name) -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(name, Modifier.weight(1f)); OutlinedButton({ confirm = { scope.launch { msg = if (GoogleSync.restoreBackup(model, id)) "اترجعت النسخة" else "فشل الاسترجاع" } } }) { Text("استرجاع") } } }
            }
        }
        CardBox(Modifier.weight(1f)) {
            Text("النسخ التلقائية على الجهاز (الأحدث فوق)", fontWeight = FontWeight.Bold)
            val l = model.autoBackups()
            if (l.isEmpty()) Text("لسه مفيش")
            l.forEach { f -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("${f.name} · ${fmtTime(f.lastModified())}", Modifier.weight(1f)); OutlinedButton({ confirm = { msg = if (model.restoreFrom(f)) "اترجعت النسخة" else "" } }) { Text("استرجاع") } } }
        }
    }
}
