package com.odycash.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.odycash.app.core.Units
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odycash.app.AppState
import com.odycash.app.core.CItem
import com.odycash.app.core.CSupplier
import com.odycash.app.core.CasherkSummary
import com.odycash.app.core.PoLine
import com.odycash.app.core.PurchaseOrder
import com.odycash.app.core.fmtEgp
import com.odycash.app.core.fmtQty
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * طلبات التوريد: المدير بس بيعملها (من الموبايل أو الويندوز، مش الاتنين مع بعض).
 * الموبايل بيكتب ملف الطلب على درايف بس، وكاشيرك على الويندوز هو اللي بيزوّد المخزن لما الاستلام يتأكد.
 */
private sealed interface PoView {
    object Main : PoView
    data class Detail(val id: String) : PoView
    data class Edit(val id: String?) : PoView
    data class Receive(val id: String) : PoView
}

/** صفحة طلبات التوريد المستقلة (شيب خاص في الشريط العلوي). بتحتاج ربط كاشيرك. */
@Composable
fun PurchaseOrdersScreen(state: AppState, onBack: () -> Unit) {
    if (!state.casherkConnected) {
        CasherkConnectCard(state, onBack)
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BigTextButton("رجوع", onClick = onBack, filled = false, modifier = Modifier.widthIn(min = 92.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("طلبات التوريد", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text("طلب واحد ممكن يضم أصناف كتير", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        state.casherkError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp, modifier = Modifier.padding(bottom = 6.dp)) }
        Box(Modifier.weight(1f).fillMaxWidth()) { PurchaseOrdersTab(state, state.casherk) }
    }
}

@Composable
fun PurchaseOrdersTab(state: AppState, sum: CasherkSummary?) {
    var view by remember { mutableStateOf<PoView>(PoView.Main) }
    when (val v = view) {
        is PoView.Main -> PoList(
            state, sum,
            onOpen = { view = PoView.Detail(it) },
            onNew = { view = PoView.Edit(null) },
        )
        is PoView.Detail -> {
            val po = state.purchaseOrders.firstOrNull { it.id == v.id }
            if (po == null) view = PoView.Main else PoDetail(
                state, po, sum,
                onBack = { view = PoView.Main },
                onEdit = { view = PoView.Edit(po.id) },
                onReceive = { view = PoView.Receive(po.id) },
            )
        }
        is PoView.Edit -> PoEditor(
            state, sum, state.purchaseOrders.firstOrNull { it.id == v.id },
            onDone = { id -> view = if (id != null) PoView.Detail(id) else PoView.Main },
        )
        is PoView.Receive -> {
            val po = state.purchaseOrders.firstOrNull { it.id == v.id }
            if (po == null) view = PoView.Main else PoReceive(state, po, onDone = { view = PoView.Detail(po.id) })
        }
    }
}

private fun statusColor(s: String): Color = when (s) {
    "draft" -> TextMuted
    "sent" -> WarnAmber
    "partial" -> WarnAmber
    else -> OkGreen
}

@Composable
private fun PoList(state: AppState, sum: CasherkSummary?, onOpen: (String) -> Unit, onNew: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // الزرار شغال دايمًا: لو البيانات مش جاهزة يقول ليه بدل ما يبقى زرار ميت.
        BigTextButton("+ طلب توريد جديد", onClick = {
            when {
                sum == null -> Toast.makeText(context, "بيانات Odycash لسه ما وصلتش: افتح Odycash على الكمبيوتر وتأكد إن الربط بجوجل درايف شغال، واسحب الشاشة لتحت للتحديث", Toast.LENGTH_LONG).show()
                sum.suppliers.isEmpty() -> Toast.makeText(context, "مفيش موردين متسجلين في Odycash. سجّل مورد من برنامج الكمبيوتر الأول", Toast.LENGTH_LONG).show()
                else -> onNew()
            }
        }, modifier = Modifier.fillMaxWidth())
        if (sum == null) Text("محتاجين بيانات Odycash (الموردين والأصناف) الأول.", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else if (sum.suppliers.isEmpty()) Text("مفيش موردين متسجلين في Odycash.", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        NewSupplierSection(state)
        // حسابات الموردين: ليه علينا / رصيدنا عنده (بتيجي من ملخص كاشيرك)
        val withBalance = sum?.suppliers?.filter { it.owed > 0.005 || it.credit > 0.005 }.orEmpty()
        if (withBalance.isNotEmpty()) {
            CCard {
                Text("حسابات الموردين", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                for (s in withBalance) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(s.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (s.owed > 0.005) Text("ليه علينا ${fmtEgp(s.owed)} ج", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = DangerRed)
                        if (s.owed > 0.005 && s.credit > 0.005) Spacer(Modifier.width(10.dp))
                        if (s.credit > 0.005) Text("رصيدنا ${fmtEgp(s.credit)} ج", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = OkGreen)
                    }
                }
            }
        }
        // بحث برقم الطلب: متساهل (يتجاهل PO- والشرطات والمسافات)
        var poQuery by remember { mutableStateOf("") }
        OutlinedTextField(
            value = poQuery, onValueChange = { poQuery = it }, singleLine = true,
            placeholder = { Text("دور برقم الطلب") }, modifier = Modifier.fillMaxWidth(),
        )
        fun normNum(t: String) = t.lowercase().filter { it.isLetterOrDigit() }
        val qn = normNum(poQuery)
        val shownPos = state.purchaseOrders.filter { qn.isEmpty() || normNum(it.number).contains(qn) }
        if (state.purchaseOrders.isEmpty()) {
            EmptyLine("مفيش طلبات توريد لسه")
        } else if (shownPos.isEmpty()) {
            EmptyLine("مفيش طلب بالرقم ده")
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shownPos) { po ->
                    CCard(Modifier.clickable { onOpen(po.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(po.supplierName.ifBlank { "لسه ما اتحددش مورد" }, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                Text((if (po.number.isBlank()) "مسودة" else "رقم ${po.number}") + " · " + po.updatedAt.take(10), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Pill(po.statusLabel, statusColor(po.status))
                        }
                        Text("${po.lines.size} صنف", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun PoDetail(state: AppState, po: PurchaseOrder, sum: CasherkSummary?, onBack: () -> Unit, onEdit: () -> Unit, onReceive: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var showPrices by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var confirmSend by remember { mutableStateOf(false) }
    var phoneInput by remember { mutableStateOf("") }

    fun save(next: PurchaseOrder, then: () -> Unit = {}) {
        scope.launch {
            busy = true
            val err = state.savePurchaseOrder(next)
            busy = false
            msg = err
            if (err == null) then()
        }
    }

    /** يبني الـ PDF ويبعته لرقم المورد المتسجل. لو مفيش رقم صالح بيسأل عنه الأول — مفيش إرسال من غير رقم. */
    fun sendPdf(p: PurchaseOrder, withPrices: Boolean) {
        scope.launch {
            busy = true
            // الرقم بيتولد عند أول إرسال، وبيتحفظ قبل ما الـ PDF يتعمل
            var cur = p
            if (cur.number.isBlank()) {
                val err = state.savePurchaseOrder(cur.copy(number = state.nextPoNumber()))
                if (err != null) { msg = err; busy = false; return@launch }
                cur = state.purchaseOrders.firstOrNull { it.id == p.id } ?: cur
            }
            val res = withContext(Dispatchers.IO) {
                runCatching { PoPdf.create(context, (state.casherk?.shopName ?: "").ifBlank { "Odycash" }, cur, withPrices) }
            }
            busy = false
            res.onSuccess { if (!PoPdf.shareToWhatsApp(context, it, cur)) Toast.makeText(context, "الرقم المحفوظ مش صالح — راجعه وحاول تاني", Toast.LENGTH_LONG).show() }
                .onFailure { Toast.makeText(context, "تعذّر إنشاء الـ PDF", Toast.LENGTH_LONG).show() }
        }
    }

    if (confirmSend) {
        ConfirmWhatsAppNumberDialog(
            title = if (po.supplierPhone.isBlank()) "رقم المورد مش متسجل" else "تأكيد رقم المورد",
            initialPhone = po.supplierPhone,
            onDismiss = { confirmSend = false },
        ) { chosen ->
            confirmSend = false
            if (chosen != po.supplierPhone) {
                save(po.copy(supplierPhone = chosen)) {
                    sendPdf(state.purchaseOrders.firstOrNull { it.id == po.id } ?: po, showPrices && po.status == "draft")
                }
            } else {
                sendPdf(po, showPrices && po.status == "draft")
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BigTextButton("رجوع", onClick = onBack, filled = false)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(po.supplierName.ifBlank { "لسه ما اتحددش مورد" }, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Text(if (po.number.isBlank()) "مسودة (لسه من غير رقم)" else "طلب رقم ${po.number}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Pill(po.statusLabel, statusColor(po.status))
            }
        }
        msg?.let { item { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 16.sp, fontWeight = FontWeight.Bold) } }
        item {
            CCard {
                for (l in po.lines) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(l.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            if (po.status != "draft" && (l.receivedQty > 0 || po.status == "partial" || po.status == "received")) {
                                Text("اتستلم ${fmtQty(l.receivedQty)} من ${fmtQty(l.orderedQty)}", fontSize = 14.sp, color = if (l.receivedQty + 0.0005 >= l.orderedQty) OkGreen else WarnAmber)
                            }
                        }
                        Text("${fmtQty(l.orderedQty)} ${l.unitLabel}", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    HorizontalDivider(color = CardBorder)
                }
                Text("إجمالي متوقع: ${fmtEgp(po.total)} ج", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (po.note.isNotBlank()) Text("ملاحظات: ${po.note}", fontSize = 15.sp)
            }
        }
        if (po.status == "partial" || po.status == "received") item {
            val applied = po.fullyApplied && po.lines.any { it.receivedQty > 0 }
            CCard {
                Text(
                    if (applied) "اتسجّل في المخزن" else "مستني Odycash يسجّله في المخزن (لازم برنامج الكمبيوتر يكون مفتوح)",
                    fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (applied) OkGreen else WarnAmber,
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (po.status == "draft") {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { showPrices = !showPrices }.heightIn(min = 52.dp)) {
                        Text(if (showPrices) "☑" else "☐", fontSize = 26.sp)
                        Spacer(Modifier.width(10.dp))
                        Text("اظهر الأسعار في الـ PDF", fontSize = 17.sp)
                    }
                    if (po.supplierId.isBlank()) Text("المسودة دي من غير مورد. دوس «تعديل المسودة» واختار المورد، وبعدها ابعتها.", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = WarnAmber)
                    BigTextButton(
                        "📄 عمل PDF وإرساله على واتساب", enabled = !busy && po.supplierId.isNotBlank(), modifier = Modifier.fillMaxWidth(),
                        onClick = { confirmSend = true },
                    )
                    Text(
                        "هيتبعت على: " + po.supplierPhone.ifBlank { "مفيش رقم متسجل — هتكتبه قبل الإرسال" },
                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    BigTextButton(
                        "✔ تم الإرسال للمورد", enabled = !busy && po.number.isNotBlank(), color = OkGreen, modifier = Modifier.fillMaxWidth(),
                        onClick = { save(po.copy(status = "sent", sentAt = PurchaseOrder.nowIso())) },
                    )
                    if (po.number.isBlank()) Text("اعمل الـ PDF الأول، وبعدها اضغط «تم الإرسال».", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    BigTextButton("تعديل المسودة", onClick = onEdit, filled = false, enabled = !busy, modifier = Modifier.fillMaxWidth())
                }
                if (po.status == "sent" || po.status == "partial") {
                    BigTextButton("تأكيد الاستلام", onClick = onReceive, color = OkGreen, enabled = !busy, modifier = Modifier.fillMaxWidth())
                    BigTextButton(
                        "إعادة إرسال", filled = false, enabled = !busy, modifier = Modifier.fillMaxWidth(),
                        onClick = { confirmSend = true },
                    )
                    Text(
                        "هيتبعت على: " + po.supplierPhone.ifBlank { "مفيش رقم متسجل — هتكتبه قبل الإرسال" },
                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (busy) Text("بيحفظ على درايف…", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** سطر قيد التعديل: نصوص الكمية والسعر زي ما المدير كاتبها. */
private data class EditLine(val line: PoLine, val qty: String, val price: String)

@Composable
private fun PoEditor(state: AppState, sum: CasherkSummary?, existing: PurchaseOrder?, onDone: (String?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val suppliers = sum?.suppliers ?: emptyList()
    var supplier by remember { mutableStateOf<CSupplier?>(existing?.takeIf { it.supplierId.isNotBlank() }?.let { e -> suppliers.firstOrNull { it.id == e.supplierId } ?: CSupplier(e.supplierId, e.supplierName, e.supplierPhone) }) }
    var lines by remember { mutableStateOf<List<EditLine>>(existing?.lines?.map { EditLine(it, fmtQty(it.orderedQty), fmtEgp(it.expectedPackBuyPrice).replace(",", "")) } ?: emptyList()) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var adding by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    fun build(): PurchaseOrder? {
        val sup = supplier ?: return null
        val built = lines.map { el ->
            el.line.copy(orderedQty = parseNum(el.qty) ?: 0.0, expectedPackBuyPrice = parseNum(el.price) ?: 0.0)
        }.filter { it.orderedQty > 0 }
        if (built.isEmpty()) return null
        return if (existing == null) PurchaseOrder.new(sup, built, note.trim())
        else existing.copy(supplierId = sup.id, supplierName = sup.name, supplierPhone = sup.phone, lines = built, note = note.trim())
    }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BigTextButton("رجوع", onClick = { onDone(existing?.id) }, filled = false)
                Spacer(Modifier.width(10.dp))
                Text(if (existing == null) "طلب توريد جديد" else "تعديل المسودة", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        item { Text("المورد", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(suppliers) { s ->
            val sel = supplier?.id == s.id
            CCard(Modifier.clickable { supplier = s }.border(if (sel) 2.dp else 0.dp, if (sel) BrandOrange else Color.Transparent, RoundedCornerShape(16.dp))) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        if (s.phone.isNotBlank()) Text(s.phone, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (sel) Text("✓", fontSize = 24.sp, color = BrandOrange, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        item {
            val total = lines.sumOf { (parseNum(it.qty) ?: 0.0) * (parseNum(it.price) ?: 0.0) }
            CCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("الأصناف في الطلب: ${lines.size}", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("إجمالي متوقع", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${fmtEgp(total)} ج", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = BrandOrange)
                }
            }
        }
        items(lines) { el ->
            CCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(el.line.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { lines = lines.filter { it.line.lineId != el.line.lineId } }) { Text("مسح", color = DangerRed, fontSize = 16.sp) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = el.qty, singleLine = true, label = { Text("الكمية") },
                        onValueChange = { v -> lines = lines.map { if (it.line.lineId == el.line.lineId) it.copy(qty = v) else it } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = el.price, singleLine = true, label = { Text("سعر العلبة المتوقع") },
                        onValueChange = { v -> lines = lines.map { if (it.line.lineId == el.line.lineId) it.copy(price = v) else it } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (el.line.perPack > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubChip("علبة", selected = el.line.unit == "pack") {
                            lines = lines.map { if (it.line.lineId == el.line.lineId) it.copy(line = it.line.copy(unit = "pack")) else it }
                        }
                        SubChip("قطعة", selected = el.line.unit == "piece") {
                            lines = lines.map { if (it.line.lineId == el.line.lineId) it.copy(line = it.line.copy(unit = "piece")) else it }
                        }
                    }
                }
            }
        }
        item { BigTextButton(if (lines.isEmpty()) "+ إضافة أصناف" else "+ إضافة أصناف تانية", onClick = { adding = true }, filled = false, modifier = Modifier.fillMaxWidth(), enabled = sum != null) }
        item {
            OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("ملاحظات (اختياري)") }, modifier = Modifier.fillMaxWidth())
        }
        err?.let { item { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 16.sp, fontWeight = FontWeight.Bold) } }
        item {
            BigTextButton(
                if (busy) "بيحفظ…" else "حفظ المسودة", enabled = !busy, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val po = build()
                    if (po == null) {
                        err = "اختار المورد وضيف صنف واحد على الأقل بكمية أكبر من صفر"
                    } else scope.launch {
                        busy = true
                        err = state.savePurchaseOrder(po)
                        busy = false
                        if (err == null) onDone(po.id)
                    }
                },
            )
        }
    }
    if (adding && sum != null) {
        ItemPicker(
            items = sum.stock,
            addedIds = lines.mapNotNull { it.line.itemId }.toSet(),
            addedCount = lines.size,
            onPick = { it ->
                val existingIdx = lines.indexOfFirst { l -> l.line.itemId != null && l.line.itemId == it.id }
                if (existingIdx >= 0) {
                    // الصنف موجود: نزوّد كميته واحد بدل ما نكرره
                    lines = lines.mapIndexed { i, l -> if (i == existingIdx) l.copy(qty = fmtQty((parseNum(l.qty) ?: 0.0) + 1)) else l }
                } else {
                    if (it.isMeasured && !it.scaleExplicit) {
                        android.widget.Toast.makeText(context, Units.NEEDS_UPDATE, android.widget.Toast.LENGTH_LONG).show()
                        return@ItemPicker
                    }
                    val unit = if (it.isMeasured) "scale" else if (it.perPack > 1) "pack" else "piece"
                    val price = it.packBuyPrice
                    val line = PoLine(java.util.UUID.randomUUID().toString(), it.id.ifBlank { null }, it.name, it.barcode, unit, 1.0, price, if (it.isMeasured) 1 else it.perPack, unitWord = it.unitWord, scale = it.scale)
                    lines = lines + EditLine(line, "1", if (price > 0) fmtEgp(price).replace(",", "") else "")
                }
            },
            onClose = { adding = false },
        )
    }
}

@Composable
private fun ItemPicker(items: List<CItem>, addedIds: Set<String>, addedCount: Int, onPick: (CItem) -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val shown = items.filter { q.isBlank() || it.name.contains(q.trim(), true) || it.barcode.contains(q.trim()) }.take(60)
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("تم ($addedCount)", fontSize = 18.sp, fontWeight = FontWeight.Bold) } },
        title = { Text("اختار الأصناف (واحد ورا التاني)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = q, onValueChange = { q = it }, singleLine = true, placeholder = { Text("دور بالاسم أو الباركود") }, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(shown) { it ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceAlt)
                                .clickable { onPick(it) }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (it.id in addedIds) Text("✓ ", fontSize = 20.sp, color = OkGreen, fontWeight = FontWeight.ExtraBold)
                            Text(it.name, fontSize = 17.sp, modifier = Modifier.weight(1f))
                            Text(it.qtyText(), fontSize = 14.sp, color = if (it.lowStock) DangerRed else TextMuted)
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun PoReceive(state: AppState, po: PurchaseOrder, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    // المقترح: المتبقي من كل سطر
    var qtys by remember { mutableStateOf(po.lines.associate { it.lineId to fmtQty((it.orderedQty - it.receivedQty).coerceAtLeast(0.0)) }) }
    var prices by remember { mutableStateOf(po.lines.associate { it.lineId to (it.actualPackBuyPrice?.let { p -> fmtEgp(p).replace(",", "") } ?: "") }) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BigTextButton("رجوع", onClick = onDone, filled = false)
                Spacer(Modifier.width(10.dp))
                Text("تأكيد الاستلام", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        item { Text("اكتب الكمية اللي وصلت دلوقتي لكل صنف (بنفس وحدة الطلب).", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(po.lines) { l ->
            CCard {
                Text(l.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("المطلوب ${fmtQty(l.orderedQty)} ${l.unitLabel} · اتستلم قبل كده ${fmtQty(l.receivedQty)}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtys[l.lineId] ?: "", singleLine = true, label = { Text("وصل دلوقتي") },
                        onValueChange = { v -> qtys = qtys + (l.lineId to v) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = prices[l.lineId] ?: "", singleLine = true, label = { Text("سعر العلبة الفعلي") },
                        onValueChange = { v -> prices = prices + (l.lineId to v) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        err?.let { item { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 16.sp, fontWeight = FontWeight.Bold) } }
        item {
            BigTextButton(
                if (busy) "بيحفظ…" else "تأكيد الاستلام", color = OkGreen, enabled = !busy, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val newLines = po.lines.map { l ->
                        val add = parseNum(qtys[l.lineId] ?: "") ?: 0.0
                        val p = parseNum(prices[l.lineId] ?: "")
                        l.copy(receivedQty = l.receivedQty + add.coerceAtLeast(0.0), actualPackBuyPrice = p ?: l.actualPackBuyPrice)
                    }
                    if (newLines.all { it.receivedQty <= it.let { x -> po.lines.first { o -> o.lineId == x.lineId }.receivedQty } }) {
                        err = "اكتب كمية واحدة على الأقل"
                        return@BigTextButton
                    }
                    val complete = newLines.all { it.receivedQty + 0.0005 >= it.orderedQty }
                    val next = po.copy(
                        lines = newLines,
                        status = if (complete) "received" else "partial",
                        receivedAt = if (complete) PurchaseOrder.nowIso() else po.receivedAt,
                    )
                    scope.launch {
                        busy = true
                        err = state.savePurchaseOrder(next)
                        busy = false
                        if (err == null) onDone()
                    }
                },
            )
        }
    }
}
