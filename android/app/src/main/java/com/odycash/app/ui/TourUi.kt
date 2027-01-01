package com.odycash.app.ui

import android.content.SharedPreferences
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** خطوة في الجولة: key = العنصر المضاء (null = رسالة في النص)، وtab = الشاشة اللي نروحلها. */
class TourStep(val key: String?, val title: String, val text: String, val tab: Int = 0)

object TourSteps {
    val all = listOf(
        TourStep(null, "أهلاً بيك في اودي كاش", "جولة سريعة تعرّفك على التطبيق في أقل من دقيقة. تقدر تتخطاها دلوقتي وترجعلها في أي وقت من صفحة «حول التطبيق»."),
        TourStep("header", "حالة التحديث", "هنا اسم المحل ووقت آخر تحديث. التطبيق بيحدّث بياناته لوحده كل 5 دقايق وانت فاتحه، وتقدر تسحب الشاشة لتحت لتحديث فوري."),
        TourStep("chips", "شاشات التطبيق", "اسحب الشريط يمين وشمال: الرئيسية، الرسوم، العمليات، الخطوط، الموظفين، العملاء. اضغط أي زر تروح له، أو اسحب الشاشة نفسها يمين وشمال."),
        TourStep("content_top", "ملخص اليوم", "وارد وصادر وربح اليوم والشهر، من آخر نسخة رفعها برنامج الكمبيوتر على جوجل درايف."),
        TourStep("content_top", "الخطوط", "اضغط أي خط تشوف رصيده وعملياته وحدوده الشهرية واليومية. الشريط بيتلوّن لما تقرّب من الحد.", tab = 3),
        TourStep("actions", "تحديث البيانات وتقرير PDF", "في آخر الصفحة الرئيسية: زر تحديث البيانات، وتقرير PDF تشاركه، والتبديل بين الغامق والفاتح."),
        TourStep("chips", "حول التطبيق وفك الربط", "من «حول التطبيق» تعيد الجولة وتجدد اشتراكك وتلاقي بيانات التواصل. زر «فك الربط» الأحمر بيفصل حسابك، اضغطه بس لو عايز تربط حساب تاني."),
    )

    /** جولة وضع كاشيرك: بتتخزن لوحدها (tour_done_casherk) فكل وضع ليه جولته. */
    val casherk = listOf(
        TourStep(null, "أهلاً بيك في اودي كاش على الموبايل", "جولة سريعة على شاشات اودي كاش في أقل من دقيقة. تقدر تتخطاها دلوقتي وترجعلها في أي وقت من زر «حول»."),
        TourStep("cheader", "التحديث والحساب", "هنا وقت آخر تحديث وصل من Odycash على الكمبيوتر. التطبيق بيشوف كل ٦٠ ثانية لو في بيانات جديدة على جوجل درايف. البيانات بتتجدد بس لما Odycash على الكمبيوتر يكون شغال ومتصل؛ لو مقفول هتشوف آخر نسخة وصلت. أيقونة المزامنة جنب صورة الحساب بتعمل مزامنة كاملة، وصورة الحساب على الشمال بتفتح صفحة الحساب، وشريط الشاشات بقى تحت خالص، وزرار الرجوع بيرجعك لصفحة اختيار الوضع."),
        TourStep("cchips", "شاشات اودي كاش", "تحت خالص ٣ تبويبات: النهاردة، المخزون، المزيد. أي شاشة تانية (الفواتير، الورديات، المصروفات، التوصيل، العملاء، التوريد، الجرد، طلبات الموبايل) موجودة جوّه «المزيد» بضغطة واحدة."),
        TourStep("content_top", "النهاردة", "الرقم الكبير هو مبيعات الفترة المختارة (اليوم/الأسبوع/الشهر)، وتحته عدد الفواتير والربح والمقارنة بالمتوسط، ورسم آخر ٧ أيام.", tab = 0),
        TourStep("content_top", "المخزون وطلب صنف", "دور على أي صنف بالاسم أو الباركود، وشوف الكمية بالعلبة والقطعة وسعر القطعة. ولو صنف مش موجود، «+ طلب صنف جديد» بيبعت اسمه وباركوده لـ Odycash يتكمّل على الكمبيوتر.", tab = 1),
        TourStep("content_top", "الفواتير", "دور برقم الفاتورة أو اسم العميل، ودوس على أي فاتورة تشوف تفاصيلها كاملة: الأصناف والأسعار وطريقة الدفع.", tab = 5),
        TourStep("content_top", "التوريد", "اعمل طلب شراء للمورد، ابعته PDF على واتساب، ولما البضاعة توصل أكّد الاستلام من هنا. المخزون نفسه بيتحدث من Odycash على الكمبيوتر. وفوق حسابات الموردين: ليه علينا ورصيدنا عنده.", tab = 6),
        TourStep("content_top", "الجرد", "عدّ المخزون من الموبايل: جرد كامل أو مجموعة أو عشوائي. العدّ أعمى (من غير كمية النظام)، والمدير بيراجع الفروق على الكمبيوتر وهو اللي يطبّق.", tab = 7),
        TourStep("cchips", "حول والحساب", "من «حول» تعيد الجولة دي وتشوف رقم النسخة. حساب جوجل وحالة المزامنة في زر «الحساب» فوق: منه تزامن وتشوف الإيميل المتصل، ومنه كمان «تسجيل الخروج» لو حبيت تفصل الحساب."),
    )
}

