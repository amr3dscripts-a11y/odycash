package com.amr3d.odycash.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.clickable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amr3d.odycash.core.*
import com.amr3d.odycash.AppModel
import com.amr3d.odycash.offerRules
import com.amr3d.odycash.reservedMilli
import com.amr3d.odycash.scaleParse
import com.amr3d.odycash.model.Customer
import com.amr3d.odycash.model.Invoice
import com.amr3d.odycash.model.Inv
import com.amr3d.odycash.model.*
import java.util.Locale

private fun qtyText(q: Long) = if (q % 1000 == 0L) "${q / 1000}" else if (q < 1000) "$q جرام" else String.format(Locale.ROOT, "%.3f", q / 1000.0).trimEnd('0') + " كيلو"
private val methodName = mapOf(Method.CASH to "كاش", Method.VODAFONE_CASH to "فودافون كاش", Method.INSTAPAY to "إنستاباي", Method.VISA to "فيزا", Method.CREDIT to "آجل")

/** شاشة بيع السوبر ماركت: بحث بالباركود/الاسم، بلاطات، سلة بعروض تلقائية، وزن بالكيلو أو الجرام أو بالمبلغ، ودفع مقسّم وفكة. */
@Composable
fun SaleSuper(activity: BusinessType, model: AppModel) {
    val catalog = model.data.items.map { Product(Item(it.id, it.name, it.price), it.barcode, weighed = it.unit == "كيلو" || it.unit == "لتر", outOfStock = it.qtyMilli <= 0 && !model.data.allowSellBelowStock, boxQty = it.boxQty, boxPrice = it.boxPrice) }
    val rules = model.offerRules()
    val engine = PricingEngine(rules)
    var inquiry by remember { mutableStateOf(false) }
    val cart = model.cart
    var query by remember { mutableStateOf("") }
    var weigh by remember { mutableStateOf<Product?>(null) }
    var boxFor by remember { mutableStateOf<Product?>(null) }
    var paying by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<Invoice?>(null) }
    var showHeld by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    val totals = engine.price(cart.toList())
    var sel by remember { mutableStateOf<String?>(null) }
    var searchFocus by remember { mutableStateOf(false) }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    /** الفاتورة ما تعدّيش الرصيد: بنقف عند المتاح ونقول كام. */
    fun limit(id: String, q: Long): Long {
        if (model.data.allowSellBelowStock) return q
        val box = id.endsWith("#box")
        val st = model.data.items.firstOrNull { x -> x.id == id.substringBefore("#box") } ?: return q
        val f = if (box) st.boxQty.coerceAtLeast(1) else 1
        val avail = (st.qtyMilli - model.reservedMilli(st.id)).coerceAtLeast(0)
        if (q * f <= avail) return q
        note = "المتاح من ${st.name}: ${Inv.fmtShop(st, avail)} بس" + if (avail < st.qtyMilli) " (والباقي محجوز في فواتير معلّقة)" else ""
        return if (box) (avail / f / 1000) * 1000 else avail
    }
    fun move(d: Int): Boolean { val l = totals.lines; if (l.isEmpty()) return false
        val i = l.indexOfFirst { it.line.item.id == sel }
        sel = l[if (i < 0) (if (d > 0) 0 else l.lastIndex) else (i + d).coerceIn(0, l.lastIndex)].line.item.id; return true }
    fun setQty(id: String, q0: Long) { val i = cart.indexOfFirst { it.item.id == id }; if (i >= 0) { val q = limit(id, q0); if (q <= 0) cart.removeAt(i) else cart[i] = cart[i].copy(qtyMilli = q) } }
    fun bump(d: Long): Boolean { val id = sel ?: return false; val i = cart.indexOfFirst { it.item.id == id }; if (i < 0) return false
        val w = catalog.firstOrNull { it.item.id == id }?.weighed == true; val q = limit(id, cart[i].qtyMilli + d * (if (w) 250 else 1000))
        if (q <= 0) cart.removeAt(i) else cart[i] = cart[i].copy(qtyMilli = q); return true }

    fun addLine(p: Product, q: Long) {
        val i = cart.indexOfFirst { it.item.id == p.item.id }
        if (i >= 0) cart[i] = cart[i].copy(qtyMilli = limit(p.item.id, cart[i].qtyMilli + q)) else cart.add(Line(p.item, limit(p.item.id, q)))
        sel = p.item.id
    }
    fun pick(p: Product) { if (p.outOfStock) { note = "${p.item.name} خلص"; return }; note = ""; if (p.weighed) weigh = p else if (p.boxQty > 1) boxFor = p else addLine(p, 1000) }
    fun scan() {
        val q = query.trim(); query = ""
        val sc = model.scaleParse(q)
        if (sc != null) { val sp = catalog.firstOrNull { x -> x.item.id == sc.first.id }; if (sp != null) { if (sp.outOfStock) note = "${sp.item.name} خلص" else { note = ""; addLine(sp, sc.second) }; return } }
        val p = catalog.firstOrNull { it.barcode == q } ?: catalog.firstOrNull { q.isNotEmpty() && it.item.name.contains(q) }
        if (p != null) pick(p) else note = "مفيش صنف بالباركود أو الاسم ده"
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
    val cartW = (maxWidth * 0.34f).coerceIn(280.dp, 440.dp)
    Row(Modifier.fillMaxSize().onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown || (searchFocus && query.isNotEmpty())) false
        else when (e.key) {
            Key.DirectionDown -> move(1)
            Key.DirectionUp -> move(-1)
            Key.F9 -> { inquiry = true; true }
            Key.Delete -> { val id = sel; if (id != null) { cart.removeAll { it.item.id == id }; sel = null; true } else false }
            Key.Plus, Key.Equals, Key.NumPadAdd -> bump(1)
            Key.Minus, Key.NumPadSubtract -> bump(-1)
            else -> false
        }
    }.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().focusRequester(fr).onFocusChanged { searchFocus = it.isFocused }.onPreviewKeyEvent {
                if (it.key == Key.Enter && it.type == KeyEventType.KeyDown) { scan(); true } else false },
                singleLine = true, textStyle = TextStyle(fontSize = 22.sp), placeholder = { Text("امسح الباركود أو اكتب الاسم ثم Enter (جرّب 6223)") })
            if (note.isNotEmpty()) Text(note, color = MaterialTheme.colorScheme.error)
            LazyVerticalGrid(GridCells.Adaptive(160.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(catalog) { p ->
                    val offer = rules.firstOrNull { p.item.id in it.itemIds }
                    Card(Modifier.clickable { pick(p) }, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp).heightIn(min = 84.dp)) {
                            Text(p.item.name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text(if (p.outOfStock) "خلص" else Money.fmt(p.item.price) + (if (p.weighed) " / كيلو" else ""), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (offer != null) Text("عرض ${offer.pct}٪", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Card(Modifier.width(cartW).fillMaxHeight(), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الفاتورة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val rowH = maxHeight / totals.lines.size.coerceAtLeast(1)
                    val level = if (rowH >= 100.dp) 2 else if (rowH >= 66.dp) 1 else 0
                    val listState = rememberLazyListState()
                    LaunchedEffect(sel, totals.lines.size) { val i = totals.lines.indexOfFirst { it.line.item.id == sel }; if (i >= 0) listState.animateScrollToItem(i) }
                    Row(Modifier.fillMaxSize()) {
                        LazyColumn(Modifier.weight(1f), state = listState) {
                            items(totals.lines, key = { it.line.item.id }) { pl ->
                                val id = pl.line.item.id
                                CartLine(pl, catalog.firstOrNull { it.item.id == id }?.weighed == true, sel == id, level, if (model.data.allowSellBelowStock) Long.MAX_VALUE else (model.data.items.firstOrNull { it.id == id }?.qtyMilli ?: Long.MAX_VALUE),
                                    { sel = id; runCatching { fr.requestFocus() } }, { setQty(id, it) }, { cart.removeAll { c -> c.item.id == id } })
                                HorizontalDivider()
                            }
                        }
                        VerticalScrollbar(rememberScrollbarAdapter(listState), Modifier.fillMaxHeight().padding(start = 4.dp),
                            style = ScrollbarStyle(minimalHeight = 24.dp, thickness = 10.dp, shape = RoundedCornerShape(5.dp), hoverDurationMillis = 300,
                                unhoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), hoverColor = MaterialTheme.colorScheme.primary))
                    }
                }
                val tx = Tax.calc(totals.total, model.data.tax)
                if (model.data.tax.enabled && tx.tax > 0) {
                    Row { Text("المجموع", Modifier.weight(1f)); Text(Money.fmt(tx.subtotal)) }
                    Row { Text("ضريبة ${Tax.pctText(model.data.tax.bp)}٪" + if (model.data.tax.inclusive) " (مضمّنة)" else "", Modifier.weight(1f)); Text(Money.fmt(tx.tax)) }
                }
                Row { Text("المطلوب", Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold); Text(Money.fmt(tx.total), fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ model.holdCart() }, Modifier.weight(1f)) { Text("تعليق") }
                    OutlinedButton({ showHeld = true }, Modifier.weight(1f)) { Text("معلّقة (${model.data.held.size})") }
                    OutlinedButton({ cart.clear() }, Modifier.weight(1f)) { Text("مسح") }
                }
                Button({ if (cart.isNotEmpty()) paying = true }, Modifier.fillMaxWidth().height(56.dp)) { Text("دفع", fontSize = 22.sp) }
            }
        }
    }
    }

    boxFor?.let { p -> AlertDialog({ boxFor = null }, title = { Text(p.item.name) }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ addLine(p, 1000); boxFor = null }, Modifier.fillMaxWidth()) { Text("قطعة - ${Money.fmt(p.item.price)}") }
        Button({ addLine(p.copy(item = Item(p.item.id + "#box", p.item.name + " (علبة ${p.boxQty})", p.boxPrice)), 1000); boxFor = null }, Modifier.fillMaxWidth()) { Text("علبة ${p.boxQty} قطعة - ${Money.fmt(p.boxPrice)}") } } },
        confirmButton = {}, dismissButton = { TextButton({ boxFor = null }) { Text("إلغاء") } }) }
    weigh?.let { p -> WeightDialog(p, { weigh = null }) { addLine(p, it); weigh = null } }
    if (paying) {
        if (model.currentShift == null) OpenShiftDialog(model) { paying = false }
        else PayDialog(activity, model, Tax.calc(totals.total, model.data.tax).total, { paying = false }) { tenders, ct, cid ->
            val inv = model.completeSale(totals, tenders, ct, cid, note)
            if (inv != null) { cart.clear(); note = ""; done = inv; paying = false; com.amr3d.odycash.print.Printing.printInvoice(model, inv, auto = true) }
        }
    }
    if (inquiry) InquiryDialog(model, rules) { inquiry = false }
    done?.let { inv ->
        AlertDialog({ done = null }, title = { Text("تمت الفاتورة رقم ${inv.no}", fontWeight = FontWeight.Bold) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("الإجمالي: ${Money.fmt(inv.total)}", fontWeight = FontWeight.Bold)
                if (inv.change > 0) Text("الباقي للعميل: ${Money.fmt(inv.change)} (" + when (inv.changeTo) { "CUSTOMER_CREDIT" -> "رصيد للعميل"; "HELD" -> "معلّق"; else -> "كاش" } + ")")
                if (inv.onCredit > 0) Text("آجل على العميل: ${Money.fmt(inv.onCredit)}")
            }
        }, confirmButton = { Button({ done = null }) { Text("تمام") } })
    }
    if (showHeld) AlertDialog({ showHeld = false }, confirmButton = { TextButton({ showHeld = false }) { Text("إغلاق") } }, title = { Text("الفواتير المعلّقة") }, text = {
        Column { if (model.data.held.isEmpty()) Text("مفيش فواتير معلّقة")
            model.data.held.forEachIndexed { i, h -> OutlinedButton({ model.resumeHeld(h.at); showHeld = false }, Modifier.fillMaxWidth()) { Text("فاتورة ${i + 1} - ${h.lines.size} صنف - ${java.text.SimpleDateFormat("HH:mm").format(java.util.Date(h.at))}") } } } })
}

