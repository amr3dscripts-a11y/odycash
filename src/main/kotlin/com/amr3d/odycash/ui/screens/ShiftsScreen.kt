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

@Composable
fun ShiftsScreen(model: AppModel) {
    var opening by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var moveKind by remember { mutableStateOf<String?>(null) }
    val sh = model.currentShift
    if (opening) OpenShiftDialog(model) { opening = false }
    if (closing) CloseShiftDialog(model) { closing = false }
    moveKind?.let { k ->
        var amt by remember(k) { mutableStateOf("") }
        var note by remember(k) { mutableStateOf("") }
        val v = parseMoney(amt)
        AlertDialog({ moveKind = null }, title = { Text(if (k == "in") "إدخال فلوس للدرج" else "سحب فلوس من الدرج") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(amt, { amt = it }, label = { Text("المبلغ") }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("السبب") }, singleLine = true)
                if (k == "out" && v != null && v > model.drawerCash()) Text("تنبيه: المبلغ أكبر من اللي المفروض في الدرج", color = MaterialTheme.colorScheme.error)
                ErrorLine(model)
            }
        }, confirmButton = { Button({ if (v != null && v > 0 && model.addMove(k, "CASH", if (k == "in") v else -v, note.ifBlank { if (k == "in") "إدخال" else "سحب" })) moveKind = null }) { Text("تأكيد") } },
            dismissButton = { TextButton({ moveKind = null }) { Text("إلغاء") } })
    }
    ScreenBox("الدرج والورديات") {
        ErrorLine(model)
        CardBox {
            if (sh == null) {
                Text("مفيش وردية مفتوحة. افتح وردية عشان تبدأ البيع.")
                Button({ opening = true }) { Text("فتح وردية") }
            } else {
                Text("وردية مفتوحة: ${sh.employee} من ${fmtTime(sh.openedAt)}", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Stat("رصيد الافتتاح", Money.fmt(sh.openingCash))
                    Stat("المتوقع في الدرج دلوقتي", Money.fmt(model.drawerCash()))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ closing = true }) { Text("قفل الوردية") }
                    OutlinedButton({ moveKind = "in" }) { Text("إدخال فلوس للدرج") }
                    OutlinedButton({ moveKind = "out" }) { Text("سحب فلوس من الدرج") }
                }
            }
        }
        Text("آخر الورديات", fontWeight = FontWeight.Bold)
        CardBox(Modifier.weight(1f)) {
            val list = model.data.shifts.filter { it.closedAt > 0 }.reversed().take(30)
            if (list.isEmpty()) Text("لسه مفيش ورديات اتقفلت")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list) { s ->
                    val diff = s.countedCash - s.expectedCash
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${s.employee} · ${fmtTime(s.openedAt)} ← ${fmtTime(s.closedAt)}", fontWeight = FontWeight.SemiBold)
                            Text("المتوقع ${Money.fmt(s.expectedCash)} · اللي اتعدّ ${Money.fmt(s.countedCash)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(if (diff == 0L) "مظبوط" else if (diff > 0) "زيادة ${Money.fmt(diff)}" else "عجز ${Money.fmt(-diff)}",
                            color = if (diff == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
