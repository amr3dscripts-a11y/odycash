package com.odycash.app.core

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** تحديث التطبيق من قناة odycash-updates: مانيفست latest.json على Pages، وملفات الـ APK في Releases. */
object Updater {
    const val MANIFEST_URL = "https://amr3dscripts-a11y.github.io/odycash-updates/latest.json"

    data class Info(
        val versionCode: Int,
        val versionName: String,
        val url: String,
        val sha256: String,
        val size: Long,
        val notes: String,
    )

    /** app = "odycash". يرجع null لو المانيفست بايظ أو مفيش قسم للتطبيق. */
    fun parseManifest(text: String, app: String): Info? = runCatching {
        val o = JSONObject(text).optJSONObject(app) ?: return null
        Info(
            o.getInt("versionCode"),
            o.optString("versionName"),
            o.getString("url"),
            o.getString("sha256"),
            o.optLong("size"),
            o.optString("notes"),
        )
    }.getOrNull()

    fun isNewer(info: Info, currentVc: Int) = info.versionCode > currentVc

    fun sha256Hex(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { ins ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun fetchManifest(app: String): Info? = runCatching {
        val conn = URL(MANIFEST_URL).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            if (conn.responseCode !in 200..299) return null
            parseManifest(String(conn.inputStream.use { it.readBytes() }, Charsets.UTF_8), app)
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    /** ينزّل الـ APK ويتحقق من الحجم وبصمة SHA-256. يرمي Exception برسالة عربية لو حاجة غلط. */
    fun download(info: Info, dest: File, onProgress: (Int) -> Unit) {
        val conn = URL(info.url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 60_000
            if (conn.responseCode !in 200..299) error("السيرفر رد بخطأ (${conn.responseCode})")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.size
            dest.parentFile?.mkdirs()
            var done = 0L
            conn.inputStream.use { ins ->
                dest.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = ins.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) onProgress(((done * 100) / total).toInt().coerceIn(0, 100))
                    }
                }
            }
            if (info.size > 0 && done != info.size) error("الملف نزل ناقص، جرب تاني")
            if (!sha256Hex(dest).equals(info.sha256, ignoreCase = true)) error("الملف نزل بايظ، جرب تاني")
        } finally {
            conn.disconnect()
        }
    }

    /** أمر التثبيت: أندرويد بيعرض تأكيد التثبيت بضغطة واحدة (شرط النظام). */
    fun installIntent(context: Context, apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", apk)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
