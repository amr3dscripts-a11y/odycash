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

val methodLabels = mapOf("CASH" to "كاش", "VODAFONE_CASH" to "فودافون كاش", "INSTAPAY" to "إنستاباي", "VISA" to "فيزا", "CREDIT" to "آجل", "OTHER" to "غير كاش")
fun fmtTime(ms: Long): String = java.text.SimpleDateFormat("yyyy/MM/dd HH:mm").format(java.util.Date(ms))
fun fmtDay(ms: Long): String = java.text.SimpleDateFormat("yyyy/MM/dd").format(java.util.Date(ms))
/** مبلغ بالقروش من نص المستخدم (بيقبل فاصلة)، أو null لو مش رقم. */
fun parseMoney(s: String): Long? = Inv.parse(s.trim().replace(',', '.'), 2)

@Composable
fun ScreenBox(title: String, actions: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            actions()
        }
        content()
    }
}

@Composable
fun CardBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, warn: Boolean = false) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun NotAllowed() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("الصفحة دي مش متاحة لحسابك. اطلب من المدير يديك الصلاحية.") }
}

@Composable
fun ErrorLine(model: AppModel) { model.error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) } }

/** فتح وردية: الرصيد الافتتاحي للدرج. بيتقفل لوحده لما الوردية تتفتح (الشاشة اللي حواليه بتتغير). onDismiss للإلغاء بس. */
@Composable
fun OpenShiftDialog(model: AppModel, onDismiss: () -> Unit) {
    var t by remember { mutableStateOf(model.data.shifts.lastOrNull { it.closedAt > 0 }?.let { Inv.text(it.countedCash, 2) } ?: "0") }
    val v = parseMoney(t)
    AlertDialog(onDismiss, title = { Text("فتح وردية") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("الموظف: ${model.me.name}")
            OutlinedTextField(t, { t = it }, label = { Text("الفلوس اللي في الدرج دلوقتي") }, singleLine = true)
            if (v == null || v < 0) Text("اكتب مبلغ صحيح", color = MaterialTheme.colorScheme.error)
            ErrorLine(model)
        }
    }, confirmButton = { Button({ if (v != null && v >= 0) model.openShift(v) }) { Text("فتح الوردية") } },
        dismissButton = { TextButton(onDismiss) { Text("إلغاء") } })
}

/** قفل الوردية: الكاشير بيعدّ الدرج ويكتب الرقم، والبرنامج بيقارنه بالمتوقع. */
@Composable
fun CloseShiftDialog(model: AppModel, onDismiss: () -> Unit) {
    var t by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<Shift?>(null) }
    val v = parseMoney(t)
    val r = result
    if (r != null) {
        val diff = r.countedCash - r.expectedCash
        AlertDialog(onDismiss, title = { Text("اتقفلت الوردية") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("المتوقع في الدرج: ${Money.fmt(r.expectedCash)}"); Text("اللي اتعدّ: ${Money.fmt(r.countedCash)}")
                Text(if (diff == 0L) "الدرج مظبوط" else if (diff > 0) "زيادة ${Money.fmt(diff)}" else "عجز ${Money.fmt(-diff)}",
                    fontWeight = FontWeight.Bold, color = if (diff == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            }
        }, confirmButton = { Button(onDismiss) { Text("تمام") } })
        return
    }
    AlertDialog(onDismiss, title = { Text("قفل الوردية") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("عدّ الفلوس اللي في الدرج واكتب الرقم:")
            OutlinedTextField(t, { t = it }, label = { Text("اللي في الدرج فعلًا") }, singleLine = true)
            OutlinedTextField(note, { note = it }, label = { Text("ملاحظة (اختياري)") }, singleLine = true)
            ErrorLine(model)
        }
    }, confirmButton = { Button({ if (v != null && v >= 0) result = model.closeShift(v, note) }, enabled = v != null && v >= 0) { Text("قفل") } },
        dismissButton = { TextButton(onDismiss) { Text("إلغاء") } })
}

/** بحث عن صنف بالاسم أو الباركود، وبيرجّع اللي يتختار. */
@Composable
fun ItemSearch(model: AppModel, label: String = "دوّر على صنف (اسم أو باركود)", onPick: (StockItem) -> Unit) {
    var q by remember { mutableStateOf("") }
    val res = if (q.isBlank()) emptyList() else model.data.items.filter { it.name.contains(q.trim()) || it.barcode == q.trim() }.take(6)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(q, { q = it }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        res.forEach { i -> OutlinedButton({ onPick(i); q = "" }, Modifier.fillMaxWidth()) { Text("${i.name} · ${Inv.fmtShop(i, i.qtyMilli)}") } }
    }
}
/** كمية من نص المستخدم (بالقطعة أو الكيلو...) لألف الوحدة. */
fun parseQty(s: String): Long? = Inv.parse(s.trim().replace(',', '.'), 3)
