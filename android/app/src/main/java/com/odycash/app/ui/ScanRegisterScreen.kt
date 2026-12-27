package com.odycash.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odycash.app.AppState
import com.odycash.app.core.NewItemRequest
import com.odycash.app.core.StocktakeDraft
import com.odycash.app.core.StocktakeDraftLine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun num(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()

/**
 * مسح وتسجيل الأصناف على مرحلتين:
 * 1) الكاميرا بتاخد الشاشة كلها لحد ما يتقرا باركود (مع صوت).
 * 2) الكاميرا بتختفي ويظهر نموذج قصير، والمؤشر ينزل على أول خانة، فلوحة المفاتيح ما تغطيش حاجة.
 *    - باركود موجود: اسمه ورصيده + العدد بس (بيتحط في مسودة الجرد) + تخطي.
 *    - باركود جديد: الاسم والعدد وسعر البيع وسعر الشراء، وبيتحفظ على الدرايف لحد ما Odycash على الكمبيوتر يستلمه.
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
    var place by remember { mutableStateOf("shop") }
    var unit by remember { mutableStateOf("قطعة") }
    var packed by remember { mutableStateOf(false) }
    var boxQ by remember { mutableStateOf("") }
    var boxSell by remember { mutableStateOf("") }
    var boxBuy by remember { mutableStateOf("") }
    var inBoxes by remember { mutableStateOf(false) }
    var plu by remember { mutableStateOf("") }
    val hasWarehouse = state.casherk?.caps?.contains("warehouse") == true
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(0) }
    val found = remember(code, stock) { if (code.isBlank()) null else stock.firstOrNull { it.barcode == code } }
    // صنف اتبعت من الموبايل قبل كده (الكمبيوتر لسه ما ردّش عليه): ما نبعتوش تاني.
    val sentBefore = remember(code, state.newItems) { if (code.isBlank()) null else state.newItems.firstOrNull { it.barcode == code } }
    val focus = remember { FocusRequester() }

    fun reset() { code = ""; name = ""; qty = ""; sell = ""; buy = ""; place = "shop"; unit = "قطعة"; packed = false; boxQ = ""; boxSell = ""; boxBuy = ""; inBoxes = false; plu = ""; msg = null }

    LaunchedEffect(code) {
        if (code.isNotBlank()) { delay(200); runCatching { focus.requestFocus() } }
    }

    fun saveNew() {
        if (busy) return
        if (name.isBlank()) { Toast.makeText(context, "اكتب اسم الصنف الأول", Toast.LENGTH_LONG).show(); return }
        val bq = boxQ.trim().toIntOrNull()
        if (packed && unit == "قطعة" && (bq == null || bq < 2)) { Toast.makeText(context, "اكتب عدد القطع في العلبة (٢ أو أكتر)", Toast.LENGTH_LONG).show(); return }
        if (plu.isNotBlank() && (plu.trim().length != 5 || !plu.trim().all { it.isDigit() })) { Toast.makeText(context, "كود الميزان لازم يكون ٥ أرقام", Toast.LENGTH_LONG).show(); return }
        val rawQty = num(qty)
        val pieces = if (packed && inBoxes && rawQty != null && bq != null) rawQty * bq else rawQty
        val extra = com.odycash.app.core.NewItemExtra(
            unit = if (unit == "قطعة") null else unit,
            boxQty = if (packed && unit == "قطعة") bq else null,
            boxSell = if (packed) num(boxSell) else null, boxBuy = if (packed) num(boxBuy) else null,
            plu = plu.trim().ifBlank { null },
        )
        scope.launch {
            busy = true
            val err = state.submitNewItem(name.trim(), code, pieces, num(sell), num(buy), if (hasWarehouse) place else null, extra)
            busy = false
            if (err != null) msg = err else {
                done++
                Toast.makeText(context, "اتبعت للكمبيوتر على الدرايف", Toast.LENGTH_SHORT).show()
                reset()
            }
        }
    }

    fun saveCount(itemId: String, itemName: String, itemBarcode: String, perPack: Double) {
        val q = num(qty)
        if (q == null || q < 0) { Toast.makeText(context, "اكتب العدد الأول", Toast.LENGTH_LONG).show(); return }
        val d = state.stocktakeDraft ?: StocktakeDraft(kind = "random", place = "shop", name = "جرد بالمسح", countedBy = "", lines = emptyList())
        val line = StocktakeDraftLine(itemId = itemId, name = itemName, barcode = itemBarcode, perPack = perPack, qty = q, countedAt = NewItemRequest.nowIso())
        state.saveStocktakeDraft(d.copy(lines = d.lines.filter { it.itemId != itemId } + line))
        done++
        Toast.makeText(context, "اتحفظ في مسودة الجرد", Toast.LENGTH_SHORT).show()
        reset()
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (code.isBlank()) {
            // المرحلة ١: الكاميرا بالشاشة كلها
            BarcodeScanner(
                onCode = { c -> if (!busy) { reset(); code = c } },
                onClose = onClose,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // المرحلة ٢: نموذج قصير من غير كاميرا
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BigTextButton("إنهاء", onClick = onClose, filled = false)
                    if (done > 0) Text("اتسجّل: $done", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                msg?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp, fontWeight = FontWeight.Bold) }

                if (found != null) {
                    CCard {
                        Text("موجود بالفعل", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OkGreen)
                        Text(found.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        Text("الرصيد الحالي: ${found.qtyText()}", fontSize = 16.sp)
                        Text(code, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (found.isMeasured) {
                        Text("الصنف ده بالقياس، اعدّه من شاشة الجرد.", fontSize = 15.sp)
                        BigTextButton("تخطي", onClick = { reset() }, modifier = Modifier.fillMaxWidth())
                    } else {
                        OutlinedTextField(
                            value = qty, onValueChange = { qty = it }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { saveCount(found.id, found.name, found.barcode, found.perPack.toDouble()) }),
                            label = { Text("العدد اللي عدّيته") },
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BigTextButton("تخطي", onClick = { reset() }, filled = false, modifier = Modifier.weight(1f))
                            BigTextButton("حفظ العدّ", onClick = { saveCount(found.id, found.name, found.barcode, found.perPack.toDouble()) }, modifier = Modifier.weight(1f))
                        }
                    }
                } else if (sentBefore != null) {
                    CCard {
                        Text("اتسجّل قبل كده من الموبايل", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OkGreen)
                        Text(sentBefore.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        sentBefore.qty?.let { q -> Text("العدد: ${if (q % 1.0 == 0.0) q.toLong().toString() else q.toString()}", fontSize = 16.sp) }
                        Text(code, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    BigTextButton("تخطي", onClick = { reset() }, modifier = Modifier.fillMaxWidth())
                } else {
                    Text("صنف جديد: $code", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = BrandOrange)
                    OutlinedTextField(
                        value = name, onValueChange = { name = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        label = { Text("اسم الصنف") },
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                    if (hasWarehouse) {
                        Text("الكمية دي رايحة فين؟", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BigTextButton("المحل", onClick = { place = "shop" }, filled = place == "shop", modifier = Modifier.weight(1f))
                            BigTextButton("المخزن", onClick = { place = "warehouse" }, filled = place == "warehouse", modifier = Modifier.weight(1f))
                        }
                    }
                    Text("نوع الصنف", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("قطعة", "كيلو", "لتر", "متر").forEach { u ->
                            BigTextButton(u, onClick = { unit = u; if (u != "قطعة") { packed = false; inBoxes = false } }, filled = unit == u, modifier = Modifier.weight(1f))
                        }
                    }
                    if (unit == "قطعة") {
                        BigTextButton(if (packed) "له علبة / كرتونة ✓" else "له علبة / كرتونة؟", onClick = { packed = !packed; if (!packed) inBoxes = false }, filled = packed, modifier = Modifier.fillMaxWidth())
                        if (packed) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = boxQ, onValueChange = { boxQ = it }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                    label = { Text("قطع في العلبة") }, modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = boxSell, onValueChange = { boxSell = it }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                    label = { Text("بيع العلبة") }, modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = boxBuy, onValueChange = { boxBuy = it }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                    label = { Text("شراء العلبة") }, modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BigTextButton("العدد بالقطع", onClick = { inBoxes = false }, filled = !inBoxes, modifier = Modifier.weight(1f))
                                BigTextButton("العدد بالعلب", onClick = { inBoxes = true }, filled = inBoxes, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qty, onValueChange = { qty = it }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                            label = { Text(if (unit != "قطعة") "الكمية ($unit)" else if (packed && inBoxes) "عدد العلب" else "العدد") }, modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = sell, onValueChange = { sell = it }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                            label = { Text(if (unit != "قطعة") "سعر ال$unit" else "البيع") }, modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = buy, onValueChange = { buy = it }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = if (unit != "قطعة") ImeAction.Next else ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { saveNew() }),
                            label = { Text(if (unit != "قطعة") "شراء ال$unit" else "الشراء") }, modifier = Modifier.weight(1f),
                        )
                    }
                    if (unit != "قطعة") OutlinedTextField(
                        value = plu, onValueChange = { plu = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { saveNew() }),
                        label = { Text("كود الميزان (٥ أرقام، اختياري)") }, modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BigTextButton("تخطي", onClick = { reset() }, filled = false, modifier = Modifier.weight(1f))
                        BigTextButton(if (busy) "بيحفظ…" else "حفظ", onClick = { saveNew() }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