@Composable
private fun WeightDialog(p: Product, onDismiss: () -> Unit, onAdd: (Long) -> Unit) {
    var grams by remember { mutableStateOf(false) }
    var v by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    val num = v.toDoubleOrNull()
    val qty: Long = when {
        amount.toDoubleOrNull() != null && amount.toDouble() > 0 -> Money.qtyForAmount(p.item.price, Math.round(amount.toDouble() * 100))
        num != null && num > 0 -> if (grams) Math.round(num) else Math.round(num * 1000)
        else -> 0
    }
    AlertDialog(onDismiss, title = { Text("${p.item.name} - ${Money.fmt(p.item.price)} للكيلو") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!grams, { grams = false }, { Text("كيلو") }); FilterChip(grams, { grams = true }, { Text("جرام") }) }
            OutlinedTextField(v, { v = it; amount = "" }, label = { Text(if (grams) "الوزن بالجرام" else "الوزن بالكيلو") }, singleLine = true)
            OutlinedTextField(amount, { amount = it; v = "" }, label = { Text("أو المبلغ بالجنيه (مثلاً 60)") }, singleLine = true)
            if (qty > 0) Text("= ${qtyText(qty)} = ${Money.fmt(Money.lineTotal(p.item.price, qty))}") } },
        confirmButton = { Button({ if (qty > 0) onAdd(qty) }) { Text("أضف") } }, dismissButton = { TextButton(onDismiss) { Text("إلغاء") } })
}

