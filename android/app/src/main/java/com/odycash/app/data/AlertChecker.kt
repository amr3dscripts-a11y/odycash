package com.odycash.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.odycash.app.MainActivity
import com.odycash.app.R
import org.json.JSONObject

/**
 * تنبيهات اودي كاش.
 *
 * القاعدة (قرار عمرو): **فقاعة واحدة بس في أي وقت** بتجمع كل اللي محتاج مراجعة
 * (نواقص + جرد مستني + طلبات توريد مفتوحة). مش إشعار لكل صنف ومش فقاعة لكل نوع.
 * الإشعار ليه معرّف ثابت، فكل تحديث بيعدّل نفس الإشعار ونفس الفقاعة في مكانها،
 * ولما مفيش حاجة محتاجة مراجعة الإشعار بيتشال والفقاعة بتختفي.
 * دوسة الفقاعة بتفتح شاشة «محتاج مراجعة» على طول (مش الرئيسية).
 *
 * أول لقطة بتتحفظ كأساس من غير إشعارات عشان منزعجش المستخدم بتاريخ قديم.
 */
object AlertChecker {

    /** نوع التنبيه — بيفضل موجود عشان كل نوع يبقى ليه سطر في نص الإشعار. */
    enum class Kind { STOCKTAKE, LOW_STOCK, PO }

    /**
     * سياسة النوع: بالونة؟ صوت؟
     * ⬅️ مكان واحد بس للتغيير. دلوقتي كل التنبيهات بفقاعة وصوت (طلب عمرو)،
     * ولو في نوع عايزه عدّاد من غير صوت مستقبلًا، ده السطر الوحيد اللي يتغيّر.
     */
    data class Policy(val bubble: Boolean, val sound: Boolean)

    fun policyFor(kind: Kind): Policy = when (kind) {
        Kind.STOCKTAKE -> Policy(bubble = true, sound = true)
        Kind.PO -> Policy(bubble = true, sound = true)
        Kind.LOW_STOCK -> Policy(bubble = true, sound = true)
    }

    /** قناة واحدة: صوت + اهتزاز + بالونات. */
    const val CHANNEL_ID = "casherk_alerts_v2"

    /** القناة القديمة (من غير صوت صريح ولا بالونات): بتتشال، وخصائص القناة بتتجمّد بعد الإنشاء. */
    private const val OLD_CHANNEL_ID = "casherk_alerts"

    /** الاختصار المربوط بالإشعار: أندرويد ١١+ مش بيعرض بالونة من غيره. */
    const val SHORTCUT_ID = "casherk_alerts"

    /** الإشعار بيودّي على شاشة «محتاج مراجعة» مباشرة. */
    const val EXTRA_REVIEW = "ody_review"

    /** معرّف الإشعار الواحد المجمّع: ثابت عشان التحديث يعدّل في مكانه. */
    const val REVIEW_ID = 4100

    private const val PREF_KEY = "alert_baseline"
    /** بصمة آخر إشعار اتعرض فعليًا (عشان نحترم إن المستخدم شاله). */
    private const val PREF_POSTED = "alert_posted_hash"

    /** اللي بنقارن عليه: أوراق مستنية، أصناف ناقصة (بالاسم للعرض)، وحالات طلبات التوريد. */
    data class Baseline(
        val submittedIds: Set<String>,
        val lowIds: Set<String>,
        val lowNames: Map<String, String>,
        val poStates: Map<String, String>,
        val poNumbers: Map<String, String>,
    )

    data class Alert(val notifId: Int, val kind: Kind, val title: String, val body: String)

    /** اللي محتاج مراجعة دلوقتي — منه بتتبني الفقاعة الواحدة. */
    data class Review(
        val lowCount: Int,
        val stocktakeCount: Int,
        val poOpenCount: Int,
        val lowNames: List<String>,
    ) {
        val total: Int get() = lowCount + stocktakeCount + poOpenCount
        val empty: Boolean get() = total == 0
    }

    /** حساب اللي محتاج مراجعة من اللقطة — نقي عشان يتختبر. */
    fun reviewOf(b: Baseline): Review = Review(
        lowCount = b.lowIds.size,
        stocktakeCount = b.submittedIds.size,
        poOpenCount = b.poStates.count { (_, st) -> st != "received" },
        lowNames = b.lowIds.mapNotNull { b.lowNames[it] },
    )

    /** عنوان الفقاعة الواحدة. */
    fun reviewTitle(r: Review): String = when {
        r.empty -> "مفيش حاجة محتاجة مراجعة"
        r.total == 1 -> "فيه حاجة واحدة محتاجة مراجعتك"
        r.total == 2 -> "فيه حاجتين محتاجين مراجعتك"
        r.total <= 10 -> "فيه ${r.total} حاجات محتاجة مراجعتك"
        else -> "فيه ${r.total} حاجة محتاجة مراجعتك"
    }

