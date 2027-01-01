package com.odycash.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odycash.app.R
import com.odycash.app.core.CDay
import com.odycash.app.core.CItem
import com.odycash.app.core.CSales
import com.odycash.app.core.CasherkSummary
import com.odycash.app.core.fmtEgp
import com.odycash.app.core.pcStale
import com.odycash.app.core.fmtQty
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * واجهة الجيل التاني: ٣ تبويبات (النهاردة / المخزون / المزيد) على نفس هوية اودي كاش.
 * القواعد: أقل نص ١٣sp، الجسم ١٥–١٦sp، الرقم الكبير ٤٤sp، خط Tajawal، أيقونات Material Symbols Rounded.
 */

enum class V2Tab(val label: String, val icon: Int) {
    HOME("النهاردة", R.drawable.ms_today),
    STOCK("المخزون", R.drawable.ms_inventory_2),
    MORE("المزيد", R.drawable.ms_more_horiz),
}

enum class Period(val label: String) { TODAY("اليوم"), WEEK("الأسبوع"), MONTH("الشهر") }

enum class StockSection(val label: String) {
    ITEMS("الأصناف"), LOW("النواقص"), PO("التوريد"), COUNT("الجرد"), MOBILE("طلبات الموبايل"),
}

/** أرقام عربية-هندية (زي الموك أب المعتمد) — للعرض بس، والحسابات كلها لاتينية. */
fun arNum(s: String): String = buildString { for (c in s) append(if (c in '0'..'9') ('٠' + (c - '0')) else c) }

private val AR_DAYS = listOf("الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")

fun weekdayAr(date: String): String = runCatching { AR_DAYS[LocalDate.parse(date.take(10)).dayOfWeek.value - 1] }.getOrDefault("")
fun dayNumAr(date: String): String = runCatching { arNum(LocalDate.parse(date.take(10)).dayOfMonth.toString()) }.getOrDefault("")

/** مبيعات الفترة المختارة من نفس السلسلة اليومية — الأرقام متسقة مع الرسم بالحرف. */
fun salesOf(sum: CasherkSummary, p: Period): CSales = when (p) {
    Period.TODAY -> sum.today
    Period.WEEK -> {
        val d = sum.daily.takeLast(7)
        CSales(sales = d.sumOf { it.sales }, invoices = d.sumOf { it.invoices }, profit = d.sumOf { it.profit })
    }
    Period.MONTH -> sum.period
}

/** متوسط اليوم على آخر ٧ أيام (أو على أيام الملخص لو أقل). */
fun avgDaily(sum: CasherkSummary): Double {
    val d = sum.daily.takeLast(7)
    return if (d.isEmpty()) 0.0 else d.sumOf { it.sales } / d.size
}

/** نسبة الفرق عن المتوسط، مقرّبة لعدد صحيح. */
fun vsAvgPct(sales: Double, avg: Double): Int = if (avg <= 0) 0 else ((sales / avg - 1) * 100).roundToInt()

@Composable
fun MIcon(icon: Int, size: Dp, tint: Color = Color.Unspecified, modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        modifier = modifier.size(size),
        tint = if (tint == Color.Unspecified) LocalContentColor.current else tint,
    )
}

/** علامة صغيرة تقول إن اللي على الشاشة بيانات تجريبية. */
@Composable
fun PreviewTag(text: String = "نسخة معاينة · بيانات تجريبية") {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(WarnAmber.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MIcon(R.drawable.ms_info, 14.dp, WarnAmber)
        Spacer(Modifier.width(5.dp))
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WarnAmber, maxLines = 1, softWrap = false)
    }
}

@Composable
fun PeriodChips(selected: Period, onSelect: (Period) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Period.entries.forEach { p ->
            val on = p == selected
            Box(
                Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp))
                    .background(if (on) BrandOrange else SurfaceAlt)
                    .clickable { onSelect(p) }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    p.label, fontSize = 15.sp, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Bold,
                    color = if (on) Color.White else MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false,
                )
            }
        }
    }
}

