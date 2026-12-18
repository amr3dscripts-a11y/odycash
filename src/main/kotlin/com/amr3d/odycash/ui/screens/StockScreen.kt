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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amr3d.odycash.AppModel
import com.amr3d.odycash.core.Money
import com.amr3d.odycash.model.*

/** شاشة المخزون: بحث، قايمة بالرصيد والتنبيهات، إضافة وتعديل ومسح صنف. الوحدة لازم تكون من وحدات النشاط. */
@Composable
fun StockScreen(activity: BusinessType, model: AppModel) {
    var q by remember { mutableStateOf("") }
    var form by remember { mutableStateOf<StockItem?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<StockItem?>(null) }
    val list = model.data.items.filter { q.isBlank() || it.name.contains(q.trim()) || it.barcode == q.trim() }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(q, { q = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("ابحث بالاسم أو الباركود") })
            Button({ creating = true }) { Text("+ صنف جديد") }
        }
        Text("${model.data.items.size} صنف" + model.data.items.count { it.qtyMilli <= 0 }.let { if (it > 0) " - $it خلصوا" else "" }, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(Modifier.padding(12.dp)) {
                Row(Modifier.padding(8.dp)) { listOf("الصنف" to 3f, "المجموعة" to 2f, "الباركود" to 2f, "الرصيد" to 2f, "سعر البيع" to 2f, "" to 2.2f).forEach { (t, w) -> Text(t, Modifier.weight(w), fontWeight = FontWeight.Bold, fontSize = 14.sp) } }
                HorizontalDivider()
                if (list.isEmpty()) Text(if (model.data.items.isEmpty()) "مفيش أصناف لسه. دوس + صنف جديد." else "مفيش نتيجة.", Modifier.padding(16.dp))
                LazyColumn { items(list, key = { it.id }) { i ->
                    val out = i.qtyMilli <= 0; val low = !out && i.qtyMilli <= i.minMilli
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(i.name, Modifier.weight(3f), fontWeight = FontWeight.Bold)
                        Text(i.group, Modifier.weight(2f)); Text(i.barcode, Modifier.weight(2f))
                        Text(if (i.qtyMilli < 0) "ناقص " + Inv.fmtQty(i.unit, -i.qtyMilli) else if (out) "خلص" else Inv.fmtQty(i.unit, i.qtyMilli) + if (low) " (قرب يخلص)" else "", Modifier.weight(2f),
                            color = if (out) MaterialTheme.colorScheme.error else if (low) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        Text(Money.fmt(i.price), Modifier.weight(2f))
                        Row(Modifier.weight(2.2f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton({ form = i }, contentPadding = PaddingValues(8.dp, 2.dp)) { Text("تعديل", fontSize = 13.sp) }
                            TextButton({ deleting = i }) { Text("مسح", fontSize = 13.sp) }
                        }
                    }
                    HorizontalDivider() } }
            }
        }
    }
    if (creating) ItemDialog(null, activity, model) { creating = false }
    form?.let { ItemDialog(it, activity, model) { form = null } }
    deleting?.let { d -> AlertDialog({ deleting = null }, title = { Text("مسح ${d.name}؟") }, text = { Text("الصنف هيتمسح من المخزون.") },
        confirmButton = { Button({ model.update { s -> s.copy(items = s.items.filter { it.id != d.id }) }; deleting = null }) { Text("امسح") } },
        dismissButton = { TextButton({ deleting = null }) { Text("إلغاء") } }) }
}

@Composable
private fun ItemDialog(old: StockItem?, activity: BusinessType, model: AppModel, onClose: () -> Unit) {
    val units = activity.units.filter { it in setOf("قطعة", "كيلو", "لتر", "متر") }
    var name by remember { mutableStateOf(old?.name ?: "") }
    var group by remember { mutableStateOf(old?.group ?: "") }
    var unit by remember { mutableStateOf(old?.unit ?: units.first()) }
    var barcode by remember { mutableStateOf(old?.barcode ?: "") }
    var cost by remember { mutableStateOf(old?.let { Inv.text(it.cost, 2) } ?: "") }
    var price by remember { mutableStateOf(old?.let { Inv.text(it.price, 2) } ?: "") }
    var qty by remember { mutableStateOf(old?.let { Inv.text(it.qtyMilli, 3) } ?: "") }
    var min by remember { mutableStateOf(old?.let { Inv.text(it.minMilli, 3) } ?: "") }
    var err by remember { mutableStateOf("") }
    fun save() {
        val p = Inv.parse(price, 2); val c = if (cost.isBlank()) 0L else Inv.parse(cost, 2)
        val qm = if (qty.isBlank()) 0L else Inv.parse(qty, 3); val mm = if (min.isBlank()) 0L else Inv.parse(min, 3)
        val bc = barcode.trim()
        err = when {
            name.isBlank() -> "اكتب اسم الصنف"
            p == null || p <= 0 -> "اكتب سعر بيع صحيح"
            c == null || qm == null || mm == null || qm < 0 || mm < 0 -> "في رقم مش صحيح"
            bc.isNotEmpty() && model.data.items.any { it.barcode == bc && it.id != old?.id } -> "الباركود ده مستخدم لصنف تاني"
            else -> ""
        }
        if (err.isNotEmpty()) return
        val item = StockItem(old?.id ?: "i${System.currentTimeMillis()}", name.trim(), group.trim(), unit, bc, c!!, p!!, qm!!, mm!!)
        if (model.update { s -> s.copy(items = if (old == null) s.items + item else s.items.map { if (it.id == old.id) item else it }) }) onClose()
    }
    AlertDialog(onClose, title = { Text(if (old == null) "صنف جديد" else "تعديل ${old.name}") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, singleLine = true)
            OutlinedTextField(group, { group = it }, label = { Text("المجموعة") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { units.forEach { u -> FilterChip(u == unit, { unit = u }, { Text(u) }) } }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(barcode, { barcode = it }, Modifier.weight(1f), label = { Text("الباركود") }, singleLine = true)
                OutlinedButton({ barcode = "2" + (1000000..9999999).random() }) { Text("ولّد") } }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(cost, { cost = it }, Modifier.weight(1f), label = { Text("سعر الشراء") }, singleLine = true)
                OutlinedTextField(price, { price = it }, Modifier.weight(1f), label = { Text("سعر البيع") }, singleLine = true) }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(qty, { qty = it }, Modifier.weight(1f), label = { Text("الرصيد ($unit)") }, singleLine = true)
                OutlinedTextField(min, { min = it }, Modifier.weight(1f), label = { Text("حد التنبيه") }, singleLine = true) }
            if (err.isNotEmpty()) Text(err, color = MaterialTheme.colorScheme.error)
        } }, confirmButton = { Button({ save() }) { Text("حفظ") } }, dismissButton = { TextButton(onClose) { Text("إلغاء") } })
}
