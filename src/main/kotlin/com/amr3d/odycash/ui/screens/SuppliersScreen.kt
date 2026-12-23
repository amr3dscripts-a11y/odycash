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
import com.amr3d.odycash.core.Money
import com.amr3d.odycash.model.Inv
import com.amr3d.odycash.model.Supplier

@Composable
fun SuppliersScreen(model: AppModel) {
    var adding by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf<Supplier?>(null) }
    val list = model.data.suppliers
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("الموردين", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Button({ adding = true }) { Text("+ مورد جديد") }
        }
        Text("إجمالي اللي عليك للموردين: ${Money.fmt(list.sumOf { it.owed })}")
        Card(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            if (list.isEmpty()) Text("لسه مفيش موردين. بيتضافوا من هنا أو من شاشة الاستلام.", Modifier.padding(16.dp))
            LazyColumn(Modifier.padding(12.dp)) {
                items(list, key = { it.id }) { s ->
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) { Text(s.name, fontWeight = FontWeight.Bold); if (s.phone.isNotBlank()) Text(s.phone, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Text(if (s.owed > 0) "عليك ${Money.fmt(s.owed)}" else "مفيش عليك", color = if (s.owed > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        if (s.owed > 0) OutlinedButton({ paying = s }) { Text("سداد") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
    if (adding) {
        var n by remember { mutableStateOf("") }; var p by remember { mutableStateOf("") }
        AlertDialog({ adding = false }, title = { Text("مورد جديد") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(n, { n = it }, label = { Text("اسم المورد") }, singleLine = true)
            OutlinedTextField(p, { p = it }, label = { Text("التليفون (اختياري)") }, singleLine = true) } },
            confirmButton = { Button({ if (n.isNotBlank()) { model.addSupplier(n, p); adding = false } }) { Text("حفظ") } },
            dismissButton = { TextButton({ adding = false }) { Text("إلغاء") } })
    }
    paying?.let { s ->
        var a by remember(s.id) { mutableStateOf(Inv.text(s.owed, 2)) }
        val v = Inv.parse(a, 2)
        var fromDrawer by remember(s.id) { mutableStateOf(false) }
        AlertDialog({ paying = null }, title = { Text("سداد لـ ${s.name}") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("عليك: ${Money.fmt(s.owed)}")
            OutlinedTextField(a, { a = it }, label = { Text("دفعت كام؟") }, singleLine = true)
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Switch(fromDrawer, { fromDrawer = it }); Text("  السداد من الدرج") }
            model.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (v == null || v <= 0 || v > s.owed) Text("اكتب مبلغ من ١ لحد ${Money.fmt(s.owed)}", color = MaterialTheme.colorScheme.error)
            else Text("هيفضل عليك ${Money.fmt(s.owed - v)}") } },
            confirmButton = { Button({ if (v != null && v > 0 && v <= s.owed) { if (model.paySupplier(s.id, v, fromDrawer)) paying = null } }) { Text("تأكيد") } },
            dismissButton = { TextButton({ paying = null }) { Text("إلغاء") } })
    }
}
