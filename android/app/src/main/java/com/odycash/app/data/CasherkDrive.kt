package com.odycash.app.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * قراءة ملخص كاشيرك وقراءة/كتابة ملفات طلبات التوريد على درايف (REST مباشر).
 * كله داخل appDataFolder المخفي بتاع كاشيرك (صلاحية drive.appdata بمعرّف عميل كاشيرك).
 * الكتابة لملفات طلبات التوريد بس؛ ملف الملخص بيكتبه كاشيرك فقط، ومفيش حذف من الموبايل.
 */
class CasherkDrive(private val auth: Auth) {

    data class Remote(val id: String, val name: String, val modifiedTime: String)

    class Conflict : Exception("الطلب اتعدّل من جهاز تاني")

    fun findSummary(): Remote? =
        search("name='$SUMMARY_NAME' and trashed=false", 1).firstOrNull()

    fun readText(id: String): String = request("GET", "https://www.googleapis.com/drive/v3/files/$id?alt=media")

    /** إيميل الحساب المربوط فعلًا من درايف نفسه (للتشخيص). */
    fun accountEmail(): String {
        val resp = request("GET", "https://www.googleapis.com/drive/v3/about?fields=user")
        return JSONObject(resp).getJSONObject("user").optString("emailAddress")
    }

    /** بيانات الحساب المربوط: (الإيميل، لينك صورة الحساب). أفضل جهد — بيرجّع فاضي بدل ما يرمي. */
    fun accountProfile(): Pair<String, String> {
        val resp = request("GET", "https://www.googleapis.com/drive/v3/about?fields=user(emailAddress,photoLink)")
        val u = JSONObject(resp).optJSONObject("user") ?: return "" to ""
        return u.optString("emailAddress") to u.optString("photoLink")
    }