/**
 * أعمدة آخر ٧ أيام: العمود المختار برتقالي.
 * الترتيب مقفول: الأقدم على اليمين والأحدث على الشمال (زي الشاشة العربية)،
 * والاتجاه مثبّت LTR جوه الرسم عشان الترتيب ما يتقلبش حسب لغة الجهاز.
 */
@Composable
fun SalesChart(days: List<CDay>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val maxV = (days.maxOfOrNull { it.sales } ?: 0.0).takeIf { it > 0 } ?: 1.0
    val minV = days.minOfOrNull { it.sales } ?: 0.0
    val span = (maxV - minV).takeIf { it > 0.0 } ?: 1.0
    val barMax = 64.dp
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
    ) {
        Row(
            modifier.fillMaxWidth().heightIn(min = 112.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            // الأحدث الأول في الترتيب المنطقي = الشمال، فالأقدم يبقى على اليمين
            days.withIndex().toList().reversed().forEach { (i, d) ->
                val frac = (0.32f + 0.68f * ((d.sales - minV) / span).toFloat()).coerceIn(0.18f, 1f)
                val on = i == selected
                Column(
                    Modifier.weight(1f).clickable { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(barMax * frac).clip(RoundedCornerShape(10.dp))
                            .background(if (on) BrandOrange else SurfaceAlt),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        dayNumAr(d.date), fontSize = 13.sp,
                        color = if (on) MaterialTheme.colorScheme.onSurface else TextMuted, maxLines = 1, softWrap = false,
                    )
                }
            }
        }
    }
}

