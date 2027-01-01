package com.odycash.app.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odycash.app.R

/**
 * هوية Odycash: نفس توكنات ثيم برنامج الكمبيوتر (pos/ui/Theme.kt عند 572720e).
 * الوضع الغامق/الفاتح محفوظ، ومقاس الواجهة كله بيتحكم فيه uiScale واحد من 0.9 لـ 1.4.
 */
object ThemeState {
    private const val PREFS = "vcshop_ui"
    private const val KEY_DARK = "dark_theme"
    private var prefs: SharedPreferences? = null

    /** الوضع الغامق مفعّل. الافتراضي غامق مثل تطبيق الكمبيوتر. */
    var dark by mutableStateOf(true)
        private set

    fun attach(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        dark = p.getBoolean(KEY_DARK, true)
    }

    fun set(value: Boolean) {
        dark = value
        prefs?.edit()?.putBoolean(KEY_DARK, value)?.apply()
    }

    fun toggle() = set(!dark)
}

/**
 * مقاس الواجهة: نفس فكرة A+/A- في برنامج الكمبيوتر. كل المقاسات والمسافات بتتضرب فيه
 * من نقطة واحدة (كثافة العرض)، فمفيش مقاس ثابت في الشاشات.
 */
object UiScale {
    private const val PREFS = "vcshop_ui"
    private const val KEY_SCALE = "ui_scale"
    const val MIN = 0.9f
    const val MAX = 1.4f
    private var prefs: SharedPreferences? = null

    var scale by mutableStateOf(1f)
        private set

    fun attach(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        scale = p.getFloat(KEY_SCALE, 1f).coerceIn(MIN, MAX)
    }

    fun set(value: Float) {
        val v = value.coerceIn(MIN, MAX)
        scale = v
        prefs?.edit()?.putFloat(KEY_SCALE, v)?.apply()
    }

    fun up() = set(scale + 0.1f)
    fun down() = set(scale - 0.1f)
}

// ===== الألوان: نفس أسماء الثيم القديم + توكنات ويندوز =====
// القيمة الفاتحة الأول، والغامقة بعدها — زي pos/ui/Theme.kt.

private fun c(light: Long, dark: Long) = Color(if (ThemeState.dark) dark else light)

/** خلفية الشاشة. */
val Charcoal: Color get() = c(0xFFF6F3EF, 0xFF121417)
/** سطح الكروت. */
val CardBg: Color get() = c(0xFFFFFFFF, 0xFF1B1E22)
/** حدود الكروت (hair). */
val CardBorder: Color get() = c(0xFFD3CBC1, 0xFF3A4048)
/** الهيدر. */
val CharcoalHeader: Color get() = c(0xFFFFFFFF, 0xFF222529)
/** النص الأساسي. */
val Ink: Color get() = c(0xFF1B1B1F, 0xFFEDEEF2)
/** النص الثانوي. */
val TextMuted: Color get() = c(0xFF5A5A63, 0xFFB0B5BF)
/** حدود الخانات. */
val FieldLine: Color get() = c(0xFF7A6F64, 0xFF8A93A0)
/** سطح ثانوي (شرائح داخل الكروت). */
val SurfaceAlt: Color get() = c(0xFFF0EAE3, 0xFF24282D)
/** البرتقالي الأساسي للنصوص والأرقام المميزة. */
val BrandOrange: Color get() = c(0xFFB44300, 0xFFF07B26)
/** بداية التدرّج للأزرار والتبويب المختار. */
val BrandOrangeDeep: Color get() = c(0xFF8A3300, 0xFFC4510A)
/** نهاية التدرّج في كارت الربح وشعار المحل الافتراضي. */
val HeroEnd: Color get() = Color(0xFF8A3A0A)
val HeroText: Color get() = c(0xFFFFF0E4, 0xFFFFF3E8)
val HeroTextDim: Color get() = c(0xFFFFE3CF, 0xFFFFE9D8)
val OkGreen: Color get() = c(0xFF1E8A66, 0xFF2FBF8F)
val DangerRed: Color get() = c(0xFFD41F2D, 0xFFF87171)
val WarnAmber: Color get() = c(0xFF8F5A05, 0xFFF59E0B)
/** خلفية تنبيه كهرماني. */
val AmberSoft: Color get() = c(0xFFFBF0DC, 0xFF4A3A18)
/** زر كهرماني (ثابت في الوضعين). */
val AmberBtn: Color = Color(0xFF9A6208)
/** خلفية تنبيه أحمر. */
val RedSoft: Color get() = c(0xFFFCE9EA, 0xFF4D2427)
/** شريحة مختارة. */
val SelectedChip: Color get() = c(0xFFFFE8D6, 0xFF3A2412)
/** نص الشريحة المختارة. */
val SelectionText: Color get() = c(0xFF8A3300, 0xFFFFDCC2)
/** أزرار الحوارات. */
val DialogBtn: Color get() = c(0xFFB44300, 0xFFC4510A)
/** زر أساسي: تدرّج accent ← accentDeep. */
val OnAccent: Color = Color(0xFFFFFFFF)
/** نص فوق سطح بلون ink. */
val OnInk: Color get() = c(0xFFFFFFFF, 0xFF121417)
/** وهج الشاشة. */
val ScreenGlow: Color get() = c(0x33F07B26, 0x553A2412)
/** خلفية التلميح. */
val TooltipBg: Color = Color(0xE6222222)
/** شريط التمرير. */
val Scrollbar: Color = Color(0x1A000000)
/** بلوك جهاز البلايستيشن. */
val PsBlock: Color get() = c(0xFFF1E9DF, 0xFF23262C)
val PsBorder: Color get() = c(0xFFC9BDAD, 0xFF6E7885)
val PsEmptyChip: Color get() = c(0xFFB9C0C8, 0xFF5D6673)
/** ألوان التعتيم. */
val ScrimLight: Color = Color(0x55000000)
val ScrimMid: Color = Color(0x66000000)
val ScrimHeavy: Color = Color(0x99000000)