/** حالة الجولة: شغالة؟ رقم الخطوة؟ أماكن العناصر؟ وهل خلصت قبل كده (محفوظ على الموبايل). */
class TourState(private val prefs: SharedPreferences, private val doneKey: String = KEY_DONE) {
    var active by mutableStateOf(false)
        private set
    var index by mutableIntStateOf(0)
    val bounds = mutableStateMapOf<String, Rect>()

    val done: Boolean get() = prefs.getBoolean(doneKey, false)

    fun start() { index = 0; active = true }

    fun finish() {
        prefs.edit().putBoolean(doneKey, true).apply()
        active = false
    }

    private companion object { const val KEY_DONE = "tour_done" }
}

/** يسجّل مكان العنصر، ويمسحه لما العنصر يختفي من الشاشة (عشان ما يفضلش مكان قديم). */
fun Modifier.tourTarget(tour: TourState, key: String): Modifier = composed {
    DisposableEffect(key) { onDispose { tour.bounds.remove(key) } }
    onGloballyPositioned { tour.bounds[key] = it.boundsInWindow() }
}

private val BubbleBg = Color(0xFFFFF4E6)
private val BubbleInk = Color(0xFF3A2412)
private val BubbleMuted = Color(0xFF6F5440)

@Composable
fun TourOverlay(tour: TourState, steps: List<TourStep> = TourSteps.all, ready: Boolean = true) {
    if (!tour.active) return
    val step = steps[tour.index]
    val last = tour.index == steps.lastIndex
    val density = LocalDensity.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var bubbleH by remember { mutableIntStateOf(0) }

    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow(); size = it.size }
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        val pad = with(density) { 6.dp.toPx() }
        val raw: Rect? = when (step.key) {
            null -> null
            "content_top" -> tour.bounds["content"]?.let {
                Rect(it.left + pad, it.top + pad, it.right - pad, it.top + with(density) { 250.dp.toPx() })
            }
            else -> tour.bounds[step.key]
        }
        // ما نرسمش الإطار لحد ما الشاشة تثبت (التمرير بين الصفحات أو القائمة يكون خلص)
        val rect = if (ready) raw?.translate(-origin.x, -origin.y) else null

        Canvas(Modifier.fillMaxSize()) canv@{
            val dim = Color(0xA6000000)
            if (rect == null) {
                drawRect(dim)
            } else {
                // تظليل بأربعة مستطيلات حول الهدف بدل مسح بالـ BlendMode: شكل مضمون على أي ريندر (هاردوير أو سوفتوير)
                val cw = this@canv.size.width
                val ch = this@canv.size.height
                val l = (rect.left - pad).coerceAtLeast(0f)
                val t = (rect.top - pad).coerceAtLeast(0f)
                val r = (rect.right + pad).coerceAtMost(cw)
                val b = (rect.bottom + pad).coerceAtMost(ch)
                val corner = CornerRadius(16.dp.toPx())
                drawRect(dim, size = androidx.compose.ui.geometry.Size(cw, t))
                drawRect(dim, topLeft = Offset(0f, b), size = androidx.compose.ui.geometry.Size(cw, ch - b))
                drawRect(dim, topLeft = Offset(0f, t), size = androidx.compose.ui.geometry.Size(l, b - t))
                drawRect(dim, topLeft = Offset(r, t), size = androidx.compose.ui.geometry.Size(cw - r, b - t))
                drawRoundRect(BrandOrange, Offset(l, t), androidx.compose.ui.geometry.Size(r - l, b - t), corner, style = Stroke(3.dp.toPx()))
            }
        }

        val margin = with(density) { 16.dp.roundToPx() }
        val gap = with(density) { 18.dp.roundToPx() }
        val bw = min(size.width - margin * 2, with(density) { 420.dp.roundToPx() })
        val bh = if (bubbleH == 0) with(density) { 260.dp.roundToPx() } else bubbleH
        val x = (size.width - bw) / 2
        val y = when {
            rect == null -> max(margin, (size.height - bh) / 2)
            rect.bottom + gap + bh <= size.height - margin -> rect.bottom.roundToInt() + gap
            rect.top - gap - bh >= margin -> rect.top.roundToInt() - gap - bh
            else -> max(margin, size.height - bh - margin)
        }

        Column(
            Modifier.absoluteOffset { IntOffset(x, y) }
                .width(with(density) { bw.toDp() })
                .heightIn(max = with(density) { (size.height * 0.7f).toDp() })
                .onSizeChanged { bubbleH = it.height }
                .background(BubbleBg, RoundedCornerShape(18.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("الخطوة ${tour.index + 1} من ${steps.size}", color = Color(0xFFC2410C), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(step.title, color = BubbleInk, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text(step.text, color = BubbleInk, fontSize = 18.sp)
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { tour.finish() }, modifier = Modifier.height(52.dp)) {
                    Text("تخطي الجولة", color = BubbleMuted, fontSize = 16.sp, maxLines = 1, softWrap = false)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (tour.index > 0) {
                        TextButton(onClick = { tour.index-- }, modifier = Modifier.height(52.dp)) {
                            Text("السابق", color = BubbleMuted, fontSize = 16.sp, maxLines = 1, softWrap = false)
                        }
                    }
                    Button(
                        onClick = { if (last) tour.finish() else tour.index++ },
                        modifier = Modifier.height(52.dp).defaultMinSize(minWidth = 96.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandOrangeDeep, contentColor = Color.White),
                    ) { Text(if (last) "إنهاء" else "التالي", fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
                }
            }
        }
    }
}
