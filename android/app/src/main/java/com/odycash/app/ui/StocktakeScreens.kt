package com.odycash.app.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odycash.app.AppState
import com.odycash.app.core.CItem
import com.odycash.app.core.Calc
import com.odycash.app.core.CasherkSummary
import com.odycash.app.core.StocktakeCount
import com.odycash.app.core.StocktakeDraft
import com.odycash.app.core.StocktakeDraftLine
import com.odycash.app.core.Units
import com.odycash.app.core.StocktakeLine
import com.odycash.app.core.fmtQty
import java.time.OffsetDateTime
import kotlinx.coroutines.launch

/**
 * الجرد: عدّ أعمى من الموبايل (اسم وباركود وعدّ فعلي بس، من غير كمية النظام).
 * الورقة بتتبعت لكاشيرك على الويندوز بحالة submitted والمدير هو اللي يراجع ويقرر التطبيق.
 * المسودة بتتحفظ على الجهاز مع كل تغيير، فلو التطبيق اتقفل يرجع يكمل من مكانه.
 */

private sealed interface StView {
    object Main : StView
    object Count : StView
    data class Detail(val id: String) : StView
}

private fun stStatusColor(s: String): Color = when (s) {
    "submitted" -> WarnAmber
    "applied" -> OkGreen
    else -> TextMuted
}

@Composable
fun StocktakeTab(state: AppState, sum: CasherkSummary?) {
    var view by remember { mutableStateOf<StView>(StView.Main) }
    // لو المسودة اتحذفت (اتبعتت من جهاز تاني مثلًا) ارجع للقائمة
    if (view is StView.Count && state.stocktakeDraft == null) view = StView.Main
    when (val v = view) {
        is StView.Main -> StList(state, sum, onNew = { view = StView.Count }, onResume = { view = StView.Count }, onOpen = { view = StView.Detail(it) })
        is StView.Count -> {
            val draft = state.stocktakeDraft
            if (draft == null) view = StView.Main else StCount(state, sum, draft, onDone = { view = StView.Main })
        }
        is StView.Detail -> {
            val count = state.stocktakes.firstOrNull { it.id == v.id }
            if (count == null) view = StView.Main else StDetail(state, sum, count, onBack = { view = StView.Main })
        }
    }
}