/** زرار مربع صغير (صنف جديد / فواتير) — الأيقونة فوق والكلام تحتها. */
@Composable
fun SquareAction(icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape).background(CardBg).border(1.dp, CardBorder, shape).clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MIcon(icon, 24.dp, MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** الشاشة الرئيسية: الرقم الكبير + الشرائح + الزراير + الرسم + آخر فاتورة. */
@Composable
fun HomeToday(
    sum: CasherkSummary,
    pcText: String,
    pcOk: Boolean,
    reviewCount: Int,
    reviewRows: List<String> = emptyList(),
    period: Period,
    onPeriod: (Period) -> Unit,
    onReview: () -> Unit,
    onPrimary: () -> Unit,
    onNewItem: () -> Unit,
    onInvoices: () -> Unit,
    primaryLabel: String = PRIMARY_ACTION_LABEL,
    modifier: Modifier = Modifier,
) {
    val s = salesOf(sum, period)
    val avg = avgDaily(sum)
    val pct = vsAvgPct(s.sales, avg)
    val days = sum.daily.takeLast(7)
    val last = sum.invoices.firstOrNull()

    Column(
        // سكرول + هامش سفلي بارتفاع شريط التنقل + ١٦dp، فآخر عنصر بيبان كامل
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // كارت «محتاج مراجعة»: سطر واحد مضغوط — النقرة بتفتح شاشة المراجعة بالتفاصيل
        if (reviewRows.isNotEmpty()) {
            val shape16 = RoundedCornerShape(16.dp)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape16)
                    .background(BrandOrange.copy(alpha = 0.10f)).border(1.dp, BrandOrange.copy(alpha = 0.45f), shape16)
                    .clickable(onClick = onReview).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MIcon(R.drawable.ms_warning, 18.dp, BrandOrange)
                Spacer(Modifier.width(8.dp))
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    reviewRows.forEachIndexed { i, row ->
                        if (i > 0) Text(" · ", fontSize = 13.sp, color = TextMuted)
                        Text(row, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
                    }
                }
                Spacer(Modifier.width(4.dp))
                MIcon(R.drawable.ms_chevron_left, 18.dp, BrandOrange)
            }
        }

        // الرقم الكبير
        Column {
            Text(
                when (period) { Period.TODAY -> "مبيعات اليوم"; Period.WEEK -> "مبيعات الأسبوع"; Period.MONTH -> "مبيعات الشهر" },
                fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(fmtEgp(s.sales), fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.width(6.dp))
                Text("ج.م", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${s.invoices} فاتورة", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                Dot()
                Text("ربح ${fmtEgp(s.profit)} ج", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
            if (period != Period.MONTH && avg > 0) {
                Text(
                    if (pct >= 0) "أعلى من المتوسط $pct%" else "أقل من المتوسط ${abs(pct)}%",
                    fontSize = 15.sp, color = if (pct >= 0) OkGreen else WarnAmber,
                )
            }
        }

        PeriodChips(period, onPeriod)

        // الزرار الأساسي (بعرض الشاشة) + مربعين تحته
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).background(BrandOrange)
                    .clickable(onClick = onPrimary).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                MIcon(R.drawable.ms_shopping_cart, 24.dp, Color.White)
                Spacer(Modifier.width(8.dp))
                Text(primaryLabel, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, softWrap = false)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SquareAction(R.drawable.ms_add_box, "صنف جديد", onNewItem, Modifier.weight(1f).heightIn(min = 56.dp))
                SquareAction(R.drawable.ms_receipt_long, "فواتير", onInvoices, Modifier.weight(1f).heightIn(min = 56.dp))
            }
        }

        // كارت الرسم
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardBg).border(1.dp, CardBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("مبيعات آخر ٧ أيام", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(2.dp))
                    Text("مقارنة بالمتوسط ${fmtEgp(avg)}", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val sel = days.lastOrNull()
                if (sel != null) {
                    // الشيبس جوه هيدر الكارت — مستحيل يطلع بره أو يتقطع
                    Box(
                        Modifier.clip(RoundedCornerShape(10.dp)).background(SurfaceAlt).padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            "${weekdayAr(sel.date)} · ${fmtEgp(sel.sales)}",
                            fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (days.isEmpty()) {
                Text("مفيش أيام كفاية للرسم", fontSize = 15.sp, color = TextMuted)
            } else {
                SalesChart(days, days.lastIndex, {})
            }
        }

        if (last != null) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBg).border(1.dp, CardBorder, RoundedCornerShape(16.dp))
                    .clickable(onClick = onInvoices).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MIcon(R.drawable.ms_receipt_long, 20.dp, TextMuted)
                Spacer(Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("آخر فاتورة", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Dot()
                    Text("رقم ${last.invoiceNo}", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Dot()
                    Text("${fmtEgp(last.total)} ج", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
                    Dot()
                    Text(last.payment, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Dot()
                    Text(last.date.takeLast(5), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}


private fun pcOnline(hb: com.odycash.app.core.CasherkHeartbeat?): Boolean =
    hb?.tsMs != null && !hb.pcStale(System.currentTimeMillis())

/** سطر حالة واحد بالعربي: الكمبيوتر + آخر تحديث. مفيش أي اسم أو رقم لاتيني متلخبط جوه العربي. */
private fun statusLine(sum: CasherkSummary?, hb: com.odycash.app.core.CasherkHeartbeat?): String {
    val clock = sum?.generatedAtMs?.let { com.odycash.app.core.Calc.formatClock(it) }
    val pc = when {
        hb?.tsMs == null -> "الكمبيوتر مش متصل"
        hb.pcStale(System.currentTimeMillis()) -> "الكمبيوتر واقف"
        else -> "الكمبيوتر شغال"
    }
    return if (clock != null) "$pc · آخر تحديث $clock" else pc
}

/** الهيدر الموحّد لكل التبويبات: اللوجو، وقت آخر تحديث، المزامنة، الوضع، والحساب. */
@Composable
fun AppHeader(
    sum: CasherkSummary?,
    heartbeat: com.odycash.app.core.CasherkHeartbeat?,
    photo: androidx.compose.ui.graphics.ImageBitmap?,
    preview: Boolean,
    syncing: Boolean,
    reviewCount: Int = 0,
    onReview: () -> Unit = {},
    onSync: () -> Unit,
    onTheme: () -> Unit,
    onAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth().background(CharcoalHeader)) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(BrandOrange, HeroEnd))),
                    contentAlignment = Alignment.Center,
                ) { LIcon("store", 24.dp, tint = Color.White) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("اودي كاش", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                        if (reviewCount > 0) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                Modifier.size(22.dp).clip(CircleShape).background(BrandOrange).clickable(onClick = onReview),
                                contentAlignment = Alignment.Center,
                            ) { Text("$reviewCount", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White) }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(Modifier.align(Alignment.Top)) { HeaderIconButton("refresh", "زامن دلوقتي", busy = syncing, onClick = onSync) }
                Spacer(Modifier.width(6.dp))
                Box(Modifier.align(Alignment.Top)) {
                    HeaderIconButton(if (ThemeState.dark) "sun" else "moon", if (ThemeState.dark) "الوضع الفاتح" else "الوضع الغامق", onClick = onTheme)
                }
                Spacer(Modifier.width(6.dp))
                AccountChip(photo, Modifier.align(Alignment.Top), onAccount)
            }
            // سطر الحالة بعرض الشاشة كله — مش بينقط ولا بيتقص
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (pcOnline(heartbeat)) OkGreen else WarnAmber))
                Spacer(Modifier.width(6.dp))
                Text(
                    statusLine(sum, heartbeat),
                    fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextMuted,
                    maxLines = 1, softWrap = false,
                )
            }
            if (preview) {
                Spacer(Modifier.height(6.dp))
                PreviewTag()
            }
        }
    }
}

