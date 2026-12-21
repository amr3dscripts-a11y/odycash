package com.odycash.app.core

import java.time.OffsetDateTime
import java.time.ZoneId
import org.json.JSONObject

/**
 * طلب صنف جديد من الموبايل (casherk-newitem-*.json): اسم + باركود بس.
 * كاشيرك على الويندوز بيكمّل باقي البيانات (السعر، العبوة، الرف) ويوافق أو يرفض.
 * الأندرويد بيبعت وبيقرأ الحالة بس، ما بيعدّلش الملف بعد الإرسال.
 */
data class NewItemRequest(
    val id: String,
    val number: String,
    val name: String,
    val barcode: String,
    val createdAt: String,
    val updatedAt: String,
    val createdBy: String,
    val rev: Int,
    val status: String,
    val note: String,
    val driveId: String? = null,
    val raw: JSONObject = JSONObject(),
) {
    val statusLabel: String
        get() = when (status) {
            "submitted" -> "مستني الإضافة"
            "added" -> "اتضاف للأصناف"
            "discarded" -> "اترفض"
            else -> status
        }

    fun toJson(): JSONObject {
        val o = JSONObject(raw.toString())
        o.put("schemaVersion", 1)
        o.put("id", id)
        o.put("number", number)
        o.put("name", name)
        o.put("barcode", barcode)
        o.put("createdAt", createdAt)
        o.put("updatedAt", updatedAt)
        o.put("createdBy", createdBy)
        o.put("rev", rev)
        o.put("status", status)
        o.put("note", note)
        return o
    }

    companion object {
        fun nowIso(): String = OffsetDateTime.now(ZoneId.of("Africa/Cairo")).toString()

        fun makeNumber(id: String): String {
            val f = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")
            return "NI-" + OffsetDateTime.now(ZoneId.of("Africa/Cairo")).format(f) + "-" + id.takeLast(2).uppercase()
        }

        fun new(name: String, barcode: String): NewItemRequest {
            val id = java.util.UUID.randomUUID().toString()
            val now = nowIso()
            return NewItemRequest(
                id = id, number = makeNumber(id), name = name.trim(), barcode = barcode.trim(),
                createdAt = now, updatedAt = now, createdBy = "android", rev = 1, status = "submitted", note = "",
            )
        }

        fun parse(o: JSONObject): NewItemRequest {
            val st = o.optString("status", "submitted")
            return NewItemRequest(
                id = o.optString("id"),
                number = o.optString("number"),
                name = o.optString("name"),
                barcode = o.optString("barcode"),
                createdAt = o.optString("createdAt"),
                updatedAt = o.optString("updatedAt"),
                createdBy = o.optString("createdBy", "android"),
                rev = o.optInt("rev", 1),
                status = if (st == "draft") "submitted" else st,
                note = o.optString("note"),
                raw = o,
            )
        }

        fun parse(text: String): NewItemRequest? = try { parse(JSONObject(text)) } catch (_: Exception) { null }
    }
}