/** أول رسالة في الشاشة لو مفيش بيانات كاشيرك بعد. */
@Composable
private fun StList(state: AppState, sum: CasherkSummary?, onNew: () -> Unit, onResume: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    var showStart by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // الزرار شغال دايمًا: لو البيانات مش جاهزة يقول ليه بدل ما يبقى زرار ميت.
        BigTextButton("+ بدء جرد جديد", onClick = {
            when {
                sum == null -> Toast.makeText(context, "بيانات Odycash لسه ما وصلتش: افتح Odycash على الكمبيوتر وتأكد إن الربط بجوجل درايف شغال، واسحب الشاشة لتحت للتحديث", Toast.LENGTH_LONG).show()
                sum.stock.isEmpty() -> Toast.makeText(context, "مفيش أصناف متسجلة في Odycash. سجّل الأصناف من برنامج الكمبيوتر الأول", Toast.LENGTH_LONG).show()
                else -> showStart = true
            }
        }, modifier = Modifier.fillMaxWidth())
        if (sum == null) Text("محتاجين بيانات Odycash (الأصناف) الأول.", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        val draft = state.stocktakeDraft
        if (draft != null) {
            CCard(Modifier.clickable { onResume() }) {
                Text("▶ كمّل الجرد اللي واقف", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = WarnAmber)
                Text(
                    "${kindLabelOf(draft.kind)} · ${if (draft.place == "shop") "المحل" else "المخزن"} · اتعدّ ${draft.lines.count { it.qty != null }} من ${draft.lines.size} صنف",
                    fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (state.stocktakes.isEmpty()) {
            if (draft == null) EmptyLine("مفيش جرد لسه")
        } else {
            Text("أوراق الجرد المبعوتة", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.stocktakes) { c ->
                    CCard(Modifier.clickable { onOpen(c.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.name.ifBlank { c.kindLabel }, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                Text(c.number + " · " + (c.submittedAt ?: c.updatedAt).take(10), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    listOfNotNull(c.kindLabel, c.placeLabel, if (c.countedBy.isNotBlank()) "عدّه: ${c.countedBy}" else null).joinToString(" · "),
                                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Pill(c.statusLabel, stStatusColor(c.status))
                        }
                        Text("${c.lines.size} صنف", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    if (showStart && sum != null) StStartSheet(state, sum, onStarted = { showStart = false; onNew() }, onClose = { showStart = false })
}

private fun kindLabelOf(kind: String): String = when (kind) {
    "random" -> "جرد عشوائي"
    "full" -> "جرد كامل"
    "group" -> "جرد مجموعة"
    else -> kind
}

/** شاشة اختيارات بداية الجرد: النوع، العدد للعشوائي، المكان، الاسم، واسم اللي بيعد. */
@Composable
private fun StStartSheet(state: AppState, sum: CasherkSummary, onStarted: () -> Unit, onClose: () -> Unit) {
    var kind by remember { mutableStateOf("full") }
    var place by remember { mutableStateOf("wh") }
    var name by remember { mutableStateOf("") }
    var countedBy by remember { mutableStateOf("") }
    var nText by remember { mutableStateOf("10") }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("جرد جديد", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("نوع الجرد", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigTextButton("كامل", onClick = { kind = "full" }, filled = kind == "full", modifier = Modifier.weight(1f))
                    BigTextButton("مجموعة", onClick = { kind = "group" }, filled = kind == "group", modifier = Modifier.weight(1f))
                    BigTextButton("عشوائي", onClick = { kind = "random" }, filled = kind == "random", modifier = Modifier.weight(1f))
                }
                if (kind == "random") {
                    OutlinedTextField(
                        value = nText, onValueChange = { nText = it.filter { ch -> ch.isDigit() }.take(3) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text("عدد الأصناف العشوائية") }, modifier = Modifier.fillMaxWidth(),
                    )
                    Text("التطبيق هيختار الأصناف عشوائيًا ويبعد عن اللي اتجرد آخر ١٤ يوم.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("مكان الجرد", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigTextButton("المخزن", onClick = { place = "wh" }, filled = place == "wh", modifier = Modifier.weight(1f))
                    BigTextButton("المحل", onClick = { place = "shop" }, filled = place == "shop", modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("اسم الجرد (اختياري)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = countedBy, onValueChange = { countedBy = it }, singleLine = true, label = { Text("اسم اللي بيعد (اختياري)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val lines: List<StocktakeDraftLine> = when (kind) {
                    "full" -> sum.stock.sortedBy { it.name }.map { it.toDraftLine() }
                    "random" -> pickRandom(sum.stock, nText.toIntOrNull() ?: 10, recentCountedIds(state))
                    else -> emptyList()
                }
                if (kind == "random" && lines.isEmpty()) {
                    return@TextButton
                }
                state.saveStocktakeDraft(StocktakeDraft(kind = kind, place = place, name = name.trim(), countedBy = countedBy.trim(), lines = lines))
                onStarted()
            }) { Text("ابدأ العدّ", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء", fontSize = 17.sp) } },
    )
}

private fun CItem.toDraftLine(): StocktakeDraftLine =
    StocktakeDraftLine(itemId = id.ifBlank { null }, name = name, barcode = barcode, perPack = perPack.toDouble().let { if (it > 0) it else 1.0 }, qty = null, unitWord = unitWord, scale = scale, scaleExplicit = scaleExplicit)

/** اختيار عشوائي: يفضّل الأصناف اللي ما اتجردتش عشوائيًا في آخر ١٤ يوم (زي SpotCheck في كاشيرك). */
private fun pickRandom(stock: List<CItem>, n: Int, recentIds: Set<String>): List<StocktakeDraftLine> {
    val fresh = stock.filter { it.id.isBlank() || it.id !in recentIds }
    val pool = if (fresh.size >= n) fresh else stock
    return pool.shuffled().take(n.coerceAtLeast(1)).sortedBy { it.name }.map { it.toDraftLine() }
}

/** الأصناف اللي دخلت في جرد عشوائي خلال آخر ١٤ يوم. */
private fun recentCountedIds(state: AppState): Set<String> {
    val cutoff = OffsetDateTime.now().minusDays(14)
    val ids = mutableSetOf<String>()
    for (c in state.stocktakes) {
        val at = try { OffsetDateTime.parse(c.createdAt) } catch (_: Exception) { continue }
        if (at.isAfter(cutoff)) c.lines.mapNotNullTo(ids) { it.itemId }
    }
    return ids
}

/** شاشة العدّ: بحث وإضافة أصناف + تسجيل العدّ لكل سطر + إنهاء وإرسال. */
@Composable
private fun StCount(state: AppState, sum: CasherkSummary?, draft: StocktakeDraft, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var qtyFor by remember { mutableStateOf<Int?>(null) }
    var confirmSend by remember { mutableStateOf(false) }
    var confirmDrop by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }

    fun upd(f: (StocktakeDraft) -> StocktakeDraft) {
        state.saveStocktakeDraft(f(state.stocktakeDraft ?: return))
    }

    val counted = draft.lines.count { it.qty != null }
    val results = remember(query, sum, draft) {
        val q = query.trim()
        if (q.isEmpty() || sum == null) emptyList()
        else sum.stock.filter { it.name.contains(q, true) || (it.barcode.isNotBlank() && it.barcode.contains(q)) }
            .filter { s -> draft.lines.none { it.itemId != null && it.itemId == s.id } }
            .take(8)
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BigTextButton("رجوع", onClick = { confirmDrop = false; onDone() }, filled = false)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(draft.name.ifBlank { kindLabelOf(draft.kind) }, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "${kindLabelOf(draft.kind)} · ${if (draft.place == "shop") "المحل" else "المخزن"} · عدّيت $counted من ${draft.lines.size}",
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        msg?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 16.sp, fontWeight = FontWeight.Bold) }

        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            placeholder = { Text("دور بالاسم أو الباركود وأضف صنف") }, modifier = Modifier.fillMaxWidth(),
        )
        if (results.isNotEmpty()) {
            CCard {
                for (it in results) {
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            upd { d -> d.copy(lines = d.lines + it.toDraftLine()) }
                            query = ""
                        }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(it.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            if (it.barcode.isNotBlank()) Text(it.barcode, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("+ أضف", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = OkGreen)
                    }
                    HorizontalDivider()
                }
            }
        }

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(draft.lines.size) { i ->
                val l = draft.lines[i]
                CCard(Modifier.clickable { qtyFor = i }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(l.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(if (l.barcode.isNotBlank()) l.barcode else "بدون باركود", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            if (l.qty == null) "؟" else if (l.isMeasured) Units.fmtMeasure(l.qty, l.unitWord) else fmtQty(l.qty) + " قطعة",
                            fontSize = 20.sp, fontWeight = FontWeight.ExtraBold,
                            color = if (l.qty == null) WarnAmber else OkGreen,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "حذف", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DangerRed,
                            modifier = Modifier.clickable { upd { d -> d.copy(lines = d.lines.filterIndexed { j, _ -> j != i }) } }.padding(6.dp),
                        )
                    }
                }
            }
        }

        BigTextButton("✔ حفظ وتطبيق", onClick = { confirmSend = true }, color = OkGreen, modifier = Modifier.fillMaxWidth())
        BigTextButton("إلغاء الجرد", onClick = { confirmDrop = true }, filled = false, modifier = Modifier.fillMaxWidth())
        if (busy) Text("بيبعت لـ Odycash…", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    val qi = qtyFor
    if (qi != null && qi < draft.lines.size) {
        StQtyDialog(
            line = draft.lines[qi],
            onSave = { qty -> upd { d -> d.copy(lines = d.lines.mapIndexed { j, l -> if (j == qi) l.copy(qty = qty, countedAt = StocktakeCount.nowIso()) else l }) }; qtyFor = null },
            onClose = { qtyFor = null },
        )
    }

    if (confirmSend) {
        val skipped = draft.lines.size - counted
        AlertDialog(
            onDismissRequest = { confirmSend = false },
            title = { Text("حفظ الجرد وتطبيقه؟", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    "هيتحفظ $counted صنف وهيتطبّق على المخزون في Odycash على طول." +
                        (if (skipped > 0) "\n$skipped صنف لسه ما اتعدّش ومش هيتحسب." else "") +
                        "\nOdycash بيحسب الفروق ويراعي حركة البيع بعد وقت عدّ كل صنف.",
                    fontSize = 16.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmSend = false
                    scope.launch {
                        busy = true
                        val err = state.submitAndApplyStocktake(state.stocktakeDraft ?: draft)
                        busy = false
                        if (err != null) msg = err else {
                            Toast.makeText(context, "اتحفظ واتبعت للتطبيق على المخزون في Odycash.", Toast.LENGTH_LONG).show()
                            onDone()
                        }
                    }
                }) { Text("حفظ وتطبيق", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmSend = false }) { Text("رجوع", fontSize = 17.sp) } },
        )
    }

    if (confirmDrop) {
        AlertDialog(
            onDismissRequest = { confirmDrop = false },
            title = { Text("إلغاء الجرد؟", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) },
            text = { Text("المسودة المحلية هتتمسح من التليفون. مفيش حاجة اتبعتت لـ Odycash.", fontSize = 16.sp) },
            confirmButton = {
                TextButton(onClick = { confirmDrop = false; state.saveStocktakeDraft(null); onDone() }) {
                    Text("امسح المسودة", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = DangerRed)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDrop = false }) { Text("رجوع", fontSize = 17.sp) } },
        )
    }
}

/** حوار تسجيل العدّ: قطع، أو علب + قطع لو الصنف بعلب. */
@Composable
private fun StQtyDialog(line: StocktakeDraftLine, onSave: (Double) -> Unit, onClose: () -> Unit) {
    val measured = line.isMeasured
    val hasPacks = !measured && line.perPack > 1.0
    val startQty = line.qty
    var err by remember { mutableStateOf<String?>(null) }
    var packs by remember {
        mutableStateOf(
            if (hasPacks && startQty != null) (startQty / line.perPack).toInt().let { if (it > 0) it.toString() else "" } else "",
        )
    }
    var pieces by remember {
        mutableStateOf(
            when {
                startQty == null -> ""
                hasPacks -> (startQty % line.perPack).let { if (it > 0.0005) fmtQty(it) else "" }
                else -> fmtQty(startQty)
            },
        )
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(line.name, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hasPacks) {
                    OutlinedTextField(
                        value = packs, onValueChange = { packs = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text("علب كاملة (العلبة ${fmtQty(line.perPack)} قطعة)") }, modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = pieces, onValueChange = { pieces = it }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text(if (hasPacks) "قطع زيادة" else if (measured) "الكمية (${Units.display(line.unitWord)})" else "العدد (قطع)") }, modifier = Modifier.fillMaxWidth(),
                )
                if (measured && !line.scaleExplicit) {
                    Text(Units.NEEDS_UPDATE, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = DangerRed)
                } else if (measured && Units.isMeter(line.unitWord)) {
                    Text("تقدر تكتب كسر: 2.5 = مترين ونص. أصغر قياس 1 سم (0.01 متر).", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                err?.let { Text(it, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = DangerRed) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val p = packs.replace(',', '.').toDoubleOrNull() ?: 0.0
                val s = pieces.replace(',', '.').toDoubleOrNull() ?: 0.0
                val total = p * line.perPack + s
                if (total < 0) return@TextButton
                if (measured) {
                    if (!line.scaleExplicit) { err = Units.NEEDS_UPDATE; return@TextButton }
                    if (Units.toBase(total, line.scale) == null) { err = "الكمية فيها كسر أصغر من أصغر وحدة (${Units.baseWord(line.unitWord)}). اكتب رقم أدق."; return@TextButton }
                }
                onSave(total)
            }) { Text("حفظ العدد", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء", fontSize = 17.sp) } },
    )
}

/**
 * عرض ورقة جرد مبعوتة. لو لسه «submitted» المدير يقدر يشوف الفروق من هنا
 * (كمية النظام من آخر ملخص وصل من الكمبيوتر) ويبعت تطبيق لكاشيرك.
 * الإلغاء بيتم من كاشيرك على الكمبيوتر.
 */
@Composable
private fun StDetail(state: AppState, sum: CasherkSummary?, count: StocktakeCount, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDiffs by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var confirmApply by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var editLine by remember { mutableStateOf<StocktakeLine?>(null) }
    var finals by remember { mutableStateOf(mapOf<String, Double>()) }
    var managerName by remember {
        mutableStateOf(context.getSharedPreferences("shopinfo", android.content.Context.MODE_PRIVATE).getString("manager_name", "") ?: "")
    }
    val pending = state.countPendingAction(count)

    fun systemQty(l: StocktakeLine): Double? {
        val st = sum?.stock ?: return null
        val byId = if (l.itemId != null) st.firstOrNull { it.id == l.itemId } else null
        val byBc = if (byId == null && l.barcode.isNotBlank()) st.firstOrNull { it.barcode.isNotBlank() && it.barcode == l.barcode } else byId
        return byBc?.qty
    }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BigTextButton("رجوع", onClick = onBack, filled = false)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(count.name.ifBlank { count.kindLabel }, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Text(count.number, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Pill(count.statusLabel, stStatusColor(count.status))
            }
        }
        item {
            Text(
                listOfNotNull(
                    count.kindLabel, count.placeLabel,
                    if (count.countedBy.isNotBlank()) "عدّه: ${count.countedBy}" else null,
                    "اتبعت: ${(count.submittedAt ?: count.updatedAt).take(16).replace('T', ' ')}",
                ).joinToString(" · "),
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            CCard {
                for (l in count.lines) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(l.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            if (l.barcode.isNotBlank()) Text(l.barcode, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(l.qtyText(l.countedQty), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    HorizontalDivider()
                }
                Text("${count.lines.size} صنف", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        when (count.status) {
            "submitted" -> {
                if (pending != null) {
                    item {
                        Text(
                            "طلب التطبيق اتبعت من الموبايل. Odycash على الكمبيوتر هيطبّق الكميات على المخزون.",
                            fontSize = 16.sp, fontWeight = FontWeight.Bold, color = WarnAmber,
                        )
                    }
                } else {
                    item {
                        BigTextButton(
                            if (showDiffs) "إخفاء الفروق" else "عرض الفروق (للمدير)",
                            onClick = { showDiffs = !showDiffs }, filled = false, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (showDiffs) {
                        item {
                            val t = sum?.generatedAtMs
                            Text(
                                "الفروق محسوبة من بيانات الكمبيوتر" + (if (t != null) " (آخر تحديث ${Calc.formatClock(t)})" else "") +
                                    ". لو حصلت مبيعات بعدها، Odycash هيطبّق على الكميات الحالية عنده. اضغط على أي صنف لو عاوز تعدّل العدد النهائي قبل التطبيق.",
                                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        item { msg?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp, fontWeight = FontWeight.Bold) } }
                        item {
                            BigTextButton(
                                if (busy) "بيبعت…" else "✔ تطبيق على المخزون",
                                onClick = { confirmApply = true }, color = OkGreen, enabled = !busy, modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        items(count.lines, key = { it.lineId }) { l ->
                            val sys = systemQty(l)
                            val fin = finals[l.lineId] ?: l.countedQty
                            val diff = if (sys != null) fin - sys else null
                            CCard(Modifier.fillMaxWidth().clickable { editLine = l }) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(l.name, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("النظام: " + (if (sys != null) fmtQty(sys) else "مش معروف"), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("النهائي: " + fmtQty(fin), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                        if (diff != null) {
                                            val dc = if (diff == 0.0) TextMuted else if (diff > 0) OkGreen else DangerRed
                                            val ds = (if (diff > 0) "+" else "") + fmtQty(diff)
                                            Text("الفرق: $ds", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = dc)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item { Text("مستني المراجعة: اعرض الفروق وراجع من هنا، أو من Odycash على الكمبيوتر.", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
            "applied" -> item { Text("المدير راجعه واتطبّق على المخزون في Odycash.", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = OkGreen) }
            "discarded" -> item { Text("المدير لغاه في Odycash.", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextMuted) }
        }
        item {
            BigTextButton(
                "🗑 حذف الورقة من السجل",
                onClick = { confirmDelete = true }, filled = false, color = DangerRed, enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    editLine?.let { l ->
        var txt by remember(l.lineId) { mutableStateOf(fmtQty(finals[l.lineId] ?: l.countedQty)) }
        AlertDialog(
            onDismissRequest = { editLine = null },
            title = { Text(l.name, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold) },
            text = {
                OutlinedTextField(
                    value = txt, onValueChange = { txt = it }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text("العدد النهائي (${l.unitLabel})") }, modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = txt.replace(',', '.').toDoubleOrNull()
                    if (v == null || v < 0) {
                        Toast.makeText(context, "اكتب عدد صحيح", Toast.LENGTH_LONG).show()
                    } else {
                        finals = finals + (l.lineId to v)
                        editLine = null
                    }
                }) { Text("حفظ", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editLine = null }) { Text("إلغاء", fontSize = 17.sp) } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmDelete = false },
            title = { Text("حذف ورقة الجرد؟", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(deleteConfirmBody(count.status), fontSize = 16.sp)
                    OutlinedTextField(
                        value = managerName, onValueChange = { managerName = it }, singleLine = true,
                        label = { Text("اسم المدير") }, modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (managerName.isBlank()) {
                        Toast.makeText(context, "اكتب اسم المدير الأول", Toast.LENGTH_LONG).show()
                        return@TextButton
                    }
                    context.getSharedPreferences("shopinfo", android.content.Context.MODE_PRIVATE)
                        .edit().putString("manager_name", managerName.trim()).apply()
                    scope.launch {
                        busy = true
                        val err = state.deleteStocktake(count)
                        busy = false
                        confirmDelete = false
                        if (err != null) {
                            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "اتمسحت من السجل", Toast.LENGTH_LONG).show()
                            onBack()
                        }
                    }
                }) { Text("حذف", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = DangerRed) }
            },
            dismissButton = { TextButton(onClick = { if (!busy) confirmDelete = false }) { Text("رجوع", fontSize = 17.sp) } },
        )
    }

    if (confirmApply) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmApply = false },
            title = { Text("تطبيق الجرد على المخزون؟", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Odycash على الكمبيوتر هيطبّق الكميات النهائية على المخزون. الخطوة دي مش بتتراجع.", fontSize = 16.sp)
                    OutlinedTextField(
                        value = managerName, onValueChange = { managerName = it }, singleLine = true,
                        label = { Text("اسم المدير") }, modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (managerName.isBlank()) {
                        Toast.makeText(context, "اكتب اسم المدير الأول", Toast.LENGTH_LONG).show()
                        return@TextButton
                    }
                    context.getSharedPreferences("shopinfo", android.content.Context.MODE_PRIVATE)
                        .edit().putString("manager_name", managerName.trim()).apply()
                    scope.launch {
                        busy = true
                        val err = state.reviewStocktake(count, finals, managerName)
                        busy = false
                        confirmApply = false
                        if (err != null) msg = err else {
                            msg = null
                            showDiffs = false
                            Toast.makeText(context, "اتبعت طلب التطبيق لـ Odycash", Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text("تطبيق", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { if (!busy) confirmApply = false }) { Text("رجوع", fontSize = 17.sp) } },
        )
    }
}

/** نص حوار تأكيد حذف ورقة الجرد حسب حالتها (internal عشان يتختبر في الهارنس). */
internal fun deleteConfirmBody(status: String): String =
    if (status == "applied")
        "الورقة دي اتطبّقت على المخزون قبل كده. المسح هيشيلها من السجل على الموبايل والكمبيوتر بس، والمخزون مش هيتغيّر ولا يرجع."
    else
        "الورقة هتتمسح من السجل على الموبايل والكمبيوتر. المخزون مش هيتأثر."