/** شريط التنقل السفلي: ٣ تبويبات. */
@Composable
fun V2Nav(selected: V2Tab, badge: Int, onSelect: (V2Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(CharcoalHeader).padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
    ) {
        V2Tab.entries.forEach { t ->
            val on = t == selected
            Box(Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(RoundedCornerShape(18.dp))
                        .clickable { onSelect(t) }.padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    MIcon(t.icon, 24.dp, if (on) BrandOrange else TextMuted)
                    Spacer(Modifier.height(3.dp))
                    Text(t.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (on) BrandOrange else TextMuted, maxLines = 1, softWrap = false)
                }
                if (t == V2Tab.HOME && badge > 0) {
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 14.dp).size(16.dp).clip(CircleShape).background(DangerRed),
                        contentAlignment = Alignment.Center,
                    ) { Text("$badge", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color.White) }
                }
            }
        }
    }
}

/** عنوان شاشة داخلي (المخزون / المزيد). */
@Composable
fun ScreenTitle(title: String, sub: String? = null) {
    Column {
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
        if (sub != null) {
            Spacer(Modifier.height(2.dp))
            Text(sub, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** شاشة المخزون: شيبس الأقسام + محتوى القسم. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun StockV2(
    itemsCount: Int,
    outCount: Int,
    lowCount: Int,
    section: StockSection,
    onSection: (StockSection) -> Unit,
    modifier: Modifier = Modifier,
    onScan: () -> Unit = {},
    body: @Composable () -> Unit,
) {
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ScreenTitle("المخزون", "$itemsCount صنف · $outCount خلصوا · $lowCount قرب يخلصوا") }
            // زرار مسح الباركود: نفس مكان أدوات الهيدر
            Row(
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).background(CardBg)
                    .border(1.dp, CardBorder, RoundedCornerShape(14.dp)).clickable(onClick = onScan)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MIcon(R.drawable.ms_qr_code_scanner, 22.dp, BrandOrange)
                Spacer(Modifier.width(6.dp))
                Text("امسح", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
            }
        }
        androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StockSection.entries.forEach { s ->
                val on = s == section
                Box(
                    Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp))
                        .background(if (on) BrandOrange else SurfaceAlt).clickable { onSection(s) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        s.label, fontSize = 15.sp, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Bold,
                        color = if (on) Color.White else MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false,
                    )
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { body() }
    }
}

/** فاصل صغير بين أجزاء السطر. */
@Composable
private fun Dot() {
    Text(" · ", fontSize = 15.sp, color = TextMuted)
}

/** سطر صنف في قايمة المخزون. */
@Composable
fun StockItemRow(item: CItem, showAdd: Boolean, onAdd: () -> Unit) {
    // نفس تعريف العدّاد بالظبط (StockLevels) — مفيش حساب تاني هنا
    val level = com.odycash.app.core.StockLevels.of(item)
    val color = when (level) {
        com.odycash.app.core.StockLevel.OUT -> DangerRed
        com.odycash.app.core.StockLevel.LOW -> WarnAmber
        else -> OkGreen
    }
    val levelText = com.odycash.app.core.StockLevels.label(item)
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(CardBg).border(1.dp, CardBorder, shape).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(
                "${fmtEgp(item.sellPrice)} ج · الحد الأدنى ${fmtQty(item.minQty)}",
                fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${item.qtyText()} في المحل", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1, softWrap = false)
                if (levelText.isNotBlank()) {
                    Text(" · ", fontSize = 15.sp, color = TextMuted)
                    Text(levelText, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1, softWrap = false)
                }
            }
        }
        if (showAdd) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(BrandOrange).clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { MIcon(R.drawable.ms_add, 22.dp, Color.White) }
        }
    }
}