    /** سطر التفصيل: «٣ أصناف ناقصة · ورقة جرد مستنية · طلب توريد مفتوح». */
    fun reviewBody(r: Review): String {
        val parts = mutableListOf<String>()
        if (r.lowCount > 0) {
            val names = r.lowNames.take(3).joinToString("، ")
            parts.add(
                if (names.isBlank()) "${r.lowCount} صنف ناقص"
                else "${r.lowCount} صنف ناقص (${names}${if (r.lowCount > 3) " وغيرهم" else ""})",
            )
        }
        if (r.stocktakeCount > 0) parts.add(if (r.stocktakeCount == 1) "ورقة جرد مستنية" else "${r.stocktakeCount} أوراق جرد مستنية")
        if (r.poOpenCount > 0) parts.add(if (r.poOpenCount == 1) "طلب توريد مفتوح" else "${r.poOpenCount} طلبات توريد مفتوحة")
        return parts.joinToString(" · ")
    }

    /** بصمة المحتوى: بنستخدمها عشان لو المستخدم شال الفقاعة منزعجوش تاني بنفس المحتوى. */
    fun reviewHash(r: Review): String = "${r.lowCount}/${r.stocktakeCount}/${r.poOpenCount}"

    /** المقارنة نقية من غير أندرويد عشان تتختبر بسهولة. أساس فاضي (أول مرة) = مفيش إشعارات. */
    fun diffPure(old: Baseline?, new: Baseline): List<Alert> {
        if (old == null) return emptyList()
        val alerts = mutableListOf<Alert>()
        val newSubmitted = new.submittedIds - old.submittedIds
        if (newSubmitted.isNotEmpty()) {
            alerts.add(Alert(REVIEW_ID, Kind.STOCKTAKE, "جرد مستني مراجعة", "${newSubmitted.size} ورقة جرد جديدة مستنية مراجعتك"))
        }
        val newLow = new.lowIds - old.lowIds
        if (newLow.isNotEmpty()) {
            val names = newLow.mapNotNull { new.lowNames[it] }.take(3)
            val suffix = if (newLow.size > 3) " وغيرهم" else ""
            alerts.add(Alert(REVIEW_ID, Kind.LOW_STOCK, "نواقص في المخزون", "${newLow.size} صنف نزل تحت الحد الأدنى: ${names.joinToString("، ")}$suffix"))
        }
        val poChanged = new.poStates.filter { (id, st) -> old.poStates[id] != st }
        if (poChanged.isNotEmpty()) {
            val body = if (poChanged.size == 1) {
                val (id, st) = poChanged.entries.first()
                "طلب ${new.poNumbers[id] ?: ""} بقى ${poStatusLabel(st)}"
            } else "${poChanged.size} طلبات توريد اتحدّثت"
            alerts.add(Alert(REVIEW_ID, Kind.PO, "تحديث طلب توريد", body))
        }
        return alerts
    }

    private fun poStatusLabel(status: String) = when (status) {
        "draft" -> "مسودة"
        "sent" -> "اتبعت"
        "partial" -> "استلام جزئي"
        "received" -> "اتستلم"
        else -> status
    }

    /** مواصفات القناة كنوع نقي عشان تتختبر من غير أندرويد. */
    data class ChannelSpec(
        val id: String,
        val name: String,
        val importance: Int,
        val sound: Boolean,
        val vibrate: Boolean,
        val bubbles: Boolean,
    )

    /** أهمية عالية (4) = صوت + ظهور على الشاشة. الرقم مكتوب عشان الاختبار النقي ما يحتاجش أندرويد. */
    private const val IMPORTANCE_HIGH = 4

    fun channelSpec(): ChannelSpec = ChannelSpec(
        id = CHANNEL_ID, name = "تنبيهات اودي كاش", importance = IMPORTANCE_HIGH,
        sound = true, vibrate = true, bubbles = true,
    )