@Composable
private fun PayDialog(a: BusinessType, model: AppModel, due: Long, onDismiss: () -> Unit, onDone: (List<Tender>, ChangeTo, String) -> Unit) {
    var m1 by remember { mutableStateOf(a.payMethods.first()) }
    var p1 by remember { mutableStateOf(Inv.text(due, 2)) }
    var split by remember { mutableStateOf(false) }
    var m2 by remember { mutableStateOf(a.payMethods.firstOrNull { it != Method.CASH && it != Method.CREDIT } ?: Method.VISA) }
    var p2 by remember { mutableStateOf("") }
    var changeTo by remember { mutableStateOf(ChangeTo.CASH) }
    var customer by remember { mutableStateOf<Customer?>(null) }
    var q by remember { mutableStateOf("") }
    fun amt(m: Method, t: String): Long = if (m == Method.CREDIT) 0L else (parseMoney(t) ?: 0L).coerceAtLeast(0L)
    val tenders = buildList { add(Tender(m1, amt(m1, p1))); if (split) add(Tender(m2, amt(m2, p2))) }
    val s = Payments.settle(due, tenders, changeTo)
    val matches = if (q.isBlank()) emptyList() else model.data.customers.filter { it.name.contains(q.trim()) || it.phone.contains(q.trim()) || it.barcode == q.trim() }.take(5)
    AlertDialog(onDismiss, title = { Text("الدفع - ${Money.fmt(due)}") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { a.payMethods.forEach { m -> FilterChip(m == m1, { m1 = m }, { Text(methodName.getValue(m)) }) } }
        if (m1 != Method.CREDIT) OutlinedTextField(p1, { p1 = it }, label = { Text("المدفوع (${methodName.getValue(m1)})") }, singleLine = true)
        if (a.payMethods.size > 1 && m1 != Method.CREDIT) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Switch(split, { split = it }); Text("  دفع مقسّم على طريقتين") }
            if (split) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { a.payMethods.filter { it != Method.CREDIT && it != m1 }.forEach { m -> FilterChip(m == m2, { m2 = m }, { Text(methodName.getValue(m)) }) } }
                OutlinedTextField(p2, { p2 = it }, label = { Text("المدفوع (${methodName.getValue(m2)})") }, singleLine = true)
            }
        }
        if (s.change > 0) { Text("الباقي: ${Money.fmt(s.change)} (بالقرش، من غير تقريب)", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(changeTo == ChangeTo.CASH, { changeTo = ChangeTo.CASH }, { Text("يرجع كاش") })
                FilterChip(changeTo == ChangeTo.CUSTOMER_CREDIT, { changeTo = ChangeTo.CUSTOMER_CREDIT }, { Text("رصيد للعميل") })
                FilterChip(changeTo == ChangeTo.HELD, { changeTo = ChangeTo.HELD }, { Text("يفضل معلّق") }) } }
        if (s.needsCustomer) {
            if (s.onCredit > 0) Text("الباقي آجل على العميل: ${Money.fmt(s.onCredit)}", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            val c = customer
            if (c == null) {
                OutlinedTextField(q, { q = it }, label = { Text("اختار العميل (اسم أو تليفون أو باركود)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                matches.forEach { m -> OutlinedButton({ customer = m; q = "" }, Modifier.fillMaxWidth()) { Text(m.name + if (m.balance > 0) "  (عليه ${Money.fmt(m.balance)})" else "") } }
                if (q.isNotBlank() && matches.isEmpty()) Text("مفيش عميل بالاسم ده. ضيفه من «العملاء والآجل».")
            } else {
                Text("العميل: ${c.name}" + if (c.balance > 0) " · عليه ${Money.fmt(c.balance)}" else "", fontWeight = FontWeight.Bold)
                if (c.limit > 0 && c.balance + s.onCredit > c.limit) Text("تنبيه: الآجل هيعدّي السقف (${Money.fmt(c.limit)}). القرار ليك.", color = MaterialTheme.colorScheme.error)
                TextButton({ customer = null }) { Text("غيّر العميل") }
            }
        }
        ErrorLine(model) } },
        confirmButton = { Button({ onDone(tenders, changeTo, customer?.id ?: "") }, enabled = !s.needsCustomer || customer != null) { Text("تأكيد") } }, dismissButton = { TextButton(onDismiss) { Text("رجوع") } })
}

