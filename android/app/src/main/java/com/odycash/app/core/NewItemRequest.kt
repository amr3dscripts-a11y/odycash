package com.odycash.app.core

import java.time.OffsetDateTime
import java.time.ZoneId
import org.json.JSONObject

/**
 * طلب صنف جديد من الموبايل (casherk-newitem-*.json): اسم + باركود بس.
 * كاشيرك على الويندوز بيكمّل باقي البيانات (السعر، العبوة، الرف) ويوافق أو يرفض.
 * الأندرويد بيبعت وبيقرأ الحالة بس، ما بيعدّلش الملف بعد الإرسال.
 *
 * الوحدة: الكمية بتتبعت بالوحدة الأساسية (جرام / مللي / سم) في `qty`، ومعاها `unitWord`
 * (كيلو / لتر / متر) و`scale` (1000 / 100). نفس اللي كاشيرك 1.1.135 بيقراه في NewItemMap.
 * وبنكتب نفس الكلمة في `unit` كمان: نسخة Odycash الأقدم على الكمبيوتر (MobileImport) بتقرا `unit`
 * ومش بتعرف `unitWord`. القطعة العادية مابيتكتبلهاش أي مفتاح من دول — زي الطلبات القديمة بالحرف.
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
    /** الوحدة لو مش قطعة (كيلو / لتر / متر). القطعة = null. */
    val unitWord: String? = null,
    /** مقياس الوحدة الأساسية اللي `qty` محسوب بيها (كيلو = 1000 جرام، متر = 100 سم). القطعة = null. */
    val scale: Int? = null,
    /**
     * `scale` كان مكتوب في الملف نفسه (مش مستنتج من كلمة الوحدة).
     * true = `qty` بالوحدة الأساسية (الطلبات الجديدة)، false = `qty` بالوحدة الكبيرة (طلبات f7acc2c القديمة).
     */
    val scaleExplicit: Boolean = false,
    val boxQty: Int? = null,
    val boxSellPrice: Double? = null,
    val boxBuyPrice: Double? = null,
    val plu: String? = null,
) {
    val statusLabel: String
        get() = when (status) {
            "submitted" -> "مستني الإضافة"
            "added" -> "اتضاف للأصناف"
            "discarded" -> "اترفض"
            else -> status
        }

    /** صنف بالوزن/القياس (كيلو/لتر/متر)، مش قطعة. */
    val isMeasured: Boolean get() = unitWord != null && Units.isMeasured(unitWord)

    /** مقياس الوحدة الأساسية: اللي في الملف، وإلا المعروف للوحدة، وإلا 1 للقطعة. */
    val unitScale: Int get() = scale?.takeIf { it >= 1 } ?: Units.defaultScale(unitWord ?: "")

    /** اسم الوحدة اللي بيتعرض: قطعة / كيلو / لتر / متر. */
    val unitLabel: String get() = if (isMeasured) Units.display(unitWord!!) else "قطعة"

    /** الكمية بالوحدة الأساسية زي ما كاشيرك بيخزّنها (جرام/مللي/سم/قطعة). */
    fun qtyBase(): Double? {
        val q = qty ?: return null
        if (!isMeasured) return q
        // الملفات القديمة كانت بتبعت الكمية بالوحدة الكبيرة (2.5) والجديدة بالوحدة الأساسية (2500)
        return if (scaleExplicit) q else q * unitScale
    }

    /** نص الكمية للعرض: «2.5 كيلو»، «35 سم»، «12 قطعة». */
    fun qtyText(): String? {
        val base = qtyBase() ?: return null
        return if (isMeasured) Units.fmtMeasure(Units.fromBase(Math.round(base).toLong(), unitScale), unitWord!!)
        else fmtQty(base) + " قطعة"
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
        // الوحدة للصنف اللي بالوزن/القياس: الكمية في `qty` بالوحدة الأساسية (جرام/مللي/سم).
        // المفتاحين بنفس القيمة: كاشيرك 1.1.135 بيقرا unitWord، ونسخة Odycash على الكمبيوتر بتقرا unit.
        unitWord?.takeIf { it.isNotBlank() }?.let {
            o.put("unitWord", it)
            o.put("unit", it)
            o.put("scale", unitScale)
        }
        boxQty?.let { o.put("boxQty", it) }
        boxSellPrice?.let { o.put("boxSellPrice", it) }
        boxBuyPrice?.let { o.put("boxBuyPrice", it) }
        plu?.let { o.put("plu", it) }
        return o
    }

    companion object {
        fun nowIso(): String = OffsetDateTime.now(ZoneId.of("Africa/Cairo")).toString()

        fun makeNumber(id: String): String {
            val f = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")
            return "NI-" + OffsetDateTime.now(ZoneId.of("Africa/Cairo")).format(f) + "-" + id.takeLast(2).uppercase()
        }

        fun new(name: String, barcode: String, qty: Double? = null, sellPrice: Double? = null, buyPrice: Double? = null, place: String? = null, extra: NewItemExtra = NewItemExtra()): NewItemRequest {
            val id = java.util.UUID.randomUUID().toString()
            val now = nowIso()
            val word = extra.unitWord?.trim()?.takeIf { it.isNotBlank() && Units.isMeasured(it) }
            return NewItemRequest(
                id = id, number = makeNumber(id), name = name.trim(), barcode = barcode.trim(),
                createdAt = now, updatedAt = now, createdBy = "android", rev = 1, status = "submitted", note = "",
                qty = qty, sellPrice = sellPrice, buyPrice = buyPrice, place = place,
                unitWord = word,
                scale = word?.let { extra.scale?.takeIf { s -> s >= 1 } ?: Units.defaultScale(it) },
                scaleExplicit = word != null,
                boxQty = extra.boxQty?.takeIf { it >= 2 }, boxSellPrice = extra.boxSell, boxBuyPrice = extra.boxBuy, plu = extra.plu?.trim()?.ifBlank { null },
            )
        }

        fun parse(o: JSONObject): NewItemRequest {
            val st = o.optString("status", "submitted")
            // الوحدة: unitWord (كاشيرك 1.1.135) وإلا unit (النسخة الأقدم). فاضية = قطعة.
            val word = o.optString("unitWord").ifBlank { o.optString("unit") }.trim().ifBlank { null }
                ?.takeIf { Units.isMeasured(it) }
            val rawScale = o.optInt("scale", 0)
            // الملف الجديد بيكتب unitWord + scale، والقديم (1.0.14) كان بيكتب unit والكمية بالوحدة الكبيرة.
            // فلو مفيش scale صالح بس فيه unitWord → الكمية برضه بالوحدة الأساسية (زي ما كاشيرك بيقراها).
            val baseUnits = rawScale >= 1 || o.has("unitWord")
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
                unitWord = word,
                // scale غلط أو صفر → مقياس الوحدة المعروف (كيلو 1000 / متر 100)، وقطعة = 1
                scale = word?.let { if (rawScale >= 1) rawScale else Units.defaultScale(it) },
                scaleExplicit = word != null && baseUnits,
                boxQty = if (o.has("boxQty") && !o.isNull("boxQty")) o.optInt("boxQty") else null,
                boxSellPrice = if (o.has("boxSellPrice") && !o.isNull("boxSellPrice")) o.optDouble("boxSellPrice") else null,
                boxBuyPrice = if (o.has("boxBuyPrice") && !o.isNull("boxBuyPrice")) o.optDouble("boxBuyPrice") else null,
                plu = o.optString("plu").ifBlank { null },
            )
        }

        fun parse(text: String): NewItemRequest? = try { parse(JSONObject(text)) } catch (_: Exception) { null }
    }
}

/** بيانات إضافية لصنف جديد: الوحدة (كيلو/لتر/متر) ومقياسها، وعلبته/كرتونته وكود الميزان. */
data class NewItemExtra(
    val unitWord: String? = null, val scale: Int? = null,
    val boxQty: Int? = null, val boxSell: Double? = null, val boxBuy: Double? = null, val plu: String? = null,
)
