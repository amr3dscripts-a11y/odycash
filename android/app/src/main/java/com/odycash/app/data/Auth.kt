package com.odycash.app.data

import android.content.Context
import androidx.browser.customtabs.CustomTabsIntent
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * ربط حساب جوجل بنفس نمط تطبيق سطح المكتب: تدفق OAuth لتطبيق مثبّت
 * (متصفح + منفذ محلي على الجهاز نفسه + PKCE) بنفس معرّف العميل، بدون سر عميل.
 * نفس المعرّف = نفس الهوية عند درايف، فيرى التطبيق ملفات النسخ التي أنشأها
 * تطبيق الكمبيوتر ضمن صلاحية drive.file.
 */
class Auth(
    context: Context,
    private val clientId: String,
    private val clientSecret: String = "",
    private val scope: String = SCOPE,
    private val prefsName: String = "auth",
) {
    /** جوجل رجّعنا من المتصفح برفض (مش كود): بنحوّله لرسالة عربية واضحة بدل «انتهت المهلة». */
    class OAuthReject(val code: String, val desc: String) : Exception(code)

    private fun secretParam(): String =
        if (clientSecret.isBlank()) "" else "&client_secret=${enc(clientSecret)}"

    private val prefs: android.content.SharedPreferences = openPrefs(context)

    private fun createPrefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        prefsName,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    /** لو التخزين المشفّر اتبوّظ (مفتاح الجهاز اتغيّر) نمسحه ونبدأ نظيف بدل ما التطبيق يقفل؛ المستخدم يربط الحساب تاني. */
    private fun openPrefs(context: Context): android.content.SharedPreferences =
        try {
            createPrefs(context)
        } catch (e: Exception) {
            runCatching { context.deleteSharedPreferences(prefsName) }
            runCatching {
                java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                    .deleteEntry("_androidx_security_master_key_")
            }
            createPrefs(context)
        }

    private var cachedToken: String? = null
    private var cachedTokenExpiry = 0L

    val isConnected: Boolean get() = !prefs.getString("refresh", null).isNullOrBlank()

    /** الصلاحيات اللي جوجل رجّعتها وقت الربط (للتشخيص). null لو الربط اتعمل قبل التخزين ده. */
    fun grantedScopes(): String? = prefs.getString("granted_scope", null)

    /** يفتح صفحة دخول جوجل في تبويب مخصص وينتظر العودة على منفذ محلي. يرجع رسالة خطأ أو null. */
    suspend fun signIn(context: Context): String? = withContext(Dispatchers.IO) {
        var stage = "تجهيز الطلب"
        runCatching {
            val server = ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))
            try {
                server.soTimeout = 180_000
                val port = server.localPort
                val redirect = "http://127.0.0.1:$port"
                val verifier = randomUrlSafe(64)
                val challenge = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.UTF_8)))
                val url = "https://accounts.google.com/o/oauth2/v2/auth?" +
                    "client_id=${enc(clientId)}" +
                    "&redirect_uri=${enc(redirect)}" +
                    "&response_type=code" +
                    "&scope=${enc(scope)}" +
                    "&access_type=offline&prompt=consent" +
                    "&code_challenge=${enc(challenge)}&code_challenge_method=S256"
                stage = "فتح صفحة جوجل"
                withContext(Dispatchers.Main) {
                    CustomTabsIntent.Builder().build().launchUrl(context, android.net.Uri.parse(url))
                }
                stage = "انتظار الرجوع من المتصفح (حتى 180 ثانية)"
                val (code, granted) = awaitCode(server)
                    ?: return@runCatching error("انتهت مهلة تسجيل الدخول")
                stage = "تبديل الكود بتوكن (oauth2.googleapis.com)"
                exchangeCode(code, verifier, redirect)
                if (scopeMissing(granted, scope)) {
                    // الموافقة الجزئية: جوجل رجّعت كود لكن من غير صلاحية درايف — نمسح المحفوظ ونقول له يعلّم الصلاحية
                    prefs.edit().clear().apply()
                    cachedToken = null
                    error("الربط ناقص: جوجل ما أعطتش صلاحية الوصول لدرايف. في شاشة الموافقة لازم تعلّم على «جوجل درايف» (أو «تحديد الكل») قبل المتابعة. جرّب الربط مرة تانية.")
                }
                prefs.edit().putString("granted_scope", granted).apply()
            } finally {
                runCatching { server.close() }
            }
            null
        }.fold(
            onSuccess = { null },
            onFailure = { e ->
                val base = e.message ?: "تعذّر الربط بحساب جوجل"
                val isTimeout = e is java.net.SocketTimeoutException && stage.startsWith("انتظار")
                if (e is OAuthReject) oauthErrorArabic(e.code, e.desc) + "\n[تشخيص] المرحلة: $stage"
                else if (isTimeout) "$base\n[تشخيص] المرحلة: $stage\nانتهت مهلة الانتظار: المتصفح لم يرجع الكود للتطبيق. لو المتصفح كتب «This site can't be reached» فالتطبيق اتقفل في الخلفية — افتحه وجرّب تاني بسرعة بعد الموافقة."
                else if (e is java.net.UnknownHostException) {
                    "الموبايل مش قادر يوصل لأسماء جوجل (مشكلة DNS).\n" +
                        "جرّب بالترتيب:\n" +
                        "1. الإعدادات ← الاتصال ← Private DNS ← خليه Off أو Automatic\n" +
                        "2. اقفل أي VPN أو مانع إعلانات\n" +
                        "3. جرّب بيانات الموبايل لو الواي فاي مش شغال، أو العكس\n" +
                        "4. أعد تشغيل الموبايل وجرّب تاني\n\n" +
                        "[تشخيص] المرحلة: $stage\nالاستثناء: ${e.javaClass.name}\n" + diagnose()
                } else "$base\n[تشخيص] المرحلة: $stage\nالاستثناء: ${e.javaClass.name}\n" + diagnose()
            },
        )
    }

    /** ترجمة أكواد أخطاء جوجل أووث لعربي واضح، مع نص جوجل الأصلي عشان يتصوّر ويتبعت لنا. */
    private fun oauthErrorArabic(code: String, desc: String): String {
        val ar = when (code) {
            "access_denied" -> "جوجل رفض الدخول. السبب الشائع: التطبيق لسه «في الاختبار» في مشروع جوجل وحسابك مش ضمن المستخدمين التجريبيين (Test users) — أو اتضغط إلغاء في المتصفح. لو ظهرت صفحة «التطبيق لم يتم التحقق منه» اضغط «متقدم» ثم «متابعة»."
            "invalid_client" -> "بيانات عميل جوجل (client id/secret) غير صحيحة. راجع نسخ المعرّف والسر من مشروع جوجل."
            "invalid_grant" -> "جوجل رفض الطلب. لو التطبيق «في الاختبار» عند جوجل فالصلاحية تعيش ٧ أيام فقط — افك الربط واربط من جديد."
            "redirect_uri_mismatch", "unauthorized_client" -> "نوع العميل في مشروع جوجل غير مناسب للموبايل: يجب أن يكون «تطبيق سطح مكتب» (Desktop app)."
            "invalid_scope" -> "الصلاحية المطلوبة غير مسجلة في شاشة الموافقة في مشروع جوجل."
            else -> "جوجل رفض الربط ($code)."
        }
        return if (desc.isBlank()) ar else "$ar\n[Google] $desc"
    }

    /** تشخيص مؤقت: يحلّل ويتصل بكل مضيف ويرجع نص الاستثناء الحقيقي لكل خطوة. */
    private fun diagnose(): String = buildString {
        for (host in listOf("google.com", "oauth2.googleapis.com", "www.googleapis.com")) {
            append("\n$host\n")
            val t0 = System.currentTimeMillis()
            try {
                val addrs = java.net.InetAddress.getAllByName(host).joinToString { it.hostAddress ?: "?" }
                append("  DNS ok (${System.currentTimeMillis() - t0}ms): $addrs\n")
            } catch (e: Throwable) {
                append("  DNS فشل (${System.currentTimeMillis() - t0}ms): ${e.javaClass.simpleName}: ${e.message}\n")
                continue
            }
            val t1 = System.currentTimeMillis()
            try {
                val c = URL("https://$host/").openConnection() as HttpURLConnection
                c.connectTimeout = 8_000
                c.readTimeout = 8_000
                c.instanceFollowRedirects = false
                val code = c.responseCode
                c.disconnect()
                append("  HTTPS ok (${System.currentTimeMillis() - t1}ms): HTTP $code\n")
            } catch (e: Throwable) {
                append("  HTTPS فشل (${System.currentTimeMillis() - t1}ms): ${e.javaClass.simpleName}: ${e.message}\n")
            }
        }
    }

    /** يرجع (الكود، الصلاحيات المتفق عليها فعليًا) — جوجل بتبعت scope في الرجوع مع الموافقة الجزئية. */
    private fun awaitCode(server: ServerSocket): Pair<String, String?>? {
        val socket = server.accept()
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val requestLine = reader.readLine() ?: return null
            // GET /?code=...&scope=... HTTP/1.1
            val path = requestLine.split(" ").getOrNull(1) ?: return null
            val params = path.substringAfter('?', "").split("&").mapNotNull {
                val kv = it.split("=", limit = 2)
                if (kv.size == 2) kv[0] to java.net.URLDecoder.decode(kv[1], Charsets.UTF_8) else null
            }.toMap()
            val code = params["code"]
            val html = if (code != null) "تم الربط بنجاح. ارجع إلى التطبيق."
                else "لم يصل كود الربط: ${params["error"] ?: "خطأ غير معروف"} ${params["error_description"] ?: ""}"
            val body = "<meta charset=\"utf-8\"><body style=\"font-family:sans-serif;text-align:center;padding:60px\">$html</body>"
                .toByteArray(Charsets.UTF_8)
            val out = OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)
            out.write("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n")
            out.flush()
            socket.getOutputStream().write(body)
            socket.getOutputStream().flush()
            if (code == null) throw OAuthReject(params["error"] ?: "unknown", params["error_description"] ?: "")
            return code to params["scope"]
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun exchangeCode(code: String, verifier: String, redirect: String) {
        val body = "client_id=${enc(clientId)}&code=${enc(code)}" +
            "&code_verifier=${enc(verifier)}&redirect_uri=${enc(redirect)}" +
            secretParam() + "&grant_type=authorization_code"
        val resp = JSONObject(postWithRetry(TOKEN_URL, body))
        val errCode = resp.optString("error")
        if (errCode.isNotBlank()) error(oauthErrorArabic(errCode, resp.optString("error_description")))
        val refresh = resp.optString("refresh_token")
        if (refresh.isBlank()) error("جوجل وافق لكن لم يرجّع صلاحية دائمة (refresh token). جرّب مرة أخرى، ولو تكرر افك الربط من حسابك في جوجل واربط من جديد.")
        prefs.edit().putString("refresh", refresh).apply()
        cachedToken = resp.optString("access_token").ifBlank { null }
        cachedTokenExpiry = System.currentTimeMillis() + resp.optLong("expires_in", 3000) * 1000
    }

    /** توكن وصول صالح (يُحدَّث تلقائياً). يجب استدعاؤه خارج الخيط الرئيسي. */
    fun accessToken(): String {
        val now = System.currentTimeMillis()
        cachedToken?.let { if (now < cachedTokenExpiry - 60_000) return it }
        val refresh = prefs.getString("refresh", null) ?: error("الحساب غير مربوط")
        val resp = JSONObject(postWithRetry(TOKEN_URL, "client_id=${enc(clientId)}&refresh_token=${enc(refresh)}${secretParam()}&grant_type=refresh_token"))
        val token = resp.optString("access_token")
        if (token.isBlank()) {
            if (resp.optString("error") == "invalid_grant") {
                error("جوجل أنهى صلاحية الربط (بيحصل لو التطبيق عند جوجل لسه في وضع التجربة). اضغط «فك الربط» من الشريط العلوي ثم اربط الحساب تاني.")
            }
            error("تعذّر تجديد الربط مع جوجل (${resp.optString("error").ifBlank { "خطأ غير معروف" }}). حاول تاني، ولو تكرر أعد ربط الحساب.")
        }
        cachedToken = token
        cachedTokenExpiry = now + resp.optLong("expires_in", 3000) * 1000
        return token
    }

    /** فك الربط: إلغاء الصلاحية عند جوجل (أفضل جهد) ومسح المحفوظ. */
    suspend fun signOut() = withContext(Dispatchers.IO) {
        runCatching {
            prefs.getString("refresh", null)?.let {
                val conn = URL("https://oauth2.googleapis.com/revoke?token=${enc(it)}").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 15_000
                conn.readTimeout = 15_000
                conn.doOutput = true
                conn.outputStream.close()
                runCatching { conn.inputStream.close() }
                conn.disconnect()
            }
        }
        prefs.edit().clear().apply()
        cachedToken = null
    }

    companion object {
        private const val SCOPE = "https://www.googleapis.com/auth/drive.file"
        /** صلاحية مجلد كاشيرك المخفي (appDataFolder). */
        const val SCOPE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
        private const val TOKEN_URL = "https://oauth2.googleapis.com/token"

        fun enc(s: String): String = URLEncoder.encode(s, Charsets.UTF_8)

        /** جوجل بترجع الصلاحيات المتفق عليها فعليًا في الرجوع؛ لو ناقصة صلاحية درايف الربط بينجح شكليًا ويفشل بعدين بـ 403. */
        internal fun scopeMissing(granted: String?, required: String): Boolean =
            granted != null && granted.split(' ').filter { it.isNotBlank() }.none { it == required }

        /**
         * نفس post لكن بإعادة محاولة تلقائية عند أخطاء الشبكة العابرة فقط
         * (انقطاع الاتصال/مشكلة DNS لحظية): ٣ محاولات بفاصل متزايد. ردود جوجل
         * نفسها (٤٠٠/٥٠٠) بترجع من أول مرة لأنها إجابة نهائية مش مشكلة شبكة.
         */
        internal fun postWithRetry(url: String, body: String, attempts: Int = 3, backoffMs: Long = 1500): String {
            var last: java.io.IOException? = null
            repeat(attempts) { i ->
                try {
                    return post(url, body)
                } catch (e: java.io.IOException) {
                    last = e
                    if (i < attempts - 1) Thread.sleep(backoffMs * (i + 1))
                }
            }
            throw last!!
        }

        private fun post(url: String, body: String): String {
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = "POST"
                conn.connectTimeout = 20_000
                conn.readTimeout = 20_000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }

        fun randomUrlSafe(len: Int): String {
            val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"
            val r = SecureRandom()
            return buildString(len) { repeat(len) { append(chars[r.nextInt(chars.length)]) } }
        }
    }
}
