package com.odycash.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * كاش آخر مزامنة محفوظ على الجهاز (مش في الذاكرة).
 *
 * ليه: المزامنة بتقرأ لحد ١٨١ ملف من درايف. الكاش القديم كان في الذاكرة بس، فكل مرة
 * أندرويد يقتل التطبيق أول فتحة بتنزّل كل الملفات من الأول (١–٢.٥ دقيقة على نت موبايل).
 * دلوقتي بنحفظ نصوص الملفات زي ما نزلت + بصمة modifiedTime بتاعتها، فأول فتحة بتقرأ
 * من الجهاز (مللي ثواني) وتعرض بيانات آخر مرة فورًا، والمزامنة بعد كده بتنزّل اللي اتغيّر بس.
 *
 * بنحفظ النص الخام مش الشكل المفكوك عشان يفضل قارئ واحد للصيغة (CasherkParser) — لو
 * صيغة ملف اتغيّرت بنصلّح مكان واحد.
 */
object SummaryCache {

    /** لو غيّرنا شكل الملف، النسخة القديمة بتترمي بدل ما تتقرا غلط. */
    const val VERSION = 1
    const val FILE_NAME = "casherk-cache.json"

    /** حد أقصى لحجم الكاش؛ أكبر من كده منكتبش (بيحصل نادرًا) عشان ما ناكلش مساحة الموبايل. */
    const val MAX_CHARS = 6 * 1024 * 1024

    /** ملف واحد زي ما نزل من درايف: المعرّف + وقت التعديل (للمقارنة) + النص. */
    data class Entry(val id: String, val modifiedTime: String, val text: String)

    /** لقطة كاملة: الملخص + أوامر التوريد + أوراق الجرد + طلبات الأصناف + طلبات الموردين. */
    data class Snapshot(
        val savedAt: Long,
        val summary: Entry?,
        val po: List<Entry>,
        val counts: List<Entry>,
        val items: List<Entry>,
        val suppliers: List<Entry>,
    ) {
        val all: List<Entry> get() = listOfNotNull(summary) + po + counts + items + suppliers
        val totalChars: Int get() = all.sumOf { it.text.length }
    }

    fun encode(s: Snapshot): String {
        val o = JSONObject()
        o.put("v", VERSION)
        o.put("savedAt", s.savedAt)
        o.put("summary", s.summary?.let { entryToJson(it) } ?: JSONObject.NULL)
        o.put("po", entriesToJson(s.po))
        o.put("counts", entriesToJson(s.counts))
        o.put("items", entriesToJson(s.items))
        o.put("suppliers", entriesToJson(s.suppliers))
        return o.toString()
    }

    /** بيرجّع null لو الملف بايظ أو من نسخة قديمة/جديدة — أسوأ حالة: الواجهة تستنى المزامنة زي الأول. */
    fun decode(text: String): Snapshot? = runCatching {
        val o = JSONObject(text)
        if (o.optInt("v", -1) != VERSION) return null
        val savedAt = o.optLong("savedAt", 0L)
        val summary = o.optJSONObject("summary")?.let { entryFromJson(it) }
        Snapshot(
            savedAt = savedAt,
            summary = summary,
            po = entriesFromJson(o.optJSONArray("po")),
            counts = entriesFromJson(o.optJSONArray("counts")),
            items = entriesFromJson(o.optJSONArray("items")),
            suppliers = entriesFromJson(o.optJSONArray("suppliers")),
        )
    }.getOrNull()

    fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    /** قراءة الكاش — ناديها من Dispatchers.IO. */
    fun load(context: Context): Snapshot? = runCatching {
        val f = file(context)
        if (!f.isFile) return null
        decode(f.readText())
    }.getOrNull()

    /** كتابة الكاش — ناديها من Dispatchers.IO. بترجّع false لو الحجم أكبر من الحد. */
    fun save(context: Context, s: Snapshot): Boolean = runCatching {
        if (s.totalChars > MAX_CHARS) return false
        val tmp = File(context.filesDir, "$FILE_NAME.tmp")
        tmp.writeText(encode(s))
        val dst = file(context)
        if (dst.exists()) dst.delete()
        tmp.renameTo(dst)
    }.getOrDefault(false)

    fun clear(context: Context) {
        runCatching { file(context).delete() }
        runCatching { File(context.filesDir, "$FILE_NAME.tmp").delete() }
    }

    private fun entryToJson(e: Entry) = JSONObject().apply {
        put("id", e.id)
        put("mt", e.modifiedTime)
        put("text", e.text)
    }

    private fun entryFromJson(o: JSONObject): Entry? {
        val id = o.optString("id")
        val text = o.optString("text")
        if (id.isBlank() || text.isBlank()) return null
        return Entry(id, o.optString("mt"), text)
    }

    private fun entriesToJson(list: List<Entry>) = JSONArray().apply { list.forEach { put(entryToJson(it)) } }

    private fun entriesFromJson(arr: JSONArray?): List<Entry> {
        if (arr == null) return emptyList()
        val out = ArrayList<Entry>(arr.length())
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { entryFromJson(it) }?.let { out.add(it) }
        return out
    }
}
