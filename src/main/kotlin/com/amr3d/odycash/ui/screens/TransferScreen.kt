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
import com.amr3d.odycash.model.Inv
import com.amr3d.odycash.model.StockItem

/** نقل بين المخزن والمحل (بيظهر لو المخزن مفعّل). */
@Composable
fun TransferScreen(model: AppModel) {
    var sel by remember { mutableStateOf<StockItem?>(null) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("نقل بين المخزن والمحل", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Card(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            if (model.data.items.isEmpty()) Text("مفيش أصناف لسه.", Modifier.padding(16.dp))
            LazyColumn(Modifier.padding(12.dp)) {
                items(model.data.items, key = { it.id }) { i ->
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(i.name, Modifier.weight(2f), fontWeight = FontWeight.Bold)
                        Text("المحل: " + Inv.fmtShop(i, i.qtyMilli), Modifier.weight(2f))
                        Text("المخزن: " + Inv.fmtShop(i, i.warehouseMilli), Modifier.weight(2f))
                        OutlinedButton({ sel = i }) { Text("نقل") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
    sel?.let { i ->
        var toShop by remember(i.id) { mutableStateOf(true) }
        var box by remember(i.id) { mutableStateOf(false) }
        var qty by remember(i.id) { mutableStateOf("") }
        val hasBox = i.unit == "قطعة" && i.boxQty > 1
        val c = Inv.parse(qty, 3)
        val q = if (c == null) null else c * (if (box && hasBox) i.boxQty else 1)
        val have = if (toShop) i.warehouseMilli else i.qtyMilli
        val err = when { q == null || q <= 0 -> "اكتب عدد صحيح"; i.unit == "قطعة" && c!! % 1000 != 0L -> "اكتب عدد صحيح"; q > have -> "المتاح للنقل ${Inv.fmtShop(i, have)} بس"; else -> "" }
        AlertDialog({ sel = null }, title = { Text("نقل ${i.name}") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(toShop, { toShop = true }, { Text("من المخزن للمحل") }); FilterChip(!toShop, { toShop = false }, { Text("من المحل للمخزن") }) }
            if (hasBox) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(!box, { box = false }, { Text("قطعة") }); FilterChip(box, { box = true }, { Text("علبة") }) }
            OutlinedTextField(qty, { qty = it }, label = { Text("العدد") }, singleLine = true)
            if (err.isNotEmpty() && qty.isNotBlank()) Text(err, color = MaterialTheme.colorScheme.error) } },
            confirmButton = { Button({ if (err.isEmpty() && q != null) { model.transfer(i.id, q, toShop); sel = null } }) { Text("انقل") } },
            dismissButton = { TextButton({ sel = null }) { Text("إلغاء") } })
    }
}
