package com.amr3d.odycash.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amr3d.odycash.AppModel

/** الإعدادات: كل قرار بيرجع للمحل بيتحط هنا كمفتاح. نفس أسئلة الإعداد السريع. */
@Composable
fun SettingsScreen(model: AppModel) {
    val d = model.data
    @Composable fun row(title: String, help: String, on: Boolean, change: (Boolean) -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(title, fontSize = 18.sp); Text(help, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Switch(on, change)
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("الإعدادات", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("محلك", fontWeight = FontWeight.Bold)
                row("عندي مخزن منفصل عن المحل", "بيظهر رصيد المخزن والنقل بينه وبين المحل، واختيار مكان الصنف في الاستلام.", d.features.warehouse) { v -> model.setFeatures(d.features.copy(warehouse = v)) }
                row("بيع الأصناف بالآجل لعملاء معروفين", "بتظهر شاشة العملاء والآجل.", d.features.credit) { v -> model.setFeatures(d.features.copy(credit = v)) }
                row("السماح بالبيع قبل دخول الرصيد", "مقفول: الفاتورة بتقف عند المتاح. مفتوح: تبيع حتى لو الرصيد ٠، والعجز بيظهر في المخزون وبيتسجّل.", d.allowSellBelowStock) { v -> model.update { it.copy(allowSellBelowStock = v) } }
            }
        }
    }
}
