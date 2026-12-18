package com.amr3d.odycash.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amr3d.odycash.AppModel
import com.amr3d.odycash.RecvLine
import com.amr3d.odycash.core.Money
import com.amr3d.odycash.model.*

private data class RRow(val itemId: String, val box: Boolean = false, val qty: String = "", val price: String = "", val toWh: Boolean = false)

/** استلام بضاعة بتلات خطوات: مين المورد؟ إيه اللي جه؟ دفعت كام؟ سعر البيع ما بيتغيّرش من هنا، والتغيير اقتراح لصاحب المحل. */
@Composable
fun ReceiveScreen(activity: BusinessType, model: AppModel) {
    val d = model.data
    val stock = d.items
    var step by remember { mutableStateOf(1) }
    var supId by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    var noSup by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var paid by remember { mutableStateOf("") }
    var paidTouched by remember { mutableStateOf(false) }
    val rows = remember { mutableStateListOf<RRow>() }
    val review = remember { mutableStateListOf<Triple<StockItem, Long, Long>>() }

    fun item(id: String) = stock.first { it.id == id }
    fun cm(r: RRow) = Inv.parse(r.qty, 3)
    fun up(r: RRow) = Inv.parse(r.price, 2)
    fun valid(r: RRow): Boolean {
        val c = cm(r); val p = up(r); val si = stock.firstOrNull { x -> x.id == r.itemId } ?: return false
        return c != null && c > 0 && p != null && p > 0 && (si.unit != "قطعة" || c % 1000 == 0L)
    }
    fun cost(r: RRow) = (up(r)!! * cm(r)!! + 500) / 1000
    fun sq(r: RRow) = cm(r)!! * (if (r.box) item(r.itemId).boxQty.coerceAtLeast(1) else 1)
    fun unitCost(r: RRow) = (cost(r) * 1000 + sq(r) / 2) / sq(r)
    val total = rows.filter { valid(it) }.sumOf { cost(it) }
    val paidV = if (paidTouched) Inv.parse(paid, 2) else total
    val hasSup = supId != null || newName.isNotBlank()

    fun addByQuery() {
        val s = q.trim(); q = ""
        val f = stock.firstOrNull { it.barcode == s } ?: stock.firstOrNull { s.isNotEmpty() && it.name.contains(s) }
        if (f == null) note = "مفيش صنف بالاسم أو الباركود ده. ضيفه الأول من المخزون."
        else if (rows.any { it.itemId == f.id }) note = "الصنف ده مضاف بالفعل"
        else { rows.add(RRow(f.id, box = f.unit == "قطعة" && f.boxQty > 1)); note = "" }
    }
    fun confirm() {
        val pv = paidV ?: return
        val sid = supId ?: if (newName.isNotBlank()) model.addSupplier(newName)?.id else null
        val sname = if (supId != null) d.suppliers.first { it.id == supId }.name else newName.trim()
        val changed = rows.mapNotNull { r -> val si = item(r.itemId); val nu = unitCost(r); if (si.cost > 0 && nu != si.cost) Triple(si, si.cost, nu) else null }
        val lines = rows.map { RecvLine(it.itemId, sq(it), cost(it), it.toWh) }
        if (model.receive(sid, sname, lines, pv)) {
            review.clear(); review.addAll(changed); rows.clear()
            step = 1; supId = null; newName = ""; noSup = false; paid = ""; paidTouched = false; note = "تم الاستلام"
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("استلام بضاعة - الخطوة $step من 3", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (note.isNotEmpty() && step != 2) Text(note, color = MaterialTheme.colorScheme.primary)
        when (step) {
            1 -> {
                Text("مين المورد؟", fontSize = 20.sp)
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(d.suppliers, key = { it.id }) { s ->
                        val label = s.name + if (s.owed > 0) " (عليك ${Money.fmt(s.owed)})" else ""
                        if (supId == s.id) Button({ supId = null }, Modifier.fillMaxWidth()) { Text("✓ $label") }
                        else OutlinedButton({ supId = s.id; newName = ""; noSup = false }, Modifier.fillMaxWidth()) { Text(label) }
                    }
                }
                OutlinedTextField(newName, { newName = it; supId = null; noSup = false }, Modifier.fillMaxWidth(), label = { Text("أو اكتب اسم مورد جديد") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (noSup) Button({ noSup = false }) { Text("✓ من غير مورد") } else OutlinedButton({ noSup = true; supId = null; newName = "" }) { Text("من غير مورد") }
                    Spacer(Modifier.weight(1f))
                    Button({ step = 2; note = "" }, enabled = hasSup || noSup) { Text("التالي") }
                }
            }
            2 -> {
                Text("إيه اللي جه؟", fontSize = 20.sp)
                OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().onPreviewKeyEvent { e ->
                    if (e.key == Key.Enter && e.type == KeyEventType.KeyDown) { addByQuery(); true } else false },
                    singleLine = true, placeholder = { Text("امسح الباركود أو اكتب اسم الصنف ثم Enter") })
                if (note.isNotEmpty()) Text(note, color = MaterialTheme.colorScheme.error)
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(rows.size) { idx ->
                        val r = rows[idx]; val si = stock.firstOrNull { x -> x.id == r.itemId }
                        if (si != null) Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(si.name, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                    TextButton({ rows.removeAt(idx) }) { Text("✕") }
                                }
                                if (si.unit == "قطعة" && si.boxQty > 1) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(!r.box, { rows[idx] = r.copy(box = false) }, { Text("قطعة") })
                                    FilterChip(r.box, { rows[idx] = r.copy(box = true) }, { Text("علبة (${si.boxQty} قطعة)") })
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(r.qty, { v -> rows[idx] = r.copy(qty = v) }, Modifier.weight(1f), label = { Text("العدد") }, singleLine = true)
                                    OutlinedTextField(r.price, { v -> rows[idx] = r.copy(price = v) }, Modifier.weight(1f), label = { Text(if (r.box) "سعر شراء العلبة" else "سعر الشراء") }, singleLine = true)
                                }
                                if (d.features.warehouse) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(!r.toWh, { rows[idx] = r.copy(toWh = false) }, { Text("رايح المحل") })
                                    FilterChip(r.toWh, { rows[idx] = r.copy(toWh = true) }, { Text("رايح المخزن") })
                                }
                                if (valid(r)) {
                                    val nu = unitCost(r)
                                    if (si.cost > 0 && nu != si.cost) Text("سعر الشراء اتغيّر: كان ${Money.fmt(si.cost)} وبقى ${Money.fmt(nu)}", color = MaterialTheme.colorScheme.primary)
                                    if (si.price in 1 until nu) Text("هتبيع بخسارة: سعر البيع أقل من سعر الشراء", color = MaterialTheme.colorScheme.error)
                                } else if (r.qty.isNotBlank() || r.price.isNotBlank()) Text("راجع العدد والسعر", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("الإجمالي ${Money.fmt(total)}", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    OutlinedButton({ step = 1 }) { Text("رجوع") }
                    Button({ step = 3; note = "" }, enabled = rows.isNotEmpty() && rows.all { valid(it) }) { Text("التالي") }
                }
            }
            else -> {
                Text("كده تمام؟ دفعت كام؟", fontSize = 20.sp)
                LazyColumn(Modifier.weight(1f)) {
                    items(rows.toList()) { r ->
                        val si = item(r.itemId)
                        Row(Modifier.padding(6.dp)) {
                            Text(si.name, Modifier.weight(2f)); Text("${Inv.text(cm(r)!!, 3)} ${if (r.box) "علبة" else si.unit}", Modifier.weight(1f)); Text(Money.fmt(cost(r)), Modifier.weight(1f))
                        }
                        HorizontalDivider()
                    }
                }
                Text("الإجمالي ${Money.fmt(total)}", fontWeight = FontWeight.Bold, fontSize = 22.sp)
                OutlinedTextField(if (paidTouched) paid else Inv.text(total, 2), { paid = it; paidTouched = true }, Modifier.fillMaxWidth(), label = { Text("دفعت كام؟") }, singleLine = true)
                val bad = paidV == null || paidV < 0 || paidV > total || (!hasSup && paidV != total)
                if (paidV == null || paidV < 0 || paidV > total) Text("اكتب مبلغ من ٠ لحد ${Money.fmt(total)}", color = MaterialTheme.colorScheme.error)
                else if (paidV < total) {
                    if (hasSup) Text("لسه عليك للمورد: ${Money.fmt(total - paidV)}", color = MaterialTheme.colorScheme.primary)
                    else Text("من غير مورد لازم تدفع المبلغ كامل", color = MaterialTheme.colorScheme.error)
                } else Text("مدفوع بالكامل")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ step = 2 }) { Text("رجوع") }
                    Button({ confirm() }, enabled = !bad) { Text("تأكيد الاستلام") }
                }
            }
        }
    }
    if (review.isNotEmpty()) AlertDialog({ review.clear() }, title = { Text("راجع أسعار البيع") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("سعر الشراء اتغيّر. البرنامج ما غيّرش أي سعر بيع، والقرار ليك.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            review.toList().forEach { t ->
                val (si, old, nu) = t
                val sugg = ((si.price * nu / old + 25) / 50) * 50
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(si.name, fontWeight = FontWeight.Bold)
                    Text("الشراء كان ${Money.fmt(old)} وبقى ${Money.fmt(nu)}. البيع حاليًا ${Money.fmt(si.price)}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({ review.remove(t) }) { Text("سيبه زي ما هو") }
                        Button({
                            model.update { dd -> dd.copy(items = dd.items.map { x -> if (x.id == si.id) x.copy(price = sugg, boxPrice = if (x.boxPrice > 0) ((x.boxPrice * nu / old + 25) / 50) * 50 else 0) else x }) }
                            review.remove(t)
                        }) { Text("غيّره لـ ${Money.fmt(sugg)}") }
                    }
                } }
            }
        } }, confirmButton = { TextButton({ review.clear() }) { Text("تم") } })
}