/** سطر في «المزيد». */
@Composable
fun MoreRow(icon: Int, title: String, sub: String? = null, badge: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceAlt), contentAlignment = Alignment.Center) {
            MIcon(icon, 20.dp, MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) {
                Spacer(Modifier.height(1.dp))
                Text(sub, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (badge != null) {
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(BrandOrange.copy(alpha = 0.16f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Text(badge, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = BrandOrange, maxLines = 1, softWrap = false)
            }
            Spacer(Modifier.width(6.dp))
        }
        MIcon(R.drawable.ms_chevron_left, 20.dp, TextMuted)
    }
}

@Composable
fun MoreGroup(title: String, content: @Composable () -> Unit) {
    Column {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextMuted, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CardBg).border(1.dp, CardBorder, RoundedCornerShape(18.dp)),
        ) { content() }
    }
}

/** شاشة المزيد: كارت الحساب + ٣ مجموعات — كل شاشة قديمة ليها سطر واحد هنا. */
@Composable
fun MoreV2(
    preview: Boolean,
    accountTitle: String,
    accountSub: String,
    versionText: String,
    reviewCount: Int,
    onAccount: () -> Unit,
    onRoute: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenTitle("المزيد")

        // كارت الحساب
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardBg).border(1.dp, CardBorder, RoundedCornerShape(20.dp))
                .clickable(onClick = onAccount).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(BrandOrange.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                MIcon(R.drawable.ms_account_circle, 26.dp, BrandOrange)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(accountTitle, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(1.dp))
                Text(accountSub, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            MIcon(R.drawable.ms_chevron_left, 20.dp, TextMuted)
        }

        MoreGroup("البيع والفلوس") {
            MoreRow(R.drawable.ms_receipt_long, "الفواتير", "كل فاتورة وتفاصيلها", null) { onRoute("invoices") }
            MoreRow(R.drawable.ms_schedule, "الورديات", "بداية ونهاية كل وردية والفرق", null) { onRoute("shifts") }
            MoreRow(R.drawable.ms_payments, "المصروفات", "إيجار وكهرباء ونقل", null) { onRoute("expenses") }
            MoreRow(R.drawable.ms_local_shipping, "التوصيل", "حالة كل طلب توصيل", null) { onRoute("deliveries") }
            MoreRow(R.drawable.ms_group, "العملاء", "الأرصدة والباركود", null) { onRoute("customers") }
        }
        MoreGroup("المخزون") {
            MoreRow(R.drawable.ms_shopping_cart, "التوريد", "طلبات الشراء للموردين", null) { onRoute("po") }
            MoreRow(R.drawable.ms_checklist, "الجرد", "عدّ المخزون من الموبايل", null) { onRoute("stocktake") }
            MoreRow(R.drawable.ms_phone_iphone, "طلبات الموبايل", "أصناف وموردين جداد اتبعتوا للكمبيوتر", null) { onRoute("requests") }
        }
        MoreGroup("النظام") {
            MoreRow(R.drawable.ms_fact_check, "محتاج مراجعة", "نواقص وجرد وطلبات توريد", if (reviewCount > 0) "$reviewCount" else null) { onRoute("review") }
            MoreRow(R.drawable.ms_desktop_windows, "الكمبيوتر والأوامر", "حالة Odycash والأوامر", null) { onRoute("cmds") }
            MoreRow(R.drawable.ms_dark_mode, "المقاس والوضع", "غامق/فاتح وحجم الواجهة", null) { onRoute("settings") }
            MoreRow(R.drawable.ms_info, "حول التطبيق", versionText, null) { onRoute("about") }
        }
    }
}

