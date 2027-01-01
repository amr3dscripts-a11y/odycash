package com.odycash.app.ui

import com.odycash.app.core.CCustomer
import com.odycash.app.core.CDay
import com.odycash.app.core.CDelivery
import com.odycash.app.core.CExpense
import com.odycash.app.core.CInvLine
import com.odycash.app.core.CInvoice
import com.odycash.app.core.CItem
import com.odycash.app.core.CSales
import com.odycash.app.core.CShift
import com.odycash.app.core.CSupplier
import com.odycash.app.core.CUnits
import com.odycash.app.core.CasherkHeartbeat
import com.odycash.app.core.CasherkSummary
import com.odycash.app.core.NewItemRequest
import com.odycash.app.core.NewSupplierRequest
import com.odycash.app.core.PoLine
import com.odycash.app.core.PurchaseOrder
import com.odycash.app.core.StocktakeCount
import com.odycash.app.core.StocktakeLine
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * بيانات نموذجية **للاختبارات بس** (مش بتتشحن مع التطبيق): محل وهمي كامل ومتناسق — مبيعات ٣٠ يوم، أصناف، ورديات،
 * مصروفات، توصيل، فواتير، عملاء، موردين، طلبات توريد، وجرد.
 *
 * كل الأرقام محسوبة من نفس السلسلة اليومية، فمبيعات اليوم والأسبوع والشهر والرسم
 * والعدد والربح كلهم متسقين مع بعض بالحرف. مفيش أي قراءة أو كتابة على جوجل درايف.
 */
object SampleData {

    const val SHOP = "سوبر ماركت النور"

