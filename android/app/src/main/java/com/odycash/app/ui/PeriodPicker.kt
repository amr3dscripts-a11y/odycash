package com.odycash.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odycash.app.core.CDay
import com.odycash.app.core.CSales
import com.odycash.app.core.fmtEgp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** فلترة فترة الملخص على شاشة نظرة عامة: اختيار من/إلى من بيانات الأيام المتاحة. */
object PeriodFilter {
    private val ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    private val DMY = DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.US)
    private val DISPLAY = DateTimeFormatter.ofPattern("dd/MM", Locale.US)

    /** يقبل 2026-12-01 أو 01-12-2026 (أول 10 حروف). */
    fun parse(text: String): LocalDate? {
        val t = text.trim().take(10)
        return runCatching { LocalDate.parse(t, ISO) }.getOrNull()
            ?: runCatching { LocalDate.parse(t, DMY) }.getOrNull()
    }

    fun show(d: LocalDate): String = d.format(DISPLAY)

    /** حدود البيانات المتاحة (أول وآخر يوم فيه بيانات). */
    fun bounds(daily: List<CDay>): Pair<LocalDate, LocalDate>? {
        val ds = daily.mapNotNull { parse(it.date) }
        if (ds.isEmpty()) return null
        return ds.min() to ds.max()
    }

    /** إجمالي فترة من بيانات الأيام. المرتجعات وطرق الدفع مش متاحة يوميًا فبتفضل صفر. */
    fun sum(daily: List<CDay>, from: LocalDate, to: LocalDate): CSales {
        var sales = 0.0
        var profit = 0.0
        var invoices = 0
        for (d in daily) {
            val dt = parse(d.date) ?: continue
            if (dt < from || dt > to) continue
            sales += d.sales
            profit += d.profit
            invoices += d.invoices
        }
        return CSales(sales = sales, profit = profit, invoices = invoices)
    }
}

/** ديالوج اختيار الفترة: اختصارات سريعة + تقويم شهري بأزرار كبيرة. */
@Composable
fun PeriodPickerDialog(
    daily: List<CDay>,
    currentFrom: LocalDate,
    currentTo: LocalDate,
    onDismiss: () -> Unit,
    onApply: (LocalDate, LocalDate) -> Unit,
) {
    val bounds = PeriodFilter.bounds(daily)
    val minD = bounds?.first ?: currentFrom
    val maxD = bounds?.second ?: currentTo

    var from by remember { mutableStateOf(currentFrom) }
    var to by remember { mutableStateOf(currentTo) }
    var month by remember { mutableStateOf(currentTo.withDayOfMonth(1)) }

    fun pick(d: LocalDate) {
        if (d < minD || d > maxD) return
        if (from == to) {
            // يوم واحد مختار: كمّل المدى
            if (d < from) { to = from; from = d } else to = d
        } else {
            // فيه مدى مكتمل: ابدأ مدى جديد من اليوم المدوس
            from = d; to = d
        }
    }

    fun quick(daysBack: Long) {
        from = maxD.minusDays(daysBack).coerceAtLeast(minD)
        to = maxD
        month = to.withDayOfMonth(1)
    }

    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier.fillMaxSize().background(Color(0xB3000000)).clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.safeDrawingPadding().padding(8.dp).fillMaxWidth().widthIn(max = 480.dp)
                .clip(shape).background(CardBg).border(1.dp, CardBorder, shape)
                .clickable(enabled = false) {}
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("اختار الفترة", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // اختصارات
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PeriodChip("النهارده", from == maxD && to == maxD, Modifier.weight(1f)) { quick(0) }
                    PeriodChip("آخر ٧ أيام", from == maxD.minusDays(6).coerceAtLeast(minD) && to == maxD, Modifier.weight(1f)) { quick(6) }
                    PeriodChip("آخر ٣٠ يوم", from == maxD.minusDays(29).coerceAtLeast(minD) && to == maxD, Modifier.weight(1f)) { quick(29) }
                }
                PeriodChip("كل المتاح (${PeriodFilter.show(minD)} → ${PeriodFilter.show(maxD)})", from == minD && to == maxD, Modifier.fillMaxWidth()) {
                    from = minD; to = maxD; month = to.withDayOfMonth(1)
                }
                // التقويم
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    PeriodNavBtn("‹") { month = month.minusMonths(1) }
                    Text(
                        month.format(DateTimeFormatter.ofPattern("MMMM", Locale("ar"))) + " " + month.year,
                        fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                    )
                    PeriodNavBtn("›") { month = month.plusMonths(1) }
                }
                // رأس أيام الأسبوع (السبت أول الأسبوع)
                val weekLetters = listOf("س", "ح", "ن", "ث", "ر", "خ", "ج")
                Row(Modifier.fillMaxWidth()) {
                    for (w in weekLetters) Text(w, Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextMuted, textAlign = TextAlign.Center)
                }
                val first = month.withDayOfMonth(1)
                val leadBlanks = (first.dayOfWeek.value % 7 + 1) % 7 // السبت=0
                val daysInMonth = month.lengthOfMonth()
                Column {
                    var day = 1
                    for (row in 0..5) {
                        if (day > daysInMonth && row > 0) break
                        Row(Modifier.fillMaxWidth()) {
                            for (col in 0..6) {
                                val idx = row * 7 + col
                                if (idx < leadBlanks || day > daysInMonth) {
                                    Spacer(Modifier.weight(1f).height(40.dp))
                                } else {
                                    val d = month.withDayOfMonth(day)
                                    val enabled = d >= minD && d <= maxD
                                    val inRange = d >= from && d <= to
                                    val isEdge = d == from || d == to
                                    Box(
                                        Modifier.weight(1f).height(40.dp).padding(2.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                when {
                                                    isEdge -> BrandOrange
                                                    inRange -> BrandOrange.copy(alpha = 0.28f)
                                                    else -> Color.Transparent
                                                },
                                            )
                                            .clickable(enabled = enabled) { pick(d) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "${d.dayOfMonth}",
                                            fontSize = 16.sp,
                                            fontWeight = if (isEdge) FontWeight.ExtraBold else FontWeight.Normal,
                                            color = when {
                                                isEdge -> Color.White
                                                !enabled -> TextMuted.copy(alpha = 0.4f)
                                                else -> Color.Unspecified
                                            },
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                    day++
                                }
                            }
                        }
                    }
                }
                Text(
                    "من ${PeriodFilter.show(from)} إلى ${PeriodFilter.show(to)}",
                    fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "إلغاء", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
                        .background(BrandOrange.copy(alpha = 0.25f)).clickable(onClick = onDismiss).padding(vertical = 13.dp),
                )
                Text(
                    "طبّق", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
                        .background(BrandOrange).clickable { if (from <= to) onApply(from, to) }.padding(vertical = 13.dp),
                )
            }
        }
    }
}

@Composable
private fun PeriodChip(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        label,
        fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1,
        color = if (active) Color.White else Color.Unspecified,
        modifier = modifier.heightIn(min = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) BrandOrange else CardBg)
            .border(1.dp, if (active) BrandOrange else CardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    )
}

@Composable
private fun PeriodNavBtn(label: String, onClick: () -> Unit) {
    Text(
        label,
        fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(CardBg).border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    )
}
