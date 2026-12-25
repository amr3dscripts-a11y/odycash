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
import com.amr3d.odycash.core.PriceRaise
import androidx.compose.ui.input.key.*

// ================= العروض =================
@Composable
fun OffersScreen(model: AppModel) {
    var editing by remember { mutableStateOf<OfferDef?>(null) }
    var adding by remember { mutableStateOf(false) }
    if (adding || editing != null) OfferForm(model, editing) { adding = false; editing = null }
    ScreenBox("العروض", actions = { Button({ adding = true }) { Text("+ عرض جديد") } }) {
        Text("العرض بيتطبق تلقائي على الفاتورة لما الصنف يدخلها. الكاشير مبيختارش خصم.", style = MaterialTheme.typography.bodySmall)
        ErrorLine(model)
        CardBox(Modifier.weight(1f)) {
            if (model.data.offers.isEmpty()) Text("مفيش عروض")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(model.data.offers, key = { it.id }) { o ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("${o.name} - ${o.pct}٪", fontWeight = FontWeight.Bold)
                            Text((o.groups.toList() + o.itemIds.mapNotNull { id -> model.data.items.firstOrNull { it.id == id }?.name }).joinToString("، ").ifBlank { "-" }, style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(o.active, { on -> model.saveOffer(o.copy(active = on)) })
                        TextButton({ editing = o }) { Text("تعديل") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun OfferForm(model: AppModel, o: OfferDef?, onClose: () -> Unit) {
    var name by remember { mutableStateOf(o?.name ?: "") }
    var pct by remember { mutableStateOf(o?.pct?.toString() ?: "") }
    var groups by remember { mutableStateOf(o?.groups ?: emptySet()) }
    var ids by remember { mutableStateOf(o?.itemIds ?: emptySet()) }
    val allGroups = model.data.items.map { it.group }.filter { it.isNotBlank() }.distinct()
    AlertDialog(onClose, title = { Text(if (o == null) "عرض جديد" else "تعديل العرض") }, text = {
        Column(Modifier.widthIn(min = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("اسم العرض") }, singleLine = true)
            OutlinedTextField(pct, { pct = it }, label = { Text("نسبة الخصم ٪") }, singleLine = true)
            if (allGroups.isNotEmpty()) { Text("مجموعات كاملة:", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { allGroups.forEach { g -> FilterChip(g in groups, { groups = if (g in groups) groups - g else groups + g }, { Text(g) }) } } }
            Text("أصناف محددة:", fontWeight = FontWeight.SemiBold)
            ids.forEach { id -> Row(verticalAlignment = Alignment.CenterVertically) { Text(model.data.items.firstOrNull { it.id == id }?.name ?: id, Modifier.weight(1f)); TextButton({ ids = ids - id }) { Text("شيل") } } }
            ItemSearch(model, "ضيف صنف") { ids = ids + it.id }
            ErrorLine(model)
        }
    }, confirmButton = { Button({ if (model.saveOffer(OfferDef(o?.id ?: "o${System.currentTimeMillis()}", name.trim(), pct.trim().toIntOrNull() ?: 0, ids, groups, o?.active ?: true))) onClose() }) { Text("حفظ") } },
        dismissButton = { Row { if (o != null) TextButton({ model.deleteOffer(o.id); onClose() }) { Text("حذف", color = MaterialTheme.colorScheme.error) }; TextButton(onClose) { Text("إلغاء") } } })
}

// ================= رفع الأسعار =================
@Composable
fun PriceRaiseScreen(model: AppModel) {
    var pct by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("") }
    var step by remember { mutableStateOf(25L) }
    var confirm by remember { mutableStateOf(false) }
    val p = pct.trim().replace(',', '.').toDoubleOrNull()
    val groups = model.data.items.map { it.group }.filter { it.isNotBlank() }.distinct()
    val changes = if (p == null || p == 0.0) emptyList() else PriceRaise.calc(model.data.items, p, group, step)
    if (confirm) AlertDialog({ confirm = false }, title = { Text("تأكيد تغيير الأسعار") }, text = { Text("هيتغيّر سعر بيع ${changes.size} صنف بنسبة ${pct}٪. ماينفعش ترجع تلقائي.") },
        confirmButton = { Button({ if (model.raisePrices(changes, "${pct}٪" + if (group.isBlank()) "" else " ($group)")) { confirm = false; pct = "" } }) { Text("طبّق") } },
        dismissButton = { TextButton({ confirm = false }) { Text("إلغاء") } })
    ScreenBox("رفع الأسعار") {
        ErrorLine(model)
        CardBox {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(pct, { pct = it }, label = { Text("النسبة ٪ (سالب = خفض)") }, singleLine = true, modifier = Modifier.width(220.dp))
                Text("التقريب:"); listOf(1L to "بدون", 25L to "٠٫٢٥", 50L to "٠٫٥", 100L to "١").forEach { (s, l) -> FilterChip(step == s, { step = s }, { Text(l) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(group.isBlank(), { group = "" }, { Text("كل الأصناف") }); groups.forEach { g -> FilterChip(group == g, { group = g }, { Text(g) }) } }
            Button({ confirm = true }, enabled = changes.isNotEmpty()) { Text("تطبيق على ${changes.size} صنف") }
        }
        CardBox(Modifier.weight(1f)) {
            if (changes.isEmpty()) Text("اكتب النسبة وهتشوف معاينة الأسعار الجديدة هنا")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) { items(changes.take(300)) { c ->
                Row(Modifier.fillMaxWidth()) { Text(c.item.name, Modifier.weight(1f)); Text("${Money.fmt(c.item.price)}  ←  ${Money.fmt(c.newPrice)}", fontWeight = FontWeight.Bold) }; HorizontalDivider() } }
        }
    }
}

// ================= الجرد =================
@Composable
fun StocktakeScreen(model: AppModel) {
    val wh = model.data.features.warehouse
    var warehouse by remember { mutableStateOf(false) }
    val order = remember { mutableStateListOf<String>() }
    val txt = remember { mutableStateMapOf<String, String>() }
    var q by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    fun add() {
        val s = q.trim(); q = ""; if (s.isEmpty()) return
        val i = model.data.items.firstOrNull { it.barcode == s } ?: model.data.items.firstOrNull { it.name.contains(s) }
        if (i == null) { msg = "مفيش صنف بالباركود أو الاسم ده"; return }
        msg = ""
        if (i.id !in order) { order.add(0, i.id); txt[i.id] = "1" } else { txt[i.id] = Inv.text((parseQty(txt[i.id] ?: "0") ?: 0L) + 1000, 3) }
    }
    val rows = order.mapNotNull { id -> model.data.items.firstOrNull { it.id == id } }
    val counts = rows.associate { it.id to (parseQty(txt[it.id] ?: "") ?: -1L) }
    if (confirm) AlertDialog({ confirm = false }, title = { Text("تطبيق الجرد") }, text = { Text("رصيد ${rows.size} صنف هيتظبط على العدّ، واللي فيه فرق هيتسجّل في الاستثناءات.") },
        confirmButton = { Button({ if (model.applyCounts(counts, warehouse, note)) { order.clear(); txt.clear(); confirm = false; msg = "اتطبّق الجرد" } }) { Text("طبّق") } },
        dismissButton = { TextButton({ confirm = false }) { Text("إلغاء") } })
    ScreenBox("الجرد") {
        ErrorLine(model)
        CardBox {
            if (wh) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(!warehouse, { warehouse = false; order.clear(); txt.clear() }, { Text("جرد المحل") }); FilterChip(warehouse, { warehouse = true; order.clear(); txt.clear() }, { Text("جرد المخزن") }) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(q, { q = it }, label = { Text("امسح الباركود أو اكتب الاسم (كل مسحة = +١)") }, singleLine = true, modifier = Modifier.weight(1f)
                    .onPreviewKeyEvent { if (it.key == Key.Enter && it.type == KeyEventType.KeyDown) { add(); true } else false })
                Button({ add() }) { Text("إضافة") }
            }
            OutlinedTextField(note, { note = it }, label = { Text("ملاحظة (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (msg.isNotBlank()) Text(msg, fontWeight = FontWeight.Bold)
        }
        CardBox(Modifier.weight(1f)) {
            if (rows.isEmpty()) Text("ابدأ امسح الأصناف اللي بتعدّها")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) { items(rows, key = { it.id }) { i ->
                val sys = if (warehouse) i.warehouseMilli else i.qtyMilli; val c = counts[i.id] ?: -1L; val diff = c - sys
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) { Text(i.name, fontWeight = FontWeight.Bold); Text("في النظام: ${Inv.fmtShop(i, sys)}", style = MaterialTheme.typography.bodySmall) }
                    OutlinedTextField(txt[i.id] ?: "", { txt[i.id] = it }, singleLine = true, label = { Text("العدّ") }, modifier = Modifier.width(120.dp))
                    Text(if (c < 0) "-" else if (diff == 0L) "مظبوط" else (if (diff > 0) "+" else "-") + Inv.fmtShop(i, kotlin.math.abs(diff)), Modifier.width(110.dp), fontWeight = FontWeight.Bold, color = if (diff == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    TextButton({ order.remove(i.id); txt.remove(i.id) }) { Text("شيل") }
                }
                HorizontalDivider() } }
            Button({ confirm = true }, enabled = rows.isNotEmpty() && counts.values.all { it >= 0 }) { Text("تطبيق الجرد على ${rows.size} صنف") }
        }
    }
}

// ================= الراكد =================
@Composable
fun DeadScreen(model: AppModel) {
    var days by remember { mutableStateOf(30) }
    val now = System.currentTimeMillis(); val cutoff = now - days * 86_400_000L
    val last = HashMap<String, Long>()
    model.data.invoices.filter { !it.voided }.forEach { inv -> inv.lines.forEach { l -> if ((last[l.itemId] ?: 0L) < inv.at) last[l.itemId] = inv.at } }
    val dead = model.data.items.filter { (it.qtyMilli + it.warehouseMilli) > 0 && (last[it.id] ?: 0L) < cutoff }
        .sortedByDescending { (it.qtyMilli + it.warehouseMilli) * it.cost }
    ScreenBox("الراكد") {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("ما اتباعش من:"); listOf(15, 30, 60, 90).forEach { d -> FilterChip(days == d, { days = d }, { Text("$d يوم") }) }
            Spacer(Modifier.weight(1f)); Text("فلوس واقفة: ${Money.fmt(dead.sumOf { (it.qtyMilli + it.warehouseMilli) * it.cost / 1000 })}", fontWeight = FontWeight.Bold)
        }
        CardBox(Modifier.weight(1f)) {
            if (dead.isEmpty()) Text("مفيش أصناف راكدة في المدة دي")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) { items(dead, key = { it.id }) { i ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(i.name, fontWeight = FontWeight.Bold); Text(last[i.id]?.let { "آخر بيع: ${fmtDay(it)}" } ?: "ما اتباعش خالص", style = MaterialTheme.typography.bodySmall) }
                    Text("${Inv.fmtShop(i, i.qtyMilli + i.warehouseMilli)} · ${Money.fmt((i.qtyMilli + i.warehouseMilli) * i.cost / 1000)}")
                }
                HorizontalDivider() } }
        }
    }
}

// ================= الهالك =================
@Composable
fun WasteScreen(model: AppModel) {
    val wh = model.data.features.warehouse
    var item by remember { mutableStateOf<StockItem?>(null) }
    var qty by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("انتهت الصلاحية") }
    var other by remember { mutableStateOf("") }
    var warehouse by remember { mutableStateOf(false) }
    val reasons = listOf("انتهت الصلاحية", "كسر", "تلف", "سرقة / عجز", "أخرى")
    val start = Ledger.startOfDay(System.currentTimeMillis())
    var todayOnly by remember { mutableStateOf(true) }
    val list = model.data.waste.filter { !todayOnly || it.at >= start }.reversed()
    ScreenBox("الهالك والتالف") {
        CardBox {
            val it0 = item
            if (it0 == null) ItemSearch(model) { item = it }
            else {
                Row(verticalAlignment = Alignment.CenterVertically) { Text("${it0.name} · المتاح ${Inv.fmtShop(it0, if (warehouse) it0.warehouseMilli else it0.qtyMilli)}", Modifier.weight(1f), fontWeight = FontWeight.Bold); TextButton({ item = null }) { Text("غيّر") } }
                if (wh) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(!warehouse, { warehouse = false }, { Text("من المحل") }); FilterChip(warehouse, { warehouse = true }, { Text("من المخزن") }) }
                OutlinedTextField(qty, { qty = it }, label = { Text("الكمية (${it0.unit})") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { reasons.forEach { r -> FilterChip(reason == r, { reason = r }, { Text(r) }) } }
                if (reason == "أخرى") OutlinedTextField(other, { other = it }, label = { Text("السبب") }, singleLine = true)
                val q = parseQty(qty)
                Button({ if (q != null && model.recordWaste(it0.id, q, warehouse, if (reason == "أخرى") other else reason)) { item = null; qty = "" } }, enabled = q != null && q > 0) { Text("تسجيل الهالك") }
            }
            ErrorLine(model)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(todayOnly, { todayOnly = true }, { Text("النهاردة") }); FilterChip(!todayOnly, { todayOnly = false }, { Text("الكل") })
            Spacer(Modifier.weight(1f)); Text("خسارة الهالك: ${Money.fmt(list.sumOf { it.cost })}", fontWeight = FontWeight.Bold)
        }
        CardBox(Modifier.weight(1f)) {
            if (list.isEmpty()) Text("مفيش هالك")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) { items(list, key = { it.id }) { w ->
                Row(Modifier.fillMaxWidth()) { Column(Modifier.weight(1f)) { Text("${w.name} × ${Inv.text(w.qtyMilli, 3)}", fontWeight = FontWeight.Bold); Text("${fmtTime(w.at)} · ${w.who} · ${w.reason}", style = MaterialTheme.typography.bodySmall) }; Text(Money.fmt(w.cost), fontWeight = FontWeight.Bold) }
                HorizontalDivider() } }
        }
    }
}

// ================= التصنيع داخل المحل =================
@Composable
fun ProductionScreen(model: AppModel) {
    var editing by remember { mutableStateOf<Recipe?>(null) }
    var adding by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf<Recipe?>(null) }
    if (adding || editing != null) RecipeForm(model, editing) { adding = false; editing = null }
    running?.let { r ->
        var n by remember(r.id) { mutableStateOf("1") }
        AlertDialog({ running = null }, title = { Text("تشغيل ${r.name}") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(n, { n = it }, label = { Text("عدد الدفعات") }, singleLine = true)
                val k = n.trim().toIntOrNull() ?: 0
                r.lines.forEach { l -> val i = model.data.items.firstOrNull { it.id == l.itemId }
                    Text("${i?.name ?: "؟"}: ${Inv.text(l.qtyMilli * k, 3)}" + if (i != null && i.qtyMilli < l.qtyMilli * k) "  (ناقص! المتاح ${Inv.text(i.qtyMilli, 3)})" else "",
                        color = if (i != null && i.qtyMilli < l.qtyMilli * k) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) }
                ErrorLine(model)
            }
        }, confirmButton = { Button({ if (model.produce(r.id, n.trim().toIntOrNull() ?: 0)) running = null }) { Text("تصنيع") } }, dismissButton = { TextButton({ running = null }) { Text("إلغاء") } })
    }
    ScreenBox("التصنيع داخل المحل", actions = { Button({ adding = true }) { Text("+ وصفة جديدة") } }) {
        Text("الوصفة بتحدد المكوّنات اللي بتتخصم من المخزون والناتج اللي بيتضاف بتكلفته المحسوبة.", style = MaterialTheme.typography.bodySmall)
        CardBox(Modifier.weight(1f)) {
            if (model.data.recipes.isEmpty()) Text("مفيش وصفات")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(model.data.recipes, key = { it.id }) { r ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, fontWeight = FontWeight.Bold)
                        Text("الدفعة: ${Inv.text(r.outputMilli, 3)} ${model.data.items.firstOrNull { it.id == r.outputId }?.name ?: "؟"} ← " + r.lines.joinToString("، ") { l -> "${model.data.items.firstOrNull { it.id == l.itemId }?.name ?: "؟"} ${Inv.text(l.qtyMilli, 3)}" }, style = MaterialTheme.typography.bodySmall)
                    }
                    Button({ running = r }) { Text("تشغيل دفعة") }; TextButton({ editing = r }) { Text("تعديل") }
                }
                HorizontalDivider() } }
        }
    }
}