/** نص الزرار الأساسي في مكان واحد — عشان يتغيّر من سطر واحد. */
const val PRIMARY_ACTION_LABEL = "طلب توريد جديد"

/** نص حالة الكمبيوتر للهيدر. */
fun pcLine(heartbeatText: String?, clock: String?): Pair<String, Boolean> {
    val ok = heartbeatText != null && heartbeatText.contains("شغّال")
    val text = when {
        heartbeatText == null && clock == null -> "الكمبيوتر مش متصل · مفيش تحديث"
        heartbeatText == null -> "آخر تحديث ${clock ?: ""}"
        clock == null -> heartbeatText
        else -> "$heartbeatText · آخر تحديث $clock"
    }
    return text to ok
}

@Composable
fun EmptyNote(text: String) {
    Text(text, fontSize = 15.sp, color = TextMuted, modifier = Modifier.padding(12.dp), textAlign = TextAlign.Center)
}


// ======================= مسح الباركود (نسخة المعاينة) =======================

/**
 * شيت المسح في نسخة المعاينة: مفيش كاميرا حقيقية، فبيحاكي نفس التدفق:
 * «وجّه الكاميرا على الباركود» ثم يرجع كود — إما بتجربة باركود موجود أو جديد، أو بكتابة يدوية.
 * نفس منطق التطبيق الأصلي: الكود اللي بيرجع بيتدوّر عليه في المخزون، ولو مش موجود بيتفتح «صنف جديد» بيه.
 */
@Composable
fun DemoScanDialog(
    onDismiss: () -> Unit,
    onCode: (String) -> Unit,
    foundSample: String = "6221031001053",
    newSample: String = "6221099000031",
) {
    var manual by remember { mutableStateOf("") }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CardBg).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("مسح باركود", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Box(
                Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(16.dp)).background(SurfaceAlt),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MIcon(R.drawable.ms_qr_code_scanner, 40.dp, TextMuted)
                    Spacer(Modifier.height(6.dp))
                    Text("وجّه الكاميرا على الباركود", fontSize = 15.sp, color = TextMuted, maxLines = 1, softWrap = false)
                }
            }
            Text("نسخة معاينة: مفيش كاميرا. جرّب واحد من الاتنين دول، أو اكتب الباركود بإيدك.", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScanPickButton("باركود صنف موجود", foundSample, Modifier.weight(1f)) { onCode(foundSample) }
                ScanPickButton("باركود صنف جديد", newSample, Modifier.weight(1f)) { onCode(newSample) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = manual, onValueChange = { manual = it }, singleLine = true,
                    placeholder = { Text("اكتب الباركود", fontSize = 15.sp) },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { if (manual.isNotBlank()) onCode(manual.trim()) }) {
                    Text("تأكيد", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BrandOrange)
                }
            }
            TextButton(onClick = onDismiss) { Text("إلغاء", fontSize = 16.sp, color = TextMuted) }
        }
    }
}

