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

private val categories = listOf("إيجار", "كهرباء ومياه", "مرتبات", "نقل وتوصيل", "صيانة", "أدوات ومستلزمات", "أخرى")

@Composable
fun ExpensesScreen(model: AppModel) {
    var cat by remember { mutableStateOf(categories.first()) }
    var amt by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var fromDrawer by remember { mutableStateOf(true) }
    var todayOnly by remember { mutableStateOf(true) }
    val v = parseMoney(amt)
    val start = Ledger.startOfDay(System.currentTimeMillis())
    val list = model.data.moves.filter { it.kind == "expense" && (!todayOnly || it.at >= start) }.reversed()
    ScreenBox("المصروفات") {
        CardBox {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { categories.forEach { c -> FilterChip(cat == c, { cat = c }, { Text(c) }) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(amt, { amt = it }, label = { Text("المبلغ") }, singleLine = true, modifier = Modifier.width(160.dp))
                OutlinedTextField(note, { note = it }, label = { Text("تفاصيل (اختياري)") }, singleLine = true, modifier = Modifier.weight(1f))
                Switch(fromDrawer, { fromDrawer = it }); Text("من الدرج")
                Button({ if (v != null && model.addExpense(cat, v, note, fromDrawer)) { amt = ""; note = "" } }, enabled = v != null && v > 0) { Text("تسجيل") }
            }
            ErrorLine(model)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(todayOnly, { todayOnly = true }, { Text("النهاردة") }); FilterChip(!todayOnly, { todayOnly = false }, { Text("الكل") })
            Spacer(Modifier.weight(1f)); Text("الإجمالي: ${Money.fmt(-list.sumOf { it.amount })}", fontWeight = FontWeight.Bold)
        }
        CardBox(Modifier.weight(1f)) {
            if (list.isEmpty()) Text("مفيش مصروفات")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list) { m ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(m.note, fontWeight = FontWeight.SemiBold); Text("${fmtTime(m.at)} · ${m.who} · ${if (m.method == "CASH") "من الدرج" else "من برا الدرج"}", style = MaterialTheme.typography.bodySmall) }
                        Text(Money.fmt(-m.amount), fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
