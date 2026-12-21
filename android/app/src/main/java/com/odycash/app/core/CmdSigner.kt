package com.odycash.app.core

import org.json.JSONArray
import org.json.JSONObject
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * توقيع أوامر الموبايل لكاشيرك (casherk-cmd-*.json). متفق عليه مع الويندوز:
 * - كل القيم نصوص (schemaVersion "1"، الكمية رقم صحيح بالوحدة الأساسية كنص، الفلوس نص عشري "12.50").
 * - التوقيع على الأمر كله ما عدا "sig": مفاتيح مرتبة أبجديًا بشكل متداخل، بدون مسافات، UTF-8 خام،
 *   وبنهرّب بس اللي JSON بيفرضه. HMAC-SHA256 hex صغير على بايتات UTF-8.
 */
object CmdSigner {
    fun canonical(o: JSONObject): String = StringBuilder().also { write(it, o.also { x -> x.remove("sig") }) }.toString()

    private fun write(sb: StringBuilder, v: Any?) {
        when (v) {
            is JSONObject -> {
                sb.append('{')
                val keys = v.keys().asSequence().toList().sorted()
                keys.forEachIndexed { i, k ->
                    if (i > 0) sb.append(',')
                    str(sb, k); sb.append(':'); write(sb, v.get(k))
                }
                sb.append('}')
            }
            is JSONArray -> {
                sb.append('[')
                for (i in 0 until v.length()) { if (i > 0) sb.append(','); write(sb, v.get(i)) }
                sb.append(']')
            }
            is String -> str(sb, v)
            else -> throw IllegalArgumentException("الأمر لازم كله نصوص: " + v)
        }
    }

    private fun str(sb: StringBuilder, s: String) {
        sb.append('"')
        for (c in s) when {
            c == '"' -> sb.append("\\\"")
            c == '\\' -> sb.append("\\\\")
            c == '\n' -> sb.append("\\n")
            c == '\r' -> sb.append("\\r")
            c == '\t' -> sb.append("\\t")
            c == '\b' -> sb.append("\\b")
            c == '\u000c' -> sb.append("\\f")
            c < ' ' -> sb.append(String.format(java.util.Locale.US, "\\u%04x", c.code))
            else -> sb.append(c)
        }
        sb.append('"')
    }

    fun hmacHex(canonical: String, key: ByteArray): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(canonical.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun sign(cmd: JSONObject, key: ByteArray): JSONObject {
        val sig = hmacHex(canonical(JSONObject(cmd.toString())), key)
        return JSONObject(cmd.toString()).put("sig", sig)
    }

    fun verify(cmd: JSONObject, key: ByteArray): Boolean {
        val sig = cmd.optString("sig")
        return sig.isNotBlank() && sig == hmacHex(canonical(JSONObject(cmd.toString())), key)
    }
}

/** بناء أوامر كاشيرك. كل القيم نصوص. */
object CmdBuilder {
    fun money(d: Double): String = java.math.BigDecimal.valueOf(d).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()

    private fun base(type: String, cmdId: String, by: String, ts: String, body: JSONObject): JSONObject =
        JSONObject().put("schemaVersion", "1").put("cmdId", cmdId).put("type", type).put("ts", ts).put("by", by).put("body", body)

    fun priceSet(cmdId: String, by: String, ts: String, barcode: String, sellPrice: Double, buyPrice: Double? = null, id: String? = null): JSONObject {
        val b = JSONObject().put("sellPrice", money(sellPrice))
        if (barcode.isNotBlank()) b.put("barcode", barcode) else if (!id.isNullOrBlank()) b.put("id", id)
        if (buyPrice != null) b.put("buyPrice", money(buyPrice))
        return base("price.set", cmdId, by, ts, b)
    }

    /** صنف جديد/تعديل. الوحدة (unitWord) للصنف الجديد بس، من غير scale. qty = وحدة أساسية صحيحة (رصيد افتتاحي للجديد). */
    fun itemUpsert(
        cmdId: String, by: String, ts: String, barcode: String, name: String, sellPrice: Double,
        buyPrice: Double? = null, unitWord: String? = null, perPack: Int? = null, qtyBase: Long? = null, id: String? = null,
    ): JSONObject {
        val b = JSONObject().put("barcode", barcode).put("name", name).put("sellPrice", money(sellPrice))
        id?.let { b.put("id", it) }
        buyPrice?.let { b.put("buyPrice", money(it)) }
        unitWord?.let { b.put("unitWord", it) }
        perPack?.let { b.put("perPack", it.toString()) }
        qtyBase?.let { b.put("qty", it.toString()) }
        return base("item.upsert", cmdId, by, ts, b)
    }
}

/** وقت الأمر: ISO بتوقيت القاهرة بالثواني من غير كسور (كاشيرك بيرفض ts أقدم من 10 دقايق أو بعد أكتر من دقيقتين). */
fun cmdNow(nowMs: Long = System.currentTimeMillis()): String =
    java.time.OffsetDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMs), java.time.ZoneId.of("Africa/Cairo"))
        .truncatedTo(java.time.temporal.ChronoUnit.SECONDS).format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME)
