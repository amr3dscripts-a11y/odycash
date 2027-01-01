@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.odycash.app.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odycash.app.AppState
import com.odycash.app.R
import com.odycash.app.core.CDelivery
import com.odycash.app.core.CExpense
import com.odycash.app.core.CInvoice
import com.odycash.app.core.CItem
import com.odycash.app.core.Units
import com.odycash.app.core.CSales
import com.odycash.app.core.CShift
import com.odycash.app.core.CasherkSummary
import com.odycash.app.core.CasherkHeartbeat
import com.odycash.app.core.ageMinutes
import com.odycash.app.core.pcStale
import com.odycash.app.core.fmtEgp
import com.odycash.app.core.fmtQty
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch

/** شاشات كاشيرك (عرض فقط) + طلبات التوريد. الأرقام كلها جاية جاهزة من كاشيرك، التطبيق بيعرضها بس. */

private val casherkTabs = listOf("نظرة عامة", "المخزون", "الورديات", "المصروفات", "التوصيل", "الفواتير", "التوريد", "الجرد", "العملاء")
private val casherkIcons = listOf("@chart", "@box", "@clock", "@wallet", "@truck", "@receipt", "@clip", "@count", "@users")

@Composable
fun CasherkMode(state: AppState) {
    // التنقل الجديد: ٣ تبويبات تحت (النهاردة / المخزون / المزيد)، وكل شاشة قديمة ليها مسار هنا.
    var route by remember { mutableStateOf("home") }
    var section by remember { mutableStateOf(StockSection.ITEMS) }
    var period by remember { mutableStateOf(Period.TODAY) }
    // مسح الباركود: نفس تدفق التطبيق الأصلي (امسح → دور على الصنف → موجود افتحه، مش موجود افتح «صنف جديد»)
    var scanOpen by remember { mutableStateOf(false) }
    var scanTarget by remember { mutableStateOf("stock") }
    var foundItem by remember { mutableStateOf<CItem?>(null) }
    var newItemBarcode by remember { mutableStateOf("") }
    val sum = state.casherk
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val tour = remember { TourState(context.getSharedPreferences("shopinfo", android.content.Context.MODE_PRIVATE), "tour_done_casherk") }
    val sumReady = sum != null
    androidx.compose.runtime.LaunchedEffect(sumReady) { if (sumReady && !tour.done && !tour.active) tour.start() }
    androidx.compose.runtime.LaunchedEffect(tour.active, tour.index) {
        if (tour.active) {
            val t = TourSteps.casherk[tour.index].tab
            route = routeForLegacyTab(t)
            if (t == 1) section = StockSection.ITEMS
        }
    }
    androidx.activity.compose.BackHandler(enabled = true) {
        when {
            tour.active -> tour.finish()
            state.showAccount -> state.closeAccount()
            route in SUB_ROUTES -> route = if (route in STOCK_SUB_ROUTES) "stock" else "more"
            route == "stock" && section != StockSection.ITEMS -> section = StockSection.ITEMS
            route != "home" -> route = "home"
            else -> if (!state.demo) state.openChooser()
        }
    }
    androidx.compose.runtime.LaunchedEffect(state.pendingReview) {
        if (state.pendingReview) {
            tour.finish(); route = "review"; state.pendingReview = false
        }
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.LaunchedEffect(lifecycleOwner, state.casherkConnected) {
        if (state.casherkConnected) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                state.hydrateCasherkCache()
                state.loadAccountInfo()
                while (true) {
                    state.refreshCasherk()
                    kotlinx.coroutines.delay(60_000L)
                }
            }
        }
    }
    // العدّاد والبادج وسطر الملخص كلهم من تعريف واحد (StockLevels) — مفيش رقمين متضاربين
    val outCount = sum?.stock?.let { com.odycash.app.core.StockLevels.outCount(it) } ?: 0
    val nearLowCount = sum?.stock?.let { com.odycash.app.core.StockLevels.lowCount(it) } ?: 0
    val lowCount = outCount
    val pendingCounts = state.stocktakes.count { it.status == "submitted" }
    val openPos = state.purchaseOrders.count { it.status != "received" }
    val reviewCount = outCount + nearLowCount + pendingCounts + openPos
    // بنود كارت «محتاج مراجعة» في الشاشة الرئيسية — من نفس البيانات، مش أرقام مكتوبة
    val reviewRows = buildList {
        if (outCount > 0) add("$outCount خلصوا")
        if (nearLowCount > 0) add("$nearLowCount قرب يخلصوا")
        if (pendingCounts > 0) add(if (pendingCounts == 1) "جرد مستني" else "$pendingCounts جرد مستني")
        if (openPos > 0) add(if (openPos == 1) "طلب توريد" else "$openPos طلبات توريد")
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(Charcoal)) {
            // ===== الهيدر =====
            Box(Modifier.tourTarget(tour, "cheader")) {
                AppHeader(
                    sum = sum,
                    heartbeat = state.heartbeat,
                    photo = state.casherkPhoto,
                    preview = state.demo,
                    syncing = state.casherkSyncing,
                    reviewCount = reviewCount,
                    onReview = { route = "review" },
                    onSync = {
                        scope.launch {
                            state.syncNowCasherk()
                            Toast.makeText(
                                context,
                                when {
                                    state.demo -> "نسخة معاينة: مفيش مزامنة، البيانات تجريبية"
                                    state.casherkError == null -> "تمت المزامنة الكاملة من درايف"
                                    else -> "المزامنة ما تمتش — شوف الخطأ اللي فوق"
                                },
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    },
                    onTheme = { ThemeState.toggle() },
                    onAccount = { state.openAccount(); scope.launch { state.loadAccountInfo() } },
                )
            }
            if (!state.casherkConnected) {
                Row(
                    Modifier.fillMaxWidth().background(AmberSoft).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LIcon("alert", 16.dp, tint = Ink)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "مش مربوط بجوجل درايف",
                        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { state.openAccount(); scope.launch { state.loadAccountInfo() } }) { Text("اربط", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Ink) }
                }
            }
            state.casherkError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp, modifier = Modifier.padding(12.dp))
            }

            // ===== المحتوى =====
            Box(Modifier.weight(1f).fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp).tourTarget(tour, "content")) {
                when {
                    state.showAccount -> AccountPage(state, onBack = { state.closeAccount() })
                    route == "review" -> ReviewPage(state, sum, onBack = { route = "more" }, onOpenTab = { legacy ->
                        when (legacy) {
                            1 -> { route = "stock"; section = StockSection.LOW }
                            6 -> route = "po"
                            7 -> route = "stocktake"
                            else -> route = "home"
                        }
                    })
                    route == "cmds" -> CasherkCmds(state) { route = "more" }
                    route == "about" -> CasherkAbout(state, sum, onReplayTour = { route = "home"; tour.start() }) { route = "more" }
                    route == "settings" -> SettingsScreen()
                    route == "newitem" -> NewItemV2(
                        initialBarcode = newItemBarcode,
                        onScan = { scanTarget = "newitem"; scanOpen = true },
                        onBack = { route = "stock" },
                        onSubmit = { n, b, sl ->
                            scope.launch {
                                val err = state.submitNewItem(n, b, sellPrice = sl.toDoubleOrNull())
                                Toast.makeText(
                                    context,
                                    err ?: "اتسجل طلب «$n» — في نسخة المعاينة محليًا بس",
                                    if (err == null) Toast.LENGTH_SHORT else Toast.LENGTH_LONG,
                                ).show()
                                if (err == null) route = "stock"
                            }
                        },
                    )
                    route == "requests" -> SubScreen("طلبات الموبايل", onBack = { route = "stock" }) { MobileRequestsTab(state) }
                    route == "invoices" -> if (sum == null) EmptyCasherk(state) else SubScreen("الفواتير", onBack = { route = "more" }) { CasherkInvoices(state, sum) }
                    route == "shifts" -> SubScreen("الورديات", onBack = { route = "more" }) { CasherkShifts(sum?.shifts.orEmpty()) }
                    route == "expenses" -> SubScreen("المصروفات", onBack = { route = "more" }) { CasherkExpenses(sum?.expenses.orEmpty()) }
                    route == "deliveries" -> SubScreen("التوصيل", onBack = { route = "more" }) { CasherkDeliveries(sum?.deliveries.orEmpty()) }
                    route == "customers" -> SubScreen("العملاء", onBack = { route = "more" }) { CustomersTab(state, sum) }
                    route == "po" -> SubScreen("التوريد", onBack = { route = "stock" }) { PurchaseOrdersTab(state, sum) }
                    route == "stocktake" -> SubScreen("الجرد", onBack = { route = "stock" }) { StocktakeTab(state, sum) }
                    route == "home" -> if (sum == null) EmptyCasherk(state) else HomeToday(
                        sum = sum,
                        pcText = pcTextFor(state.heartbeat, sum),
                        pcOk = !state.heartbeat.pcStale(System.currentTimeMillis()),
                        reviewCount = reviewCount,
                        reviewRows = reviewRows,
                        period = period,
                        onPeriod = { period = it },
                        onReview = { route = "review" },
                        onPrimary = { route = "po" },
                        onNewItem = { newItemBarcode = ""; route = "newitem" },
                        onInvoices = { route = "invoices" },
                    )
                    route == "stock" -> StockV2(
                        itemsCount = sum?.stock?.size ?: 0,
                        outCount = outCount,
                        lowCount = nearLowCount,
                        section = section,
                        onSection = { section = it },
                        onScan = { scanTarget = "stock"; scanOpen = true },
                    ) {
                        when (section) {
                            StockSection.ITEMS, StockSection.LOW -> StockSectionList(state, sum, section == StockSection.LOW)
                            StockSection.PO -> PurchaseOrdersTab(state, sum)
                            StockSection.COUNT -> StocktakeTab(state, sum)
                            StockSection.MOBILE -> MobileRequestsTab(state)
                        }
                    }
                    else -> MoreV2(
                        preview = state.demo,
                        accountTitle = if (state.demo) "نسخة معاينة" else if (state.casherkConnected) (state.casherkEmail.ifBlank { "حساب جوجل" }) else "مش مربوط بحساب",
                        accountSub = if (state.demo) "بيانات تجريبية — مفيش أي اتصال بجوجل" else "الحساب والمزامنة والصلاحيات",
                        versionText = "الإصدار ${com.odycash.app.BuildConfig.VERSION_NAME}",
                        reviewCount = reviewCount,
                        onAccount = { state.openAccount() },
                        onRoute = { r -> route = r },
                    )
                }
            }

            // ===== شريط التنقل =====
            Box(Modifier.tourTarget(tour, "cchips").padding(horizontal = 8.dp, vertical = 6.dp)) {
                V2Nav(
                    selected = when (route) {
                        "home" -> V2Tab.HOME
                        "stock", "po", "stocktake", "requests" -> V2Tab.STOCK
                        else -> V2Tab.MORE
                    },
                    badge = reviewCount,
                    onSelect = { t ->
                        section = StockSection.ITEMS
                        route = when (t) { V2Tab.HOME -> "home"; V2Tab.STOCK -> "stock"; V2Tab.MORE -> "more" }
                    },
                )
            }
        }
        if (scanOpen) {
            DemoScanDialog(
                onDismiss = { scanOpen = false },
                onCode = { code ->
                    scanOpen = false
                    if (scanTarget == "newitem") {
                        // جاي من شاشة «صنف جديد»: الكود بيتحط في الخانة وبس
                        newItemBarcode = code
                        route = "newitem"
                    } else {
                        // جاي من المخزون: موجود → شيت الصنف، مش موجود → «صنف جديد» بالباركود
                        val found = sum?.stock?.firstOrNull { it.barcode == code }
                        if (found != null) foundItem = found else { newItemBarcode = code; route = "newitem" }
                    }
                },
            )
        }
        foundItem?.let { it ->
            ItemFoundSheet(
                item = it,
                onDismiss = { foundItem = null },
                onAddToDraft = {
                    scope.launch {
                        val (ok, msg) = state.addShortageToDraft(it)
                        Toast.makeText(context, msg, if (ok) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
                        foundItem = null
                    }
                },
            )
        }
        TourOverlay(tour, TourSteps.casherk, ready = true)
    }
}

