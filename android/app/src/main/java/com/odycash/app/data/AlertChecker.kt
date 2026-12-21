package com.odycash.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import org.json.JSONObject

/**
 * تنبيهات كاشيرك: بيقارن آخر لقطة باللي اتشاف المرة اللي فاتت، ويبعت إشعار
 * منسدل لما يلاقي (جرد مستني مراجعة / نواقص جديدة / تحديث في طلب توريد).
 * أول لقطة بتتحفظ كأساس من غير إشعارات عشان منزعجش المستخدم بتاريخ قديم.
 */
object AlertChecker {
    const val CHANNEL_ID = "casherk_alerts"
    private const val PREF_KEY = "alert_baseline"
    private const val ID_STOCKTAKE = 4101
    private const val ID_LOW = 4102
    private const val ID_PO = 4103

    /** اللي بنقارن عليه: أوراق مستنية، أصناف ناقصة (بالاسم للعرض)، وحالات طلبات التوريد. */
    data class Baseline(
        val submittedIds: Set<String>,
        val lowIds: Set<String>,
        val lowNames: Map<String, String>,
        val poStates: Map<String, String>,
        val poNumbers: Map<String, String>,
    )

    data class Alert(val notifId: Int, val title: String, val body: String)

    /** المقارنة نقية من غير أندرويد عشان تتختبر بسهولة. أساس فاضي (أول مرة) = مفيش إشعارات. */
    fun diffPure(old: Baseline?, new: Baseline): List<Alert> {
        if (old == null) return emptyList()
        val alerts = mutableListOf<Alert>()
        val newSubmitted = new.submittedIds - old.submittedIds
        if (newSubmitted.isNotEmpty()) {
            alerts.add(Alert(ID_STOCKTAKE, "جرد مستني مراجعة", "${newSubmitted.size} ورقة جرد جديدة مستنية مراجعتك"))
        }
        val newLow = new.lowIds - old.lowIds
        if (newLow.isNotEmpty()) {
            val names = newLow.mapNotNull { new.lowNames[it] }.take(3)
            val suffix = if (newLow.size > 3) " وغيرهم" else ""
            alerts.add(Alert(ID_LOW, "نواقص في المخزون", "${newLow.size} صنف نزل تحت الحد الأدنى: ${names.joinToString("، ")}$suffix"))
        }
        val poChanged = new.poStates.filter { (id, st) -> old.poStates[id] != st }
        if (poChanged.isNotEmpty()) {
            val body = if (poChanged.size == 1) {
                val (id, st) = poChanged.entries.first()
                "طلب ${new.poNumbers[id] ?: ""} بقى ${poStatusLabel(st)}"
            } else "${poChanged.size} طلبات توريد اتحدّثت"
            alerts.add(Alert(ID_PO, "تحديث طلب توريد", body))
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

    fun ensureChannel(context: Context) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
            mgr.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "تنبيهات اودي كاش", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "جرد مستني مراجعة ونواقص وتحديثات التوريد"
                },
            )
        }
    }

    private fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** قارن واحفظ الأساس الجديد وابعت إشعارات الفروق. بيشتغل من التطبيق وهو مفتوح ومن فحص الخلفية. */
    fun checkAndNotify(context: Context, new: Baseline) {
        val prefs = context.getSharedPreferences("shopinfo", Context.MODE_PRIVATE)
        val old = prefs.getString(PREF_KEY, null)?.let { baselineFromJson(it) }
        val alerts = diffPure(old, new)
        prefs.edit().putString(PREF_KEY, baselineToJson(new)).apply()
        if (alerts.isEmpty() || !canNotify(context)) return
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        for (a in alerts) {
            val tap = PendingIntent.getActivity(
                context, a.notifId,
                context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                } ?: Intent(),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val n = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(context.applicationInfo.icon)
                .setContentTitle(a.title)
                .setContentText(a.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(a.body))
                .setAutoCancel(true)
                .setContentIntent(tap)
                .build()
            runCatching { nm.notify(a.notifId, n) }
        }
    }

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
