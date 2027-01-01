package com.odycash.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import com.odycash.app.core.Calc
import com.odycash.app.core.CasherkHeartbeat
import com.odycash.app.core.CmdBuilder
import com.odycash.app.core.CmdGate
import com.odycash.app.core.CmdLog
import com.odycash.app.core.CmdLogEntry
import com.odycash.app.core.CmdReply
import com.odycash.app.core.CmdSigner
import com.odycash.app.core.cmdNow
import com.odycash.app.data.PairStore
import com.odycash.app.core.CSupplier
import com.odycash.app.core.PoLine
import com.odycash.app.data.Auth
import com.odycash.app.data.AlertChecker
import com.odycash.app.data.CasherkDrive
import com.odycash.app.data.CasherkCheckWorker
import com.odycash.app.data.SummaryCache
import com.odycash.app.data.DemoData
import com.odycash.app.core.CasherkParser
import com.odycash.app.core.CasherkSummary
import com.odycash.app.core.CountApply
import com.odycash.app.core.NewItemRequest
import com.odycash.app.core.NewSupplierRequest
import com.odycash.app.core.PurchaseOrder
import com.odycash.app.core.StocktakeCount
import com.odycash.app.core.StocktakeDraft
import com.odycash.app.core.StocktakeLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** حالة التطبيق كاملة: الربط، التنزيل، والبيانات المقروءة من آخر نسخة. */
class AppState(context: Context) {

    private val appContext = context.applicationContext

    /**
     * نسخة المعاينة: بتفتح على داتا تجريبية جاهزة، ومفيش أي اتصال بجوجل درايف ولا ربط حساب.
     * كائنات المصادقة نفسها بتتبني null، فمفيش أي مسار يقدر يقرا أو يكتب على درايف.
     */
    val demo: Boolean = BuildConfig.DEMO_DATA

    /** التحقق من تحديث التطبيق وتنزيله (قناة odycash-updates). */
    val updater by lazy { com.odycash.app.core.UpdateState(appContext, "odycash") }
    private val clientId: String = appContext.getString(R.string.drive_client_id).trim()

    val auth: Auth? = if (demo || clientId.isBlank()) null else Auth(appContext, clientId, appContext.getString(R.string.drive_client_secret).trim())
    /** معرّف عميل كاشيرك: من متغيرات البيئة لو موجودة، وإلا نفس عميل سطح المكتب اللي في drive_config.xml. */
    private val casherkClientId: String = BuildConfig.CASHERK_CLIENT_ID.trim()
        .ifBlank { appContext.getString(R.string.drive_client_id).trim() }
    /**
     * سر العميل: عميل جوجل بتاع كاشيرك من نوع Desktop، وجوجل بتطلب السر إجباريًا في تبديل الكود
     * (من غيره: client_secret is missing). ده نموذج جوجل نفسه للتطبيقات المثبّتة: السر جوه البرنامج
     * ومش سري فعلًا، وكاشيرك على ويندوز بيشحنه جوه الـexe بنفس الطريقة.
     */
    private val casherkSecret: String = BuildConfig.CASHERK_CLIENT_SECRET.trim()
        .ifBlank { appContext.getString(R.string.drive_client_secret).trim() }

    /** ربط تاني منفصل لكاشيرك: معرّف عميل كاشيرك وصلاحية appdata، وتخزين توكن لوحده. null لو مش متظبط في البيلد. */
    val casherkAuth: Auth? = if (demo || casherkClientId.isBlank()) null else Auth(
        appContext, casherkClientId, casherkSecret,
        scope = Auth.SCOPE_APPDATA, prefsName = "auth_casherk",
    )
    private val casherkDrive: CasherkDrive? = casherkAuth?.let { CasherkDrive(it) }

    /** مربوط فعلاً بحساب جوجل (مش بيانات تجريبية). الشارات الخضرا بتقرأ من هنا بس. */
    var casherkConnected by mutableStateOf(casherkAuth?.isConnected == true)
        private set
    /** إيميل حساب جوجل المربوط فعلًا (بيتقري من درايف نفسه). */
    var casherkEmail by mutableStateOf("")
        private set
    /** وقت آخر مزامنة ناجحة على الموبايل. */
    var casherkLastSyncMs by mutableStateOf<Long?>(null)
        private set
    /** صورة حساب جوجل المربوط (null معناها نعرض الأيقونة). */
    var casherkPhoto by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
        private set
    private var casherkPhotoUrl = ""
    /** صفحة الحساب مفتوحة. */
    var showAccount by mutableStateOf(false)
        private set
    fun openAccount() { showAccount = true }
    fun closeAccount() { showAccount = false }