    /** صوت التنبيه: نغمة قصيرة مدمجة في التطبيق عشان تتعرف من غير ما يبص على الشاشة. */
    fun soundUri(context: Context): Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.ody_alert}")

    fun ensureChannel(context: Context) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { mgr.deleteNotificationChannel(OLD_CHANNEL_ID) }
        if (mgr.getNotificationChannel(CHANNEL_ID) == null) createChannel(mgr, channelSpec(), soundUri(context))
        shortcutReady(context)
    }

    private fun createChannel(mgr: NotificationManager, spec: ChannelSpec, sound: Uri) {
        val ch = NotificationChannel(spec.id, spec.name, spec.importance).apply {
            description = "كل اللي محتاج مراجعة: نواقص وجرد وطلبات توريد"
            if (spec.sound) {
                val attrs = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .build()
                setSound(sound, attrs)
            } else {
                setSound(null, null)
            }
            enableVibration(spec.vibrate)
            setShowBadge(true)
            if (Build.VERSION.SDK_INT >= 29) setAllowBubbles(spec.bubbles)
        }
        mgr.createNotificationChannel(ch)
    }

    private fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** الإشعارات مقفولة للتطبيق (من النظام أو من القناة) — بنقولها للمستخدم بدل ما يفضل يستنى فقاعة مش جاية. */
    fun notificationsBlocked(context: Context): Boolean {
        if (!canNotify(context)) return true
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!mgr.areNotificationsEnabled()) return true
        val ch = mgr.getNotificationChannel(CHANNEL_ID)
        return ch != null && ch.importance == NotificationManager.IMPORTANCE_NONE
    }

    /** قرار النشر — نقي عشان يتختبر: نعرض؟ ولا ساكت؟ */
    enum class Action { NONE, POST }

    /**
     * [changed] فيه جديد؟ [showing] الإشعار معروض دلوقتي؟ [postedHash] بصمة آخر إشعار اتعرض.
     *
     * القاعدة اللي اتصلحت (سبب إن الفقاعة مظهرتش عند عمرو): الإشعار بيتعرض **أول ما يبقى
     * فيه حاجة محتاجة مراجعة**، مش بس لما يحصل تغيير. قبل كده كان أول تشغيل بعد التثبيت
     * بيسجّل «اتشالت» وما يبعتش حاجة خالص لحد ما الأرقام تتغيّر.
     */
    fun decide(hasReview: Boolean, changed: Boolean, showing: Boolean, postedHash: String?, hash: String): Action {
        if (!hasReview) return Action.NONE
        if (changed) return Action.POST          // فيه جديد: اعرض وصوّت
        if (showing) return Action.NONE          // معروض ولسه ما اتغيّرش: منزعجش تاني
        if (postedHash == hash) return Action.NONE   // اتعرض قبل كده والمستخدم شاله: نحترمه لحد ما يحصل جديد
        return Action.POST                        // أول مرة (تثبيت جديد) أو بعد ما الأرقام رجعت: اعرض
    }

    /**
     * بيقارن باللي اتشاف قبل كده، ويحدّث **الإشعار الواحد** اللي فيه كل حاجة محتاجة مراجعة.
     * بيشتغل من التطبيق وهو مفتوح ومن فحص الخلفية.
     */
    fun checkAndNotify(context: Context, new: Baseline) {
        val prefs = context.getSharedPreferences("shopinfo", Context.MODE_PRIVATE)
        val old = prefs.getString(PREF_KEY, null)?.let { baselineFromJson(it) }
        val alerts = diffPure(old, new)
        prefs.edit().putString(PREF_KEY, baselineToJson(new)).apply()
        if (!canNotify(context)) return

        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val review = reviewOf(new)
        if (review.empty) {
            // خلصت المراجعة: الإشعار والفقاعة بيتشالوا
            runCatching { mgr.cancel(REVIEW_ID) }
            prefs.edit().remove(PREF_POSTED).apply()
            return
        }
        val hash = reviewHash(review)
        val showing = runCatching {
            mgr.activeNotifications.any { it.id == REVIEW_ID && it.packageName == context.packageName }
        }.getOrDefault(false)
        val action = decide(
            hasReview = true,
            changed = alerts.isNotEmpty(),
            showing = showing,
            postedHash = prefs.getString(PREF_POSTED, null),
            hash = hash,
        )
        android.util.Log.i("OdyAlerts", "قرار الإشعار: $action (جديد=${alerts.isNotEmpty()} معروض=$showing بصمة=$hash)")
        if (action == Action.NONE) return
        prefs.edit().putString(PREF_POSTED, hash).apply()
        ensureChannel(context)
        post(context, review, ring = true)
    }

    /** ينشر الإشعار الواحد (بنفس المعرّف) — بيتنادى من المزامنة ومن زرار التجربة. */
    fun post(context: Context, review: Review, ring: Boolean) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(context)
        val tap = PendingIntent.getActivity(
            context, REVIEW_ID, reviewIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val b = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(context.applicationInfo.icon)
            .setContentTitle(reviewTitle(review))
            .setContentText(reviewBody(review))
            .setStyle(NotificationCompat.BigTextStyle().bigText(reviewBody(review)))
            .setAutoCancel(true)
            .setContentIntent(tap)
            .setOnlyAlertOnce(!ring)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        // البالونة بتحتاج: قناة بتسمح بالبالونات + اختصار ديناميكي مربوط + setShortcutId على الإشعار.
        val bubbleOk = policyFor(Kind.LOW_STOCK).bubble && Build.VERSION.SDK_INT >= 29 && shortcutReady(context)
        if (bubbleOk) {
            bubbleFor(context, tap)?.let {
                b.setShortcutId(SHORTCUT_ID)
                b.setBubbleMetadata(it)
            }
        }
        android.util.Log.i("OdyAlerts", "نشر الإشعار: فقاعة=$bubbleOk قناة=$CHANNEL_ID اختصار=$SHORTCUT_ID")
        runCatching { mgr.notify(REVIEW_ID, b.build()) }
    }

    /** زرار «جرّب الإشعار» في «حول»: ينشر نفس الإشعار فورًا عشان عمرو يتأكد بعينه إن الفقاعة بتظهر. */
    fun postTest(context: Context, review: Review) {
        val sample = if (review.empty) Review(lowCount = 2, stocktakeCount = 1, poOpenCount = 0, lowNames = listOf("شاي", "سكر")) else review
        post(context, sample, ring = true)
    }

    /** إلغاء الإشعار/الفقاعة (بيتنادى لما مفيش حاجة محتاجة مراجعة). */
    fun clear(context: Context) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { mgr.cancel(REVIEW_ID) }
    }

    /** دوسة الفقاعة: شاشة «محتاج مراجعة» على طول. */
    private fun reviewIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_REVIEW, true)
        }

    /** بيانات البالونة (أندرويد ١٠+). فشلها = إشعار عادي، مش كراش. */
    private fun bubbleFor(context: Context, tap: PendingIntent): NotificationCompat.BubbleMetadata? {
        if (Build.VERSION.SDK_INT < 29) return null
        return runCatching {
            NotificationCompat.BubbleMetadata.Builder(tap, IconCompat.createWithResource(context, context.applicationInfo.icon))
                .setDesiredHeight(360)
                .setAutoExpandBubble(true)
                .setSuppressNotification(false)
                .build()
        }.getOrNull()
    }

    /**
     * اختصار ديناميكي مربوط بالإشعار. أندرويد ١١+ بيرفض يعرض البالونة لو الإشعار
     * مش مربوط باختصار، فبنرجّع false لو الاختصار مش موجود وبنبعت إشعار عادي.
     */
    private fun shortcutReady(context: Context): Boolean = runCatching {
        val has = ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_DYNAMIC)
            ?.any { it.id == SHORTCUT_ID } == true
        if (has) {
            true
        } else {
            val sc = ShortcutInfoCompat.Builder(context, SHORTCUT_ID)
                .setShortLabel("محتاج مراجعة")
                .setLongLabel("محتاج مراجعة — اودي كاش")
                .setIcon(IconCompat.createWithResource(context, context.applicationInfo.icon))
                .setIntent(
                    Intent(context, MainActivity::class.java).apply {
                        action = Intent.ACTION_VIEW
                        putExtra(EXTRA_REVIEW, true)
                    },
                )
                .setLongLived(true)
                .setCategories(setOf("android.shortcut.conversation"))
                .build()
            val pushed = ShortcutManagerCompat.pushDynamicShortcut(context, sc)
            val now = ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_DYNAMIC)
                ?.any { it.id == SHORTCUT_ID } == true
            android.util.Log.i("OdyAlerts", "اختصار الفقاعة: push=$pushed موجود=$now")
            now
        }
    }.getOrDefault(false)

    private fun baselineToJson(b: Baseline): String {
        val o = JSONObject()
        o.put("submitted", org.json.JSONArray(b.submittedIds.toList()))
        o.put("low", org.json.JSONArray(b.lowIds.toList()))
        o.put("lowNames", JSONObject(b.lowNames))
        o.put("poStates", JSONObject(b.poStates))
        o.put("poNumbers", JSONObject(b.poNumbers))
        return o.toString()
    }

    private fun baselineFromJson(text: String): Baseline? = runCatching {
        val o = JSONObject(text)
        fun strSet(name: String) = o.optJSONArray(name)?.let { arr -> (0 until arr.length()).map { arr.getString(it) }.toSet() } ?: emptySet()
        fun strMap(name: String) = o.optJSONObject(name)?.let { obj -> obj.keys().asSequence().associateWith { obj.getString(it) } } ?: emptyMap()
        Baseline(strSet("submitted"), strSet("low"), strMap("lowNames"), strMap("poStates"), strMap("poNumbers"))
    }.getOrNull()
}
