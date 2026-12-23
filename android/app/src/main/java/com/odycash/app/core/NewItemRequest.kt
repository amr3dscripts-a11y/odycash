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
    /** اختياري: الكمية وسعر البيع وسعر الشراء (لو الصنف اتسجل بالمسح). */
    val qty: Double? = null,
    val sellPrice: Double? = null,
    val buyPrice: Double? = null,
    /** اختياري: مكان الصنف لو المحل عنده مخزن (shop / warehouse). */
    val place: String? = null,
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
        qty?.let { o.put("qty", it) }
        sellPrice?.let { o.put("sellPrice", it) }
        buyPrice?.let { o.put("buyPrice", it) }
        place?.let { o.put("place", it) }
        return o
    }

    companion object {
        fun nowIso(): String = OffsetDateTime.now(ZoneId.of("Africa/Cairo")).toString()

        fun makeNumber(id: String): String {
            val f = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")
            return "NI-" + OffsetDateTime.now(ZoneId.of("Africa/Cairo")).format(f) + "-" + id.takeLast(2).uppercase()
        }

        fun new(name: String, barcode: String, qty: Double? = null, sellPrice: Double? = null, buyPrice: Double? = null, place: String? = null): NewItemRequest {
            val id = java.util.UUID.randomUUID().toString()
            val now = nowIso()
            return NewItemRequest(
                id = id, number = makeNumber(id), name = name.trim(), barcode = barcode.trim(),
                createdAt = now, updatedAt = now, createdBy = "android", rev = 1, status = "submitted", note = "",
                qty = qty, sellPrice = sellPrice, buyPrice = buyPrice, place = place,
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
                qty = if (o.has("qty") && !o.isNull("qty")) o.optDouble("qty") else null,
                sellPrice = if (o.has("sellPrice") && !o.isNull("sellPrice")) o.optDouble("sellPrice") else null,
                buyPrice = if (o.has("buyPrice") && !o.isNull("buyPrice")) o.optDouble("buyPrice") else null,
                place = o.optString("place").ifBlank { null },
            )
        }

        fun parse(text: String): NewItemRequest? = try { parse(JSONObject(text)) } catch (_: Exception) { null }
    }
}
