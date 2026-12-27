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
import com.amr3d.odycash.AppModel
import com.amr3d.odycash.core.MobileImport
import com.amr3d.odycash.google.GoogleSync
import com.amr3d.odycash.model.MobileRequest
import kotlinx.coroutines.launch
import java.io.File
import javax.swing.JFileChooser

/** أصناف اتسجلت من الموبايل: المدير يراجعها قبل ما تدخل المخزون. */
@Composable
fun MobileItemsScreen(model: AppModel, onOpenSettings: () -> Unit = {}) {
    var msg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<MobileRequest?>(null) }
    editing?.let { e -> EditRequestDialog(e, model.data.features.warehouse, onSave = { x -> model.editRequest(x); editing = null }, onDismiss = { editing = null }) }
    fun after(ids: Collection<String>, st: String) { GoogleSync.enqueue(ids, st); if (GoogleSync.linked) scope.launch { GoogleSync.syncNow(model) } }
    val inbox = model.data.inbox
    val known = model.data.items.mapNotNull { it.barcode.ifBlank { null } }.toSet()
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("أصناف من الموبايل", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Button(
                onClick = {
                    val ids = inbox.filter { it.barcode.isBlank() || it.barcode !in known }.map { it.id }.toSet()
                    val r = model.approveRequests(ids)
                    after(ids, "added")
                    msg = "اتضاف ${r.added} صنف جديد"
                },
                enabled = inbox.any { it.barcode.isBlank() || it.barcode !in known },
            ) { Text("اعتماد الكل") }
        }
        // حالة الاستلام من الموبايل: مربوط ولا لأ، آخر استلام امتى، وكام صنف وصل، وسبب الفشل لو فيه.
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الاستلام من الموبايل", fontWeight = FontWeight.Bold)
                if (!GoogleSync.configured) {
                    Text(
                        "الربط مش متفعّل في النسخة دي (اتبنت من غير مفاتيح جوجل)، فالأصناف مش هتوصل من الدرايف. " +
                            "نزّل ملفات الموبايل على الجهاز واستخدم «استيراد من فولدر».",
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (GoogleSync.linked) {
                    Text(if (GoogleSync.busy) "بيزامن…" else GoogleSync.lastSyncLabel(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    if (GoogleSync.lastError.isNotBlank()) {
                        Text("آخر مزامنة فشلت: ${GoogleSync.lastError}", color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Text("الموبايل مش مربوط", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    Text("اربط حساب جوجل مرة واحدة عشان أصناف الموبايل توصل لوحدها كل دقيقة.")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (GoogleSync.configured && GoogleSync.linked) {
                        Button({ scope.launch { GoogleSync.syncNow(model) } }, enabled = !GoogleSync.busy) { Text("استلام من الموبايل") }
                    } else if (GoogleSync.configured) {
                        Button(onClick = onOpenSettings) { Text("ربط الموبايل") }
                    }
                    OutlinedButton({
                        val ch = JFileChooser().apply { fileSelectionMode = JFileChooser.DIRECTORIES_ONLY; dialogTitle = "اختار الفولدر اللي فيه ملفات الأصناف" }
                        if (ch.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                            val found = MobileImport.readFolder(File(ch.selectedFile.path))
                            val n = model.addToInbox(found)
                            msg = if (found.isEmpty()) "مفيش ملفات أصناف في الفولدر ده" else if (n == 0) "مفيش أصناف جديدة (اللي في الفولدر اتراجع أو موجود تحت)" else "اتضاف $n صنف للمراجعة"
                        }
                    }) { Text("استيراد من فولدر") }
                }
            }
        }
        msg?.let { Text(it, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
        model.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Card(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            if (inbox.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("مفيش أصناف مستنية. اعمل «استيراد من فولدر» لملفات الموبايل.")
            } else LazyColumn(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(inbox, key = { it.id }) { r ->
                    val dup = r.barcode.isNotBlank() && r.barcode in known
                    val wh = model.data.features.warehouse
                    val toWarehouse = wh && r.place == "warehouse"
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(r.name, fontWeight = FontWeight.Bold)
                                Text(if (toWarehouse) "إضافة للمخزن" else "إضافة للمحل", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall,
                                    color = if (toWarehouse) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary)
                            }
                            Text(buildString {
                                if (r.barcode.isNotBlank()) append(r.barcode).append(" · ")
                                append("الكمية ").append(r.qty.ifBlank { "-" })
                                append(" · بيع ").append(r.sell.ifBlank { "-" })
                                append(" · شراء ").append(r.buy.ifBlank { "-" })
                                if (r.unit.isNotBlank()) append(" · ").append(r.unit)
                                if (r.boxQty.isNotBlank()) append(" · علبة ").append(r.boxQty).append(" قطعة")
                                if (r.place == "warehouse" && model.data.features.warehouse) append(" · للمخزن")
                            }, style = MaterialTheme.typography.bodySmall)
                            if (dup) Text("موجود بالفعل في الأصناف: هيتخطى", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        if (wh) {
                            FilterChip(!toWarehouse, { model.editRequest(r.copy(place = "shop")) }, { Text("محل") })
                            FilterChip(toWarehouse, { model.editRequest(r.copy(place = "warehouse")) }, { Text("مخزن") })
                        }
                        TextButton({ editing = r }) { Text("تعديل") }
                        TextButton({ model.rejectRequests(setOf(r.id)); after(setOf(r.id), "discarded") }) { Text("رفض") }
                        Button({ val x = model.approveRequests(setOf(r.id)); after(setOf(r.id), "added"); msg = if (x.added > 0) "اتضاف: ${r.name}" else "${r.name} موجود بالفعل، اتشال من القايمة" }) { Text("اعتماد") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun EditRequestDialog(r: MobileRequest, warehouseOn: Boolean, onSave: (MobileRequest) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(r.name) }
    var barcode by remember { mutableStateOf(r.barcode) }
    var qty by remember { mutableStateOf(r.qty) }
    var sell by remember { mutableStateOf(r.sell) }
    var buy by remember { mutableStateOf(r.buy) }
    var place by remember { mutableStateOf(if (r.place == "warehouse") "warehouse" else "shop") }
    var unit by remember { mutableStateOf(r.unit.ifBlank { "قطعة" }) }
    var boxQty by remember { mutableStateOf(r.boxQty) }
    var boxSell by remember { mutableStateOf(r.boxSell) }
    var boxBuy by remember { mutableStateOf(r.boxBuy) }
    var plu by remember { mutableStateOf(r.plu) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل الصنف قبل الاعتماد", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(barcode, { barcode = it }, label = { Text("الباركود") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(qty, { qty = it }, label = { Text("الكمية") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(sell, { sell = it }, label = { Text("سعر البيع") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(buy, { buy = it }, label = { Text("سعر الشراء") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("الوحدة:"); listOf("قطعة", "كيلو", "لتر", "متر").forEach { u -> FilterChip(unit == u, { unit = u }, { Text(u) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(boxQty, { boxQty = it }, label = { Text("قطع في العلبة") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(boxSell, { boxSell = it }, label = { Text("بيع العلبة") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(boxBuy, { boxBuy = it }, label = { Text("شراء العلبة") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                if (unit != "قطعة") OutlinedTextField(plu, { plu = it }, label = { Text("كود الميزان (٥ أرقام)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (warehouseOn) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("الكمية رايحة فين؟  ")
                    RadioButton(place == "shop", { place = "shop" }); Text("المحل")
                    Spacer(Modifier.width(12.dp))
                    RadioButton(place == "warehouse", { place = "warehouse" }); Text("المخزن")
                }
            }
        },
        confirmButton = { Button({ if (name.isNotBlank()) onSave(r.copy(name = name.trim(), barcode = barcode.trim(), qty = qty.trim(), sell = sell.trim(), buy = buy.trim(), place = place, unit = if (unit == "قطعة") "" else unit, boxQty = boxQty.trim(), boxSell = boxSell.trim(), boxBuy = boxBuy.trim(), plu = plu.trim())) }) { Text("حفظ") } },
        dismissButton = { TextButton(onDismiss) { Text("إلغاء") } },
    )
}
