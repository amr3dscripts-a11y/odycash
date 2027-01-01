package com.amr3d.odycash.google

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.amr3d.odycash.AppModel
import com.amr3d.odycash.core.MobileImport
import com.amr3d.odycash.core.SummaryBuilder
import com.amr3d.odycash.model.MobileRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.OffsetDateTime
import java.time.ZoneId

/** مزامنة Odycash مع جوجل درايف: يستلم الأصناف اللي اتسجلت من الموبايل، ويكتب الملخص والنبضة اللي الموبايل بيقراهم. */
object GoogleSync {
    private const val NEWITEM = "casherk-newitem-"
    private const val SUMMARY = "casherk-summary.json"
    private const val HEARTBEAT = "casherk-heartbeat.json"
    private val zone = ZoneId.of("Africa/Cairo")

    var linked by mutableStateOf(false); private set
    var busy by mutableStateOf(false); private set
    var status by mutableStateOf(""); private set
    var lastSyncMs by mutableStateOf(0L); private set
    /** عدد الأصناف اللي وصلت في آخر مزامنة (صفر = مفيش جديد). */
    var lastCount by mutableStateOf(0); private set
    /** آخر خطأ مزامنة. فاضي = آخر محاولة نجحت. */
    var lastError by mutableStateOf(""); private set
    /** إيميل حساب جوجل المربوط (بيتقري مرة واحدة من درايف) — عشان يبان مربوط بأنهي حساب. */
    var accountEmail by mutableStateOf(""); private set

    /** «آخر استلام ١٤:٠٥ · ٣ أصناف» أو «لسه محصلش استلام» — بيتعرض في الشريط العلوي وشاشة الموبايل. */
    fun lastSyncLabel(): String =
        if (lastSyncMs == 0L) "لسه محصلش استلام"
        else syncStatusText(lastCount, lastSyncMs)

    private var auth: GoogleAuth? = null
    private var api: DriveApi? = null
    private val pending = LinkedHashMap<String, String>() // id الطلب -> الحالة الجديدة (added / discarded)
    private var lastSummaryHash = 0
    private var lastSummaryAt = 0L

    val configured: Boolean get() = GoogleConfig.configured

    fun init(dir: File) {
        if (auth != null) return
        try {
            val a = GoogleAuth(dir); auth = a; api = DriveApi(a); linked = a.linked()
        } catch (t: Throwable) {
            status = "الربط مش شغال على الجهاز ده: ${t.message ?: t.javaClass.simpleName}"
        }
    }

    /** يسجّل إن المدير اعتمد/رفض طلبات، وهتتبلّغ للموبايل في أول مزامنة. */
    fun enqueue(ids: Collection<String>, newStatus: String) {
        synchronized(pending) { ids.forEach { pending[it] = newStatus } }
    }

    suspend fun link(model: AppModel) {
        val a = auth ?: return
        if (busy) return
        busy = true; status = "افتح المتصفح ووافق على الربط…"
        val err = try { withContext(Dispatchers.IO) { a.login() } } catch (t: Throwable) { t.message ?: t.javaClass.simpleName }
        linked = a.linked()
        busy = false
        if (err != null) status = "الربط ماتمش: $err" else syncNow(model)
    }

    fun unlink() { auth?.unlink(); linked = false; status = "اتفك الربط"; accountEmail = "" }

    private const val BACKUP = "odycash-backup-"
    var backups by mutableStateOf<List<String>>(emptyList()); private set

    /** نسخة على الدرايف بتاريخ النهارده (بنحتفظ بآخر ٧). بتتنده من خيط خلفي. */
    private fun uploadBackup(a: DriveApi, text: String, day: String) {
        a.upsert("$BACKUP$day.json", text)
        a.list("name contains '$BACKUP' and trashed=false", 50).drop(7).forEach { runCatching { a.delete(it.id) } }
    }
    suspend fun backupNow(model: AppModel): String {
        val a = api ?: return "الربط مش شغال"
        val text = model.backupText() ?: return "مفيش بيانات تتنسخ"
        val day = java.time.LocalDate.now(zone).toString()
        return try {
            withContext(Dispatchers.IO) { uploadBackup(a, text, day) }
            model.update { it.copy(lastBackupDay = day) }; "اتحفظت نسخة على الدرايف ($day)"
        } catch (t: Throwable) { "فشل: ${t.message}" }
    }
    suspend fun listBackups(): List<Pair<String, String>> {
        val a = api ?: return emptyList()
        return try { withContext(Dispatchers.IO) { a.list("name contains '$BACKUP' and trashed=false", 50).map { it.id to it.name } } } catch (t: Throwable) { emptyList() }
    }
    suspend fun restoreBackup(model: AppModel, fileId: String): Boolean {
        val a = api ?: return false
        return try {
            val text = withContext(Dispatchers.IO) { a.read(fileId) }
            val tmp = java.io.File.createTempFile("ody-restore", ".json"); tmp.writeText(text)
            val ok = model.restoreFrom(tmp); tmp.delete(); ok
        } catch (t: Throwable) { false }
    }