/** سطر الفاتورة بيصغّر تدريجيًا كل ما الأصناف تكتر: 2 = كبير، 1 = متوسط، 0 = مضغوط (سطر واحد). */
@Composable
private fun CartLine(pl: PricedLine, weighed: Boolean, selected: Boolean, level: Int, maxQty: Long, onSelect: () -> Unit, onQty: (Long) -> Unit, onRemove: () -> Unit) {
    val nameSp = when (level) { 2 -> 22.sp; 1 -> 18.sp; else -> 16.sp }
    val btn = when (level) { 2 -> 34.dp; 1 -> 30.dp; else -> 26.dp }
    val q = pl.line.qtyMilli
    val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else androidx.compose.ui.graphics.Color.Transparent
    val title = pl.line.item.name + if (pl.offerPct > 0) " • عرض ${pl.offerPct}٪" else ""
    val controls: @Composable () -> Unit = {
        if (weighed) WeightField(q, pl.line.item.id, maxQty, onQty)
        else Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            QtyBtn("−", btn) { onQty(q - 1000) }
            Text("${q / 1000}", fontWeight = FontWeight.Bold, fontSize = nameSp)
            QtyBtn("+", btn) { onQty(q + 1000) }
        }
    }
    Column(Modifier.fillMaxWidth().background(bg, RoundedCornerShape(10.dp)).clickable(onClick = onSelect).padding(horizontal = 6.dp, vertical = if (level == 0) 2.dp else 6.dp)) {
        if (level == 0) Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = nameSp, maxLines = 1)
            controls()
            Text(Money.fmt(pl.total), fontWeight = FontWeight.Bold, fontSize = nameSp)
            TextButton(onRemove, contentPadding = PaddingValues(4.dp)) { Text("✕") }
        } else {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = nameSp)
                Text(Money.fmt(pl.total), fontWeight = FontWeight.Bold, fontSize = nameSp)
                TextButton(onRemove, contentPadding = PaddingValues(4.dp)) { Text("✕") }
            }
            controls()
        }
    }
}