/** مسارات الشاشات القديمة اللي بتفتح من «المزيد» أو من شيبس المخزون. */
private val STOCK_SUB_ROUTES = setOf("po", "stocktake", "requests")
private val SUB_ROUTES = STOCK_SUB_ROUTES + setOf("invoices", "shifts", "expenses", "deliveries", "customers", "cmds", "about", "settings", "review")

/** خريطة أرقام تبويبات الجولة القديمة على المسارات الجديدة. */
private fun routeForLegacyTab(t: Int): String = when (t) {
    1 -> "stock"
    5 -> "invoices"
    6 -> "po"
    7 -> "stocktake"
    else -> "home"
}

/** سطر حالة الكمبيوتر في الشاشة الرئيسية. */
private fun pcTextFor(hb: CasherkHeartbeat?, sum: CasherkSummary?): String {
    val now = System.currentTimeMillis()
    val clock = sum?.generatedAtMs?.let { com.odycash.app.core.Calc.formatClock(it) }
    val hbText = if (hb?.tsMs == null) null else if (hb.pcStale(now)) "الكمبيوتر واقف" else "الكمبيوتر شغّال"
    return when {
        hbText != null && clock != null -> "$hbText · آخر تحديث $clock"
        hbText != null -> hbText
        clock != null -> "آخر تحديث $clock"
        else -> "مفيش تحديث لسه"
    }
}

