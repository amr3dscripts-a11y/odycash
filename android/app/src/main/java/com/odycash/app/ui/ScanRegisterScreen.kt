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
import com.odycash.app.core.CUnits
import com.odycash.app.core.NewItemExtra
import com.odycash.app.core.NewItemRequest
import com.odycash.app.core.StocktakeDraft
import com.odycash.app.core.StocktakeDraftLine
import com.odycash.app.core.Units
import com.odycash.app.core.fmtQty
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun num(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()

/**
 * مسح وتسجيل الأصناف على مرحلتين:
 * 1) الكاميرا بتاخد الشاشة كلها لحد ما يتقرا باركود (مع صوت).
 * 2) الكاميرا بتختفي ويظهر نموذج قصير، والمؤشر ينزل على أول خانة، فلوحة المفاتيح ما تغطيش حاجة.
 *    - باركود موجود: اسمه ورصيده + العدد بس (بيتحط في مسودة الجرد) + تخطي.
 *    - باركود جديد: الاسم والعدد وسعر البيع وسعر الشراء، وبيتحفظ على الدرايف لحد ما Odycash على الكمبيوتر يستلمه.
 *
 * النموذج مقسّم مجموعات، وكل حقل بيظهر مرة واحدة بس:
 *   الصنف (الاسم + الباركود) · الوحدة · المخزون (الكمية + المحل/المخزن) · الأسعار (بيع/شراء) ·
 *   العلبة (بتتفتح بس لو «له علبة/كرتونة» مفعّل) · كود الميزان (للوزن/القياس بس).
 *
 * الوحدات: بنعرض بس الوحدات اللي المحل مفعّلها، وبتيجي من كتلة `units` في ملخص كاشيرك (cap `units.v1`).
 * الكمية بتتكتب بالوحدة الكبيرة (2.5 كيلو) وبتتبعت لكاشيرك بالوحدة الأساسية (2500 جرام) عن طريق [Units.toBase].
 * لو الكاشيرك المتوصل قديم ومش بيبعت الوحدات، بنقول «حدّث كاشيرك» ونسجّل بالقطعة بس — من غير تخمين.
 */
@Composable
fun ScanRegisterScreen(state: AppState, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stock = state.casherk?.stock ?: emptyList()
    val summary = state.casherk
    val units = summary?.units
    val unitsReady = summary?.unitsReady == true
    val unitsKnown = summary?.unitsKnown == true
    val unitChoices = summary?.registerUnits ?: listOf(CUnits.PIECE)
    val warehouseAvailable = summary?.warehouseAvailable == true

    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    var sell by remember { mutableStateOf("") }
    var buy by remember { mutableStateOf("") }
    var place by remember { mutableStateOf("shop") }
    // الوحدة المختارة: أول وحدة مفعّلة من كاشيرك، وبتترجع لأول واحدة لو قايمة الوحدات اتغيرت من الكمبيوتر
    var unitKey by remember(unitChoices.joinToString(",")) { mutableStateOf(unitChoices.firstOrNull() ?: CUnits.PIECE) }
    var packed by remember { mutableStateOf(false) }
    var boxQ by remember { mutableStateOf("") }
    var boxSell by remember { mutableStateOf("") }
    var boxBuy by remember { mutableStateOf("") }
    var inBoxes by remember { mutableStateOf(false) }
    var plu by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(0) }
    val found = remember(code, stock) { if (code.isBlank()) null else stock.firstOrNull { it.barcode == code } }
    // صنف اتبعت من الموبايل قبل كده (الكمبيوتر لسه ما ردّش عليه): ما نبعتوش تاني.
    val sentBefore = remember(code, state.newItems) { if (code.isBlank()) null else state.newItems.firstOrNull { it.barcode == code } }
    val focus = remember { FocusRequester() }

    val measured = unitsReady && Units.isMeasured(unitKey)
    val unitScale = if (measured) (units?.scaleOf(unitKey) ?: Units.defaultScale(unitKey)) else 1
    val unitLabel = if (unitsReady) (units?.label(unitKey) ?: Units.display(unitKey)) else "قطعة"
    val baseLabel = if (measured) (units?.baseLabel(unitKey) ?: Units.baseWord(unitKey)) else "قطعة"
    val qtyNum = num(qty)
    val baseQty = qtyNum?.let { Units.toBase(it, unitScale) }
    val boxed = packed && !measured

    fun reset() {
        code = ""; name = ""; qty = ""; sell = ""; buy = ""; place = "shop"
        unitKey = unitChoices.firstOrNull() ?: CUnits.PIECE
        packed = false; boxQ = ""; boxSell = ""; boxBuy = ""; inBoxes = false; plu = ""; msg = null
    }

    LaunchedEffect(code) {
        if (code.isNotBlank()) { delay(200); runCatching { focus.requestFocus() } }
    }

    fun saveNew() {
        if (busy) return
        if (name.isBlank()) { Toast.makeText(context, "اكتب اسم الصنف الأول", Toast.LENGTH_LONG).show(); return }
        val bq = boxQ.trim().toIntOrNull()
        if (boxed && (bq == null || bq < 2)) { Toast.makeText(context, "اكتب عدد القطع في العلبة (٢ أو أكتر)", Toast.LENGTH_LONG).show(); return }
        if (measured && plu.isNotBlank() && (plu.trim().length != 5 || !plu.trim().all { it.isDigit() })) { Toast.makeText(context, "كود الميزان لازم يكون ٥ أرقام", Toast.LENGTH_LONG).show(); return }
        // الكمية بالوحدة الأساسية: جرام للكيلو، مللي لللتر، سم للمتر، وقطعة كاملة للقطعة
        val base: Double? = if (qtyNum == null) null else {
            val b = Units.toBase(qtyNum, unitScale)
            if (b == null) {
                val why = if (measured) "الكمية أصغر من $baseLabel — اكتب رقم صحيح بال$baseLabel" else "الكمية لازم تكون رقم صحيح بالقطعة"
                Toast.makeText(context, why, Toast.LENGTH_LONG).show()
                return
            }
            b.toDouble()
        }
        // العلبة: لو الكمية بالعلب، القطع = العلب × عدد القطع في العلبة (القطعة مقياسها 1)
        val pieces = if (boxed && inBoxes && base != null && bq != null) base * bq else base
        val extra = NewItemExtra(
            unitWord = if (measured) Units.display(unitKey) else null,
            scale = if (measured) unitScale else null,
            boxQty = if (boxed) bq else null,
            boxSell = if (boxed) num(boxSell) else null,
            boxBuy = if (boxed) num(boxBuy) else null,
            plu = if (measured) plu.trim().ifBlank { null } else null,
        )
        scope.launch {
            busy = true
            val err = state.submitNewItem(name.trim(), code, pieces, num(sell), num(buy), if (warehouseAvailable) place else null, extra)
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
                        sentBefore.qtyText()?.let { Text("العدد: $it", fontSize = 16.sp) }
                        Text(code, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    BigTextButton("تخطي", onClick = { reset() }, modifier = Modifier.fillMaxWidth())
                } else {
                    // ---------- ١) الصنف ----------
                    SectionTitle("الصنف")
                    OutlinedTextField(
                        value = name, onValueChange = { name = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        label = { Text("اسم الصنف") },
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                    OutlinedTextField(
                        value = code, onValueChange = {}, singleLine = true, enabled = false,
                        label = { Text("الباركود") },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // ---------- ٢) الوحدة ----------
                    if (!unitsKnown) {
                        // الكمبيوتر مش بيبعت كتلة الوحدات (نسخة قديمة): منخمّنش، ونسجّل بالقطعة ونقول للمستخدم يحدّث
                        CCard {
                            Text("حدّث كاشيرك", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            Text(
                                "نسخة الكاشيرك المتوصلة مش بتبعت وحدات المحل، فالتسجيل هنا بالقطعة بس. " +
                                    "حدّث كاشيرك على الكمبيوتر واعمل مزامنة عشان تظهر وحدات الكيلو واللتر والمتر.",
                                fontSize = 14.sp,
                            )
                        }
                    } else if (unitChoices.size > 1) {
                        SectionTitle("الوحدة")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            unitChoices.forEach { k ->
                                BigTextButton(
                                    units?.label(k) ?: Units.display(k),
                                    onClick = { unitKey = k; if (Units.isMeasured(k)) { packed = false; inBoxes = false } },
                                    filled = unitKey == k,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    } else {
                        Text(
                            "المحل مفعّل «قطعة» بس. الوحدات بتتظبط من الكمبيوتر، والموبايل بيعرض اللي مفعّل هناك.",
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // ---------- ٣) المخزون: الكمية + مكانها ----------
                    SectionTitle("المخزون")
                    OutlinedTextField(
                        value = qty, onValueChange = { qty = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (measured) KeyboardType.Decimal else KeyboardType.Number,
                            imeAction = ImeAction.Next,
                        ),
                        label = { Text(if (measured) "الكمية بال$unitLabel" else if (boxed && inBoxes) "عدد العلب" else "العدد بالقطع") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (warehouseAvailable) {
                        Text("الكمية دي رايحة فين؟", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BigTextButton("المحل", onClick = { place = "shop" }, filled = place == "shop", modifier = Modifier.weight(1f))
                            BigTextButton("المخزن", onClick = { place = "warehouse" }, filled = place == "warehouse", modifier = Modifier.weight(1f))
                        }
                    }

                    // ---------- ٤) الأسعار ----------
                    SectionTitle("الأسعار")
                    OutlinedTextField(
                        value = sell, onValueChange = { sell = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        label = { Text(if (measured) "سعر البيع لل$unitLabel" else "سعر البيع للقطعة") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = buy, onValueChange = { buy = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onDone = { saveNew() }),
                        label = { Text(if (measured) "سعر الشراء لل$unitLabel" else "سعر الشراء للقطعة") },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // ---------- ٥) العلبة/الكرتونة: اختياري، وبيتفتح بس ----------
                    if (!measured) {
                        SectionTitle("العلبة / الكرتونة (اختياري)")
                        BigTextButton(
                            if (packed) "له علبة / كرتونة ✓" else "له علبة / كرتونة؟",
                            onClick = { packed = !packed; if (!packed) inBoxes = false },
                            filled = packed,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (packed) {
                            OutlinedTextField(
                                value = boxQ, onValueChange = { boxQ = it }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                label = { Text("عدد القطع في العلبة") }, modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = boxSell, onValueChange = { boxSell = it }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                label = { Text("سعر بيع العلبة") }, modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = boxBuy, onValueChange = { boxBuy = it }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                label = { Text("سعر شراء العلبة") }, modifier = Modifier.fillMaxWidth(),
                            )
                            Text("العدد فوق مكتوب إزاي؟", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BigTextButton("بالقطع", onClick = { inBoxes = false }, filled = !inBoxes, modifier = Modifier.weight(1f))
                                BigTextButton("بالعلب", onClick = { inBoxes = true }, filled = inBoxes, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    // ---------- ٦) كود الميزان: للوزن/القياس بس ----------
                    if (measured) {
                        SectionTitle("كود الميزان")
                        OutlinedTextField(
                            value = plu, onValueChange = { plu = it }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { saveNew() }),
                            label = { Text("كود الميزان (٥ أرقام)") },
                            supportingText = { Text("اختياري — للأصناف اللي بتتباع بباركود الميزان", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // الوحدة الكبيرة للعرض، والرقم اللي هيتبعت لكاشيرك بالوحدة الأساسية
                    if (qtyNum != null) {
                        val boxes = boxQ.trim().toIntOrNull()
                        val pieces = if (boxed && inBoxes && baseQty != null && boxes != null) baseQty * boxes else baseQty
                        if (pieces != null) {
                            Text(
                                "هتتبعت لكاشيرك: ${fmtQty(pieces.toDouble())} $baseLabel" +
                                    (if (measured) " (= ${fmtQty(qtyNum)} $unitLabel)" else ""),
                                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else if (measured) {
                            Text("أصغر من $baseLabel — اكتب رقم صحيح بال$baseLabel", fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
                        } else {
                            Text("القطعة بتتبعت رقم صحيح", fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BigTextButton("تخطي", onClick = { reset() }, filled = false, modifier = Modifier.weight(1f))
                        BigTextButton(if (busy) "بيحفظ…" else "حفظ", onClick = { saveNew() }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** عنوان مجموعة في النموذج: سطر واحد واضح يفصل الأقسام عن بعض. */
@Composable
private fun SectionTitle(t: String) {
    Text(t, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BrandOrange, modifier = Modifier.padding(top = 4.dp))
}
