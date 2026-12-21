package com.odycash.app.core

import java.time.OffsetDateTime
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONObject

/** سطر في ورقة الجرد. العدّ بالقطع (countedQty). */
data class StocktakeLine(
    val lineId: String,
    val itemId: String?,
    val name: String,
    val barcode: String,
    val countedQty: Double,
    val perPack: Double,
    val note: String,
    /** كيلو/لتر/متر لو الصنف بالقياس (فاضية للقطعة/العلبة). countedQty بالوحدة الكبيرة (2.5 متر). */
    val unitWord: String = "",
    val scale: Int = 1,
    val scaleExplicit: Boolean = false,
    /** وقت تسجيل العدّ على السطر ده (ISO) — كاشيرك بيحسب حركة المخزون بعده. */
    val countedAt: String = "",
) {
    val isMeasured: Boolean get() = Units.isMeasured(unitWord)
    val unitLabel: String get() = if (isMeasured) Units.display(unitWord) else "قطعة"
    /** العدّ بالوحدة الأساسية (سم/جرام/مللي) كرقم صحيح، أو null لو مش قياس أو فيه كسر. */
    val countedBase: Long? get() = if (isMeasured) Units.toBase(countedQty, scale) else null
    fun qtyText(q: Double): String = if (isMeasured) Units.fmtMeasure(q, unitWord) else fmtQty(q) + " قطعة"
}