@Composable
private fun QtyBtn(label: String, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) =
    OutlinedButton(onClick, Modifier.size(size), contentPadding = PaddingValues(0.dp)) { Text(label, fontSize = 18.sp) }

/** صنف بالوزن: خانة بتتعدّل مباشرة، بالكيلو أو الجرام. */
@Composable
private fun WeightField(qtyMilli: Long, id: String, maxQty: Long, onChange: (Long) -> Unit) {
    var grams by remember(id) { mutableStateOf(false) }
    var t by remember(id, grams) { mutableStateOf(if (grams) qtyMilli.toString() else java.math.BigDecimal(qtyMilli).movePointLeft(3).stripTrailingZeros().toPlainString()) }
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicTextField(t, { v -> t = v; val n = v.replace(',', '.').toDoubleOrNull()
                if (n != null && n > 0) { val raw = if (grams) Math.round(n) else Math.round(n * 1000)
                    if (raw > maxQty) t = if (grams) maxQty.toString() else java.math.BigDecimal(maxQty).movePointLeft(3).stripTrailingZeros().toPlainString()
                    onChange(raw) } },
            Modifier.width(78.dp).border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(8.dp)).padding(8.dp),
            singleLine = true, textStyle = TextStyle(fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface), cursorBrush = SolidColor(MaterialTheme.colorScheme.primary))
        TextButton({ grams = !grams }, contentPadding = PaddingValues(6.dp, 0.dp)) { Text(if (grams) "جرام" else "كيلو", fontSize = 14.sp) }
    }
}