    /** تحميل صورة الحساب نفسها كـ bytes (أفضل جهد — null معناها نستخدم الأيقونة). */
    fun fetchPhotoBytes(url: String): ByteArray? {
        if (url.isBlank()) return null
        val conn = URL(url).openConnection() as HttpURLConnection
        return try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            conn.setRequestProperty("Authorization", "Bearer ${auth.accessToken()}")
            if (conn.responseCode !in 200..299) {
                null
            } else {
                val bytes = conn.inputStream.use { it.readBytes() }
                if (bytes.isEmpty() || bytes.size > 4_000_000) null else bytes
            }
        } catch (t: Throwable) {
            null
        } finally {
            conn.disconnect()
        }
    }

    /** تشخيص: كل الملفات الظاهرة في appDataFolder من غير فلترة اسم. */
    fun listAllFiles(pageSize: Int = 20): List<Remote> = search("trashed=false", pageSize)

    /** ملفات طلبات التوريد (الأحدث الأول). كاشيرك بيسميها casherk-po-<uuid>.json داخل appDataFolder. */
    fun listPoFiles(): List<Remote> =
        search("name contains '$PO_PREFIX' and trashed=false", 100)

    fun listCountFiles(): List<Remote> =
        search("name contains '$COUNT_PREFIX' and trashed=false", 100)

    fun listNewItemFiles(): List<Remote> =
        search("name contains '$NEWITEM_PREFIX' and trashed=false", 100)

    /** ملفات طلبات إضافة الموردين من الموبايل (الأحدث الأول). */
    fun listNewSupplierFiles(): List<Remote> =
        search("name contains '$NEWSUPPLIER_PREFIX' and trashed=false", 40)

    /** ينشئ ملف طلب مورد جديد (الويندوز هو اللي بيعتمده بعد كده وهو الكاتب الوحيد عليه). */
    fun createNewSupplier(reqId: String, json: String): String {
        val meta = JSONObject().put("name", "$NEWSUPPLIER_PREFIX$reqId.json").put("parents", org.json.JSONArray().put("appDataFolder"))
        val boundary = "odycash" + System.nanoTime()
        val body = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$json\r\n--$boundary--"
        val resp = request(
            "POST", "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id",
            body = body, contentType = "multipart/related; boundary=$boundary",
        )
        return JSONObject(resp).getString("id")
    }

    fun createNewItem(reqId: String, json: String): String {
        val meta = JSONObject().put("name", "$NEWITEM_PREFIX$reqId.json").put("parents", org.json.JSONArray().put("appDataFolder"))
        val boundary = "odycash" + System.nanoTime()
        val body = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$json\r\n--$boundary--"
        val resp = request(
            "POST", "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id",
            body = body, contentType = "multipart/related; boundary=$boundary",
        )
        return JSONObject(resp).getString("id")
    }

    fun createCount(countId: String, json: String): String {
        val meta = JSONObject().put("name", "$COUNT_PREFIX$countId.json").put("parents", org.json.JSONArray().put("appDataFolder"))
        val boundary = "odycash" + System.nanoTime()
        val body = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$json\r\n--$boundary--"
        val resp = request(
            "POST", "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id",
            body = body, contentType = "multipart/related; boundary=$boundary",
        )
        return JSONObject(resp).getString("id")
    }

    /** ملف عام بالاسم (heartbeat وغيره). */
    fun findFile(name: String): Remote? = search("name = '$name' and trashed=false", 1).firstOrNull()

    /** ردود كاشيرك على الأوامر (casherk-reply-<cmdId>.json). */
    fun listReplyFiles(): List<Remote> = search("name contains '$REPLY_PREFIX' and trashed=false", 60)

    /** أمر موقّع من الموبايل. بيتكتب مرة واحدة؛ كاشيرك بيرد في ملف reply وبيمسح الأمر. */
    fun createCmd(cmdId: String, json: String): String {
        val meta = JSONObject().put("name", "$CMD_PREFIX$cmdId.json").put("parents", org.json.JSONArray().put("appDataFolder"))
        val boundary = "odycash" + System.nanoTime()
        val body = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$json\r\n--$boundary--"
        val resp = request(
            "POST", "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id",
            body = body, contentType = "multipart/related; boundary=$boundary",
        )
        return JSONObject(resp).getString("id")
    }

    fun createCountApply(reqId: String, json: String): String {
        val meta = JSONObject().put("name", "$COUNTAPPLY_PREFIX$reqId.json").put("parents", org.json.JSONArray().put("appDataFolder"))
        val boundary = "odycash" + System.nanoTime()
        val body = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$json\r\n--$boundary--"
        val resp = request(
            "POST", "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id",
            body = body, contentType = "multipart/related; boundary=$boundary",
        )
        return JSONObject(resp).getString("id")
    }

    fun createPo(poId: String, json: String): String {
        val meta = JSONObject().put("name", "$PO_PREFIX$poId.json").put("parents", org.json.JSONArray().put("appDataFolder"))
        val boundary = "odycash" + System.nanoTime()
        val body = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$json\r\n--$boundary--"
        val resp = request(
            "POST", "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id",
            body = body, contentType = "multipart/related; boundary=$boundary",
        )
        return JSONObject(resp).getString("id")
    }

    /** ملف عداد أرقام الطلبات المشترك مع كاشيرك (casherk-po-counter.json). */
    fun findCounter(): Remote? =
        search("name = '$COUNTER_NAME' and trashed=false", 1).firstOrNull()

    fun createCounter(json: String): String {
        val meta = JSONObject().put("name", COUNTER_NAME).put("parents", org.json.JSONArray().put("appDataFolder"))
        val boundary = "odycash" + System.nanoTime()
        val body = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$json\r\n--$boundary--"
        val resp = request(
            "POST", "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id",
            body = body, contentType = "multipart/related; boundary=$boundary",
        )
        return JSONObject(resp).getString("id")
    }

    /** تحديث محتوى ملف موجود (الكتابة كاملة فوق القديم). PATCH عن طريق POST + override لأن HttpURLConnection ما بيدعمش PATCH. */
    fun updateFile(fileId: String, json: String) {
        request(
            "POST", "https://www.googleapis.com/upload/drive/v3/files/$fileId?uploadType=media&fields=id",
            body = json, contentType = "application/json; charset=UTF-8", override = "PATCH",
        )
    }

    /** تحديث محتوى ملف طلب موجود: اسم قديم لـ updateFile. */
    fun updatePo(fileId: String, json: String) = updateFile(fileId, json)

    /** مسح ملف نهائي من appDataFolder: جوجل مانعة النقل لسلة المهملات جوّا appDataFolder (notSupportedForAppDataFolderFiles)، فالحذف النهائي هو الطريقة الوحيدة. بيختفي من قوايم الجهازين مع أول تحديث. */
    fun deleteFile(fileId: String) {
        request("DELETE", "https://www.googleapis.com/drive/v3/files/$fileId")
    }

    private fun search(q: String, pageSize: Int): List<Remote> {
        val resp = request(
            "GET", "https://www.googleapis.com/drive/v3/files?q=${Auth.enc(q)}" +
                "&spaces=appDataFolder&fields=files(id,name,modifiedTime)&orderBy=modifiedTime%20desc&pageSize=$pageSize",
        )
        val a = JSONObject(resp).optJSONArray("files") ?: return emptyList()
        return (0 until a.length()).map {
            val f = a.getJSONObject(it)
            Remote(f.getString("id"), f.optString("name"), f.optString("modifiedTime"))
        }
    }

    private fun request(
        method: String, url: String, body: String? = null, contentType: String? = null, override: String? = null,
    ): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 20_000
            conn.readTimeout = 30_000
            conn.requestMethod = method
            conn.setRequestProperty("Authorization", "Bearer ${auth.accessToken()}")
            if (override != null) conn.setRequestProperty("X-HTTP-Method-Override", override)
            if (body != null) {
                conn.doOutput = true
                contentType?.let { conn.setRequestProperty("Content-Type", it) }
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) error(driveError(code, text))
            return text
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        /** رسالة خطأ درايف مع سبب جوجل نفسه (مختصر) عشان أي سكرين شوت يقولنا السبب الحقيقي. */
        internal fun driveError(code: Int, body: String): String {
            val reason = runCatching {
                JSONObject(body).optJSONObject("error")?.optString("message")
            }.getOrNull()?.take(140).orEmpty()
            val hint = when {
                code == 403 -> " — الصلاحية مرفوضة: افك الربط واربط تاني وتأكد من تعليم صلاحية جوجل درايف في شاشة الموافقة"
                code == 401 -> " — الربط انتهى: افك الربط واربط من جديد"
                else -> ""
            }
            return if (reason.isBlank()) "خطأ من درايف ($code)$hint" else "خطأ من درايف ($code): $reason$hint"
        }

        const val SUMMARY_NAME = "casherk-summary.json"
        const val PO_PREFIX = "casherk-po-"
        const val COUNT_PREFIX = "casherk-count-"
        const val COUNTAPPLY_PREFIX = "casherk-countapply-"
        const val NEWITEM_PREFIX = "casherk-newitem-"
        const val NEWSUPPLIER_PREFIX = "casherk-newsupplier-"
        const val CMD_PREFIX = "casherk-cmd-"
        const val REPLY_PREFIX = "casherk-reply-"
        const val HEARTBEAT_NAME = "casherk-heartbeat.json"
        const val COUNTER_NAME = "casherk-po-counter.json"
    }
}
