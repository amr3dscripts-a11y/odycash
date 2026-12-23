package com.amr3d.odycash.google

import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets.UTF_8
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** مفاتيح جوجل: بتتحط وقت البناء. لو فاضية الربط بيتقفل برسالة واضحة. */
object GoogleConfig {
    val clientId: String get() = BuildSecrets.CLIENT_ID.ifBlank { System.getenv("CASHERK_CLIENT_ID") ?: "" }
    val clientSecret: String get() = BuildSecrets.CLIENT_SECRET.ifBlank { System.getenv("CASHERK_CLIENT_SECRET") ?: "" }
    val configured: Boolean get() = clientId.isNotBlank() && clientSecret.isNotBlank()
    const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
}

internal fun enc(s: String): String = URLEncoder.encode(s, UTF_8)

/** تسجيل دخول جوجل لتطبيق سطح المكتب: متصفح + رد على 127.0.0.1 + PKCE. الـrefresh token بيتخزن في فولدر بيانات البرنامج. */
class GoogleAuth(private val dir: File) {
    private val http: HttpClient = HttpClient.newHttpClient()
    private val file = File(dir, "google.json")
    @Volatile private var access = ""
    @Volatile private var expiresAt = 0L

    private fun refreshToken(): String? = runCatching {
        Json.parseToJsonElement(file.readText()).jsonObject["refresh"]?.jsonPrimitive?.contentOrNull
    }.getOrNull()?.takeIf { it.isNotBlank() }

    fun linked(): Boolean = refreshToken() != null

    fun unlink() { runCatching { file.delete() }; access = ""; expiresAt = 0 }

    private fun tokenCall(form: Map<String, String>): JsonObject {
        val body = form.entries.joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }
        val req = HttpRequest.newBuilder(URI("https://oauth2.googleapis.com/token"))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body)).build()
        val r = http.send(req, HttpResponse.BodyHandlers.ofString())
        val o = runCatching { Json.parseToJsonElement(r.body()).jsonObject }.getOrElse { buildJsonObject {} }
        if (r.statusCode() !in 200..299) {
            val why = o["error_description"]?.jsonPrimitive?.contentOrNull ?: o["error"]?.jsonPrimitive?.contentOrNull ?: "HTTP ${r.statusCode()}"
            throw IllegalStateException(why)
        }
        return o
    }

    /** توكن وصول صالح (بيتجدد لوحده). بيرمي استثناء لو الحساب مش مربوط. */
    fun accessToken(): String {
        if (access.isNotBlank() && System.currentTimeMillis() < expiresAt - 60_000) return access
        val rt = refreshToken() ?: throw IllegalStateException("الحساب مش مربوط")
        val o = try {
            tokenCall(mapOf("client_id" to GoogleConfig.clientId, "client_secret" to GoogleConfig.clientSecret, "refresh_token" to rt, "grant_type" to "refresh_token"))
        } catch (e: IllegalStateException) {
            if (e.message?.contains("invalid_grant") == true || e.message?.contains("expired or revoked") == true) unlink()
            throw e
        }
        access = o["access_token"]!!.jsonPrimitive.content
        expiresAt = System.currentTimeMillis() + (o["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L) * 1000
        return access
    }

    /** يفتح المتصفح ويستنى موافقة المستخدم. بيرجّع null لو نجح، وإلا نص الخطأ. بيتنده من خيط خلفي. */
    fun login(timeoutSec: Long = 180): String? {
        if (!GoogleConfig.configured) return "النسخة دي اتبنت من غير مفاتيح جوجل"
        val rnd = SecureRandom()
        fun rand(n: Int): String = ByteArray(n).also { rnd.nextBytes(it) }.let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }
        val verifier = rand(48)
        val challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(UTF_8)))
        val state = rand(16)
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        val latch = CountDownLatch(1)
        val got = arrayOfNulls<String>(2) // [0]=code, [1]=error
        server.createContext("/") { ex ->
            val q = (ex.requestURI.rawQuery ?: "").split('&').filter { it.contains('=') }
                .associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), UTF_8) }
            if (q["code"] == null && q["error"] == null) {
                ex.sendResponseHeaders(404, -1); ex.close()
            } else {
                if (q["state"] == state && q["code"] != null) got[0] = q["code"] else got[1] = q["error"] ?: "رد غير متوقع من جوجل"
                val html = "<html><head><meta charset=\"utf-8\"><title>Odycash</title></head><body style=\"font-family:sans-serif;text-align:center;margin-top:80px\" dir=\"rtl\">" +
                    (if (got[0] != null) "<h2>تم الربط بنجاح</h2><p>ارجع لبرنامج اودي كاش، وتقدر تقفل الصفحة دي.</p>" else "<h2>الربط ماتمش</h2><p>ارجع للبرنامج وجرّب تاني.</p>") + "</body></html>"
                val bytes = html.toByteArray(UTF_8)
                ex.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
                ex.sendResponseHeaders(200, bytes.size.toLong())
                ex.responseBody.use { it.write(bytes) }
                latch.countDown()
            }
        }
        server.start()
        try {
            val redirect = "http://127.0.0.1:${server.address.port}"
            val url = "https://accounts.google.com/o/oauth2/v2/auth?client_id=${enc(GoogleConfig.clientId)}&redirect_uri=${enc(redirect)}" +
                "&response_type=code&scope=${enc(GoogleConfig.SCOPE)}&code_challenge=$challenge&code_challenge_method=S256" +
                "&access_type=offline&prompt=consent&state=$state"
            try { java.awt.Desktop.getDesktop().browse(URI(url)) } catch (e: Exception) { return "مش قادر يفتح المتصفح: ${e.message}" }
            if (!latch.await(timeoutSec, TimeUnit.SECONDS)) return "الوقت خلص قبل ما توافق في المتصفح"
            val code = got[0] ?: return "جوجل رجّعت: ${got[1]}"
            val o = tokenCall(mapOf(
                "code" to code, "client_id" to GoogleConfig.clientId, "client_secret" to GoogleConfig.clientSecret,
                "redirect_uri" to redirect, "grant_type" to "authorization_code", "code_verifier" to verifier,
            ))
            val rt = o["refresh_token"]?.jsonPrimitive?.contentOrNull ?: return "جوجل ماسلّمتش مفتاح الاستمرار، جرّب تاني"
            access = o["access_token"]!!.jsonPrimitive.content
            expiresAt = System.currentTimeMillis() + (o["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L) * 1000
            dir.mkdirs()
            file.writeText(buildJsonObject { put("refresh", rt) }.toString())
            return null
        } catch (e: Exception) {
            return e.message ?: "فشل غير معروف"
        } finally {
            server.stop(0)
        }
    }
}