    private class Result(val requests: List<MobileRequest>, val done: Set<String>)

    suspend fun syncNow(model: AppModel) {
        val a = api ?: return
        if (!linked || busy) return
        busy = true; status = "بيزامن…"
        try {
            if (accountEmail.isBlank()) accountEmail = runCatching { a.aboutEmail() }.getOrDefault("")
            val known = model.data.inbox.map { it.id }.toSet() + model.data.importedIds
            val marks = synchronized(pending) { LinkedHashMap(pending) }
            val snapshot = model.data
            val res = withContext(Dispatchers.IO) { io(a, known, marks, snapshot) }
            val n = model.addToInbox(res.requests)
            synchronized(pending) { res.done.forEach { pending.remove(it) } }
            lastSyncMs = System.currentTimeMillis()
            lastCount = n
            lastError = ""
            val day = java.time.LocalDate.now(zone).toString()
            if (model.data.lastBackupDay != day) backupNow(model)
            status = syncStatusText(n, lastSyncMs)
        } catch (t: Throwable) {
            lastError = t.message ?: t.javaClass.simpleName
            status = "فشلت المزامنة: $lastError"
            linked = runCatching { auth?.linked() }.getOrNull() ?: false
        } finally { busy = false }
    }

    private fun io(a: DriveApi, known: Set<String>, marks: Map<String, String>, data: com.amr3d.odycash.data.AppData): Result {
        val nowIso = OffsetDateTime.now(zone).toString()
        val files = a.list("name contains '$NEWITEM' and trashed=false", 200)
        val reqs = files.mapNotNull { f ->
            val id = f.name.removePrefix(NEWITEM).removeSuffix(".json")
            if (id in known) null else MobileImport.parse(a.read(f.id))
        }
        val done = HashSet<String>()
        marks.forEach { (id, st) ->
            val f = files.firstOrNull { it.name == "$NEWITEM$id.json" }
            if (f == null) done += id else runCatching { a.update(f.id, MobileImport.withStatus(a.read(f.id), st, nowIso)) }.onSuccess { done += id }
        }
        val sum = SummaryBuilder.full(data, System.currentTimeMillis(), zone)
        val h = sum.replace(Regex("\"generatedAt\":\"[^\"]*\""), "").hashCode()
        val now = System.currentTimeMillis()
        if (h != lastSummaryHash || now - lastSummaryAt > 10 * 60_000L) {
            a.upsert(SUMMARY, sum); lastSummaryHash = h; lastSummaryAt = now
        }
        a.upsert(HEARTBEAT, SummaryBuilder.heartbeat(nowIso, "odycash-0.1.0"))
        return Result(reqs, done)
    }
}

/**
 * نص شريط المزامنة — دالة نقية عشان تتختبر. أهم حاجة فيها: **الفشل يبان**.
 * قبل كده الشريط كان بيعرض «آخر استلام» بس، فنسخة مفاتيح جوجل فيها فاضية كانت بتفشل كل ٦٠ ثانية وهي ساكتة،
 * والمستخدم يشوف «آخر استلام» قديم ويفتكر إن كل حاجة تمام.
 */
internal fun syncPillText(configured: Boolean, linked: Boolean, busy: Boolean, lastError: String, lastSyncLabel: String): String = when {
    !configured -> "النسخة دي مش متظبطة بمفاتيح جوجل"
    !linked -> "الموبايل مش مربوط"
    lastError.isNotBlank() -> "آخر محاولة فشلت: " + lastError.trim().take(60)
    busy -> "بيزامن…"
    else -> lastSyncLabel
}

/**
 * نص الحالة بعد أي مزامنة: عدد الأصناف اللي وصلت + وقت المحاولة (٢٤ ساعة، بتوقيت القاهرة).
 * صفر أصناف معناها «مفيش جديد» — المستخدم لازم يشوف إن المحاولة حصلت فعلًا.
 */
internal fun syncStatusText(count: Int, atMs: Long, zone: ZoneId = ZoneId.of("Africa/Cairo")): String {
    val hm = java.time.OffsetDateTime.ofInstant(java.time.Instant.ofEpochMilli(atMs), zone)
        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
    return if (count > 0) "استلمت $count صنف · آخر استلام $hm" else "مفيش جديد · آخر استلام $hm"
}