/** ورقة جرد واحدة (casherk-count-*.json). الأندرويد بيبعت submitted وبيقرأ حالتها من كاشيرك. */
data class StocktakeCount(
    val id: String,
    val number: String,
    val name: String,
    val kind: String,
    val place: String,
    val countedBy: String,
    val createdAt: String,
    val updatedAt: String,
    val submittedAt: String?,
    val createdBy: String,
    val rev: Int,
    val status: String,
    val note: String,
    val lines: List<StocktakeLine>,
    val driveId: String? = null,
    val raw: JSONObject = JSONObject(),
) {
    val statusLabel: String
        get() = when (status) {
            "submitted" -> "مستني مراجعة المدير"
            "applied" -> "اتطبّق في Odycash"
            "discarded" -> "اتلغى"
            else -> status
        }
    val kindLabel: String
        get() = when (kind) {
            "random" -> "جرد عشوائي"
            "full" -> "جرد كامل"
            "group" -> "جرد مجموعة"
            else -> kind
        }
    val placeLabel: String get() = if (place == "shop") "المحل" else "المخزن"
    /** لو في سطر واحد على الأقل له عبوة > 1، نكتب "ويساوي" في العرض. */
    val hasPacks: Boolean get() = lines.any { it.perPack > 1.0 }

    fun toJson(): JSONObject {
        val o = JSONObject(raw.toString())
        o.put("schemaVersion", 1)
        o.put("id", id)
        o.put("number", number)
        o.put("name", name)
        o.put("kind", kind)
        o.put("place", place)
        o.put("countedBy", countedBy)
        o.put("createdAt", createdAt)
        o.put("updatedAt", updatedAt)
        o.put("submittedAt", submittedAt ?: JSONObject.NULL)
        o.put("createdBy", createdBy)
        o.put("rev", rev)
        o.put("status", status)
        o.put("note", note)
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
            x.put("countedQty", l.countedQty)
            x.put("perPack", l.perPack)
            x.put("note", l.note)
            if (l.countedAt.isNotBlank()) x.put("countedAt", l.countedAt)
            if (l.isMeasured) {
                x.put("unitWord", Units.display(l.unitWord)).put("scale", l.scale)
                l.countedBase?.let { x.put("countedBase", it) }
            }
            arr.put(x)
        }
        o.put("lines", arr)
        return o
    }

    companion object {
        fun nowIso(): String = OffsetDateTime.now(ZoneId.of("Africa/Cairo")).toString()

        /** رقم الورقة: تاريخ + وقت + آخر حرفين من الـ uuid. */
        fun makeNumber(id: String): String {
            val f = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")
            return "CNT-" + OffsetDateTime.now(ZoneId.of("Africa/Cairo")).format(f) + "-" + id.takeLast(2).uppercase()
        }

        /** بداية ورقة جديدة قبل ما يتسجل فيها أسطر. */
        fun newCount(kind: String, place: String, name: String, countedBy: String): StocktakeCount {
            val id = java.util.UUID.randomUUID().toString()
            val now = nowIso()
            return StocktakeCount(
                id = id, number = makeNumber(id), name = name.trim(), kind = kind, place = place,
                countedBy = countedBy.trim(), createdAt = now, updatedAt = now, submittedAt = null,
                createdBy = "android", rev = 1, status = "draft", note = "", lines = emptyList(),
            )
        }

        fun parse(o: JSONObject): StocktakeCount {
            val lines = mutableListOf<StocktakeLine>()
            val arr = o.optJSONArray("lines")
            if (arr != null) for (i in 0 until arr.length()) {
                val l = arr.optJSONObject(i) ?: continue
                lines.add(
                    StocktakeLine(
                        lineId = l.optString("lineId"),
                        itemId = l.optString("itemId").ifBlank { null },
                        name = l.optString("name"),
                        barcode = l.optString("barcode"),
                        countedQty = l.optDouble("countedQty", 0.0),
                        perPack = l.optDouble("perPack", 1.0).let { if (it > 0) it else 1.0 },
                        note = l.optString("note"),
                        unitWord = l.optString("unitWord"),
                        scale = l.optInt("scale", 0).let { if (it >= 1) it else Units.defaultScale(l.optString("unitWord")) },
                        scaleExplicit = l.optInt("scale", 0) >= 1,
                        countedAt = l.optString("countedAt"),
                    ),
                )
            }
            val st = o.optString("status", "submitted")
            return StocktakeCount(
                id = o.optString("id"),
                number = o.optString("number"),
                name = o.optString("name"),
                kind = o.optString("kind", "full"),
                place = o.optString("place", "wh"),
                countedBy = o.optString("countedBy"),
                createdAt = o.optString("createdAt"),
                updatedAt = o.optString("updatedAt"),
                submittedAt = o.optString("submittedAt").ifBlank { null },
                createdBy = o.optString("createdBy", "android"),
                rev = o.optInt("rev", 1),
                status = if (st == "draft") "submitted" else st,
                note = o.optString("note"),
                lines = lines,
                raw = o,
            )
        }

        fun parse(text: String): StocktakeCount? = try { parse(JSONObject(text)) } catch (_: Exception) { null }
    }
}

/** مسودة الجرد المحلية (بتتحفظ على الجهاز لحد الإرسال). العدّ nullable عشان سطر الجرد العشوائي ممكن يفضل فاضي. */
data class StocktakeDraftLine(
    val itemId: String?,
    val name: String,
    val barcode: String,
    val perPack: Double,
    val qty: Double?,
    val unitWord: String = "",
    val scale: Int = 1,
    val scaleExplicit: Boolean = false,
    /** وقت ما اتسجّل العدّ على السطر (ISO). */
    val countedAt: String = "",
) {
    val isMeasured: Boolean get() = Units.isMeasured(unitWord)
}

