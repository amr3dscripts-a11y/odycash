package com.odycash.app.core

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** حالة التحقق من التحديث وتنزيله. الواجهة بتقراها مباشرة. */
class UpdateState(private val context: Context, private val app: String) {
    /** idle / checking / available / downloading / ready / uptodate / failed */
    var phase by mutableStateOf("idle")
        private set
    var info by mutableStateOf<Updater.Info?>(null)
        private set
    var progress by mutableIntStateOf(0)
        private set
    var message by mutableStateOf("")
        private set

    private var apkFile: File? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var busy = false

    val currentVc: Int
        get() = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
        }.getOrDefault(0)

    val currentName: String
        get() = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        }.getOrDefault("")

    /** فحص صامت عند فتح التطبيق: مفيش نت أو مفيش تحديث = مفيش أي إزعاج. */
    fun auto() = check(manual = false)

    private var lastAutoMs = 0L

    /** فحص صامت عند الرجوع للتطبيق (من الـ Recent مثلًا): مرة كل 30 دقيقة على الأكتر. */
    fun autoThrottled(now: Long = System.currentTimeMillis()) {
        if (phase != "idle") return
        if (now - lastAutoMs < 30 * 60 * 1000L) return
        auto()
    }

    /** فحص يدوي من حول: بيعرض النتيجة دايمًا (تحديث موجود / أنت على آخر إصدار / فشل). */
    fun manual() = check(manual = true)

    private fun check(manual: Boolean) {
        if (busy) return
        lastAutoMs = System.currentTimeMillis()
        busy = true
        if (manual) phase = "checking"
        scope.launch {
            val i = Updater.fetchManifest(app)
            withContext(Dispatchers.Main) {
                when {
                    i != null && Updater.isNewer(i, currentVc) -> { info = i; phase = "available" }
                    manual && i == null -> { message = "مفيش نت دلوقتي، جرب بعدين"; phase = "failed" }
                    manual -> phase = "uptodate"
                    else -> phase = "idle"
                }
                busy = false
            }
        }
    }

    fun startDownload() {
        val i = info ?: return
        if (phase == "downloading") return
        phase = "downloading"
        progress = 0
        scope.launch {
            val dest = File(context.cacheDir, "updates/update.apk")
            try {
                Updater.download(i, dest) { p -> scope.launch(Dispatchers.Main) { progress = p } }
                withContext(Dispatchers.Main) { apkFile = dest; phase = "ready" }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { message = e.message ?: "التنزيل فشل"; phase = "failed" }
            }
        }
    }

    /** بيفتح مثبّت أندرويد؛ التأكيد بضغطة واحدة من المستخدم. */
    fun install() {
        val f = apkFile ?: return
        runCatching { context.startActivity(Updater.installIntent(context, f)) }
    }

    fun dismiss() { phase = "idle" }

    /** للاختبارات فقط: يضبط الحالة عشان لقطات الشاشة. */
    internal fun debugSet(p: String, i: Updater.Info? = null, prog: Int = 0) {
        info = i; progress = prog; phase = p
    }
}