/** استعلام عن صنف (F9): السعر والرصيد والعرض من غير ما يدخل الفاتورة. */
@Composable
private fun InquiryDialog(model: AppModel, rules: List<OfferRule>, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    val s = q.trim()
    val res = if (s.isEmpty()) emptyList() else (model.scaleParse(s)?.first?.let { listOf(it) } ?: model.data.items.filter { it.barcode == s || it.name.contains(s) }.take(6))
    AlertDialog(onClose, title = { Text("استعلام عن صنف (F9)") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(q, { q = it }, Modifier.focusRequester(fr), singleLine = true, label = { Text("امسح الباركود أو اكتب الاسم") })
        if (s.isNotEmpty() && res.isEmpty()) Text("مفيش صنف بالاسم أو الباركود ده")
        res.forEach { i ->
            val offer = rules.firstOrNull { i.id in it.itemIds }
            Column {
                Text(i.name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("السعر: ${Money.fmt(i.price)}" + (if (offer != null) "  (عرض ${offer.pct}٪ ← ${Money.fmt(i.price - i.price * offer.pct / 100)})" else "") + (if (i.boxQty > 1) "  · العلبة ${Money.fmt(i.boxPrice)}" else ""))
                Text("المحل: ${Inv.fmtShop(i, i.qtyMilli)}" + (if (model.data.features.warehouse) "  · المخزن: ${Inv.fmtShop(i, i.warehouseMilli)}" else ""))
                HorizontalDivider()
            }
        }
    } }, confirmButton = { Button(onClose) { Text("إغلاق") } })
}