/** شاشة داخلية بعنوان وزرار رجوع. */
@Composable
private fun SubScreen(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceAlt).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) { MIcon(R.drawable.ms_chevron_left, 22.dp, MaterialTheme.colorScheme.onSurface) }
            Spacer(Modifier.width(10.dp))
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

/** قايمة أصناف المخزون (الكل أو النواقص) مع البحث والإضافة لمسودة التوريد. */
@Composable
private fun StockSectionList(state: AppState, sum: CasherkSummary?, lowOnly: Boolean) {
    if (sum == null) { EmptyLine("لسه مفيش بيانات"); return }
    var q by remember { mutableStateOf("") }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val shown = sum.stock.filter {
        (!lowOnly || com.odycash.app.core.StockLevels.isOut(it) || com.odycash.app.core.StockLevels.isLow(it)) && (q.isBlank() || it.name.contains(q.trim(), ignoreCase = true) || it.barcode.contains(q.trim()))
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = q, onValueChange = { q = it }, singleLine = true,
            placeholder = { Text("دور على صنف أو باركود", fontSize = 15.sp) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (shown.isEmpty()) EmptyLine("مفيش أصناف تطابق")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown) { i ->
                StockItemRow(i, showAdd = lowOnly) {
                    scope.launch {
                        val (ok, msg) = state.addShortageToDraft(i)
                        Toast.makeText(context, msg, if (ok) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}

/** طلبات الموبايل: أصناف وموردين جداد اتبعتوا من الموبايل للكمبيوتر + إرسال طلب جديد. */
@Composable
fun MobileRequestsTab(state: AppState) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.newItems.isEmpty() && state.newSuppliers.isEmpty()) {
            Text("مفيش طلبات مبعوتة لسه", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.newItems.take(20).forEach { r ->
            CCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(r.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Pill(r.statusLabel, if (r.status == "added") OkGreen else WarnAmber)
                }
                Text("طلب صنف رقم ${r.number} · باركود ${r.barcode.ifBlank { "—" }}", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        state.newSuppliers.take(20).forEach { r ->
            CCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(r.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Pill(r.statusLabel, if (r.status == "added") OkGreen else WarnAmber)
                }
                Text("مورد جديد · ${r.phone}", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        CCard {
            Text("طلب صنف جديد", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            NewItemSection(state)
        }
        CCard {
            Text("طلب مورد جديد", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            NewSupplierSection(state)
        }
    }
}

/** المقاس والوضع: نفس توكنات الثيم، من غير شاشة جديدة في الكود القديم. */
@Composable
fun SettingsScreen() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CCard {
            Text("الوضع", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigTextButton(if (ThemeState.dark) "غامق" else "فاتح", onClick = { ThemeState.toggle() }, modifier = Modifier.weight(1f))
            }
            Text("الوضع بيتغيّر من أيقونة الشمس/القمر في الهيدر كمان.", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        CCard {
            Text("مقاس الواجهة", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                BigTextButton("−", onClick = { UiScale.set(UiScale.scale - 0.1f) }, filled = false, modifier = Modifier.weight(1f))
                Text("${(UiScale.scale * 100).toInt()}%", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                BigTextButton("+", onClick = { UiScale.set(UiScale.scale + 0.1f) }, filled = false, modifier = Modifier.weight(1f))
            }
            Text("من ${(UiScale.MIN * 100).toInt()}% لـ ${(UiScale.MAX * 100).toInt()}%.", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyCasherk(state: AppState) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("لسه مفيش بيانات من Odycash", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "افتح برنامج Odycash على الكمبيوتر وفعّل الربط مع جوجل درايف، وبعد دقايق هتظهر هنا. دوس أيقونة المزامنة اللي فوق جنب صورة الحساب.\n\nلو Odycash شغال ومربوط: تأكد إن الموبايل سجل بنفس حساب جوجل بتاع الكمبيوتر.",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        var scanning by remember { mutableStateOf(false) }
        BigTextButton("مسح وتسجيل أصناف بالكاميرا", onClick = { scanning = true }, modifier = Modifier.fillMaxWidth())
        if (scanning) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { scanning = false },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            ) {
                androidx.compose.material3.Surface(Modifier.fillMaxSize()) { ScanRegisterScreen(state) { scanning = false } }
            }
        }
    }
}

/**
 * سطر «آخر تحديث من كاشيرك».
 * الحالة بقت من **نبضة الكمبيوتر** مش من وقت بناء الملخص بس: لو ويندوز ساكت أكتر من ١٠ دقايق
 * يبقى الأرقام المعروضة مش «حقيقية دلوقتي» — والكلام ده لازم يبان، مش يفضل أخضر «محدّثة».
 */
@Composable
internal fun FreshnessLine(sum: CasherkSummary?, hb: CasherkHeartbeat?) {
    val now = System.currentTimeMillis()
    val t = sum?.generatedAtMs
    if (t == null) {
        Text("مفيش وقت تحديث", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val pcDown = hb.pcStale(now)
    val ageMin = hb.ageMinutes(now)
    val old = now - t > 30 * 60_000L
    val warn = pcDown || old
    val col = if (warn) WarnAmber else OkGreen
    val txt = when {
        pcDown && ageMin != null -> "الكمبيوتر واقف من $ageMin دقيقة · آخر تحديث ${com.odycash.app.core.Calc.formatClock(t)}"
        old -> "قديمة · " + com.odycash.app.core.Calc.formatClock(t)
        else -> "محدّثة " + com.odycash.app.core.Calc.formatClock(t)
    }
    Row(
        Modifier.clip(RoundedCornerShape(20.dp)).background(col.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(col))
        Spacer(Modifier.width(6.dp))
        Text(txt, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = col, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
    }
}

// ---------- مكونات صغيرة مشتركة ----------

@Composable
internal fun SubChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.heightIn(min = 48.dp).clip(shape)
            .background(if (selected) BrandOrangeDeep else SurfaceAlt)
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
    }
}

/** زرار كبير (52dp على الأقل) لضعف النظر. */
@Composable
internal fun BigTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    color: Color = BrandOrangeDeep,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(14.dp)
    val base = modifier.heightIn(min = 52.dp).clip(shape)
    val m = if (filled) base.background(if (enabled) color else SurfaceAlt) else base.border(BorderStroke(1.dp, CardBorder), shape)
    Box(
        (if (enabled) m.clickable(onClick = onClick) else m).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            color = if (filled && enabled) Color.White else if (!enabled) TextMuted else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun CCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(CardBg).border(1.dp, CardBorder, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
private fun StatBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape).background(CardBg).border(1.dp, CardBorder, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = accent)
    }
}

@Composable
internal fun Pill(text: String, color: Color) {
    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun Kv(label: String, value: String, color: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

// ---------- نظرة عامة ----------

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CasherkOverview(s: CasherkSummary, pcStale: Boolean = false, onShowLow: () -> Unit) {
    val t = s.today
    var range by remember { mutableStateOf<Pair<java.time.LocalDate, java.time.LocalDate>?>(null) }
    var showPeriodPicker by remember { mutableStateOf(false) }
    val days = s.daily.takeLast(14)
    val avg = if (days.isEmpty()) 0.0 else days.sumOf { it.sales } / days.size
    val pc = if (avg > 0) Math.round((t.sales / avg - 1) * 100).toInt() else 0
    val low = s.stock.filter { it.lowStock }
    // باهت لو الكمبيوتر واقف (النبضة) أو الملخص نفسه قديم — الرقم «٠» مش لازم يبان حقيقة
    val stale = pcStale || ((s.generatedAtMs?.let { System.currentTimeMillis() - it > 30 * 60_000L }) ?: false)
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(if (stale) listOf(Color(0xFF5B5F66), Color(0xFF34373C)) else listOf(BrandOrange, HeroEnd))).padding(20.dp),
            ) {
                Text(if (stale) "مبيعات النهارده (بيانات قديمة، افتح Odycash على الكمبيوتر)" else "مبيعات النهارده", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = HeroText)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(fmtEgp(t.sales), fontSize = 42.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("ج", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = HeroText, modifier = Modifier.padding(bottom = 8.dp))
                }
                Spacer(Modifier.height(6.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (avg > 0) HeroPill((if (pc >= 0) "أعلى " else "أقل ") + "${Math.abs(pc)}% من المتوسط")
                    HeroPill("ربح ${fmtEgp(t.profit)} ج")
                    HeroPill("${t.invoices} فاتورة")
                }
            }
        }
        if (low.isNotEmpty()) item {
            val shape = RoundedCornerShape(20.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).background(DangerRed.copy(alpha = 0.13f)).border(1.5.dp, DangerRed.copy(alpha = 0.6f), shape)
                    .clickable(onClick = onShowLow).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(DangerRed.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                    LIcon("alert", 26.dp, tint = DangerRed)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${low.size} أصناف ناقصة", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(low.take(3).joinToString("، ") { it.name.substringBefore(" ") }, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Text(
                    "شوف النواقص", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White,
                    modifier = Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).background(DangerRed.copy(alpha = 1f)).padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconTile("cash", "كاش (ج)", fmtEgp(t.cash), OkGreen, Modifier.weight(1f))
                    IconTile("card", "فيزا (ج)", fmtEgp(t.card), androidx.compose.ui.graphics.Color(0xFF60A5FA), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconTile("clock", "آجل (ج)", fmtEgp(t.credit), WarnAmber, Modifier.weight(1f))
                    IconTile("undo", "مرتجعات (ج)", fmtEgp(t.returns), DangerRed, Modifier.weight(1f))
                }
            }
        }
        item { PaySplit(t) }
        if (days.isNotEmpty()) item { DailyBars(s) }
        item {
            val per = range?.let { PeriodFilter.sum(s.daily, it.first, it.second) } ?: s.period
            val bounds = remember(s.daily) { PeriodFilter.bounds(s.daily) }
            val title = when {
                range != null -> "الفترة (${PeriodFilter.show(range!!.first)} → ${PeriodFilter.show(range!!.second)})"
                s.periodFrom.isNotBlank() -> "الفترة (${s.periodFrom.take(10)} → ${s.periodTo.take(10)})"
                else -> "الفترة"
            }
            CCard(if (bounds != null) Modifier.clickable { showPeriodPicker = true } else Modifier) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                Kv("المبيعات", "${fmtEgp(per.sales)} ج", OkGreen)
                Kv("الربح", "${fmtEgp(per.profit)} ج", BrandOrange)
                Kv("عدد الفواتير", "${per.invoices}")
                if (range == null) Kv("مرتجعات", "${fmtEgp(per.returns)} ج", if (per.returns > 0) DangerRed else Color.Unspecified)
                if (bounds != null) {
                    Spacer(Modifier.height(6.dp))
                    Text("اضغط هنا لتغيير الفترة", fontSize = 14.sp, color = BrandOrange, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    if (showPeriodPicker) {
        val b = PeriodFilter.bounds(s.daily)
        if (b == null) {
            showPeriodPicker = false
        } else {
            PeriodPickerDialog(
                daily = s.daily,
                currentFrom = range?.first ?: b.first,
                currentTo = range?.second ?: b.second,
                onDismiss = { showPeriodPicker = false },
                onApply = { f, t2 ->
                    range = if (f == b.first && t2 == b.second) null else (f to t2)
                    showPeriodPicker = false
                },
            )
        }
    }
}

@Composable
private fun HeroPill(text: String) {
    Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.22f)).padding(horizontal = 12.dp, vertical = 6.dp))
}

@Composable
internal fun IconTile(icon: String, label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.clip(shape).background(CardBg).border(1.dp, CardBorder, shape).padding(14.dp)) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            LIcon(icon, 22.dp, tint = accent)
        }
        Spacer(Modifier.height(8.dp))
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PaySplit(t: CSales) {
    val tot = (t.cash + t.card + t.credit).coerceAtLeast(0.01)
    val blue = androidx.compose.ui.graphics.Color(0xFF60A5FA)
    val parts = listOf(Triple("كاش", t.cash, OkGreen), Triple("فيزا", t.card, blue), Triple("آجل", t.credit, WarnAmber))
    CCard {
        Text("توزيع طرق الدفع النهارده", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for ((_, v, c) in parts) if (v > 0) Box(Modifier.weight((v / tot).toFloat()).height(16.dp).background(c))
        }
        Spacer(Modifier.height(8.dp))
        for ((n, v, c) in parts) {
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(c))
                Spacer(Modifier.width(8.dp))
                Text(n, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text("${Math.round(v / tot * 100)}%", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun DailyBars(s: CasherkSummary) {
    val days = s.daily.takeLast(14)
    val max = (days.maxOfOrNull { it.sales } ?: 0.0).coerceAtLeast(1.0)
    val avg = days.sumOf { it.sales } / days.size.coerceAtLeast(1)
    CCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LIcon("chart", 24.dp, tint = BrandOrange)
            Spacer(Modifier.width(10.dp))
            Text("مبيعات آخر ${days.size} يوم", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(8.dp))
        val lineColor = MaterialTheme.colorScheme.onSurfaceVariant
        Box(Modifier.fillMaxWidth().height(150.dp)) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
            days.forEachIndexed { i, d ->
                val frac = (d.sales / max).toFloat().coerceIn(0.03f, 1f)
                val today = i == days.lastIndex
                Box(
                    Modifier.weight(1f).height((140f * frac).dp).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                        .background(if (today) BrandOrange else BrandOrange.copy(alpha = 0.35f)),
                )
            }
        }
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val y = size.height - 140.dp.toPx() * (avg / max).toFloat()
            drawLine(
                lineColor, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), strokeWidth = 3f,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
            )
        }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (d in days) Text(d.date.takeLast(2), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            Text("المتوسط ${fmtEgp(avg)} ج", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("أعلى يوم ${fmtEgp(max)} ج", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ---------- المخزون ----------

@Composable
private fun CasherkStock(s: CasherkSummary, state: AppState, initialLow: Boolean) {
    var q by remember { mutableStateOf("") }
    var lowOnly by remember { mutableStateOf(initialLow) }
    var busyAdd by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val low = s.lowStock.size
    val shown = s.stock.filter {
        (!lowOnly || it.lowStock) && (q.isBlank() || it.name.contains(q.trim(), ignoreCase = true) || it.barcode.contains(q.trim()))
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = q, onValueChange = { q = it }, singleLine = true,
            placeholder = { Text("دور على صنف أو باركود", fontSize = 16.sp) },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SubChip("الكل (${s.stock.size})", selected = !lowOnly) { lowOnly = false }
            SubChip("⚠ نواقص ($low)", selected = lowOnly) { lowOnly = true }
        }
        NewItemSection(state)
        if (shown.isEmpty()) {
            Text("مفيش أصناف تطابق", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp))
        }
        val draft = state.purchaseOrders.filter { it.status == "draft" }.maxByOrNull { it.updatedAt }
        if (lowOnly) Text(
            "دوس على + عشان تضيف الصنف لمسودة التوريد" + (draft?.let { " · المسودة فيها ${it.lines.size} صنف" } ?: ""),
            fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shown) { i ->
                val inDraft = draft?.lines?.firstOrNull { it.itemId == i.id }
                StockRow(i, lowOnly, inDraft) {
                    if (!busyAdd) scope.launch {
                        busyAdd = true
                        val (ok, msg) = state.addShortageToDraft(i)
                        android.widget.Toast.makeText(context, msg, if (ok) android.widget.Toast.LENGTH_SHORT else android.widget.Toast.LENGTH_LONG).show()
                        busyAdd = false
                    }
                }
            }
        }
    }
}

@Composable
private fun StockRow(i: CItem, showAdd: Boolean, inDraft: com.odycash.app.core.PoLine?, onAdd: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val accent = if (i.lowStock) DangerRed else OkGreen
    val level = (if (i.minQty > 0) i.qty / (i.minQty * 2) else if (i.lowStock) 0.2 else 0.8).toFloat().coerceIn(0.04f, 1f)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(CardBg).border(1.dp, if (i.lowStock) DangerRed.copy(alpha = 0.6f) else CardBorder, shape).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            LIcon("box", 26.dp, tint = accent)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(i.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Box(Modifier.padding(vertical = 7.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(SurfaceAlt)) {
                Box(Modifier.fillMaxWidth(level).height(8.dp).clip(RoundedCornerShape(4.dp)).background(accent))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(i.qtyText(), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = accent)
                Text("  · ${fmtEgp(i.sellPrice)} ج لل${if (i.isMeasured) Units.display(i.unitWord) else "قطعة"}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (showAdd && inDraft != null) Text("✓ في المسودة: ${fmtQty(inDraft.orderedQty)} ${inDraft.unitLabel}", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = BrandOrange)
        }
        if (showAdd) {
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(28.dp)).background(if (inDraft != null) OkGreen else BrandOrangeDeep).clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { LIcon(if (inDraft != null) "check" else "plus", 28.dp, tint = Color.White, stroke = 2.6f) }
        }
    }
}

// ---------- الورديات ----------

@Composable
internal fun IconBox(icon: String, tint: Color = Color.Unspecified, size: Int = 48) {
    val c = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurface else tint
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(14.dp)).background(if (tint == Color.Unspecified) SurfaceAlt else tint.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
        LIcon(icon, (size / 2 + 2).dp, tint = c)
    }
}

@Composable
internal fun Badge(text: String, color: Color, icon: String? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.16f)).padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { LIcon(icon, 16.dp, tint = color, stroke = 2.6f); Spacer(Modifier.width(5.dp)) }
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@Composable
private fun CasherkShifts(list: List<CShift>) {
    if (list.isEmpty()) return EmptyLine("مفيش ورديات")
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
        items(list.take(100)) { sh ->
            CCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(46.dp).clip(RoundedCornerShape(23.dp)).background(SurfaceAlt),
                        contentAlignment = Alignment.Center,
                    ) { Text(sh.employee.trim().take(1), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(sh.employee, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        Text(sh.start.take(16).replace('T', ' ') + (sh.end?.let { " → " + it.take(16).replace('T', ' ') } ?: ""), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (sh.end == null) Badge("شغالة", OkGreen) else {
                        val ok = kotlin.math.abs(sh.diff) < 0.005
                        Badge(
                            if (ok) "مطابق" else (if (sh.diff < 0) "عجز " else "زيادة ") + fmtEgp(kotlin.math.abs(sh.diff)) + " ج",
                            if (ok) OkGreen else if (sh.diff < 0) DangerRed else WarnAmber,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniStat("المبيعات", "${fmtEgp(sh.sales)} ج", Modifier.weight(1f))
                    MiniStat("الكاش المتوقع", "${fmtEgp(sh.cashExpected)} ج", Modifier.weight(1f))
                }
                if (sh.end != null) Kv("الكاش المعدود", "${fmtEgp(sh.cashCounted)} ج")
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.clip(shape).border(1.dp, CardBorder, shape).padding(12.dp)) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

// ---------- المصروفات ----------

@Composable
private fun CasherkExpenses(list: List<CExpense>) {
    if (list.isEmpty()) return EmptyLine("مفيش مصروفات")
    val total = list.sumOf { it.amount }
    val byCat = list.groupBy { it.category.ifBlank { "غير مصنف" } }.mapValues { e -> e.value.sumOf { it.amount } }.entries.sortedByDescending { it.value }
    val mx = (byCat.firstOrNull()?.value ?: 1.0).coerceAtLeast(1.0)
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFB3261E), Color(0xFF6E1410)))).padding(20.dp),
            ) {
                Text("إجمالي المصروفات", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(fmtEgp(total), fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Text("  ج", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(bottom = 7.dp))
                }
            }
        }
        item {
            CCard {
                for (e in byCat.take(6)) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(e.key, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("${fmtEgp(e.value)} ج", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(SurfaceAlt)) {
                            Box(
                                Modifier.fillMaxWidth((e.value / mx).toFloat().coerceIn(0.03f, 1f)).height(10.dp).clip(RoundedCornerShape(5.dp))
                                    .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(BrandOrangeDeep, BrandOrange))),
                            )
                        }
                    }
                }
            }
        }
        items(list.take(200)) { x ->
            CCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBox("wallet", DangerRed)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(x.category.ifBlank { "مصروف" }, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(x.date.take(10) + if (x.note.isNotBlank()) " · ${x.note}" else "", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${fmtEgp(x.amount)} ج", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = DangerRed)
                }
            }
        }
    }
}

// ---------- التوصيل ----------

@Composable
private fun CasherkDeliveries(list: List<CDelivery>) {
    if (list.isEmpty()) return EmptyLine("مفيش توصيلات")
    val pending = list.count { it.status == "pending" }
    val failed = list.count { it.status == "failed" }
    val loss = list.sumOf { it.lossAmount }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox("مستنية", "$pending", WarnAmber, Modifier.weight(1f))
                StatBox("فاشلة", "$failed", DangerRed, Modifier.weight(1f))
                StatBox("خسارة", "${fmtEgp(loss)} ج", DangerRed, Modifier.weight(1f))
            }
        }
        items(list.take(200)) { d ->
            val (label, color, icon) = when (d.status) {
                "delivered" -> Triple("اتسلّم", OkGreen, "check")
                "failed" -> Triple("فشل", DangerRed, "alert")
                else -> Triple("مستني", WarnAmber, "clock")
            }
            CCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBox("truck")
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("فاتورة ${d.invoiceNo}", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${d.customer} · ${d.date.take(10)}", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Badge(label, color, icon)
                }
                Kv("المبلغ", "${fmtEgp(d.amount)} ج")
                if (d.status == "failed" && d.lossAmount > 0) Kv("الخسارة", "${fmtEgp(d.lossAmount)} ج", DangerRed)
            }
        }
    }
}

// ---------- الفواتير ----------

@Composable
private fun CasherkInvoices(state: com.odycash.app.AppState, sum: CasherkSummary) {
    val list = sum.invoices
    var q by remember { mutableStateOf("") }
    var openInv by remember { mutableStateOf<CInvoice?>(null) }
    val opened = openInv
    if (opened != null) {
        InvoiceReceipt(state, sum, opened) { openInv = null }
        return
    }
    val shown = list.filter {
        val t = q.trim()
        t.isEmpty() || it.invoiceNo.contains(t) || it.customer.contains(t, ignoreCase = true)
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = q, onValueChange = { q = it }, singleLine = true,
            placeholder = { Text("دور برقم الفاتورة أو اسم العميل", fontSize = 16.sp) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (list.isEmpty()) return@Column EmptyLine("مفيش فواتير")
        if (shown.isEmpty()) return@Column EmptyLine("مفيش فاتورة تطابق")
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
        items(shown.take(200)) { inv ->
            val (payLabel, payColor) = when {
                inv.payment == "credit" && inv.settled -> "اتسدّد" to OkGreen
                inv.payment == "credit" -> "آجل" to DangerRed
                inv.payment == "cash" -> "كاش" to OkGreen
                inv.payment == "visa" || inv.payment == "card" -> "فيزا" to WarnAmber
                inv.payment == "vodafone" -> "فودافون كاش" to BrandOrange
                inv.payment == "instapay" -> "إنستاباي" to WarnAmber
                else -> inv.payment to MaterialTheme.colorScheme.onSurfaceVariant
            }
            CCard(Modifier.clickable { openInv = inv }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBox("receipt")
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("فاتورة ${inv.invoiceNo}", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "${inv.date.take(16).replace('T', ' ')} · ${inv.employee}" + (if (inv.customer.isNotBlank()) " · ${inv.customer}" else ""),
                            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (inv.payment == "credit" && !inv.settled && inv.remaining > 0.005) {
                            Text("باقي ${fmtEgp(inv.remaining)} ج", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DangerRed)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${fmtEgp(inv.total)} ج", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = OkGreen)
                        Text(payLabel, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = payColor, modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(payColor.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 2.dp))
                    }
                }
                if (inv.lines.isNotEmpty()) {
                    Text("دوس لعرض الفاتورة بشكل الإيصال", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        }
    }
}

/**
 * شاشة «محتاج مراجعة»: كل اللي مستني قرار في مكان واحد (نواقص / جرد مستني / طلبات توريد مفتوحة)،
 * وكل قسم بيفتح تابّه. الفقاعة بتفتح على الشاشة دي مباشرة.
 */
@Composable
private fun ReviewPage(
    state: AppState,
    sum: CasherkSummary?,
    onBack: () -> Unit,
    onOpenTab: (Int) -> Unit,
) {
    val low = sum?.stock?.let { com.odycash.app.core.StockLevels.needsAttention(it) } ?: emptyList()
    val counts = state.stocktakes.filter { it.status == "submitted" }
    val pos = state.purchaseOrders.filter { it.status != "received" }
    val total = low.size + counts.size + pos.size
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) { BigTextButton("رجوع", onClick = onBack, filled = false) }
        CCard {
            Text(
                if (total == 0) "مفيش حاجة محتاجة مراجعة" else "محتاج مراجعة ($total)",
                fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = BrandOrange,
            )
            Text(
                if (total == 0) "كل حاجة متظبطة. لو ظهر أي جديد هتلاقي فقاعة على الشاشة."
                else "دوس «افتح» جنب أي قسم عشان تروح على شاشته.",
                fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (low.isNotEmpty()) {
            CCard {
                ReviewHeader("نواقص المخزون (${low.size})") { onOpenTab(1) }
                low.take(30).forEach { it ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(it.name, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(
                            com.odycash.app.core.StockLevels.label(it) + " · " + it.qtyText(),
                            fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            color = if (com.odycash.app.core.StockLevels.isOut(it)) DangerRed else WarnAmber,
                        )
                    }
                }
                if (low.size > 30) Text("و${low.size - 30} صنف كمان…", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (counts.isNotEmpty()) {
            CCard {
                ReviewHeader("جرد مستني مراجعة (${counts.size})") { onOpenTab(7) }
                counts.take(20).forEach { it ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("ورقة ${it.number} · ${it.name}", fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(it.statusLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WarnAmber)
                    }
                }
            }
        }
        if (pos.isNotEmpty()) {
            CCard {
                ReviewHeader("طلبات توريد مفتوحة (${pos.size})") { onOpenTab(6) }
                pos.take(20).forEach { it ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "طلب ${it.number}" + if (it.supplierName.isBlank()) "" else " · ${it.supplierName}",
                            fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        Text(it.statusLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WarnAmber)
                    }
                }
            }
        }
    }
}

/** سطر عنوان قسم في شاشة «محتاج مراجعة» + زرار فتح شاشته. */
@Composable
private fun ReviewHeader(title: String, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        BigTextButton("افتح", onClick = onOpen, filled = false)
    }
}

@Composable
internal fun EmptyLine(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.TopCenter) {
        Text(text, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** يحوّل الأرقام العربية-الهندية لإنجليزية ويقبل الفاصلة العربية/العادية كنقطة عشرية. */
internal fun parseNum(s: String): Double? {
    val sb = StringBuilder()
    for (ch in s.trim()) {
        sb.append(
            when (ch) {
                in '٠'..'٩' -> '0' + (ch - '٠')
                '٫', ',', '،' -> '.'
                else -> ch
            },
        )
    }
    return sb.toString().toDoubleOrNull()
}

/** شاشة ربط كاشيرك (تسجيل دخول جوجل الثاني). بتتستخدم في شاشة كاشيرك وشاشة التوريد. */
@Composable
internal fun CasherkConnectCard(state: AppState, onBack: (() -> Unit)?) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
        Column(Modifier.fillMaxSize()) {
        if (onBack != null) BigTextButton("رجوع", onClick = onBack, filled = false, modifier = Modifier.widthIn(min = 92.dp).padding(vertical = 8.dp))
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("ربط Odycash", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(10.dp))
            Text(
                "اربط حساب جوجل بتاع Odycash عشان تشوف المبيعات والمخزون والورديات وتعمل طلبات التوريد.",
                fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            state.casherkError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp)) }
            if (state.casherkAuth == null) Text("ربط Odycash مش متظبط في النسخة دي من التطبيق.", fontSize = 16.sp, color = MaterialTheme.colorScheme.error) else BigTextButton(
                if (state.casherkBusy) "بيربط…" else "ربط Odycash", enabled = !state.casherkBusy,
                onClick = { scope.launch { state.connectCasherk(context) } }, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** زرار المزامنة الظاهر في شريط كاشيرك العلوي: مزامنة كاملة من درايف (مش بس اللي اتغيّر)، مش بس السحب لتحت. */
@Composable
internal fun RefreshButton(busy: Boolean, compact: Boolean = false, label: String = "تحديث", onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.heightIn(min = 48.dp).clip(shape).background(SurfaceAlt).border(1.dp, CardBorder, shape)
            .clickable(enabled = !busy, onClick = onClick)
            .then(if (compact) Modifier.semantics(mergeDescendants = true) { this.contentDescription = label } else Modifier)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else LIcon("refresh", 20.dp)
        if (!compact) {
            Spacer(Modifier.width(7.dp))
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
    }
}

/** النظام قافل الحركة؟ (reduce motion) — لو أيوة الشاشة بتظهر على طول من غير أي حركة. */
private fun reducedMotion(context: android.content.Context): Boolean = try {
    if (android.os.Build.VERSION.SDK_INT >= 26) !android.animation.ValueAnimator.areAnimatorsEnabled()
    else android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
} catch (t: Throwable) {
    false
}

/** شاشة الاختيار: كارتين كبار، والتطبيق بيفتح عليها كل مرة. */
@Composable
fun ModeChooser(state: AppState) {
    var showAbout by remember { mutableStateOf(false) }
    // صفحة الوضع هي الجذر: الرجوع هنا مش بيقفل التطبيق من أول ضغطة
    val context = androidx.compose.ui.platform.LocalContext.current
    var lastBackAt by remember { mutableStateOf(0L) }
    androidx.activity.compose.BackHandler(enabled = true) {
        if (showAbout) {
            showAbout = false
        } else {
            val now = System.currentTimeMillis()
            if (now - lastBackAt <= 2_000L) {
                var c: android.content.Context? = context
                while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
                (c as? android.app.Activity)?.finish()
            } else {
                lastBackAt = now
                Toast.makeText(context, "اضغط رجوع تاني لو عايز تقفل التطبيق", Toast.LENGTH_SHORT).show()
            }
        }
    }
    if (showAbout) {
        AboutScreen(state, onBack = { showAbout = false })
        return
    }
    val sum = state.casherk
    // دخول الشاشة: الشعار الأول، وبعده الكارت، وبعده اللي جوّاه. مرة واحدة، وما بيتكررش.
    // لو النظام قافل الحركة (reduce motion) الشاشة بتظهر على طول من غير أي حركة.
    val motion = remember { !reducedMotion(context) }
    val logoIn = remember { androidx.compose.animation.core.Animatable(if (motion) 0f else 1f) }
    val cardIn = remember { androidx.compose.animation.core.Animatable(if (motion) 0f else 1f) }
    val innerIn = remember { androidx.compose.animation.core.Animatable(if (motion) 0f else 1f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!motion) return@LaunchedEffect
        launch {
            logoIn.animateTo(1f, androidx.compose.animation.core.tween(170, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
        }
        kotlinx.coroutines.delay(110)
        launch {
            cardIn.animateTo(1f, androidx.compose.animation.core.tween(210, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
        }
        kotlinx.coroutines.delay(150)
        launch {
            innerIn.animateTo(1f, androidx.compose.animation.core.tween(180, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
        }
    }
    Column(
        Modifier.fillMaxSize().background(Charcoal).verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        val chips = buildList {
            if (state.casherkConnected && sum != null) {
                add("مبيعات النهارده ${fmtEgp(sum.today.sales)} ج")
                val low = sum.stock.count { it.lowStock }
                if (low > 0) add("$low نواقص")
            }
        }
        ModeCard(
            "store", "اودي كاش", "المبيعات والمخزون والورديات والتوريد",
            listOf(BrandOrange, HeroEnd), chips, state.mode == "casherk", state.casherkConnected,
            logoIn.value, cardIn.value, innerIn.value,
        ) { state.chooseMode("casherk") }
        Spacer(Modifier.height(16.dp))
        // صفحة حول (الإصدار + الاشتراك + التواصل + التجديد) بقت هنا بدل تبويب في الشاشات
        androidx.compose.material3.OutlinedButton(
            onClick = { showAbout = true },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("حول التطبيق", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ModeCard(icon: String, title: String, sub: String, grad: List<Color>, chips: List<String>, last: Boolean, linked: Boolean, logoIn: Float, cardIn: Float, innerIn: Float, onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 280.dp)
            // دخول الكارت: شفافية وتكبير بسيط. الحواف مش بتتحرك، فالضغط شغال من أول لحظة.
            .graphicsLayer { alpha = cardIn; scaleX = 0.97f + 0.03f * cardIn; scaleY = 0.97f + 0.03f * cardIn; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f) }
            .clip(shape).background(CardBg)
            .border(if (last) 2.dp else 1.dp, if (last) BrandOrange else CardBorder, shape)
            .clickable(onClick = onClick).padding(22.dp),
    ) {
        Column(
            Modifier.fillMaxWidth()
                .graphicsLayer { alpha = innerIn; translationY = (1f - innerIn) * 6f },
        ) {
            // شعار التطبيق في نص الكارت فوق العنوان
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(com.odycash.app.R.drawable.launch_logo),
                    contentDescription = "اودي كاش",
                    modifier = Modifier.size(140.dp)
                        .graphicsLayer { alpha = logoIn; scaleX = 0.92f + 0.08f * logoIn; scaleY = 0.92f + 0.08f * logoIn },
                )
            }
            Spacer(Modifier.height(20.dp))
            // الاسم تحت الشعار على نفس محوره، مش جانب السهم
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(title, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(sub, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (linked) OkGreen else MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (linked) "مربوط" else "غير مربوط",
                    fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    color = if (linked) OkGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (chips.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    chips.forEach {
                        Text(it, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(SurfaceAlt).padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.CenterStart).size(44.dp).clip(RoundedCornerShape(22.dp)).background(SurfaceAlt), contentAlignment = Alignment.Center) {
            LIcon("chev", 24.dp, stroke = 2.4f)
        }
    }
}