/**
 * خط التطبيق: Tajawal — مدمج في المشروع (res/font) وبيتحمّل من الجهاز، مش من النت.
 * خط واحد بأربع أوزان زي ما عمرو طلب: خط عربي واحد، من غير خلط.
 */
val Tajawal: FontFamily = FontFamily(
    Font(R.font.tajawal_regular, FontWeight.Normal),
    Font(R.font.tajawal_medium, FontWeight.Medium),
    Font(R.font.tajawal_bold, FontWeight.Bold),
    Font(R.font.tajawal_extrabold, FontWeight.ExtraBold),
)

/** Noto محفوظ كخط احتياطي لو احتاجنا وزن مش موجود في Tajawal. */
val Body: FontFamily = Tajawal

val Head: FontFamily = Tajawal

/** المقاسات: نفس سلّم ويندوز، بيتضرب في uiScale من نقطة واحدة. */
object Dim {
    // أنصاف الأقطار
    const val R50 = 50
    const val R30 = 30
    const val R20 = 20
    const val R16 = 16
    const val R14 = 14
    const val R13 = 13
    const val R12 = 12
    const val R10 = 10
    const val R9 = 9
    const val R8 = 8
    const val R7 = 7
    const val R5 = 5
    // الحدود
    const val B_CARD = 1.5f
    const val B_FIELD = 2f
    const val B_DEVICE = 2.5f
    // المسافات (dp خام، من غير مقياس)
    const val S4 = 4
    const val S6 = 6
    const val S8 = 8
    const val S10 = 10
    const val S12 = 12
    const val S14 = 14
    // قياسات ثابتة
    const val CARD_PAD = 18
    const val BUTTON_H = 62
    const val FIELD_H = 58
}

private fun scheme(dark: Boolean): ColorScheme = if (dark) darkColorScheme(
    primary = BrandOrange,
    onPrimary = Color(0xFF2A1200),
    primaryContainer = SelectedChip,
    onPrimaryContainer = SelectionText,
    secondary = WarnAmber,
    background = Charcoal,
    onBackground = Ink,
    surface = CardBg,
    onSurface = Ink,
    surfaceVariant = SurfaceAlt,
    onSurfaceVariant = TextMuted,
    outline = FieldLine,
    outlineVariant = CardBorder,
    error = DangerRed,
) else lightColorScheme(
    primary = BrandOrange,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = SelectedChip,
    onPrimaryContainer = SelectionText,
    secondary = WarnAmber,
    background = Charcoal,
    onBackground = Ink,
    surface = CardBg,
    onSurface = Ink,
    surfaceVariant = SurfaceAlt,
    onSurfaceVariant = TextMuted,
    outline = FieldLine,
    outlineVariant = CardBorder,
    error = DangerRed,
)

private val OdyShapes = Shapes(
    extraSmall = RoundedCornerShape(Dim.R7.dp),
    small = RoundedCornerShape(Dim.R10.dp),
    medium = RoundedCornerShape(Dim.R14.dp),
    large = RoundedCornerShape(Dim.R20.dp),
    extraLarge = RoundedCornerShape(Dim.R30.dp),
)

private val Base = Typography()
private val OdyTypography = Typography(
    // 30 و28 للأرقام الكبيرة، 26 لعنوان حوار، 24 و23 للعناوين والأزرار الكبيرة
    displaySmall = TextStyle(fontFamily = Head, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 38.sp),
    headlineLarge = TextStyle(fontFamily = Head, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 34.sp),
    headlineMedium = TextStyle(fontFamily = Head, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontFamily = Head, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 31.sp),
    titleLarge = TextStyle(fontFamily = Head, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 28.sp),
    titleSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 26.sp),
    bodyLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodySmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 19.sp),
    labelMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 12.sp),
)

@Composable
fun OdycashTheme(content: @Composable () -> Unit) {
    val dark = ThemeState.dark
    val scheme = remember(dark) { scheme(dark) }
    val base = LocalDensity.current
    val scale = UiScale.scale
    // uiScale من نقطة واحدة: بيضرب كل dp وsp في الشاشات كلها
    val scaled = remember(base, scale) { Density(base.density * scale, base.fontScale) }
    MaterialTheme(
        colorScheme = scheme,
        shapes = OdyShapes,
        typography = OdyTypography,
    ) {
        CompositionLocalProvider(
            LocalDensity provides scaled,
            androidx.compose.material3.LocalContentColor provides scheme.onSurface,
            // التطبيق عربي بالكامل: الاتجاه من اليمين للشمال مفروض من الجذر،
            // مش معتمد على لغة الجهاز (جهاز بلغة إنجليزي كان بيقلب الشاشة LTR).
            androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl,
        ) { content() }
    }
}
