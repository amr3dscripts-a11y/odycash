package com.odycash.app.core

import org.json.JSONObject

/** مفتاح الربط بين الموبايل وكاشيرك (32 بايت). بيتكتب بالكود المكتوب (base32 مقسّم 4-4) أو نص QR "casherk-pair|مفتاح base64url|shopId". */
object CmdPairing {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    data class Key(val bytes: ByteArray, val shopId: String = "")

    fun parse(input: String): Key? {
        val t = input.trim()
        if (t.startsWith("casherk-pair|")) {
            val p = t.split('|')
            if (p.size < 2) return null
            val b = runCatching { java.util.Base64.getUrlDecoder().decode(p[1].trim()) }.getOrNull() ?: return null
            return if (b.size == 32) Key(b, p.getOrElse(2) { "" }.trim()) else null
        }
        val s = t.uppercase().filter { it != ' ' && it != '-' && it != '\n' && it != '\t' }
            // O/I/L بتتلخبط مع 0/1: نقبل الأرقام ونحوّلها
            .replace('0', 'O').replace('1', 'I').replace('8', 'B')
        if (s.isEmpty() || s.any { it !in ALPHABET }) return null
        val b = decode32(s) ?: return null
        return if (b.size == 32) Key(b) else null
    }

    fun decode32(s: String): ByteArray? {
        var bits = 0L; var n = 0
        val out = java.io.ByteArrayOutputStream()
        for (c in s) {
            bits = (bits shl 5) or ALPHABET.indexOf(c).toLong(); n += 5
            if (n >= 8) { n -= 8; out.write(((bits shr n) and 0xff).toInt()) }
        }
        return out.toByteArray()
    }

    fun encode32(b: ByteArray): String {
        var bits = 0L; var n = 0
        val sb = StringBuilder()
        for (x in b) {
            bits = (bits shl 8) or (x.toLong() and 0xff); n += 8
            while (n >= 5) { n -= 5; sb.append(ALPHABET[((bits shr n) and 31).toInt()]) }
        }
        if (n > 0) sb.append(ALPHABET[((bits shl (5 - n)) and 31).toInt()])
        return sb.toString()
    }

    fun group4(s: String): String = s.chunked(4).joinToString("-")
}

/** ردّ كاشيرك على أمر: casherk-reply-<cmdId>.json. */
data class CmdReply(val cmdId: String, val status: String, val reason: String, val ts: String) {
    val applied: Boolean get() = status == "applied"
    companion object {
        fun parse(text: String): CmdReply? = runCatching {
            val o = JSONObject(text)
            val id = o.optString("cmdId"); val st = o.optString("status")
            if (id.isBlank() || (st != "applied" && st != "rejected")) null else CmdReply(id, st, o.optString("reason"), o.optString("ts"))
        }.getOrNull()
    }
}

/** عمر آخر نبضة بالدقايق (null لو مفيش نبضة خالص). */
fun CasherkHeartbeat?.ageMinutes(nowMs: Long): Long? = this?.tsMs?.let { (nowMs - it) / 60_000L }

/**
 * الكمبيوتر واقف؟ نبضة أقدم من [maxAgeMs] (١٠ دقايق).
 * ويندوز بيرفع نبضة كل ٦٠ ثانية، فسكوت ١٠ دقايق معناه إن البرنامج مقفول أو الرفع بيفشل.
 * نبضة مفيش خالص = منقولش «واقف» من غير دليل.
 */
fun CasherkHeartbeat?.pcStale(nowMs: Long, maxAgeMs: Long = 10 * 60_000L): Boolean {
    val t = this?.tsMs ?: return false
    return nowMs - t > maxAgeMs
}

/** casherk-heartbeat.json: {schemaVersion "1", ts, version, caps[]}. بيكتبه كاشيرك بس. */
data class CasherkHeartbeat(val tsMs: Long?, val version: String, val caps: Set<String>) {
    val supportsCmd: Boolean get() = "cmd.v1" in caps
    /** يرجع true لو كاشيرك شغال ومتصل: آخر نبضة أحدث من maxAgeMs. */
    fun isFresh(nowMs: Long, maxAgeMs: Long = 5 * 60_000L): Boolean = tsMs != null && nowMs - tsMs in -120_000L..maxAgeMs
    /** نص حالة جهاز الويندوز: "شغّال دلوقتي" أو "آخر ظهور: ..." أو "لسه ما ظهرش". كل الأرقام لاتينية. */
    fun statusText(nowMs: Long): String {
        val t = tsMs ?: return "آخر ظهور: مش معروف"
        if (isFresh(nowMs)) return "شغّال دلوقتي"
        val ageMin = (nowMs - t) / 60_000L
        val zone = java.time.ZoneId.of("Africa/Cairo")
        val seen = java.time.Instant.ofEpochMilli(t).atZone(zone)
        val today = java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val hm = java.time.format.DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.US).format(seen)
        return when {
            ageMin < 60 -> "آخر ظهور: من ${ageMin} دقيقة"
            seen.toLocalDate() == today -> "آخر ظهور: النهاردة الساعة $hm"
            seen.toLocalDate() == today.minusDays(1) -> "آخر ظهور: إمبارح الساعة $hm"
            else -> "آخر ظهور: " + java.time.format.DateTimeFormatter.ofPattern("d/M HH:mm", java.util.Locale.US).format(seen)
        }
    }

    companion object {
        fun parse(text: String): CasherkHeartbeat? = runCatching {
            val o = JSONObject(text)
            val a = o.optJSONArray("caps")
            CasherkHeartbeat(
                tsMs = CasherkParser.parseTime(o.optString("ts")),
                version = o.optString("version"),
                caps = a?.let { x -> (0 until x.length()).map { x.optString(it) }.filter { it.isNotBlank() }.toSet() } ?: emptySet(),
            )
        }.getOrNull()
    }
}
