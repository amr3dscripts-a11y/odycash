package com.odycash.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odycash.app.AppState
import com.odycash.app.core.NewItemRequest
import com.odycash.app.core.StocktakeDraft
import com.odycash.app.core.StocktakeDraftLine
import kotlinx.coroutines.launch

private fun num(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()

/**
 * مسح وتسجيل الأصناف: الكاميرا فوق، وتحتها بيانات الصنف بعد كل قراءة مؤكدة (مع صوت).
 * - باركود موجود: اسمه ورصيده + خانة العدد بس (بتتحط في مسودة الجرد) + تخطي.
 * - باركود جديد: الاسم والعدد وسعر البيع وسعر الشراء، وبيتبعت لـ Odycash عن طريق جوجل درايف.
 */
@Composable
fun ScanRegisterScreen(state: AppState, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stock = state.casherk?.stock ?: emptyList()
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    var sell by remember { mutableStateOf("") }
    var buy by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(0) }
    val found = remember(code, stock) { if (code.isBlank()) null else stock.firstOrNull { it.barcode == code } }

    fun reset() { code = ""; name = ""; qty = ""; sell = ""; buy = ""; msg = null }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.fillMaxWidth().height(330.dp)) {
            BarcodeScanner(
                onCode = { c -> if (!busy) { code = c; name = ""; qty = ""; sell = ""; buy = ""; msg = null } },
                onClose = onClose,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (done > 0) Text("اتسجّل في الجلسة دي: $done", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            msg?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp, fontWeight = FontWeight.Bold) }

            if (code.isBlank()) {
                Text("وجّه الكاميرا ناحية الباركود", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            } else if (found != null) {
                CCard {
                    Text("موجود بالفعل", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OkGreen)
                    Text(found.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Text("الرصيد الحالي: ${found.qtyText()}", fontSize = 16.sp)
                    Text(code, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (found.isMeasured) {
                    Text("الصنف ده بالقياس، اعدّه من شاشة الجرد.", fontSize = 15.sp)
                } else {
                    OutlinedTextField(
                        value = qty, onValueChange = { qty = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text("العدد اللي عدّيته (اختياري)") }, modifier = Modifier.fillMaxWidth(),
                    )
                    BigTextButton("حفظ العدّ في الجرد", onClick = {
                        val q = num(qty)
                        if (q == null || q < 0) { Toast.makeText(context, "اكتب العدد الأول", Toast.LENGTH_LONG).show(); return@BigTextButton }
                        val d = state.stocktakeDraft ?: StocktakeDraft(kind = "random", place = "shop", name = "جرد بالمسح", countedBy = "", lines = emptyList())
                        val line = StocktakeDraftLine(
                            itemId = found.id, name = found.name, barcode = found.barcode,
                            perPack = found.perPack.toDouble(), qty = q, countedAt = NewItemRequest.nowIso(),
                        )
                        state.saveStocktakeDraft(d.copy(lines = d.lines.filter { it.itemId != found.id } + line))
                        done++
                        Toast.makeText(context, "اتحفظ في مسودة الجرد", Toast.LENGTH_SHORT).show()
                        reset()
                    }, modifier = Modifier.fillMaxWidth())
                }
                BigTextButton("تخطي", onClick = { reset() }, filled = false, modifier = Modifier.fillMaxWidth())
            } else {
                Text("صنف جديد: $code", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = BrandOrange)
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text("اسم الصنف") }, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = qty, onValueChange = { qty = it }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text("العدد") }, modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sell, onValueChange = { sell = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text("سعر البيع") }, modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = buy, onValueChange = { buy = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text("سعر الشراء") }, modifier = Modifier.weight(1f),
                    )
                }
                BigTextButton(if (busy) "بيبعت…" else "حفظ وإرسال", onClick = {
                    if (busy) return@BigTextButton
                    if (name.isBlank()) { Toast.makeText(context, "اكتب اسم الصنف الأول", Toast.LENGTH_LONG).show(); return@BigTextButton }
                    scope.launch {
                        busy = true
                        val err = state.submitNewItem(name, code, num(qty), num(sell), num(buy))
                        busy = false
                        if (err != null) msg = err else {
                            done++
                            Toast.makeText(context, "اتبعت لـ Odycash", Toast.LENGTH_SHORT).show()
                            reset()
                        }
                    }
                }, modifier = Modifier.fillMaxWidth())
                BigTextButton("تخطي", onClick = { reset() }, filled = false, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
