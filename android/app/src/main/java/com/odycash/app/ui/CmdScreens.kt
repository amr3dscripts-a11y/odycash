package com.odycash.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.odycash.app.core.CItem
import com.odycash.app.core.CasherkHeartbeat
import com.odycash.app.core.CmdLog
import com.odycash.app.core.CmdLogEntry
import com.odycash.app.core.Units

/** حالة كاشيرك على الكمبيوتر: نقطة خضرا «شغّال دلوقتي» أو رمادي «آخر ظهور ...». */
@Composable
fun WindowsStatusChip(hb: CasherkHeartbeat?, nowMs: Long, modifier: Modifier = Modifier) {
    val online = hb?.isFresh(nowMs) == true
    val text = if (hb == null) "كمبيوتر Odycash: لسه ما ظهرش" else "كمبيوتر Odycash: " + hb.statusText(nowMs)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(if (online) OkGreen else TextMuted))
        Spacer(Modifier.width(8.dp))
        Text(
            text, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (online) OkGreen else TextMuted,
            maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

/**
 * شاشة الأوامر: حالة الكمبيوتر، ربط الموبايل بكود من كاشيرك، تغيير سعر صنف، صنف جديد، وسجل الأوامر وحالتها.
 * ما بتعرفش AppState (عشان تتصوّر وتتجرّب لوحدها): كل حاجة بتيجي بباراميترات وكولباك.
 */
@Composable
fun CmdsContent(
    hb: CasherkHeartbeat?,
    nowMs: Long,
    paired: Boolean,
    pairError: String?,
    blockReason: String?,
    log: List<CmdLogEntry>,
    items: List<CItem>,
    onPair: (String) -> String?,
    onUnpair: () -> Unit,
    onSendPrice: (CItem, Double, Double?, (String?) -> Unit) -> Unit,
    onSendItem: (name: String, barcode: String, sell: Double, buy: Double?, unitWord: String, qtyBase: Long?, (String?) -> Unit) -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BigTextButton("رجوع", onClick = onBack, filled = false)
        CCard {
            Text("أوامر Odycash", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            Text("من هنا تبعت لـ Odycash على الكمبيوتر تغيير سعر أو صنف جديد. Odycash هو اللي بينفّذ ويرد عليك.", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            WindowsStatusChip(hb, nowMs)
        }
        PairCard(paired, pairError, onPair, onUnpair)
        if (blockReason != null) {
            CCard { Text("الأوامر مش متاحة دلوقتي", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = WarnAmber); Text(blockReason, fontSize = 15.sp) }
        }
        PriceForm(items, enabled = blockReason == null, onSend = onSendPrice)
        ItemForm(enabled = blockReason == null, onSend = onSendItem)
        CmdLogList(log)
    }
}

@Composable
private fun PairCard(paired: Boolean, error: String?, onPair: (String) -> String?, onUnpair: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var confirmUnpair by remember { mutableStateOf(false) }
    CCard {
        Text("ربط الموبايل بـ Odycash", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        if (paired) {
            Text("✓ الموبايل مربوط. الأوامر بتتبعت موقّعة بمفتاح سري محفوظ على الموبايل ده بس.", fontSize = 15.sp, color = OkGreen, fontWeight = FontWeight.Bold)
            if (!confirmUnpair) BigTextButton("فك الربط", onClick = { confirmUnpair = true }, filled = false, color = DangerRed, modifier = Modifier.fillMaxWidth())
            else {
                Text("لو فكيت الربط مش هتقدر تبعت أوامر لحد ما تربط تاني بكود جديد.", fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigTextButton("تأكيد فك الربط", onClick = { confirmUnpair = false; onUnpair() }, color = DangerRed, modifier = Modifier.weight(1f))
                    BigTextButton("إلغاء", onClick = { confirmUnpair = false }, filled = false, modifier = Modifier.weight(1f))
                }
            }
        } else {
            Text("في Odycash على الكمبيوتر افتح كارت الربط واكتب هنا الكود اللي بيظهر (صالح 10 دقايق).", fontSize = 15.sp)
            OutlinedTextField(
                value = code, onValueChange = { code = it; err = null }, singleLine = false, modifier = Modifier.fillMaxWidth(),
                label = { Text("كود الربط") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            )
            (err ?: error)?.let { Text(it, fontSize = 15.sp, color = DangerRed, fontWeight = FontWeight.Bold) }
            BigTextButton("اربط", onClick = { err = onPair(code); if (err == null) code = "" }, enabled = code.isNotBlank(), modifier = Modifier.fillMaxWidth())
            if (code.isBlank()) Text("اكتب الكود الأول عشان الزرار يشتغل.", fontSize = 13.sp, color = TextMuted)
        }
    }
}

@Composable
private fun PriceForm(items: List<CItem>, enabled: Boolean, onSend: (CItem, Double, Double?, (String?) -> Unit) -> Unit) {
    var q by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<CItem?>(null) }
    var sell by remember { mutableStateOf("") }
    var buy by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val matches = remember(q, items) {
        if (q.isBlank()) emptyList() else items.filter { it.name.contains(q.trim(), true) || (it.barcode.isNotBlank() && it.barcode.contains(q.trim())) }.take(5)
    }
    val sellV = parseNum(sell)
    val buyV = parseNum(buy)
    val valid = picked != null && sellV != null && sellV > 0 && (buy.isBlank() || (buyV != null && buyV >= 0))
    CCard {
        Text("تغيير سعر صنف", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        val p = picked
        if (p == null) {
            OutlinedTextField(value = q, onValueChange = { q = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("ابحث بالاسم أو الباركود") })
            for (m in matches) {
                Row(Modifier.fillMaxWidth().clickable { picked = m; sell = fmtMoneyField(m.sellPrice) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(m.name, Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(fmtMoneyField(m.sellPrice) + " ج", fontSize = 15.sp, color = TextMuted)
                }
            }
        } else {
            Text(p.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("السعر الحالي: " + fmtMoneyField(p.sellPrice) + " ج", fontSize = 14.sp, color = TextMuted)
            OutlinedTextField(value = sell, onValueChange = { sell = it; confirm = false }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("سعر البيع الجديد") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(value = buy, onValueChange = { buy = it; confirm = false }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("سعر الشراء (اختياري)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            msg?.let { Text(it, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (it.startsWith("✓")) OkGreen else DangerRed) }
            if (!confirm) {
                BigTextButton("راجع وابعت", onClick = { confirm = true }, enabled = enabled && valid, modifier = Modifier.fillMaxWidth())
                if (!enabled) Text("مش متاح دلوقتي، شوف السبب فوق.", fontSize = 13.sp, color = TextMuted)
                else if (!valid) Text("اكتب سعر البيع الجديد (رقم أكبر من صفر) عشان الزرار يشتغل.", fontSize = 13.sp, color = TextMuted)
            } else {
                Text("هتبعت لـ Odycash: سعر ${p.name} يبقى ${fmtMoneyField(sellV ?: 0.0)} ج.", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigTextButton(if (busy) "بيبعت…" else "تأكيد وإرسال", enabled = !busy, modifier = Modifier.weight(1f), onClick = {
                        busy = true
                        onSend(p, sellV!!, buyV) { err ->
                            busy = false; confirm = false
                            msg = err ?: "✓ اتبعت لـ Odycash. شوف حالته تحت."
                            if (err == null) { picked = null; q = ""; sell = ""; buy = "" }
                        }
                    })
                    BigTextButton("رجوع", onClick = { confirm = false }, filled = false, modifier = Modifier.weight(1f))
                }
            }
            BigTextButton("اختار صنف تاني", onClick = { picked = null; confirm = false; msg = null }, filled = false, modifier = Modifier.fillMaxWidth())
        }
    }
}

private val UNIT_CHOICES = listOf("" to "قطعة", "كيلو" to "كيلو", "لتر" to "لتر", "متر" to "متر")

@Composable
private fun ItemForm(enabled: Boolean, onSend: (String, String, Double, Double?, String, Long?, (String?) -> Unit) -> Unit) {
    var name by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var sell by remember { mutableStateOf("") }
    var buy by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val sellV = parseNum(sell)
    val buyV = parseNum(buy)
    val scale = if (unit.isBlank()) 1 else Units.defaultScale(unit)
    val qtyV = parseNum(qty)
    val qtyBase: Long? = if (qty.isBlank()) null else qtyV?.let { Units.toBase(it, scale) }
    val qtyOk = qty.isBlank() || qtyBase != null
    val valid = name.isNotBlank() && barcode.isNotBlank() && sellV != null && sellV > 0 && (buy.isBlank() || (buyV != null && buyV >= 0)) && qtyOk
    CCard {
        Text("صنف جديد", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        OutlinedTextField(value = name, onValueChange = { name = it; confirm = false }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("اسم الصنف") })
        OutlinedTextField(value = barcode, onValueChange = { barcode = it; confirm = false }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("الباركود") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        OutlinedTextField(value = sell, onValueChange = { sell = it; confirm = false }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("سعر البيع") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        OutlinedTextField(value = buy, onValueChange = { buy = it; confirm = false }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("سعر الشراء (اختياري)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        Text("بيتباع بـ:", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((w, label) in UNIT_CHOICES) SubChip(label, selected = unit == w) { unit = w; confirm = false }
        }
        OutlinedTextField(
            value = qty, onValueChange = { qty = it; confirm = false }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text("الرصيد الافتتاحي (اختياري، بـ" + (if (unit.isBlank()) "القطعة" else unit) + ")") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        if (!qtyOk) Text("الكمية فيها كسر أصغر من أصغر وحدة (${Units.baseWord(unit)}).", fontSize = 14.sp, color = DangerRed, fontWeight = FontWeight.Bold)
        Text("Odycash هو اللي بيحدد مقياس الوحدة. الرصيد الافتتاحي بيتسجل مرة واحدة عند الإنشاء.", fontSize = 13.sp, color = TextMuted)
        msg?.let { Text(it, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (it.startsWith("✓")) OkGreen else DangerRed) }
        if (!confirm) {
            BigTextButton("راجع وابعت", onClick = { confirm = true }, enabled = enabled && valid, modifier = Modifier.fillMaxWidth())
            if (!enabled) Text("مش متاح دلوقتي، شوف السبب فوق.", fontSize = 13.sp, color = TextMuted)
            else if (!valid) Text("اكتب الاسم والباركود وسعر البيع عشان الزرار يشتغل.", fontSize = 13.sp, color = TextMuted)
        } else {
            Text("هتبعت صنف جديد لـ Odycash: $name بسعر ${fmtMoneyField(sellV ?: 0.0)} ج.", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigTextButton(if (busy) "بيبعت…" else "تأكيد وإرسال", enabled = !busy, modifier = Modifier.weight(1f), onClick = {
                    busy = true
                    onSend(name.trim(), barcode.trim(), sellV!!, buyV, unit, qtyBase) { err ->
                        busy = false; confirm = false
                        msg = err ?: "✓ اتبعت لـ Odycash. شوف حالته تحت."
                        if (err == null) { name = ""; barcode = ""; sell = ""; buy = ""; qty = ""; unit = "" }
                    }
                })
                BigTextButton("رجوع", onClick = { confirm = false }, filled = false, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CmdLogList(log: List<CmdLogEntry>) {
    CCard {
        Text("الأوامر المبعوتة", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        if (log.isEmpty()) Text("لسه ما بعتّش أي أمر.", fontSize = 15.sp, color = TextMuted)
        for (e in log.take(15)) {
            val color = when (e.status) { "applied" -> OkGreen; "rejected" -> DangerRed; "expired" -> TextMuted; else -> WarnAmber }
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(e.title, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Pill(e.statusLabel, color)
                }
                if (e.status == "rejected") Text(CmdLog.rejectedText(e), fontSize = 14.sp, color = DangerRed)
                if (e.status == "expired") Text("Odycash ما ردّش خلال 24 ساعة. تأكد إنه شغال وابعت الأمر تاني لو لسه محتاجه.", fontSize = 14.sp, color = TextMuted)
            }
        }
    }
}

internal fun fmtMoneyField(d: Double): String = if (d == Math.floor(d) && d < 1e9) d.toLong().toString() else String.format(java.util.Locale.US, "%.2f", d)

/** الشاشة الحقيقية: بتوصّل CmdsContent بـ AppState. */
@Composable
fun CasherkCmds(state: com.odycash.app.AppState, onBack: () -> Unit) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.runtime.LaunchedEffect(Unit) { state.loadPairing() }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000L); now = System.currentTimeMillis() } }
    CmdsContent(
        hb = state.heartbeat, nowMs = now, paired = state.paired, pairError = state.pairError,
        blockReason = state.cmdBlockReason(), log = state.cmdLog, items = state.casherk?.stock.orEmpty(),
        onPair = { state.pairWith(it) },
        onUnpair = { state.unpair() },
        onSendPrice = { item, sell, buy, done ->
            scope.launch {
                done(state.sendCommand("price.set", "تغيير سعر ${item.name} إلى ${fmtMoneyField(sell)} ج") { id, by, ts ->
                    com.odycash.app.core.CmdBuilder.priceSet(id, by, ts, item.barcode, sell, buy, id = item.id)
                })
            }
        },
        onSendItem = { name, barcode, sell, buy, unitWord, qtyBase, done ->
            scope.launch {
                done(state.sendCommand("item.upsert", "صنف جديد: $name") { id, by, ts ->
                    com.odycash.app.core.CmdBuilder.itemUpsert(id, by, ts, barcode, name, sell, buy, unitWord.ifBlank { null }, 1, qtyBase)
                })
            }
        },
        onBack = onBack,
    )
}
