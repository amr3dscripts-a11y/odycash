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
import com.amr3d.odycash.core.StockValues
import com.amr3d.odycash.model.*

/** شاشة المخزون: بحث، رصيد بالعلبة والقطعة، تنبيهات، إضافة وتعديل ومسح صنف. المخزن بيظهر لو متفعّل. */
@Composable
fun StockScreen(activity: BusinessType, model: AppModel) {
    var q by remember { mutableStateOf("") }
    var form by remember { mutableStateOf<StockItem?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<StockItem?>(null) }
    val wh = model.data.features.warehouse
    val list = model.data.items.filter { q.isBlank() || it.name.contains(q.trim()) || it.barcode == q.trim() }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(q, { q = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("ابحث بالاسم أو الباركود") })
            Button({ creating = true }) { Text("+ صنف جديد") }
        }
        val sv = StockValues.of(model.data.items)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("قيمة البضاعة (سعر الشراء)", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Money.fmt(sv.cost), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    if (wh) Text("المحل ${Money.fmt(sv.shopCost)} - المخزن ${Money.fmt(sv.warehouseCost)}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Column(Modifier.weight(1f)) { Text("لو بعتها كلها (سعر البيع)", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Money.fmt(sv.sale), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    if (wh) Text("المحل ${Money.fmt(sv.shopSale)} - المخزن ${Money.fmt(sv.warehouseSale)}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Column(Modifier.weight(1f)) { Text("الربح المتوقع", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Money.fmt(sv.profit), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
            }
        }
        Text(
            "${model.data.items.size} صنف" +
                model.data.items.count { it.isOut }.let { if (it > 0) " - $it خلصوا" else "" } +
                model.data.items.count { it.isLow }.let { if (it > 0) " - $it قرب يخلص" else "" },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Card(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(Modifier.padding(12.dp)) {
                val heads = listOf("الصنف" to 3f, "المجموعة" to 2f, "الباركود" to 2f, (if (wh) "رصيد المحل" else "الرصيد") to 2.4f) +
                    (if (wh) listOf("رصيد المخزن" to 2.4f) else emptyList()) + listOf("سعر البيع" to 2f, "" to 2.2f)
                Row(Modifier.padding(8.dp)) { heads.forEach { (t, w) -> Text(t, Modifier.weight(w), fontWeight = FontWeight.Bold, fontSize = 14.sp) } }
                HorizontalDivider()
                if (list.isEmpty()) Text(if (model.data.items.isEmpty()) "مفيش أصناف لسه. دوس + صنف جديد." else "مفيش نتيجة.", Modifier.padding(16.dp))
                LazyColumn { items(list, key = { it.id }) { i ->
                    val out = i.isOut; val low = i.isLow
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(i.name, Modifier.weight(3f), fontWeight = FontWeight.Bold)
                        Text(i.group, Modifier.weight(2f)); Text(i.barcode, Modifier.weight(2f))
                        Text(if (i.qtyMilli < 0) "ناقص " + Inv.fmtShop(i, -i.qtyMilli) else if (out) "خلص" else Inv.fmtShop(i, i.qtyMilli) + if (low) " (قرب يخلص)" else "", Modifier.weight(2.4f),
                            color = if (out) MaterialTheme.colorScheme.error else if (low) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        if (wh) Text(Inv.fmtShop(i, i.warehouseMilli), Modifier.weight(2.4f))
                        Text(Money.fmt(i.price) + if (i.boxQty > 1) " (علبة ${Money.fmt(i.boxPrice)})" else "", Modifier.weight(2f))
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
    var wq by remember { mutableStateOf(old?.let { Inv.text(it.warehouseMilli, 3) } ?: "") }
    var plu by remember { mutableStateOf(old?.plu ?: "") }
    var boxQ by remember { mutableStateOf(old?.boxQty?.takeIf { it > 0 }?.toString() ?: "") }
    var boxP by remember { mutableStateOf(old?.boxPrice?.takeIf { it > 0 }?.let { Inv.text(it, 2) } ?: "") }
    var err by remember { mutableStateOf("") }
    fun save() {
        val p = Inv.parse(price, 2); val c = if (cost.isBlank()) 0L else Inv.parse(cost, 2)
        val qm = if (qty.isBlank()) 0L else Inv.parse(qty, 3); val mm = if (min.isBlank()) 0L else Inv.parse(min, 3)
        val bq = if (boxQ.isBlank()) 0 else boxQ.trim().toIntOrNull(); val bp = if (boxP.isBlank()) 0L else Inv.parse(boxP, 2)
        val bc = barcode.trim()
        val wm = if (wq.isBlank()) 0L else Inv.parse(wq, 3)
        err = when {
            name.isBlank() -> "اكتب اسم الصنف"
            p == null || p <= 0 -> "اكتب سعر بيع صحيح"
            c == null || qm == null || mm == null || qm < 0 || mm < 0 -> "في رقم مش صحيح"
            bq == null || bq < 0 || bq == 1 -> "عدد القطع في العلبة لازم يكون ٢ أو أكتر"
            bq > 1 && (unit != "قطعة" || bp == null || bp <= 0) -> "العلبة للأصناف بالقطعة، واكتب سعر بيع العلبة"
            wm == null || wm < 0 -> "رصيد المخزن مش صحيح"
            plu.isNotBlank() && (plu.trim().length != 5 || !plu.trim().all { it.isDigit() }) -> "كود الميزان لازم يكون ٥ أرقام"
            plu.isNotBlank() && model.data.items.any { it.plu == plu.trim() && it.id != old?.id } -> "كود الميزان مستخدم لصنف تاني"
            bc.isNotEmpty() && model.data.items.any { it.barcode == bc && it.id != old?.id } -> "الباركود ده مستخدم لصنف تاني"
            else -> ""
        }
        if (err.isNotEmpty()) return
        val base = old ?: StockItem("i${System.currentTimeMillis()}", "")
        val layers = if (old == null && qm!! > 0 && c!! > 0) listOf(CostLayer(System.currentTimeMillis(), qm, c * qm / 1000)) else base.layers
        val item = base.copy(name = name.trim(), group = group.trim(), unit = unit, barcode = bc, cost = c!!, price = p!!, qtyMilli = qm!!, minMilli = mm!!, warehouseMilli = if (model.data.features.warehouse) wm!! else base.warehouseMilli, plu = plu.trim(),
            boxQty = bq!!, boxPrice = if (bq > 1) bp!! else 0, layers = layers)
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
            if (unit == "قطعة") Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(boxQ, { boxQ = it }, Modifier.weight(1f), label = { Text("قطع في العلبة (اختياري)") }, singleLine = true)
                OutlinedTextField(boxP, { boxP = it }, Modifier.weight(1f), label = { Text("سعر بيع العلبة") }, singleLine = true) }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(qty, { qty = it }, Modifier.weight(1f), label = { Text("الرصيد ($unit)") }, singleLine = true)
                OutlinedTextField(min, { min = it }, Modifier.weight(1f), label = { Text("حد التنبيه") }, singleLine = true) }
            if (model.data.features.warehouse) OutlinedTextField(wq, { wq = it }, label = { Text("رصيد المخزن ($unit)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (unit != "قطعة") OutlinedTextField(plu, { plu = it }, label = { Text("كود الميزان (٥ أرقام، اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (err.isNotEmpty()) Text(err, color = MaterialTheme.colorScheme.error)
        } }, confirmButton = { Button({ save() }) { Text("حفظ") } }, dismissButton = { TextButton(onClose) { Text("إلغاء") } })
}