    private val zone: ZoneId = ZoneId.of("Africa/Cairo")
    private fun today(): LocalDate = LocalDate.now(zone)
    private fun d(offset: Int): LocalDate = today().plusDays(offset.toLong())
    private fun iso(dt: LocalDateTime): String = dt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss", Locale.US))
    private fun dayStr(x: LocalDate): String = x.format(DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US))

    /** ٣٠ يوم مبيعات، آخر يوم = النهاردة. آخر ٧ أيام مجموعهم 77,350 ومتوسطهم 11,050. */
    private val dailySales = listOf(
        8_950.0, 10_400.0, 9_150.0, 11_200.0, 10_050.0, 9_700.0, 12_300.0,
        8_400.0, 10_900.0, 11_650.0, 9_050.0, 10_750.0, 12_050.0, 9_350.0,
        10_600.0, 11_150.0, 8_800.0, 10_250.0, 11_900.0, 9_450.0, 10_800.0,
        11_050.0, 9_600.0,
        9_600.0, 10_200.0, 11_400.0, 10_800.0, 11_900.0, 11_000.0, 12_450.0,
    )

    private fun profitOf(sales: Double) = (sales * 0.257).roundToInt().toDouble()
    private fun invoicesOf(sales: Double) = (sales / 265.0).roundToInt()

    private val daily: List<CDay> = dailySales.mapIndexed { i, s ->
        CDay(dayStr(d(i - (dailySales.size - 1))), s, profitOf(s), invoicesOf(s))
    }

    private fun sumOf(days: List<CDay>): CSales = CSales(
        sales = days.sumOf { it.sales },
        invoices = days.sumOf { it.invoices },
        profit = days.sumOf { it.profit },
    )

    /** مبيعات النهاردة: كاش + فيزا + آجل = الإجمالي بالحرف. */
    val todaySales: CSales = CSales(
        sales = 12_450.0, returns = 120.0, cash = 6_800.0, card = 4_150.0, credit = 1_500.0,
        invoices = 47, profit = 3_200.0,
    )

    val week: CSales get() = sumOf(daily.takeLast(7))
    val month: CSales get() = sumOf(daily)

    val stock: List<CItem> = listOf(
        CItem("it-01", "شاي العروسة 250 جم", "6221031001015", 0.0, 6, 6.0, true, 65.0, 390.0, 340.0),
        CItem("it-02", "سكر ناعم 1 كجم", "6221031001022", 0.0, 10, 10.0, true, 42.0, 420.0, 380.0),
        CItem("it-03", "زيت عافية 1 لتر", "6221031001039", 4.0, 12, 12.0, false, 78.0, 936.0, 870.0),
        CItem("it-04", "لبن جهينة 1 لتر", "6221031001046", 3.0, 8, 8.0, false, 34.0, 272.0, 250.0),
        CItem("it-05", "رز مصري 5 كجم", "6221031001053", 18.0, 5, 10.0, false, 165.0, 825.0, 780.0),
        CItem("it-06", "مكرونة إيطالية 400 جم", "6221031001060", 42.0, 15, 15.0, false, 18.0, 270.0, 240.0),
        CItem("it-07", "مياه معدنية 1.5 لتر", "6221031001077", 26.0, 12, 12.0, false, 8.0, 96.0, 84.0),
        CItem("it-08", "صلصة طماطم 320 جم", "6221031001084", 31.0, 12, 10.0, false, 14.0, 168.0, 150.0),
        CItem("it-09", "جبنة بيضاء 500 جم", "6221031001091", 12.0, 6, 6.0, false, 55.0, 330.0, 300.0),
        CItem("it-10", "بيض بلدي (طبق 30)", "6221031001107", 9.0, 1, 5.0, false, 155.0, 155.0, 140.0),
        CItem("it-11", "نسكافيه 100 جم", "6221031001114", 22.0, 6, 6.0, false, 92.0, 552.0, 500.0),
        CItem("it-12", "شيبسي كبير", "6221031001121", 60.0, 24, 12.0, false, 10.0, 240.0, 210.0),
        CItem("it-13", "صابون غسيل 2.5 كجم", "6221031001138", 7.0, 4, 4.0, false, 120.0, 480.0, 440.0),
        CItem("it-14", "سمنة 2 كجم", "6221031001145", 9.0, 6, 6.0, false, 260.0, 1_560.0, 1_440.0),
        CItem("it-15", "أرز باللبن 90 جم", "6221031001152", 48.0, 24, 12.0, false, 6.0, 144.0, 120.0),
    )

    private val suppliers = listOf(
        CSupplier("sup-1", "شركة النيل للتوزيع", "01001234567", owed = 4_850.0),
        CSupplier("sup-2", "مخازن الشرق", "01112345678", owed = 1_200.0),
        CSupplier("sup-3", "ألبان الدلتا", "01223456789", credit = 600.0),
        CSupplier("sup-4", "جملة الإسكندرية", "01098765432", owed = 0.0),
    )

    private val customers = listOf(
        CCustomer("cus-1", "أحمد عبد الله", "01001112223", "2000000000018", balance = 1_240.0, debt = 1_240.0),
        CCustomer("cus-2", "محمود سعيد", "01112223334", "2000000000025", balance = 380.0, debt = 380.0),
        CCustomer("cus-3", "محمد فتحي", "01223334445", "2000000000032", balance = 0.0),
        CCustomer("cus-4", "سمير جمال", "01034445556", "2000000000049", balance = -150.0, credit = 150.0),
        CCustomer("cus-5", "بقالة الرحمة", "01145556667", "2000000000056", balance = 2_100.0, debt = 2_100.0),
        CCustomer("cus-6", "عم صابر", "01256667778", "2000000000063", balance = 0.0),
    )

    private fun inv(no: String, time: String, total: Double, payment: String, employee: String, customer: String, lines: List<CInvLine>, remaining: Double = 0.0) =
        CInvoice(
            invoiceNo = no, date = time, total = total, payment = payment, employee = employee,
            lines = lines, customer = customer,
            settled = payment == "آجل" && remaining <= 0.0,
            remaining = remaining,
        )

    private val invoices: List<CInvoice> = listOf(
        inv("47", dayStr(today()) + " 14:12", 145.0, "كاش", "سيد", "", listOf(
            CInvLine("شاي العروسة 250 جم", 1.0, "piece", 65.0),
            CInvLine("سكر ناعم 1 كجم", 1.0, "piece", 42.0),
            CInvLine("مياه معدنية 1.5 لتر", 4.0, "piece", 8.0),
        )),
        inv("46", dayStr(today()) + " 13:40", 320.0, "فيزا", "سيد", "أحمد عبد الله", listOf(
            CInvLine("رز مصري 5 كجم", 1.0, "piece", 165.0),
            CInvLine("زيت عافية 1 لتر", 2.0, "piece", 78.0),
        )),
        inv("45", dayStr(today()) + " 12:55", 96.0, "آجل", "هشام", "بقالة الرحمة", listOf(
            CInvLine("جبنة بيضاء 500 جم", 1.0, "piece", 55.0),
            CInvLine("مكرونة إيطالية 400 جم", 2.0, "piece", 18.0),
        ), remaining = 96.0),
        inv("44", dayStr(today()) + " 12:10", 268.0, "كاش", "سيد", "", listOf(
            CInvLine("سمنة 2 كجم", 1.0, "piece", 260.0),
            CInvLine("مياه معدنية 1.5 لتر", 1.0, "piece", 8.0),
        )),
        inv("43", dayStr(today()) + " 11:20", 155.0, "كاش", "هشام", "", listOf(
            CInvLine("بيض بلدي (طبق 30)", 1.0, "piece", 155.0),
        )),
        inv("42", dayStr(today().minusDays(1)) + " 20:05", 540.0, "فيزا", "سيد", "محمود سعيد", listOf(
            CInvLine("نسكافيه 100 جم", 2.0, "piece", 92.0),
            CInvLine("شيبسي كبير", 6.0, "piece", 10.0),
            CInvLine("صلصة طماطم 320 جم", 4.0, "piece", 14.0),
        )),
        inv("41", dayStr(today().minusDays(1)) + " 18:30", 84.0, "كاش", "سيد", "", listOf(
            CInvLine("سكر ناعم 1 كجم", 2.0, "piece", 42.0),
        )),
        inv("40", dayStr(today().minusDays(1)) + " 17:15", 420.0, "آجل", "هشام", "أحمد عبد الله", listOf(
            CInvLine("رز مصري 5 كجم", 2.0, "piece", 165.0),
            CInvLine("صابون غسيل 2.5 كجم", 1.0, "piece", 120.0),
        ), remaining = 420.0),
    )

    private val shifts = listOf(
        CShift("sh-1", "سيد", dayStr(today()) + " 08:00", dayStr(today()) + " 15:00", 7_400.0, 4_100.0, 4_100.0, 0.0),
        CShift("sh-2", "هشام", dayStr(today()) + " 15:00", null, 5_050.0, 2_700.0, 0.0, 0.0),
        CShift("sh-3", "سيد", dayStr(today().minusDays(1)) + " 08:00", dayStr(today().minusDays(1)) + " 16:00", 6_980.0, 3_900.0, 3_850.0, -50.0),
    )

    private val expenses = listOf(
        CExpense("ex-1", dayStr(today()), "إيجار", 3_500.0, "إيجار الشهر"),
        CExpense("ex-2", dayStr(today()), "كهرباء", 640.0, "فاتورة كهرباء"),
        CExpense("ex-3", dayStr(today().minusDays(1)), "نقل", 180.0, "توصيل بضاعة"),
        CExpense("ex-4", dayStr(today().minusDays(2)), "صيانة", 250.0, "إصلاح ثلاجة العرض"),
        CExpense("ex-5", dayStr(today().minusDays(3)), "مستلزمات", 95.0, "أكياس وفواتير"),
    )

    private val deliveries = listOf(
        CDelivery("47", dayStr(today()), "أحمد عبد الله", 145.0, "delivered", 0.0),
        CDelivery("46", dayStr(today()), "محمود سعيد", 320.0, "pending", 0.0),
        CDelivery("44", dayStr(today().minusDays(1)), "بقالة الرحمة", 96.0, "failed", 96.0),
        CDelivery("41", dayStr(today().minusDays(2)), "سمير جمال", 84.0, "delivered", 0.0),
    )

    private val poLines = listOf(
        PoLine("pl-1", "it-01", "شاي العروسة 250 جم", "6221031001015", "pack", 4.0, 340.0, 6),
        PoLine("pl-2", "it-02", "سكر ناعم 1 كجم", "6221031001022", "pack", 6.0, 380.0, 10),
        PoLine("pl-3", "it-03", "زيت عافية 1 لتر", "6221031001039", "pack", 3.0, 870.0, 12),
    )

    private val purchaseOrders = listOf(
        PurchaseOrder(
            id = "po-demo-1", number = "1008", createdAt = iso(LocalDateTime.now(zone).minusHours(3)),
            updatedAt = iso(LocalDateTime.now(zone).minusHours(2)), createdBy = "المدير (الموبايل)", rev = 2,
            supplierId = "sup-1", supplierName = "شركة النيل للتوزيع", supplierPhone = "01001234567",
            status = "draft", note = "نواقص الأسبوع", lines = poLines, sentAt = null, receivedAt = null,
        ),
        PurchaseOrder(
            id = "po-demo-2", number = "1007", createdAt = iso(LocalDateTime.now(zone).minusDays(2)),
            updatedAt = iso(LocalDateTime.now(zone).minusDays(1)), createdBy = "المدير (الموبايل)", rev = 3,
            supplierId = "sup-2", supplierName = "مخازن الشرق", supplierPhone = "01112345678",
            status = "sent", note = "", lines = listOf(
                PoLine("pl-4", "it-06", "مكرونة إيطالية 400 جم", "6221031001060", "pack", 8.0, 240.0, 15),
                PoLine("pl-5", "it-12", "شيبسي كبير", "6221031001121", "pack", 5.0, 210.0, 24),
            ),
            sentAt = iso(LocalDateTime.now(zone).minusDays(1)), receivedAt = null,
        ),
    )

    private val stocktakes = listOf(
        StocktakeCount(
            id = "st-demo-1", number = "31", name = "جرد رف الشاي", kind = "group", place = "shop",
            countedBy = "سيد", createdAt = iso(LocalDateTime.now(zone).minusHours(5)),
            updatedAt = iso(LocalDateTime.now(zone).minusHours(4)), submittedAt = iso(LocalDateTime.now(zone).minusHours(4)),
            createdBy = "المدير (الموبايل)", rev = 1, status = "submitted", note = "",
            lines = listOf(
                StocktakeLine("sl-1", "it-01", "شاي العروسة 250 جم", "6221031001015", 0.0, 6.0, ""),
                StocktakeLine("sl-2", "it-11", "نسكافيه 100 جم", "6221031001114", 22.0, 6.0, ""),
            ),
        ),
        StocktakeCount(
            id = "st-demo-2", number = "30", name = "جرد كامل", kind = "full", place = "shop",
            countedBy = "هشام", createdAt = iso(LocalDateTime.now(zone).minusDays(3)),
            updatedAt = iso(LocalDateTime.now(zone).minusDays(3)), submittedAt = iso(LocalDateTime.now(zone).minusDays(3)),
            createdBy = "المدير (الموبايل)", rev = 2, status = "applied", note = "",
            lines = listOf(StocktakeLine("sl-3", "it-05", "رز مصري 5 كجم", "6221031001053", 18.0, 5.0, "")),
        ),
    )

    private val newItems = listOf(
        NewItemRequest(
            id = "ni-demo-1", number = "12", name = "قهوة تركية 200 جم", barcode = "6221099000017",
            createdAt = iso(LocalDateTime.now(zone).minusHours(6)), updatedAt = iso(LocalDateTime.now(zone).minusHours(6)),
            createdBy = "المدير (الموبايل)", rev = 1, status = "submitted", note = "", sellPrice = 85.0,
        ),
        NewItemRequest(
            id = "ni-demo-2", number = "11", name = "عصير مانجا 1 لتر", barcode = "6221099000024",
            createdAt = iso(LocalDateTime.now(zone).minusDays(1)), updatedAt = iso(LocalDateTime.now(zone).minusDays(1)),
            createdBy = "المدير (الموبايل)", rev = 2, status = "added", note = "", sellPrice = 30.0,
        ),
    )

    private val newSuppliers = listOf(
        NewSupplierRequest(
            id = "ns-demo-1", name = "مخبز الفجر", phone = "01005556667", note = "بيوصل كل يوم ٦ الصبح",
            createdAt = iso(LocalDateTime.now(zone).minusDays(1)), status = "added", supplierId = "sup-9",
        ),
    )

    val heartbeat: CasherkHeartbeat = CasherkHeartbeat(
        tsMs = System.currentTimeMillis(),
        version = "1.1.135",
        caps = setOf("scale.v1", "units.v1", "cmd.v2", "warehouse"),
    )

    val summary: CasherkSummary = CasherkSummary(
        schemaVersion = 1,
        generatedAt = iso(LocalDateTime.now(zone)),
        generatedAtMs = System.currentTimeMillis(),
        shopName = SHOP,
        today = todaySales,
        period = month,
        periodFrom = dayStr(d(-29)),
        periodTo = dayStr(today()),
        daily = daily,
        stock = stock,
        shifts = shifts,
        expenses = expenses,
        deliveries = deliveries,
        invoices = invoices,
        suppliers = suppliers,
        customers = customers,
        caps = setOf("scale.v1", "units.v1", "cmd.v2", "warehouse"),
        units = CUnits(enabled = listOf("piece", "kg", "l"), warehouse = true, scale = mapOf("piece" to 1, "kg" to 1000, "l" to 1000)),
    )

    val orders: List<PurchaseOrder> get() = purchaseOrders
    val counts: List<StocktakeCount> get() = stocktakes
    val itemRequests: List<NewItemRequest> get() = newItems
    val supplierRequests: List<NewSupplierRequest> get() = newSuppliers
}