    /** يقرا إيميل الحساب المربوط وصورته من درايف (لو مربوط). كله أفضل جهد. */
    suspend fun loadAccountInfo() {
        if (demo) return
        val d = casherkDrive ?: return
        if (!casherkConnected) return
        val prof = withContext(Dispatchers.IO) { runCatching { d.accountProfile() }.getOrNull() }
        if (prof != null) {
            if (prof.first.isNotBlank()) casherkEmail = prof.first
            val url = prof.second
            if (url.isNotBlank() && url != casherkPhotoUrl) {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        d.fetchPhotoBytes(url)?.let { b ->
                            android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size)
                                ?.asImageBitmap()
                        }
                    }.getOrNull()
                }
                if (bmp != null) {
                    casherkPhoto = bmp
                    casherkPhotoUrl = url
                }
            }
        }
        if (casherkEmail.isBlank()) {
            // fallback قديم: لو about.user رجّع فاضي جرّب القراءة القديمة
            val mail = withContext(Dispatchers.IO) { runCatching { d.accountEmail() }.getOrNull() }
            if (!mail.isNullOrBlank()) casherkEmail = mail
        }
    }

    var casherkBusy by mutableStateOf(false)
    /** مزامنة يدوية شغالة (زر «زامن دلوقتي») — منفصلة عن casherkBusy بتاع الربط عشان الزرار ما يفضلش متعلّق. */
    var casherkSyncing by mutableStateOf(false)
        private set

    /** دوسة على الفقاعة: افتح شاشة «محتاج مراجعة» (شاشة كاشيرك بتستهلكها وترجّعها false). */
    var pendingReview by mutableStateOf(false)

    /** البيانات المعروضة دي من الكاش المحفوظ على الجهاز ولسه ما اتزامنتش من درايف في الجلسة دي. */
    var casherkFromCache by mutableStateOf(false)
        private set

    val configured: Boolean get() = auth != null

    /** وضع التطبيق: "casherk" (آخر اختيار متحفوظ)، وفاضي لو لسه ما اتختارش. */
    var mode by mutableStateOf(appContext.getSharedPreferences("shopinfo", android.content.Context.MODE_PRIVATE).getString("app_mode", "") ?: "")
        private set
    /** شاشة اختيار الوضع ظاهرة: التطبيق يفتح عليها كل مرة، وبعد زرار الرجوع من وضع اودي كاش. */
    var showChooser by mutableStateOf(true)
        private set
    fun chooseMode(m: String) {
        mode = m
        showChooser = false
        appContext.getSharedPreferences("shopinfo", android.content.Context.MODE_PRIVATE).edit().putString("app_mode", m).apply()
    }
    fun openChooser() { showChooser = true }

    /**
     * دوسة على الفقاعة/الإشعار: نفتح شاشة «محتاج مراجعة» فورًا.
     * من غيّرش وضع التطبيق المحفوظ — بس بنعدّي شاشة اختيار الوضع.
     */
    fun openReviewFromNotification() {
        pendingReview = true
        showChooser = false
    }

    var connected by mutableStateOf(auth?.isConnected == true)
        private set
    var busy by mutableStateOf(false)
        private set
    var statusMessage by mutableStateOf<String?>(null)
    /** بصمة جهاز الكمبيوتر (إعداد lic_mid في النسخة الاحتياطية)، تتحفظ آخر قيمة عشان تظهر قبل أول تحديث. */
    /** تاريخ انتهاء اشتراك برنامج الكمبيوتر (مفكوك من lic_code للعرض فقط)، بيتحفظ آخر قيمة. */
    /** الحد اليومي للوارد وللصادر (من إعدادات برنامج الكمبيوتر). */
    var dailyLimit by mutableStateOf(Calc.DEFAULT_DAILY_LIMIT)
        private set

    /** الحد الأقصى لرصيد المحفظة (من إعدادات برنامج الكمبيوتر). */
    var maxBalance by mutableStateOf(Calc.DEFAULT_MAX_BALANCE)
        private set

    /** ملخص الشاشة الرئيسية، يُحسب مع كل تحديث. */
    /** تنبيهات الخطوط (قرب من الحد أو رصيد منخفض). */
    /** أرباح آخر ١٤ يوم للرسم البياني. */
    /** أرباح آخر ٨ أسابيع للرسم البياني. */
    /** أكثر الخطوط شغلاً هذا الشهر. */
    /** أداء الموظفين: النهارده والشهر. */
    /** أكثر العملاء تعاملاً (من أرقام موبايل عمليات الصادر). */
    /** مقارنة الشهر الحالي بالشهر السابق. */
    /** ملخص كاشيرك (قراءة فقط) لو الملف موجود على درايف، وإلا null. */
    var casherk by mutableStateOf<CasherkSummary?>(null)
        private set

    /** طلبات التوريد المقروءة من فولدر casherk-purchase-orders. */
    var purchaseOrders by mutableStateOf<List<PurchaseOrder>>(emptyList())
        private set

    /** أوراق الجرد المقروءة من ملفات casherk-count-*. */
    var stocktakes by mutableStateOf<List<StocktakeCount>>(emptyList())
        private set

    /** آخر نبضة من كاشيرك على الكمبيوتر (casherk-heartbeat.json) أو null لو لسه ما وصلتش. */
    var heartbeat by mutableStateOf<CasherkHeartbeat?>(null)
        private set
    private var heartbeatStamp = ""

    /** سجل الأوامر اللي اتبعتت لكاشيرك (الأحدث الأول) وحالة كل واحد. */
    var cmdLog by mutableStateOf<List<CmdLogEntry>>(CmdLog.parse(null))
        private set
    private var cmdLogLoaded = false
    private fun cmdPrefs() = appContext.getSharedPreferences("casherk_cmds", android.content.Context.MODE_PRIVATE)
    private fun loadCmdLog() {
        if (cmdLogLoaded) return
        cmdLogLoaded = true
        cmdLog = CmdLog.parse(cmdPrefs().getString("log", null))
    }
    private fun saveCmdLog(list: List<CmdLogEntry>) {
        cmdLog = list.take(CmdLog.KEEP)
        cmdPrefs().edit().putString("log", CmdLog.toJson(cmdLog)).apply()
    }

    /** مخزن مفتاح الربط (مشفّر)، بيتفتح أول مرة الشاشة تحتاجه بس. */
    private val pairStore: PairStore? by lazy { PairStore.encrypted(appContext) }
    var paired by mutableStateOf(false)
        private set
    var pairError by mutableStateOf<String?>(null)
        private set
    fun loadPairing() {
        loadCmdLog()
        paired = pairStore?.paired == true
        if (pairStore == null) pairError = "تخزين المفتاح الآمن مش شغال على الموبايل ده."
    }
    /** يربط بالكود المكتوب. يرجع null لو نجح أو رسالة الخطأ. */
    fun pairWith(code: String): String? {
        val st = pairStore ?: return "تخزين المفتاح الآمن مش شغال على الموبايل ده."
        val err = st.savePaste(code)
        paired = st.paired
        return err
    }
    fun unpair() { pairStore?.clear(); paired = false }

    /** حالة جهاز الكمبيوتر + سبب منع الأوامر لو فيه. */
    fun cmdBlockReason(): String? = CmdGate.blockReason(paired, heartbeat, System.currentTimeMillis())

    /**
     * يوقّع أمر ويبعته لكاشيرك. يرجع null لو اتبعت، أو رسالة الخطأ.
     * من غير ربط أو لو كاشيرك مش متصل ما بيتبعتش حاجة (عشان الأمر ما يتقبلش متأخر).
     */
    suspend fun sendCommand(type: String, title: String, build: (cmdId: String, by: String, ts: String) -> org.json.JSONObject): String? {
        if (demo) return "نسخة معاينة: الأوامر متوقفة."
        loadCmdLog()
        val d = casherkDrive ?: return "ربط Odycash مش متظبط"
        cmdBlockReason()?.let { return it }
        val key = pairStore?.key() ?: return "مفتاح الربط مش موجود. اربط الموبايل من جديد."
        val cmdId = "cmd-" + java.util.UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val signed = CmdSigner.sign(build(cmdId, "المدير (الموبايل)", cmdNow(now)), key)
        val res = withContext(Dispatchers.IO) { runCatching { d.createCmd(cmdId, signed.toString()) } }
        return res.fold(
            onSuccess = {
                saveCmdLog(listOf(CmdLogEntry(cmdId, type, title, now)) + cmdLog)
                null
            },
            onFailure = { e -> if (e is java.io.IOException) "تعذّر الإرسال. اتأكد من الإنترنت." else (e.message ?: "تعذّر الإرسال") },
        )
    }

    /** يقرأ نبضة كاشيرك وردوده على الأوامر. بيتنده بعد كل تحديث ومفيش أي فشل فيه بيكسّر باقي التحديث. */
    private suspend fun refreshCmdState() {
        val d = casherkDrive ?: return
        loadCmdLog()
        runCatching {
            withContext(Dispatchers.IO) {
                val hbFile = d.findFile(com.odycash.app.data.CasherkDrive.HEARTBEAT_NAME)
                var hb = heartbeat
                var stamp = heartbeatStamp
                if (hbFile == null) { hb = null; stamp = "" }
                else if (hbFile.modifiedTime != stamp || hb == null) { hb = CasherkHeartbeat.parse(d.readText(hbFile.id)); stamp = hbFile.modifiedTime }
                val pendingIds = cmdLog.filter { it.pending }.map { it.cmdId }.toSet()
                val replies = if (pendingIds.isEmpty()) emptyList() else d.listReplyFiles()
                    .filter { r -> pendingIds.any { r.name.contains(it) } }
                    .mapNotNull { CmdReply.parse(d.readText(it.id)) }
                Triple(hb, stamp, replies)
            }
        }.onSuccess { (hb, stamp, replies) ->
            heartbeat = hb
            heartbeatStamp = stamp
            val updated = CmdLog.applyReplies(cmdLog, replies, System.currentTimeMillis())
            if (updated != cmdLog) saveCmdLog(updated)
        }
    }

    /** طلبات الأصناف الجديدة المقروءة من ملفات casherk-newitem-*. */
    var newItems by mutableStateOf<List<NewItemRequest>>(emptyList())
        private set

    /** طلبات الموردين الجدد المقروءة من ملفات casherk-newsupplier-*. */
    var newSuppliers by mutableStateOf<List<NewSupplierRequest>>(emptyList())
        private set

    private val stocktakeDraftFile: File get() = File(appContext.filesDir, "stocktake-draft.json")

    /** مسودة الجرد المحلية (بتتحفظ على الجهاز وبتتجدد مع كل تغيير لحد الإرسال). */
    var stocktakeDraft by mutableStateOf<StocktakeDraft?>(
        try { stocktakeDraftFile.takeIf { it.exists() }?.readText()?.let { StocktakeDraft.parse(it) } } catch (_: Exception) { null },
    )
        private set

    /** يحفظ/يمسح مسودة الجرد المحلية. */
    fun saveStocktakeDraft(draft: StocktakeDraft?) {
        stocktakeDraft = draft
        try {
            if (draft == null) stocktakeDraftFile.delete() else stocktakeDraftFile.writeText(draft.toJson().toString())
        } catch (_: Exception) {}
    }

    /** آخر خطأ في قراءة بيانات كاشيرك (null لو تمام). */
    var casherkError by mutableStateOf<String?>(null)
        private set

    /** تقرير تشخيص الربط بكاشيرك (بيظهر في شاشة «مفيش بيانات»). */
    var casherkDiag by mutableStateOf<String?>(null)
    var casherkDiagBusy by mutableStateOf(false)
        private set

    private var casherkRunning = false
    private var casherkSummaryTime = ""

    /** كاش ملفات التوريد حسب modifiedTime من درايف: الاستطلاع السريع بيقرأ بس اللي اتغيّر. */
    private var poStamps = emptyMap<String, String>()
    private var poCache = emptyMap<String, PurchaseOrder>()
    private var countStamps = emptyMap<String, String>()
    private var countCache = emptyMap<String, StocktakeCount>()
    private var niStamps = emptyMap<String, String>()
    private var niCache = emptyMap<String, NewItemRequest>()
    private var nsStamps = emptyMap<String, String>()
    private var nsCache = emptyMap<String, NewSupplierRequest>()

    /** نصوص الملفات زي ما نزلت من درايف — بتحفظ على الجهاز عشان الفتحة الجاية ما تنزّلهاش تاني. */
    private val rawTexts = mutableMapOf<String, String>()
    private var summaryRaw: String? = null
    private var summaryId = ""
    private var cacheHydrated = false

    /** يفتح صفحة جوجل لربط كاشيرك (حساب جوجل نفسه أو غيره) ثم يحمّل البيانات. */
    suspend fun connectCasherk(context: Context) {
        if (demo) {
            casherkError = "نسخة معاينة: الربط بحساب جوجل متوقف. اللي بتشوفه بيانات تجريبية."
            return
        }
        val a = casherkAuth ?: run {
            casherkError = "نسخة التطبيق دي مفيهاش بيانات ربط Odycash (معرّف العميل مش متظبط في البناء). بلّغ عمرو بالرسالة دي."
            return
        }
        casherkBusy = true
        casherkError = null
        try {
            val err = a.signIn(context)
            if (err != null) {
                casherkError = err
            } else {
                casherkConnected = true
                loadAccountInfo()
                refreshCasherk()
            }
        } finally {
            casherkBusy = false
        }
    }

    /** يفك ربط كاشيرك. */
    suspend fun disconnectCasherk() {
        if (demo) return
        casherkBusy = true
        try { casherkAuth?.signOut() } finally { casherkBusy = false }
        casherkBusy = true
        casherkConnected = false
        casherk = null
        purchaseOrders = emptyList()
        stocktakes = emptyList()
        newItems = emptyList()
        newSuppliers = emptyList()
        poStamps = emptyMap()
        poCache = emptyMap()
        countStamps = emptyMap()
        countCache = emptyMap()
        niStamps = emptyMap()
        niCache = emptyMap()
        nsStamps = emptyMap()
        nsCache = emptyMap()
        casherkSummaryTime = ""
        casherkError = null
        casherkEmail = ""
        casherkPhoto = null
        casherkPhotoUrl = ""
        casherkLastSyncMs = null
        rawTexts.clear()
        summaryRaw = null
        summaryId = ""
        cacheHydrated = false
        casherkFromCache = false
        SummaryCache.clear(appContext)
        casherkBusy = false
    }

    /**
     * يفتح الواجهة فورًا بآخر مزامنة محفوظة على الجهاز، قبل أي نت من درايف.
     * قبل كده: كل فتحة بعد ما أندرويد يقتل التطبيق كانت بتنزّل لحد ١٨١ ملف من درايف
     * (الملخص + ٦٠ أمر شراء + ٤٠ جرد + ٤٠ صنف + ٤٠ مورد) = ١–٢.٥ دقيقة على نت موبايل.
     * دلوقتي: قراءة ملف واحد من الجهاز وتفكيكه = مللي ثواني، والمزامنة بعدها بتستبدل لو في جديد.
     */
    suspend fun hydrateCasherkCache() {
        if (demo) return
        if (cacheHydrated || !casherkConnected) return
        cacheHydrated = true
        val t0 = System.currentTimeMillis()
        val snap = withContext(Dispatchers.IO) { SummaryCache.load(appContext) } ?: return
        val parsed = withContext(Dispatchers.IO) {
            runCatching {
                val sum = snap.summary?.let { e ->
                    CasherkParser.parse(e.text)?.let { p ->
                        if (p.generatedAtMs == null) p.copy(generatedAtMs = CasherkParser.parseTime(e.modifiedTime)) else p
                    }
                }
                CacheParsed(
                    sum = sum,
                    pos = snap.po.mapNotNull { e -> PurchaseOrder.parse(e.text, e.id) },
                    counts = snap.counts.mapNotNull { e -> StocktakeCount.parse(e.text)?.copy(driveId = e.id) },
                    nis = snap.items.mapNotNull { e -> NewItemRequest.parse(e.text)?.copy(driveId = e.id) },
                    sups = snap.suppliers.mapNotNull { e -> NewSupplierRequest.parse(e.text)?.copy(driveId = e.id) },
                )
            }.getOrNull()
        } ?: return
        casherk = parsed.sum
        casherkSummaryTime = snap.summary?.modifiedTime ?: ""
        summaryRaw = snap.summary?.text
        summaryId = snap.summary?.id ?: ""
        purchaseOrders = parsed.pos.sortedByDescending { it.updatedAt }
        stocktakes = parsed.counts.sortedByDescending { it.updatedAt }
        newItems = parsed.nis.sortedByDescending { it.updatedAt }
        newSuppliers = parsed.sups.sortedByDescending { it.createdAt }
        poStamps = snap.po.associate { it.id to it.modifiedTime }
        poCache = parsed.pos.associateBy { it.id }
        countStamps = snap.counts.associate { it.id to it.modifiedTime }
        countCache = parsed.counts.mapNotNull { c -> c.driveId?.let { it to c } }.toMap()
        niStamps = snap.items.associate { it.id to it.modifiedTime }
        niCache = parsed.nis.mapNotNull { n -> n.driveId?.let { it to n } }.toMap()
        nsStamps = snap.suppliers.associate { it.id to it.modifiedTime }
        nsCache = parsed.sups.mapNotNull { n -> n.driveId?.let { it to n } }.toMap()
        rawTexts.clear()
        snap.all.forEach { rawTexts[it.id] = it.text }
        casherkLastSyncMs = snap.savedAt.takeIf { it > 0 }
        casherkFromCache = true
        android.util.Log.i(
            "OdyTiming",
            "فتح من الكاش: ${System.currentTimeMillis() - t0} مللي، ${snap.all.size} ملف، ${snap.totalChars} حرف",
        )
    }

    /** بيانات الكاش بعد تفكيكها (نوع داخلي صغير عشان الدالة تفضل مقروءة). */
    private data class CacheParsed(
        val sum: CasherkSummary?,
        val pos: List<PurchaseOrder>,
        val counts: List<StocktakeCount>,
        val nis: List<NewItemRequest>,
        val sups: List<NewSupplierRequest>,
    )

    /** يحفظ اللقطة الحالية على الجهاز (نصوص الملفات + بصمات modifiedTime) عشان الفتحة الجاية تبقى فورية. */
    private suspend fun saveCasherkCache(savedAt: Long) {
        val keep = poStamps.keys + countStamps.keys + niStamps.keys + nsStamps.keys
        rawTexts.keys.retainAll(keep)
        fun entries(stamps: Map<String, String>) = stamps.keys.mapNotNull { id ->
            rawTexts[id]?.let { SummaryCache.Entry(id, stamps[id] ?: "", it) }
        }
        val snap = SummaryCache.Snapshot(
            savedAt = savedAt,
            summary = summaryRaw?.let { SummaryCache.Entry(summaryId, casherkSummaryTime, it) },
            po = entries(poStamps),
            counts = entries(countStamps),
            items = entries(niStamps),
            suppliers = entries(nsStamps),
        )
        val ok = withContext(Dispatchers.IO) { SummaryCache.save(appContext, snap) }
        android.util.Log.i("OdyTiming", "حفظ الكاش: ${snap.all.size} ملف، ${snap.totalChars} حرف، نجح=$ok")
    }

    /** يحدّث ملخص كاشيرك وطلبات التوريد. فشله ما بيعطّلش باقي الشاشات. */
    suspend fun refreshCasherk() {
        if (demo) return
        val d = casherkDrive ?: return
        if (!casherkConnected || casherkRunning) return
        casherkRunning = true
        val t0 = System.currentTimeMillis()
        var downloads = 0
        try {
        if (pendingCountActions.isEmpty()) loadPendingCounts()
        val res = withContext(Dispatchers.IO) {
            runCatching {
                val f = d.findSummary()
                var sum: CasherkSummary? = casherk
                var time = casherkSummaryTime
                if (f == null) {
                    sum = null
                    time = ""
                    summaryRaw = null
                    summaryId = ""
                } else if (f.modifiedTime != casherkSummaryTime || sum == null) {
                    val text = d.readText(f.id)
                    downloads++
                    summaryRaw = text
                    summaryId = f.id
                    val parsed = CasherkParser.parse(text)
                    // وقت التحديث: من الملف نفسه، وإلا من وقت تعديل الملف على درايف
                    sum = if (parsed != null && parsed.generatedAtMs == null) parsed.copy(generatedAtMs = CasherkParser.parseTime(f.modifiedTime)) else parsed
                    time = f.modifiedTime
                }
                // قراءة ذكية: بنقارن modifiedTime لكل ملف ومنقراش غير اللي اتغيّر (عشان الاستطلاع كل ٦٠ ثانية يفضل خفيف).
                val remotes = d.listPoFiles().take(60)
                val keep = remotes.map { it.id }.toSet()
                val stamps = poStamps.toMutableMap().apply { keys.retainAll(keep) }
                val cache = poCache.toMutableMap().apply { keys.retainAll(keep) }
                val pos = remotes.mapNotNull { r ->
                    val cached = cache[r.id]
                    if (cached != null && stamps[r.id] == r.modifiedTime) cached
                    else {
                        val text = d.readText(r.id)
                        downloads++
                        rawTexts[r.id] = text
                        val parsed = PurchaseOrder.parse(text, r.id)
                        if (parsed != null) { cache[r.id] = parsed; stamps[r.id] = r.modifiedTime }
                        parsed
                    }
                }
                poStamps = stamps
                poCache = cache
                // نفس الفكرة لأوراق الجرد: الأندرويد بيبعتها وكاشيرك بيغيّر حالتها، فـ modifiedTime هو المرجع.
                val countRemotes = d.listCountFiles().take(40)
                val cKeep = countRemotes.map { it.id }.toSet()
                val cStamps = countStamps.toMutableMap().apply { keys.retainAll(cKeep) }
                val cCache = countCache.toMutableMap().apply { keys.retainAll(cKeep) }
                val counts = countRemotes.mapNotNull { r ->
                    val cached = cCache[r.id]
                    if (cached != null && cStamps[r.id] == r.modifiedTime) cached
                    else {
                        val text = d.readText(r.id)
                        downloads++
                        rawTexts[r.id] = text
                        val parsed = StocktakeCount.parse(text)
                        if (parsed != null) {
                            val withId = parsed.copy(driveId = r.id)
                            cCache[r.id] = withId; cStamps[r.id] = r.modifiedTime
                            withId
                        } else null
                    }
                }
                countStamps = cStamps
                countCache = cCache
                // طلبات الأصناف الجديدة: نفس كاش modifiedTime.
                val niRemotes = d.listNewItemFiles().take(40)
                val nKeep = niRemotes.map { it.id }.toSet()
                val nStamps = niStamps.toMutableMap().apply { keys.retainAll(nKeep) }
                val nCache = niCache.toMutableMap().apply { keys.retainAll(nKeep) }
                val nis = niRemotes.mapNotNull { r ->
                    val cached = nCache[r.id]
                    if (cached != null && nStamps[r.id] == r.modifiedTime) cached
                    else {
                        val text = d.readText(r.id)
                        downloads++
                        rawTexts[r.id] = text
                        val parsed = NewItemRequest.parse(text)
                        if (parsed != null) {
                            val withId = parsed.copy(driveId = r.id)
                            nCache[r.id] = withId; nStamps[r.id] = r.modifiedTime
                            withId
                        } else null
                    }
                }
                niStamps = nStamps
                niCache = nCache
                // طلبات الموردين الجدد: نفس كاش modifiedTime.
                val nsRemotes = d.listNewSupplierFiles().take(40)
                val sKeep = nsRemotes.map { it.id }.toSet()
                val sStamps = nsStamps.toMutableMap().apply { keys.retainAll(sKeep) }
                val sCache = nsCache.toMutableMap().apply { keys.retainAll(sKeep) }
                val sups = nsRemotes.mapNotNull { r ->
                    val cached = sCache[r.id]
                    if (cached != null && sStamps[r.id] == r.modifiedTime) cached
                    else {
                        val text = d.readText(r.id)
                        downloads++
                        rawTexts[r.id] = text
                        val parsed = NewSupplierRequest.parse(text)
                        if (parsed != null) {
                            val withId = parsed.copy(driveId = r.id)
                            sCache[r.id] = withId; sStamps[r.id] = r.modifiedTime
                            withId
                        } else null
                    }
                }
                nsStamps = sStamps
                nsCache = sCache
                CasherkSnapshot(sum, time, pos, counts, nis, sups)
            }
        }
        res.onSuccess { snap ->
            casherk = snap.sum
            casherkSummaryTime = snap.time
            purchaseOrders = snap.pos.sortedByDescending { it.updatedAt }
            stocktakes = snap.counts.sortedByDescending { it.updatedAt }
            newItems = snap.nis.sortedByDescending { it.updatedAt }
            newSuppliers = snap.sups.sortedByDescending { it.createdAt }
            casherkError = null
            casherkLastSyncMs = System.currentTimeMillis()
            casherkFromCache = false
            android.util.Log.i(
                "OdyTiming",
                "مزامنة كاملة: ${System.currentTimeMillis() - t0} مللي، تنزيل $downloads ملف",
            )
            // حفظ اللقطة على الجهاز: أول فتحة جاية تبقى فورية من غير ما تنزّل الـ١٨١ ملف تاني
            runCatching { saveCasherkCache(casherkLastSyncMs ?: System.currentTimeMillis()) }
            // الفحص في الخلفية (كل ساعة) بيحدّث نفس الكاش — بيتظبط مرة واحدة بعد أول مزامنة ناجحة
            runCatching { CasherkCheckWorker.ensureScheduled(appContext) }
            // إشعار بأي جديد (جرد مستني / نواقص / توريد) مقارنة بآخر ما شُوف
            val low = snap.sum?.lowStock ?: emptyList()
            AlertChecker.checkAndNotify(appContext, AlertChecker.Baseline(
                submittedIds = snap.counts.filter { it.status == "submitted" }.map { it.id }.toSet(),
                lowIds = low.map { it.id }.toSet(),
                lowNames = low.associate { it.id to it.name },
                poStates = snap.pos.associate { it.id to it.status },
                poNumbers = snap.pos.associate { it.id to it.number },
            ))
        }.onFailure { e ->
            casherkError = if (e is java.io.IOException) "تعذّر تحديث بيانات Odycash. اتأكد من الإنترنت." else (e.message ?: "تعذّر تحديث بيانات Odycash")
            android.util.Log.i("OdyTiming", "فشل المزامنة بعد ${System.currentTimeMillis() - t0} مللي: ${e.message}")
        }
        refreshCmdState()
        } finally {
            casherkRunning = false
        }
    }

    /** فحص الربط بكاشيرك: إيميل الحساب الفعلي + بادئة المفتاح + الصلاحيات + عدد الملفات الظاهرة وأسماءها. */
    suspend fun runCasherkDiag() {
        if (demo) { casherkDiag = "نسخة معاينة: مفيش اتصال بجوجل درايف."; return }
        val d = casherkDrive ?: return
        if (casherkDiagBusy) return
        casherkDiagBusy = true
        casherkDiag = withContext(Dispatchers.IO) {
            runCatching {
                val email = runCatching { d.accountEmail() }.getOrElse { "؟ (${it.message?.take(60)})" }
                val files = d.listAllFiles(20)
                buildCasherkDiag(email, casherkClientId, casherkAuth?.grantedScopes(), files.map { it.name }, null)
            }.getOrElse { e ->
                buildCasherkDiag(null, casherkClientId, casherkAuth?.grantedScopes(), null, e.message)
            }
        }
        casherkDiagBusy = false
    }

    /** لقطة تحديث كاشيرك (ملخص + طلبات + جرد + أصناف جديدة). */
    private data class CasherkSnapshot(
        val sum: CasherkSummary?,
        val time: String,
        val pos: List<PurchaseOrder>,
        val counts: List<StocktakeCount>,
        val nis: List<NewItemRequest>,
        val sups: List<NewSupplierRequest>,
    )

    /**
     * رقم طلب قصير متسلسل من عداد مشترك مع كاشيرك (casherk-po-counter.json): بنقرأ next ونكتب next+1.
     * لو درايف مش متاح دلوقتي: رقم احتياطي من نطاق 9000+ من عداد محلي على الجهاز (كاشيرك ما بيستخدمش النطاق ده).
     */
    suspend fun nextPoNumber(): String = withContext(Dispatchers.IO) {
        runCatching {
            val d = casherkDrive ?: throw java.io.IOException("no drive")
            val f = d.findCounter()
            if (f == null) {
                d.createCounter(org.json.JSONObject().put("schemaVersion", 1).put("next", 2).put("rev", 1).toString())
                "1"
            } else {
                val o = org.json.JSONObject(d.readText(f.id))
                val next = o.optInt("next", 1).coerceAtLeast(1)
                o.put("next", next + 1)
                o.put("rev", o.optInt("rev", 1) + 1)
                d.updateFile(f.id, o.toString())
                next.toString()
            }
        }.getOrElse {
            val p = appContext.getSharedPreferences("shopinfo", android.content.Context.MODE_PRIVATE)
            val n = p.getInt("po_local_seq", 9000) + 1
            p.edit().putInt("po_local_seq", n).apply()
            n.toString()
        }
    }

    /**
     * يبعت طلب صنف جديد لكاشيرك: ملف casherk-newitem-<uuid>.json بحالة submitted (اسم + باركود بس).
     * يرجع null لو نجح، أو رسالة الخطأ.
     */
    suspend fun submitNewItem(name: String, barcode: String, qty: Double? = null, sellPrice: Double? = null, buyPrice: Double? = null, place: String? = null, extra: com.odycash.app.core.NewItemExtra = com.odycash.app.core.NewItemExtra()): String? {
        if (demo) {
            if (name.isBlank()) return "اكتب اسم الصنف الأول"
            val req = NewItemRequest.new(name, barcode, qty, sellPrice, buyPrice, place, extra)
            newItems = (listOf(req) + newItems).sortedByDescending { it.updatedAt }
            return null
        }
        val d = casherkDrive ?: return "ربط Odycash مش متظبط"
        if (name.isBlank()) return "اكتب اسم الصنف الأول"
        val req = NewItemRequest.new(name, barcode, qty, sellPrice, buyPrice, place, extra)
        val res = withContext(Dispatchers.IO) {
            runCatching {
                val fid = d.createNewItem(req.id, req.toJson().toString(2))
                req.copy(driveId = fid)
            }
        }
        return res.fold(
            onSuccess = { saved ->
                newItems = (listOf(saved) + newItems.filter { it.id != saved.id }).sortedByDescending { it.updatedAt }
                saved.driveId?.let { fid ->
                    niCache = niCache + (fid to saved)
                    niStamps = niStamps + (fid to "")
                }
                null
            },
            onFailure = { e ->
                if (e is java.io.IOException) "تعذّر الإرسال. اتأكد من الإنترنت." else (e.message ?: "تعذّر الإرسال")
            },
        )
    }

    /**
     * يبعت طلب إضافة مورد لكاشيرك: ملف casherk-newsupplier-<uuid>.json (اسم + تليفون + ملاحظة).
     * كاشيرك بيستورده غير مكرر ويعتمده. يرجع null لو نجح، أو رسالة الخطأ.
     */
    suspend fun submitNewSupplier(name: String, phone: String, note: String): String? {
        if (demo) {
            if (name.isBlank()) return "اكتب اسم المورد الأول"
            val req = NewSupplierRequest.new(name, phone, note)
            newSuppliers = (listOf(req) + newSuppliers).sortedByDescending { it.createdAt }
            return null
        }
        val d = casherkDrive ?: return "ربط Odycash مش متظبط"
        if (name.isBlank()) return "اكتب اسم المورد الأول"
        val req = NewSupplierRequest.new(name, phone, note)
        val res = withContext(Dispatchers.IO) {
            runCatching {
                val fid = d.createNewSupplier(req.id, req.toJson().toString(2))
                req.copy(driveId = fid)
            }
        }
        return res.fold(
            onSuccess = { saved ->
                newSuppliers = (listOf(saved) + newSuppliers.filter { it.id != saved.id }).sortedByDescending { it.createdAt }
                saved.driveId?.let { fid ->
                    nsCache = nsCache + (fid to saved)
                    nsStamps = nsStamps + (fid to "")
                }
                null
            },
            onFailure = { e ->
                if (e is java.io.IOException) "تعذّر الإرسال. اتأكد من الإنترنت." else (e.message ?: "تعذّر الإرسال")
            },
        )
    }

    /**
     * مزامنة كاملة فورية («زامن دلوقتي»): بتمسح كاش الأختام ووقت الملخص، فالقراءة الجاية
     * بتنزّل كل الملفات من درايف من الأول — مش بس اللي اتغيّر — عشان أي تأخير أو كاش قديم يتكسر.
     */
    suspend fun syncNowCasherk() {
        if (demo) { casherkLastSyncMs = System.currentTimeMillis(); return }
        if (casherkSyncing) return
        casherkSyncing = true
        try {
            // لو في تحديث تلقائي شغال دلوقتي نستناه يخلص (بحد أقصى ١٥ ثانية) بدل ما المزامنة اليدوية تتخطّى بصمت
            var waited = 0
            while (casherkRunning && waited < 15_000) { kotlinx.coroutines.delay(200); waited += 200 }
            syncNowCasherkInner()
        } finally {
            casherkSyncing = false
        }
    }

    private suspend fun syncNowCasherkInner() {
        casherkSummaryTime = ""
        poStamps = emptyMap()
        poCache = emptyMap()
        countStamps = emptyMap()
        countCache = emptyMap()
        niStamps = emptyMap()
        niCache = emptyMap()
        nsStamps = emptyMap()
        nsCache = emptyMap()
        refreshCasherk()
    }

    /**
     * يبعت ورقة جرد لكاشيرك: ملف casherk-count-<uuid>.json بحالة submitted (إنشاء بس، الأندرويد ما بيعدّل بعدها).
     * الأسطر الفاضية (عدّ null) ما بتتبعتش. يرجع null لو نجح، أو رسالة الخطأ.
     */
    suspend fun submitStocktake(draft: StocktakeDraft): String? {
        if (demo) {
            val ls = draft.lines.filter { it.qty != null }.mapIndexed { i, l ->
                StocktakeLine(
                    lineId = (i + 1).toString(), itemId = l.itemId, name = l.name, barcode = l.barcode,
                    countedQty = l.qty!!, perPack = l.perPack, note = "",
                    unitWord = l.unitWord, scale = l.scale, scaleExplicit = l.scaleExplicit, countedAt = l.countedAt,
                )
            }
            if (ls.isEmpty()) return "مفيش أصناف اتعدّت. سجّل عدد صنف واحد على الأقل قبل الإرسال."
            val now = StocktakeCount.nowIso()
            val base = StocktakeCount.newCount(draft.kind, draft.place, draft.name, draft.countedBy)
            val count = base.copy(lines = ls, status = "submitted", submittedAt = now, updatedAt = now)
            stocktakes = (listOf(count) + stocktakes).sortedByDescending { it.updatedAt }
            saveStocktakeDraft(null)
            return null
        }
        val d = casherkDrive ?: return "ربط Odycash مش متظبط"
        val lines = draft.lines.filter { it.qty != null }.mapIndexed { i, l ->
            StocktakeLine(
                lineId = (i + 1).toString(), itemId = l.itemId, name = l.name, barcode = l.barcode,
                countedQty = l.qty!!, perPack = l.perPack, note = "",
                unitWord = l.unitWord, scale = l.scale, scaleExplicit = l.scaleExplicit, countedAt = l.countedAt,
            )
        }
        if (lines.isEmpty()) return "مفيش أصناف اتعدّت. سجّل عدد صنف واحد على الأقل قبل الإرسال."
        val now = StocktakeCount.nowIso()
        val base = StocktakeCount.newCount(draft.kind, draft.place, draft.name, draft.countedBy)
        val count = base.copy(lines = lines, status = "submitted", submittedAt = now, updatedAt = now)
        val res = withContext(Dispatchers.IO) {
            runCatching {
                val fid = d.createCount(count.id, count.toJson().toString(2))
                count.copy(driveId = fid)
            }
        }
        return res.fold(
            onSuccess = { saved ->
                stocktakes = (listOf(saved) + stocktakes.filter { it.id != saved.id }).sortedByDescending { it.updatedAt }
                saved.driveId?.let { fid ->
                    countCache = countCache + (fid to saved)
                    countStamps = countStamps + (fid to "")
                }
                saveStocktakeDraft(null)
                null
            },
            onFailure = { e ->
                if (e is java.io.IOException) "تعذّر الإرسال. اتأكد من الإنترنت." else (e.message ?: "تعذّر الإرسال")
            },
        )
    }

    /** إجراءات مراجعة الجرد اللي اتبعتت من الموبايل ولسه مستنية تنفيذ كاشيرك (countId -> apply/discard). */
    private var pendingCountActions by mutableStateOf<Map<String, String>>(emptyMap())

    private fun pendingPrefs() = appContext.getSharedPreferences("casherk_pending", android.content.Context.MODE_PRIVATE)

    
    private fun loadPendingCounts() {
        pendingCountActions = pendingPrefs().getStringSet("actions", emptySet()).orEmpty()
            .mapNotNull { val i = it.indexOf(':'); if (i <= 0) null else it.substring(0, i) to it.substring(i + 1) }
            .toMap()
    }

    private fun savePendingCounts() {
        pendingPrefs().edit().putStringSet("actions", pendingCountActions.map { "${it.key}:${it.value}" }.toSet()).apply()
    }

    /** إجراء معلّق على ورقة جرد (بيتجاهل لو الورقة اتحسمت من أي جهاز). */
    fun countPendingAction(count: StocktakeCount): String? =
        if (count.status == "submitted") pendingCountActions[count.id] else null

    /**
     * مسح ورقة جرد من السجل نهائيًا (جوجل مانعة سلة المهملات جوّا appDataFolder): بتختفي من الموبايل والكمبيوتر مع أول تحديث.
     * المسح بيشيل الورقة بس وممنوع يلمس المخزون، حتى لو الورقة اتطبّقت قبل كده.
     */
    suspend fun deleteStocktake(count: StocktakeCount): String? {
        if (demo) { stocktakes = stocktakes.filter { it.id != count.id }; return null }
        val d = casherkDrive ?: return "ربط Odycash مش متظبط"
        val fileId = count.driveId ?: return "مفيش ملف للورقة دي على درايف"
        val res = withContext(Dispatchers.IO) { runCatching { d.deleteFile(fileId) } }
        return res.fold(
            onSuccess = {
                stocktakes = stocktakes.filter { it.id != count.id }
                if (pendingCountActions.containsKey(count.id)) {
                    pendingCountActions = pendingCountActions - count.id
                    savePendingCounts()
                }
                null
            },
            onFailure = { e -> if (e is java.io.IOException) "تعذّر المسح. اتأكد من الإنترنت." else (e.message ?: "تعذّر المسح") },
        )
    }

    /**
     * جرد الموبايل بخطوة واحدة: المدير بنفسه موجود وقت العدّ، فنحفظ الورقة وبعدها على طول نبعت طلب التطبيق بنفس الأعداد.
     * لو الحفظ نجح والتطبيق فشل، الورقة تفضل «مستنية» والمدير يطبّقها من تفاصيلها.
     */
    suspend fun submitAndApplyStocktake(draft: StocktakeDraft): String? {
        submitStocktake(draft)?.let { return it }
        val saved = stocktakes.firstOrNull { it.status == "submitted" && it.createdBy == "android" && it.name == draft.name.trim() && it.countedBy == draft.countedBy.trim() }
            ?: return "اتحفظ الجرد، بس ما قدرتش أطبّقه. افتحه من السجل واضغط تطبيق."
        val err = reviewStocktake(saved, emptyMap(), draft.countedBy.ifBlank { "المدير" })
        return if (err == null) null else "اتحفظ الجرد، بس التطبيق على المخزون فشل: $err (افتحه من السجل واضغط تطبيق)"
    }

    /**
     * مراجعة المدير لورقة جرد من الموبايل: بيبعت ملف casherk-countapply-<uuid>.json بس،
     * وما بيلمسش ملف الجرد نفسه. كاشيرك على الويندوز بيطبّق على المخزون ويعيد نشر الورقة.
     * الإلغاء بيتم من كاشيرك على الكمبيوتر (مفيش مسار إلغاء من الموبايل في العقد الحالي).
     */
    suspend fun reviewStocktake(count: StocktakeCount, finals: Map<String, Double>, appliedBy: String): String? {
        val d = casherkDrive ?: return "ربط Odycash مش متظبط"
        if (count.status != "submitted") return "الورقة دي اتحسمت خلاص. حدّث البيانات."
        if (appliedBy.isBlank()) return "اكتب اسم المدير الأول"
        val req = CountApply.new(count, appliedBy, finals, useBase = casherk?.supportsScale == true)
        val res = withContext(Dispatchers.IO) {
            runCatching { d.createCountApply(req.id, req.toJson().toString(2)) }
        }
        return res.fold(
            onSuccess = {
                pendingCountActions = pendingCountActions + (count.id to "apply")
                savePendingCounts()
                null
            },
            onFailure = { e ->
                if (e is java.io.IOException) "تعذّر الإرسال. اتأكد من الإنترنت." else (e.message ?: "تعذّر الإرسال")
            },
        )
    }

    /**
     * يحفظ طلب توريد على درايف (إنشاء أو تعديل). يرجع null لو نجح، أو رسالة الخطأ.
     * التعديل بيقارن رقم المراجعة: لو الملف اتعدّل من جهاز تاني بيرفض ويحدّث بدل ما يكتب فوقه.
     */
    suspend fun savePurchaseOrder(po: PurchaseOrder): String? {
        if (demo) {
            val next = po.copy(updatedAt = PurchaseOrder.nowIso(), rev = po.rev + 1)
            purchaseOrders = (listOf(next) + purchaseOrders.filter { it.id != next.id }).sortedByDescending { it.updatedAt }
            return null
        }
        val d = casherkDrive ?: return "ربط Odycash مش متظبط"
        val res = withContext(Dispatchers.IO) {
            runCatching {
                val now = PurchaseOrder.nowIso()
                if (po.driveId == null) {
                    val next = po.copy(updatedAt = now)
                    val fid = d.createPo(po.id, next.toJson().toString(2))
                    next.copy(driveId = fid)
                } else {
                    val remote = PurchaseOrder.parse(d.readText(po.driveId), po.driveId)
                    if (remote != null && remote.rev > po.rev) throw CasherkDrive.Conflict()
                    val next = po.copy(rev = po.rev + 1, updatedAt = now)
                    d.updatePo(po.driveId, next.toJson().toString(2))
                    next
                }
            }
        }
        return res.fold(
            onSuccess = { saved ->
                purchaseOrders = (listOf(saved) + purchaseOrders.filter { it.id != saved.id }).sortedByDescending { it.updatedAt }
                // حدّث الكاش بالنسخة المحفوظة وخلّي الختم فاضي عشان أول استطلاع يقراها تاني وياخد modifiedTime الصح.
                saved.driveId?.let { fid ->
                    poCache = poCache + (fid to saved)
                    poStamps = poStamps + (fid to "")
                }
                null
            },
            onFailure = { e ->
                if (e is CasherkDrive.Conflict) {
                    refreshCasherk()
                    e.message
                } else if (e is java.io.IOException) "تعذّر الحفظ. اتأكد من الإنترنت." else (e.message ?: "تعذّر الحفظ")
            },
        )
    }

    /**
     * من شاشة النواقص: يضيف الصنف لأحدث مسودة توريد (أو يعمل مسودة جديدة من غير مورد)، ويفضل مسودة لحد ما المدير يكملها.
     * لو الصنف موجود بالفعل بيزوّد كميته 1. يرجع رسالة نجاح أو خطأ.
     */
    suspend fun addShortageToDraft(item: com.odycash.app.core.CItem): Pair<Boolean, String> {
        val draft = purchaseOrders.filter { it.status == "draft" }.maxByOrNull { it.updatedAt }
        val unit = if (item.perPack > 1) "pack" else "piece"
        val newLine = PoLine(java.util.UUID.randomUUID().toString(), item.id.ifBlank { null }, item.name, item.barcode, unit, 1.0, item.packBuyPrice, item.perPack)
        val po = if (draft == null) {
            PurchaseOrder.new(CSupplier("", "", ""), listOf(newLine), "")
        } else {
            val ex = draft.lines.firstOrNull { it.itemId != null && it.itemId == item.id }
            if (ex != null) draft.copy(lines = draft.lines.map { if (it.lineId == ex.lineId) it.copy(orderedQty = it.orderedQty + 1) else it })
            else draft.copy(lines = draft.lines + newLine)
        }
        val err = savePurchaseOrder(po)
        return if (err != null) false to err else true to "اتضاف «${item.name}» لمسودة التوريد (${po.lines.size} صنف)"
    }

    init {
        if (demo) {
            // نسخة المعاينة بتفتح على طول على بيانات تجريبية — مفيش شاشة ربط ولا تسجيل دخول.
            casherk = DemoData.summary
            heartbeat = DemoData.heartbeat
            purchaseOrders = DemoData.orders
            stocktakes = DemoData.counts
            newItems = DemoData.itemRequests
            newSuppliers = DemoData.supplierRequests
            casherkConnected = true
            casherkLastSyncMs = System.currentTimeMillis()
            mode = "casherk"
            showChooser = false
        }
    }

}

/** تقرير تشخيص ربط كاشيرك (internal عشان يتختبر في الهارنس). */
internal fun buildCasherkDiag(
    email: String?, clientId: String, granted: String?, files: List<String>?, error: String?,
): String {
    val idShort = clientId.substringBefore('-').ifBlank { "؟" } + " / " + clientId.substringAfter('-', "").take(4) + "…"
    return buildString {
        append("الحساب المربوط: ").append(email ?: "غير معروف").append('\n')
        append("مفتاح Odycash: ").append(idShort).append('\n')
        append("الصلاحيات المتفق عليها: ").append(granted ?: "غير مسجلة — اربط تاني بعد التحديث").append('\n')
        if (error != null) {
            append("خطأ القراءة من درايف: ").append(error)
        } else if (files != null) {
            append("عدد الملفات الظاهرة في درايف: ").append(files.size)
            if (files.isNotEmpty()) append('\n').append(files.joinToString("\n") { "• $it" })
        }
    }
}