data class StocktakeDraft(
    val kind: String,
    val place: String,
    val name: String,
    val countedBy: String,
    val lines: List<StocktakeDraftLine>,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("kind", kind).put("place", place).put("name", name).put("countedBy", countedBy)
        .put(
            "lines",
            JSONArray().also { arr ->
                for (l in lines) {
                    arr.put(
                        JSONObject().put("itemId", l.itemId ?: JSONObject.NULL).put("name", l.name)
                            .put("barcode", l.barcode).put("perPack", l.perPack)
                            .put("qty", if (l.qty == null) JSONObject.NULL else l.qty)
                            .put("unitWord", l.unitWord).put("scale", l.scale).put("scaleExplicit", l.scaleExplicit)
                            .put("countedAt", l.countedAt),
                    )
                }
            },
        )

    companion object {
        fun parse(text: String): StocktakeDraft? = try {
            val o = JSONObject(text)
            val lines = mutableListOf<StocktakeDraftLine>()
            val arr = o.optJSONArray("lines")
            if (arr != null) for (i in 0 until arr.length()) {
                val l = arr.optJSONObject(i) ?: continue
                lines.add(
                    StocktakeDraftLine(
                        itemId = l.optString("itemId").ifBlank { null },
                        name = l.optString("name"),
                        barcode = l.optString("barcode"),
                        perPack = l.optDouble("perPack", 1.0).let { if (it > 0) it else 1.0 },
                        qty = if (l.isNull("qty")) null else l.optDouble("qty"),
                        unitWord = l.optString("unitWord"),
                        scale = l.optInt("scale", 1).let { if (it >= 1) it else 1 },
                        scaleExplicit = l.optBoolean("scaleExplicit", false),
                        countedAt = l.optString("countedAt"),
                    ),
                )
            }
            StocktakeDraft(
                kind = o.optString("kind", "full"),
                place = o.optString("place", "wh"),
                name = o.optString("name"),
                countedBy = o.optString("countedBy"),
                lines = lines,
            )
        } catch (_: Exception) { null }
    }
}

/**
 * طلب تطبيق جرد من الموبايل (casherk-countapply-<uuid>.json) - عقد متفق عليه مع كاشيرك:
 * {schemaVersion, id, createdAt, countId, appliedBy, apply: {lineId: finalQty}}.
 * القيم كميات نهائية مطلقة بالوحدة الأساسية؛ سطر مش موجود في apply بيفضل زي ما هو.
 * الأندرويد بيكتب الملف مرة واحدة وبس؛ كاشيرك يطبّق (idempotent) ويمسح الملف ويعيد نشر الورقة applied.
 */
data class CountApply(
    val id: String,
    val countId: String,
    val appliedBy: String,
    val createdAt: String,
    val apply: Map<String, Number>,
    /** الأسطر اللي قيمتها في apply رقم صحيح بالوحدة الأساسية (سم/جرام/مللي). الباقي بالقطع. */
    val baseUnits: Set<String> = emptySet(),
) {
    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("schemaVersion", 1)
        o.put("id", id)
        o.put("createdAt", createdAt)
        o.put("countId", countId)
        o.put("appliedBy", appliedBy)
        val a = JSONObject()
        for ((k, v) in apply) a.put(k, if (k in baseUnits) v.toLong() else v)
        o.put("apply", a)
        if (baseUnits.isNotEmpty()) o.put("baseUnits", JSONArray(baseUnits.sorted()))
        return o
    }

    companion object {
        fun new(count: StocktakeCount, appliedBy: String, finals: Map<String, Double>, useBase: Boolean = false): CountApply = CountApply(
            id = java.util.UUID.randomUUID().toString(),
            countId = count.id,
            appliedBy = appliedBy.trim().ifBlank { "المدير" },
            createdAt = StocktakeCount.nowIso(),
            apply = count.lines.associate { l ->
                val q = finals[l.lineId] ?: l.countedQty
                val packed = !l.isMeasured && l.perPack > 1.0
                l.lineId to (when {
                    useBase && l.isMeasured -> (Units.toBase(q, l.scale) ?: q) as Number
                    useBase && packed -> Math.round(q) as Number
                    else -> q as Number
                })
            },
            baseUnits = if (useBase) count.lines.filter {
                val q = finals[it.lineId] ?: it.countedQty
                if (it.isMeasured) Units.toBase(q, it.scale) != null else it.perPack > 1.0 && Math.abs(q - Math.round(q)) < 1e-6
            }.map { it.lineId }.toSet() else emptySet(),
        )
    }
}
