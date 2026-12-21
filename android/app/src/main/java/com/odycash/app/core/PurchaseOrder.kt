package com.odycash.app.core

import org.json.JSONArray
import org.json.JSONObject
import java.time.OffsetDateTime
import java.time.ZoneId

/** سطر في طلب التوريد. الكمية بوحدة السطر (علبة أو قطعة). */
data class PoLine(
    val lineId: String,
    val itemId: String?,
    val name: String,
    val barcode: String,
    /** pack | piece */
    val unit: String,
    val orderedQty: Double,
    val expectedPackBuyPrice: Double,
    val perPack: Int,
    val receivedQty: Double = 0.0,
    val actualPackBuyPrice: Double? = null,
    val appliedQty: Double = 0.0,
    /** للأصناف بالقياس (unit = "scale"): كيلو/لتر/متر والمقياس. الكمية بالوحدة الكبيرة (2.5 متر). */
    val unitWord: String = "",
    val scale: Int = 1,
) {
    val unitLabel: String get() = when {
        unit == "pack" -> "علبة"
        unit == "scale" -> Units.display(unitWord.ifBlank { "كيلو" })
        else -> "قطعة"
    }
    val lineTotal: Double get() = orderedQty * expectedPackBuyPrice
}

/**
 * طلب توريد. الملف بيتكتب كامل، فبنحتفظ بالـ JSON الأصلي ([raw]) ونكتب فوقه الحقول المعروفة بس،
 * عشان أي حقول بيضيفها كاشيرك (زي appliedAt) ما تتمسحش.
 */
data class PurchaseOrder(
    val id: String,
    val number: String,
    val createdAt: String,
    val updatedAt: String,
    val createdBy: String,
    val rev: Int,
    val supplierId: String,
    val supplierName: String,
    val supplierPhone: String,
    /** draft | sent | partial | received */
    val status: String,
    val note: String,
    val lines: List<PoLine>,
    val sentAt: String?,
    val receivedAt: String?,
    /** رقم الملف على درايف (null لو لسه ما اتحفظش). */
    val driveId: String? = null,
    val raw: JSONObject = JSONObject(),
) {
    val statusLabel: String
        get() = when (status) {
            "draft" -> "مسودة"
            "sent" -> "اتبعت"
            "partial" -> "استلام جزئي"
            "received" -> "اتستلم"
            else -> status
        }
    val total: Double get() = lines.sumOf { it.lineTotal }
    /** كاشيرك سجّل كل المستلم في المخزن. */
    val fullyApplied: Boolean get() = lines.all { it.appliedQty + 0.0005 >= it.receivedQty }

    fun toJson(): JSONObject {
        val o = JSONObject(raw.toString())
        o.put("schemaVersion", 1)
        o.put("id", id)
        o.put("number", number)
        o.put("createdAt", createdAt)
        o.put("updatedAt", updatedAt)
        o.put("createdBy", createdBy)
        o.put("rev", rev)
        o.put(
            "supplier",
            (o.optJSONObject("supplier") ?: JSONObject()).put("id", supplierId).put("name", supplierName).put("phone", supplierPhone),
        )
        o.put("status", status)
        o.put("note", note)
        o.put("sentAt", sentAt ?: JSONObject.NULL)
        o.put("receivedAt", receivedAt ?: JSONObject.NULL)
        val old = o.optJSONArray("lines")
        val arr = JSONArray()
        for (l in lines) {
            var lo: JSONObject? = null
            if (old != null) for (i in 0 until old.length()) if (old.optJSONObject(i)?.optString("lineId") == l.lineId) lo = old.optJSONObject(i)
            val x = lo ?: JSONObject()
            x.put("lineId", l.lineId)
            x.put("itemId", l.itemId ?: JSONObject.NULL)
            x.put("name", l.name)
            x.put("barcode", l.barcode)
            x.put("unit", l.unit)
            if (l.unit == "scale") x.put("unitWord", Units.display(l.unitWord)).put("scale", l.scale)
            x.put("orderedQty", l.orderedQty)
            x.put("expectedPackBuyPrice", l.expectedPackBuyPrice)
            x.put("perPack", l.perPack)
            x.put("receivedQty", l.receivedQty)
            x.put("actualPackBuyPrice", l.actualPackBuyPrice ?: JSONObject.NULL)
            x.put("appliedQty", l.appliedQty)
            arr.put(x)
        }
        o.put("lines", arr)
        return o
    }

    companion object {
        fun nowIso(): String = OffsetDateTime.now(ZoneId.of("Africa/Cairo")).toString()

        fun new(supplier: CSupplier, lines: List<PoLine>, note: String): PurchaseOrder {
            val id = java.util.UUID.randomUUID().toString()
            val now = nowIso()
            return PurchaseOrder(
                id = id, number = "", createdAt = now, updatedAt = now, createdBy = "android", rev = 1,
                supplierId = supplier.id, supplierName = supplier.name, supplierPhone = supplier.phone,
                status = "draft", note = note, lines = lines, sentAt = null, receivedAt = null,
            )
        }

        /** رقم الطلب بيتولد وقت الإرسال: تاريخ + وقت + آخر حرفين من الـ uuid. */
        fun makeNumber(id: String): String {
            val f = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")
            return "PO-" + OffsetDateTime.now(ZoneId.of("Africa/Cairo")).format(f) + "-" + id.takeLast(2).uppercase()
        }

        fun parse(text: String, driveId: String?): PurchaseOrder? = runCatching {
            val o = JSONObject(text)
            val sup = o.optJSONObject("supplier") ?: JSONObject()
            val la = o.optJSONArray("lines") ?: JSONArray()
            val lines = (0 until la.length()).mapNotNull { la.optJSONObject(it) }.map {
                PoLine(
                    lineId = it.optString("lineId").ifBlank { java.util.UUID.randomUUID().toString() },
                    itemId = if (it.isNull("itemId")) null else it.optString("itemId").ifBlank { null },
                    name = it.optString("name"), barcode = it.optString("barcode"),
                    unit = it.optString("unit", "pack"),
                    unitWord = it.optString("unitWord"),
                    scale = it.optInt("scale", 1).coerceAtLeast(1),
                    orderedQty = it.optDouble("orderedQty", 0.0),
                    expectedPackBuyPrice = it.optDouble("expectedPackBuyPrice", 0.0),
                    perPack = it.optInt("perPack", 1).coerceAtLeast(1),
                    receivedQty = it.optDouble("receivedQty", 0.0),
                    actualPackBuyPrice = if (it.isNull("actualPackBuyPrice") || !it.has("actualPackBuyPrice")) null else it.optDouble("actualPackBuyPrice"),
                    appliedQty = it.optDouble("appliedQty", 0.0),
                )
            }
            PurchaseOrder(
                id = o.getString("id"), number = o.optString("number", ""),
                createdAt = o.optString("createdAt"), updatedAt = o.optString("updatedAt"),
                createdBy = o.optString("createdBy", "windows"), rev = o.optInt("rev", 1),
                supplierId = sup.optString("id"), supplierName = sup.optString("name"), supplierPhone = sup.optString("phone"),
                status = o.optString("status", "draft"), note = o.optString("note", ""),
                lines = lines,
                sentAt = if (o.isNull("sentAt")) null else o.optString("sentAt").ifBlank { null },
                receivedAt = if (o.isNull("receivedAt")) null else o.optString("receivedAt").ifBlank { null },
                driveId = driveId, raw = o,
            )
        }.getOrNull()
    }
}
