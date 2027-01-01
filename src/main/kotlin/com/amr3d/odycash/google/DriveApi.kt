package com.amr3d.odycash.google

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

/** جوجل درايف: مساحة appDataFolder المخفية بس (نفس اللي الموبايل بيشتغل عليها). */
class DriveApi(private val auth: GoogleAuth) {
    data class Remote(val id: String, val name: String, val modified: String)

    private val http: HttpClient = HttpClient.newHttpClient()
    private val ids = HashMap<String, String>()

    private fun send(builder: HttpRequest.Builder): String {
        val r = http.send(builder.header("Authorization", "Bearer ${auth.accessToken()}").build(), HttpResponse.BodyHandlers.ofString())
        if (r.statusCode() !in 200..299) throw IllegalStateException("Drive ${r.statusCode()}: ${r.body().take(160)}")
        return r.body()
    }

    fun list(q: String, pageSize: Int = 100): List<Remote> {
        val url = "https://www.googleapis.com/drive/v3/files?q=${enc(q)}&spaces=appDataFolder&fields=${enc("files(id,name,modifiedTime)")}&orderBy=${enc("modifiedTime desc")}&pageSize=$pageSize"
        val o = Json.parseToJsonElement(send(HttpRequest.newBuilder(URI(url)).GET())).jsonObject
        return o["files"]?.jsonArray?.map {
            val f = it.jsonObject
            Remote(f["id"]!!.jsonPrimitive.content, f["name"]!!.jsonPrimitive.content, f["modifiedTime"]?.jsonPrimitive?.contentOrNull ?: "")
        } ?: emptyList()
    }

    fun read(id: String): String = send(HttpRequest.newBuilder(URI("https://www.googleapis.com/drive/v3/files/$id?alt=media")).GET())

    /** إيميل الحساب المربوط فعلًا — بيتعرض في الشريط عشان يبان البرنامج مربوط بأنهي حساب. */
    fun aboutEmail(): String {
        val o = Json.parseToJsonElement(
            send(HttpRequest.newBuilder(URI("https://www.googleapis.com/drive/v3/about?fields=user")).GET()),
        ).jsonObject
        return o["user"]?.jsonObject?.get("emailAddress")?.jsonPrimitive?.contentOrNull ?: ""
    }

    fun find(name: String): Remote? = list("name='${name.replace("'", "\\'")}' and trashed=false", 1).firstOrNull()

    fun update(id: String, json: String) {
        send(HttpRequest.newBuilder(URI("https://www.googleapis.com/upload/drive/v3/files/$id?uploadType=media&fields=id"))
            .header("Content-Type", "application/json; charset=UTF-8")
            .method("PATCH", HttpRequest.BodyPublishers.ofString(json)))
    }

    private fun create(name: String, json: String): String {
        val b = "ody" + System.nanoTime()
        val meta = """{"name":${JsonPrimitive(name)},"parents":["appDataFolder"]}"""
        val body = "--$b\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$b\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$json\r\n--$b--"
        val res = send(HttpRequest.newBuilder(URI("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id"))
            .header("Content-Type", "multipart/related; boundary=$b")
            .POST(HttpRequest.BodyPublishers.ofString(body)))
        return Json.parseToJsonElement(res).jsonObject["id"]!!.jsonPrimitive.content
    }

    fun delete(id: String) { send(HttpRequest.newBuilder(URI("https://www.googleapis.com/drive/v3/files/$id")).DELETE()) }

    /** ينشئ الملف لو مش موجود، وإلا يحدّثه. */
    fun upsert(name: String, json: String) {
        val cached = ids[name]
        if (cached != null) {
            try { update(cached, json); return } catch (e: IllegalStateException) { ids.remove(name) }
        }
        val existing = find(name)
        if (existing != null) { ids[name] = existing.id; update(existing.id, json) } else ids[name] = create(name, json)
    }
}