@Composable
private fun RecipeForm(model: AppModel, r: Recipe?, onClose: () -> Unit) {
    var name by remember { mutableStateOf(r?.name ?: "") }
    var out by remember { mutableStateOf(r?.outputId?.let { id -> model.data.items.firstOrNull { it.id == id } }) }
    var outQty by remember { mutableStateOf(r?.outputMilli?.let { Inv.text(it, 3) } ?: "") }
    val lines = remember { mutableStateListOf<Pair<String, String>>().also { l -> r?.lines?.forEach { l.add(it.itemId to Inv.text(it.qtyMilli, 3)) } } }
    AlertDialog(onClose, title = { Text(if (r == null) "وصفة جديدة" else "تعديل الوصفة") }, text = {
        Column(Modifier.widthIn(min = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("اسم الوصفة") }, singleLine = true)
            Text("الناتج:", fontWeight = FontWeight.SemiBold)
            val o = out
            if (o == null) ItemSearch(model, "الصنف الناتج") { out = it } else Row(verticalAlignment = Alignment.CenterVertically) { Text(o.name, Modifier.weight(1f)); TextButton({ out = null }) { Text("غيّر") } }
            OutlinedTextField(outQty, { outQty = it }, label = { Text("كمية الناتج في الدفعة الواحدة") }, singleLine = true)
            Text("المكوّنات (للدفعة الواحدة):", fontWeight = FontWeight.SemiBold)
            lines.forEachIndexed { idx, (id, q) -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(model.data.items.firstOrNull { it.id == id }?.name ?: "؟", Modifier.weight(1f))
                OutlinedTextField(q, { lines[idx] = id to it }, singleLine = true, modifier = Modifier.width(110.dp)); TextButton({ lines.removeAt(idx) }) { Text("شيل") } } }
            ItemSearch(model, "ضيف مكوّن") { i -> if (lines.none { it.first == i.id }) lines.add(i.id to "1") }
            ErrorLine(model)
        }
    }, confirmButton = { Button({
        val oq = parseQty(outQty) ?: 0L
        val ls = lines.map { (id, q) -> RecipeLine(id, parseQty(q) ?: 0L) }
        if (ls.any { it.qtyMilli <= 0 }) model.fail("كمية كل مكوّن لازم تكون أكبر من صفر")
        else if (model.saveRecipe(Recipe(r?.id ?: "rc${System.currentTimeMillis()}", name.trim(), out?.id ?: "", oq, ls))) onClose()
    }) { Text("حفظ") } }, dismissButton = { Row { if (r != null) TextButton({ model.deleteRecipe(r.id); onClose() }) { Text("حذف", color = MaterialTheme.colorScheme.error) }; TextButton(onClose) { Text("إلغاء") } } })
}
