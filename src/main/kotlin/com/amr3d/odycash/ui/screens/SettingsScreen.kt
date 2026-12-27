package com.amr3d.odycash.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import com.amr3d.odycash.AppModel
import com.amr3d.odycash.google.GoogleSync
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("الإعدادات", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("محلك", fontWeight = FontWeight.Bold)
                row("عندي مخزن منفصل عن المحل", "بيظهر رصيد المخزن والنقل بينه وبين المحل، واختيار مكان الصنف في الاستلام.", d.features.warehouse) { v -> model.setFeatures(d.features.copy(warehouse = v)) }
                row("بيع الأصناف بالآجل لعملاء معروفين", "بتظهر شاشة العملاء والآجل.", d.features.credit) { v -> model.setFeatures(d.features.copy(credit = v)) }
                row("السماح بالبيع قبل دخول الرصيد", "مقفول: الفاتورة بتقف عند المتاح. مفتوح: تبيع حتى لو الرصيد ٠، والعجز بيظهر في المخزون وبيتسجّل.", d.allowSellBelowStock) { v -> model.update { it.copy(allowSellBelowStock = v) } }
            }
        }
        ShopAndPrinterCards(model)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ربط جوجل درايف (الموبايل)", fontWeight = FontWeight.Bold)
                Text("بيخلّي تطبيق الموبايل والكمبيوتر يشوفوا بعض: الأصناف اللي بتتسجل من الموبايل بتوصل هنا.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!GoogleSync.configured) {
                    Text("الربط مش متفعّل في النسخة دي (اتبنت من غير مفاتيح جوجل).", color = MaterialTheme.colorScheme.error)
                } else if (GoogleSync.linked) {
                    Text("مربوط ✓", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(if (GoogleSync.busy) "بيزامن…" else GoogleSync.lastSyncLabel(), fontSize = 14.sp)
                    if (GoogleSync.lastError.isNotBlank()) Text("آخر مزامنة فشلت: ${GoogleSync.lastError}", fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ scope.launch { GoogleSync.syncNow(model) } }, enabled = !GoogleSync.busy) { Text("مزامنة الآن") }
                        OutlinedButton({ GoogleSync.unlink() }) { Text("فك الربط") }
                    }
                } else {
                    if (GoogleSync.status.isNotBlank()) Text(GoogleSync.status, fontSize = 14.sp)
                    Button({ scope.launch { GoogleSync.link(model) } }, enabled = !GoogleSync.busy) { Text(if (GoogleSync.busy) "مستني الموافقة…" else "ربط حساب جوجل") }
                }
            }
        }
    }
}
