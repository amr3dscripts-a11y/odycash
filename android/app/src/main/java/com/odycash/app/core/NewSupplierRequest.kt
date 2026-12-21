package com.odycash.app.core

import java.time.OffsetDateTime
import java.time.ZoneId
import org.json.JSONObject

/**
 * طلب إضافة مورد من الموبايل (casherk-newsupplier-<uuid>.json): اسم + تليفون + ملاحظة.
 * كاشيرك على الويندوز بيستورده بشكل غير مكرر (نفس الاسم+التليفون = ربط بالموجود) وبيرجّع
 * status=added مع decidedAt و supplierId. الأندرويد بيبعت وبيقرأ الحالة بس —
 * الويندوز هو الكاتب الوحيد للملف بعد الإنشاء.
 */
data class NewSupplierRequest(
    val id: String,
    val name: String,
    val phone: String,
    val note: String,
    val createdAt: String,
    val status: String,
    val supplierId: String = "",
    val decidedAt: String = "",
    val driveId: String? = null,
    val raw: JSONObject = JSONObject(),
) {
    val statusLabel: String
        get() = when (status) {
            "added" -> "اتضاف للموردين"
            "discarded" -> "اترفض"
            else -> "مستني الإضافة"
        }

    fun toJson(): JSONObject {
        val o = JSONObject(raw.toString())
        o.put("schemaVersion", 1)
        o.put("id", id)
        o.put("createdAt", createdAt)
        o.put("name", name)
        o.put("phone", phone)
        o.put("note", note)
        if (status.isNotBlank()) o.put("status", status)
        return o
    }

    companion object {
        fun nowIso(): String = OffsetDateTime.now(ZoneId.of("Africa/Cairo")).toString()

        fun new(name: String, phone: String, note: String): NewSupplierRequest = NewSupplierRequest(
            id = java.util.UUID.randomUUID().toString(),
            name = name.trim(), phone = phone.trim(), note = note.trim(),
            createdAt = nowIso(), status = "submitted",
        )

        fun parse(o: JSONObject): NewSupplierRequest = NewSupplierRequest(
            id = o.optString("id"),
            name = o.optString("name"),
            phone = o.optString("phone"),
            note = o.optString("note"),
            createdAt = o.optString("createdAt"),
            status = o.optString("status", "submitted").ifBlank { "submitted" },
            supplierId = o.optString("supplierId"),
            decidedAt = o.optString("decidedAt"),
            raw = o,
        )

        fun parse(text: String): NewSupplierRequest? = try { parse(JSONObject(text)) } catch (_: Exception) { null }
    }
}