@Composable
private fun ScanPickButton(label: String, code: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.heightIn(min = 64.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceAlt).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
        Text(code, fontSize = 13.sp, color = TextMuted, maxLines = 1, softWrap = false)
    }
}

/** شيت الصنف اللي اتقرا باركوده وموجود في المخزون. */
@Composable
fun ItemFoundSheet(item: CItem, onDismiss: () -> Unit, onAddToDraft: () -> Unit) {
    val level = com.odycash.app.core.StockLevels.of(item)
    val color = when (level) {
        com.odycash.app.core.StockLevel.OUT -> DangerRed
        com.odycash.app.core.StockLevel.LOW -> WarnAmber
        else -> OkGreen
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CardBg).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("الصنف موجود", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = OkGreen)
            Text(item.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("باركود ${item.barcode}", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${item.qtyText()} في المحل", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = color, maxLines = 1, softWrap = false)
                val word = com.odycash.app.core.StockLevels.label(item)
                if (word.isNotBlank()) {
                    Text(" · ", fontSize = 15.sp, color = TextMuted)
                    Text(word, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1, softWrap = false)
                }
            }
            Text("${fmtEgp(item.sellPrice)} ج · الحد الأدنى ${fmtQty(item.minQty)}", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(BrandOrange)
                        .clickable(onClick = onAddToDraft),
                    contentAlignment = Alignment.Center,
                ) { Text("ضيفه للتوريد", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, softWrap = false) }
                Box(
                    Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceAlt).clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) { Text("تمام", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) }
            }
        }
    }
}

/**
 * شاشة «صنف جديد»: الاسم والباركود في الأول، والباركود معاه زرار «امسح».
 * نفس منطق التطبيق الأصلي: الباركود هو اللي بيحدد هل الصنف موجود ولا جديد.
 */
@Composable
fun NewItemV2(
    initialBarcode: String,
    onScan: () -> Unit,
    onBack: () -> Unit,
    onSubmit: (name: String, barcode: String, sell: String) -> Unit,
) {
    var name by remember(initialBarcode) { mutableStateOf("") }
    var barcode by remember(initialBarcode) { mutableStateOf(initialBarcode) }
    var sell by remember(initialBarcode) { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceAlt).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) { MIcon(R.drawable.ms_chevron_left, 22.dp, MaterialTheme.colorScheme.onSurface) }
            Spacer(Modifier.width(10.dp))
            Text("صنف جديد", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }

        // الباركود الأول: هو اللي بيقول هل الصنف موجود ولا جديد
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = barcode, onValueChange = { barcode = it }, singleLine = true,
                label = { Text("الباركود", fontSize = 15.sp) },
                placeholder = { Text("امسح أو اكتب", fontSize = 15.sp) },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Row(
                Modifier.heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp)).background(BrandOrange).clickable(onClick = onScan)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MIcon(R.drawable.ms_qr_code_scanner, 22.dp, Color.White)
                Spacer(Modifier.width(6.dp))
                Text("امسح", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, softWrap = false)
            }
        }

        OutlinedTextField(
            value = name, onValueChange = { name = it }, singleLine = true,
            label = { Text("اسم الصنف", fontSize = 15.sp) },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = sell, onValueChange = { sell = it }, singleLine = true,
            label = { Text("سعر البيع (اختياري)", fontSize = 15.sp) },
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (name.isBlank()) SurfaceAlt else BrandOrange)
                .clickable(enabled = name.isNotBlank()) { onSubmit(name.trim(), barcode.trim(), sell.trim()) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "ابعت الطلب للكمبيوتر", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                color = if (name.isBlank()) TextMuted else Color.White, maxLines = 1, softWrap = false,
            )
        }
        Text("الطلب بيتسجل في نسخة المعاينة محليًا بس — مفيش أي إرسال حقيقي.", fontSize = 15.sp, color = TextMuted)
    }
}
