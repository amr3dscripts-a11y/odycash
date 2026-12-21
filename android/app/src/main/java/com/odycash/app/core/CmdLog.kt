package com.odycash.app.core

import org.json.JSONArray
import org.json.JSONObject

/** أمر اتبعت لكاشيرك. status: sent (مستني) | applied | rejected | expired (محدش رد عليه). */
data class CmdLogEntry(
    val cmdId: String,
    val type: String,
    val title: String,
    val sentAtMs: Long,
    val status: String = "sent",
    val reason: String = "",
) {
    val pending: Boolean get() = status == "sent"
    val statusLabel: String
        get() = when (status) {
            "applied" -> "اتنفّذ"
            "rejected" -> "اترفض"
            "expired" -> "محدش رد"
            else -> "مستني Odycash"
        }
}

object CmdLog {
    /** أمر مستني أكتر من كده من غير رد بيتعلّم «محدش رد» عشان ما يفضلش معلّق للأبد. */
    const val EXPIRE_MS = 24 * 3_600_000L
    const val KEEP = 40

    fun toJson(list: List<CmdLogEntry>): String = JSONArray().also { a ->
        for (e in list.take(KEEP)) a.put(
            JSONObject().put("cmdId", e.cmdId).put("type", e.type).put("title", e.title)
                .put("sentAtMs", e.sentAtMs).put("status", e.status).put("reason", e.reason),
        )
    }.toString()

    fun parse(text: String?): List<CmdLogEntry> = runCatching {
        val a = JSONArray(text ?: "[]")
        (0 until a.length()).mapNotNull {
            val o = a.optJSONObject(it) ?: return@mapNotNull null
            val id = o.optString("cmdId")
            if (id.isBlank()) null else CmdLogEntry(id, o.optString("type"), o.optString("title"), o.optLong("sentAtMs"), o.optString("status", "sent"), o.optString("reason"))
        }
    }.getOrDefault(emptyList())

    /** يطبّق ردود كاشيرك على الأوامر المستنية، وبعدين يعلّم القديم اللي ما اترد عليهوش. الأحدث الأول. */
    fun applyReplies(list: List<CmdLogEntry>, replies: List<CmdReply>, nowMs: Long): List<CmdLogEntry> {
        val byId = replies.associateBy { it.cmdId }
        return list.map { e ->
            val r = byId[e.cmdId]
            when {
                !e.pending -> e
                r != null -> e.copy(status = r.status, reason = r.reason)
                nowMs - e.sentAtMs > EXPIRE_MS -> e.copy(status = "expired")
                else -> e
            }
        }
    }

    /** سبب الرفض بالعربي بسيط: كاشيرك بيبعت reason بالإنجليزي أو بالعربي، بنعرضه زي ما هو ومعاه جملة تشرح. */
    fun rejectedText(e: CmdLogEntry): String =
        if (e.reason.isBlank()) "Odycash رفض الأمر من غير سبب مكتوب." else "Odycash رفض الأمر: ${e.reason}"
}

/** ليه الأوامر مش متاحة دلوقتي؟ null = متاحة. */
object CmdGate {
    fun blockReason(paired: Boolean, hb: CasherkHeartbeat?, nowMs: Long): String? = when {
        !paired -> "اربط الموبايل بـ Odycash الأول (كود الربط من Odycash على الكمبيوتر)."
        hb == null -> "لسه ما وصلش أي إشارة من Odycash على الكمبيوتر. تأكد إنه شغال ومتصل بالإنترنت."
        !hb.supportsCmd -> "نسخة Odycash على الكمبيوتر لسه ما بتدعمش الأوامر. حدّثها الأول."
        !hb.isFresh(nowMs) -> "Odycash على الكمبيوتر مش متصل دلوقتي (${hb.statusText(nowMs)}). الأوامر هتشتغل لما يتصل."
        else -> null
    }
}
