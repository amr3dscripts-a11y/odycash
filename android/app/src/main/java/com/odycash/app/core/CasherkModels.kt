package com.odycash.app.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToLong

/** نماذج بيانات ملخص كاشيرك (casherk-summary.json). عرض فقط؛ كاشيرك هو اللي بيحسب. */

data class CSales(
    val sales: Double = 0.0,
    val returns: Double = 0.0,
    val cash: Double = 0.0,
    val card: Double = 0.0,
    val credit: Double = 0.0,
    val invoices: Int = 0,
    val profit: Double = 0.0,
)

data class CDay(val date: String, val sales: Double, val profit: Double, val invoices: Int)

data class CItem(
    val id: String,
    val name: String,
    val barcode: String,
    /** الكمية بالقطعة (الكيلو بالكسور). */
    val qty: Double,
    val perPack: Int,
    val minQty: Double,
    val lowStock: Boolean,
    val sellPrice: Double,
    val packSellPrice: Double,
    /** سعر شراء العلبة (اختياري، لتعبئة طلب التوريد). */
    val packBuyPrice: Double = 0.0,
    /** كلمة وحدة القياس (كيلو/لتر/متر) لو الصنف بيتباع بالوزن أو القياس، وفاضية للقطعة/العلبة. */
    val unitWord: String = "",
    /** مقياس الوحدة الأساسية (1000 للكيلو واللتر، 100 للمتر)، بيجي من كاشيرك. */
    val scale: Int = 1,
    /** كاشيرك بعت scale صراحة (مش افتراضي). */
    val scaleExplicit: Boolean = false,
) {
    val isMeasured: Boolean get() = Units.isMeasured(unitWord)
    /** نص الكمية: علب وقطع لو الصنف بعلب. */
    fun qtyText(): String {
        if (isMeasured) return Units.fmtMeasure(qty, unitWord)
        val q = fmtQty(qty)
        if (perPack <= 1) return q
        val packs = (qty / perPack).toLong()
        val rest = qty - packs * perPack
        return if (packs > 0) "$packs علبة" + (if (rest > 0.0005) " + ${fmtQty(rest)} قطعة" else "") else "${fmtQty(qty)} قطعة"
    }
}

data class CShift(
    val id: String,
    val employee: String,
    val start: String,
    val end: String?,
    val sales: Double,
    val cashExpected: Double,
    val cashCounted: Double,
    val diff: Double,
)

data class CExpense(val id: String, val date: String, val category: String, val amount: Double, val note: String)

data class CDelivery(
    val invoiceNo: String,
    val date: String,
    val customer: String,
    val amount: Double,
    /** pending | delivered | failed */
    val status: String,
    val lossAmount: Double,
)

/** جزء دفع في فاتورة مقسّمة (طريقة + مبلغ + عمولة). */
data class CInvPart(val method: String, val amount: Double, val commission: Double = 0.0)

/** سطر فاتورة. unitKind: piece|pack|scale (scale = بالكيلو/اللتر، unitWord = "كيلو" مثلًا). */
data class CInvLine(
    val name: String,
    val qty: Double,
    val unit: String,
    val price: Double,
    val unitKind: String = "",
    val unitWord: String = "",
) {
    /** كلمة سعر الوحدة زي الإيصال المطبوع: سعر القطعة / العلبة / الكيلو. */
    val priceWord: String
        get() = when {
            unitKind == "pack" || unit == "pack" -> "سعر العلبة"
            unitKind == "scale" -> "سعر ال${Units.display(unitWord.ifBlank { "كيلو" })}"
            else -> "سعر القطعة"
        }
    val qtyText: String
        get() = when {
            unitKind == "pack" || unit == "pack" -> "${fmtQty(qty)} علبة"
            unitKind == "scale" -> Units.fmtMeasure(qty, unitWord.ifBlank { "كيلو" })
            else -> fmtQty(qty)
        }
}

data class CInvoice(
    val invoiceNo: String,
    val date: String,
    val total: Double,
    val payment: String,
    val employee: String,
    val lines: List<CInvLine>,
    /** اسم العميل (فاضي = نقدي بدون عميل). */
    val customer: String = "",
    /** للآجل بس: true لما يتسدّد بالكامل. */
    val settled: Boolean = false,
    /** المتبقي من الآجل (0 لو اتسدّد أو مش آجل). */
    val remaining: Double = 0.0,
    val discount: Double = 0.0,
    /** اسم العرض لو الخصم جاي من عرض. */
    val offerName: String = "",
    val delivery: Boolean = false,
    val deliveryFee: Double = 0.0,
    val deliveryName: String = "",
    val deliveryPhone: String = "",
    /** عمولة التحويل (منفصلة عن سعر البيع). */
    val commission: Double = 0.0,
    /** المدفوع كاش وقت البيع (لحساب الباقي). */
    val paid: Double = 0.0,
    /** أجزاء الدفع لو مقسّم (أكتر من طريقة). فاضي = دفع بطريقة واحدة. */
    val parts: List<CInvPart> = emptyList(),
)

/** مورد من ملخص كاشيرك. owed = فلوس ليه علينا، credit = رصيدنا عنده (دفعنا له مقدم). */
data class CSupplier(val id: String, val name: String, val phone: String, val owed: Double = 0.0, val credit: Double = 0.0)

/** عميل من ملخص كاشيرك. balance صافي: موجب = العميل عليه فلوس لنا، سالب = لنا فلوس عنده (رصيده). debt/credit نفس التقسيم جاهز من كاشيرك. barcode فاضي لو العميل مالوش باركود. */
data class CCustomer(
    val id: String,
    val name: String,
    val phone: String,
    val barcode: String = "",
    val balance: Double = 0.0,
    val credit: Double = 0.0,
    val debt: Double = 0.0,
)

/**
 * وحدات المحل اللي كاشيرك بيبعتها في كتلة `units` في الملخص (cap `units.v1`):
 * {"enabled":["piece","kg"],"warehouse":true,"scale":{"piece":1,"kg":1000,"l":1000,"m":100}}
 * المفاتيح: piece | kg | l | m. الوحدة الأساسية: القطعة، والكيلو = جرام، واللتر = مللي، والمتر = سم.
 * `enabled` هي الوحدات اللي المحل مفعّلها في كاشيرك؛ الموبايل ما بيخمّنش وحدات من عنده.
 */
data class CUnits(
    val enabled: List<String> = emptyList(),
    val warehouse: Boolean = false,
    val scale: Map<String, Int> = emptyMap(),
) {
    /** الوحدات المفعّلة اللي الموبايل يعرف يعرضها، بترتيب كاشيرك ومن غير تكرار. */
    val usable: List<String> get() = enabled.map { norm(it) }.filter { it in KEYS }.distinct()

    /** مقياس الوحدة الأساسية: من كاشيرك، وإلا الافتراضي المعروف للوحدة. */
    fun scaleOf(key: String): Int = (scale[norm(key)] ?: 0).takeIf { it >= 1 } ?: Units.defaultScale(norm(key))

    /** اسم الوحدة اللي بيتعرض للكاشير: قطعة / كيلو / لتر / متر. */
    fun label(key: String): String = if (norm(key) == PIECE) "قطعة" else Units.display(norm(key))

    /** الوحدة الأساسية اللي الكمية بتتبعت بيها: قطعة / جرام / مللي / سم. */
    fun baseLabel(key: String): String = Units.baseWord(norm(key))

    companion object {
        const val PIECE = "piece"
        val KEYS = listOf(PIECE, "kg", "l", "m")

        fun norm(k: String): String = k.trim().lowercase()

        /** يقرأ الكتلة بتسامح: أي وحدة مش معروفة بتتجاهل، والمقياس الغلط بيرجع للافتراضي. */
        fun parse(o: JSONObject?): CUnits? {
            if (o == null) return null
            val a = o.optJSONArray("enabled")
            val enabled = if (a == null) emptyList() else (0 until a.length()).mapNotNull { i -> a.optString(i).takeIf { it.isNotBlank() } }
            val sc = o.optJSONObject("scale")
            val scale = LinkedHashMap<String, Int>()
            sc?.keys()?.forEach { k -> val v = sc.optInt(k, 0); if (v >= 1) scale[norm(k)] = v }
            return CUnits(enabled = enabled, warehouse = o.optBoolean("warehouse", false), scale = scale)
        }
    }
}

data class CasherkSummary(
    val schemaVersion: Int,
    val generatedAt: String,
    val generatedAtMs: Long?,
    val shopName: String,
    val today: CSales,
    val period: CSales,
    val periodFrom: String,
    val periodTo: String,
    val daily: List<CDay>,
    val stock: List<CItem>,
    val shifts: List<CShift>,
    val expenses: List<CExpense>,
    val deliveries: List<CDelivery>,
    val invoices: List<CInvoice>,
    val suppliers: List<CSupplier>,
    val customers: List<CCustomer> = emptyList(),
    /** إمكانيات كاشيرك على الكمبيوتر (مثلًا scale.v1, cmd.v2). فاضية = نسخة قديمة. */
    val caps: Set<String> = emptySet(),
    /** كتلة وحدات المحل من الملخص (cap units.v1). null = كاشيرك قديم أو مش باعت الكتلة. */
    val units: CUnits? = null,
) {
    /** كاشيرك فاهم الأرقام الصحيحة بالوحدة الأساسية (جرام/مللي/سم). */
    val supportsScale: Boolean get() = "scale.v1" in caps
    /** كاشيرك بيبعت الوحدات المفعّلة فعلًا (cap units.v1 + كتلة فيها وحدات معروفة). */
    val unitsReady: Boolean get() = "units.v1" in caps && units != null && units.usable.isNotEmpty()
    /**
     * الكمبيوتر بعت كتلة الوحدات، حتى لو فاضية: يعني نسخة جديدة واختيار المحل الحقيقي.
     * false = نسخة قديمة مش بتبعت الكتلة أصلًا، وساعتها الموبايل بيقول «حدّث كاشيرك».
     */
    val unitsKnown: Boolean get() = "units.v1" in caps && units != null
    /** الوحدات اللي تتاخد في تسجيل صنف جديد: المفعّلة لو الكتلة موجودة، وإلا القطعة بس (من غير تخمين). */
    val registerUnits: List<String>
        get() = if (unitsKnown) units!!.usable.ifEmpty { listOf(CUnits.PIECE) } else listOf(CUnits.PIECE)
    /** المحل عنده مخزن: cap warehouse أو units.warehouse. */
    val warehouseAvailable: Boolean get() = "warehouse" in caps || units?.warehouse == true
    val lowStock: List<CItem> get() = stock.filter { it.lowStock }
}

fun fmtQty(q: Double): String =
    if (kotlin.math.abs(q - q.roundToLong()) < 0.0005) q.roundToLong().toString()
    else String.format(java.util.Locale.US, "%.3f", q).trimEnd('0').trimEnd('.')

/** مبلغ بالجنيه: صحيح بفواصل، أو بكسور لو فيه قروش. */
fun fmtEgp(v: Double): String {
    val c = kotlin.math.abs((v * 100).roundToLong())
    val whole = c / 100
    val frac = c % 100
    val sign = if (v < 0 && c > 0) "-" else ""
    val base = Calc.formatAmount(whole)
    return if (frac == 0L) "$sign$base" else "$sign$base." + frac.toString().padStart(2, '0')
}

/** وحدة الصنف من الملخص: كلمة (كيلو/لتر/متر) + scale. القطعة/العلبة بتفضل scale 1. */
internal fun CItem.withUnit(rawUnit: String, rawScale: Int): CItem {
    val word = rawUnit.trim()
    if (!Units.isMeasured(word)) return this
    return copy(unitWord = Units.display(word), scale = if (rawScale >= 1) rawScale else Units.defaultScale(word), scaleExplicit = rawScale >= 1)
}

object CasherkParser {
    /** يقرأ الملف بتسامح: حقول ناقصة بقيم افتراضية، وحقول زيادة بتتجاهل. يرجع null لو مش JSON. */
    fun parse(text: String): CasherkSummary? = runCatching {
        val o = JSONObject(text)
        CasherkSummary(
            schemaVersion = o.optInt("schemaVersion", 1),
            generatedAt = o.optString("generatedAt", ""),
            generatedAtMs = parseTime(o.optString("generatedAt", "")),
            shopName = o.optString("shopName", ""),
            today = sales(o.optJSONObject("today")),
            period = sales(o.optJSONObject("period")),
            periodFrom = o.optJSONObject("period")?.optString("from", "") ?: "",
            periodTo = o.optJSONObject("period")?.optString("to", "") ?: "",
            daily = list(o.optJSONArray("daily")) { CDay(it.optString("date"), it.optDouble("sales", 0.0), it.optDouble("profit", 0.0), it.optInt("invoices")) },
            stock = list(o.optJSONArray("stock")) {
                CItem(
                    id = it.optString("id"), name = it.optString("name"), barcode = it.optString("barcode"),
                    qty = it.optDouble("qty", 0.0), perPack = it.optInt("perPack", 1).coerceAtLeast(1),
                    minQty = it.optDouble("minQty", 0.0), lowStock = it.optBoolean("lowStock", false),
                    sellPrice = it.optDouble("sellPrice", 0.0), packSellPrice = it.optDouble("packSellPrice", 0.0), packBuyPrice = it.optDouble("packBuyPrice", 0.0),
                ).withUnit(it.optString("unitWord").ifBlank { it.optString("unit") }, it.optInt("scale", 0))
            },
            shifts = list(o.optJSONArray("shifts")) {
                CShift(
                    it.optString("id"), it.optString("employee"), it.optString("start"),
                    if (it.isNull("end")) null else it.optString("end").ifBlank { null },
                    it.optDouble("sales", 0.0), it.optDouble("cashExpected", 0.0),
                    it.optDouble("cashCounted", 0.0), it.optDouble("diff", 0.0),
                )
            },
            expenses = list(o.optJSONArray("expenses")) { CExpense(it.optString("id"), it.optString("date"), it.optString("category"), it.optDouble("amount", 0.0), it.optString("note")) },
            deliveries = list(o.optJSONArray("deliveries")) {
                CDelivery(it.optString("invoiceNo"), it.optString("date"), it.optString("customer"), it.optDouble("amount", 0.0), it.optString("status", "pending"), it.optDouble("lossAmount", 0.0))
            },
            invoices = list(o.optJSONArray("invoices")) { inv ->
                CInvoice(
                    inv.optString("invoiceNo"), inv.optString("date"), inv.optDouble("total", 0.0), inv.optString("payment"), inv.optString("employee"),
                    list(inv.optJSONArray("lines")) { CInvLine(it.optString("name"), it.optDouble("qty", 0.0), it.optString("unit"), it.optDouble("price", 0.0), it.optString("unitKind"), it.optString("unitWord")) },
                    inv.optString("customer"), inv.optBoolean("settled", false), inv.optDouble("remaining", 0.0),
                    inv.optDouble("discount", 0.0), inv.optString("offerName"),
                    inv.optBoolean("delivery", false), inv.optDouble("deliveryFee", 0.0),
                    inv.optString("deliveryName"), inv.optString("deliveryPhone"),
                    inv.optDouble("commission", 0.0), inv.optDouble("paid", 0.0),
                    list(inv.optJSONArray("parts")) { CInvPart(it.optString("method"), it.optDouble("amount", 0.0), it.optDouble("commission", 0.0)) },
                )
            },
            suppliers = list(o.optJSONArray("suppliers")) {
                CSupplier(it.optString("id"), it.optString("name"), it.optString("phone"), it.optDouble("owed", 0.0), it.optDouble("credit", 0.0))
            },
            caps = o.optJSONArray("caps")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }.toSet() } ?: emptySet(),
            units = CUnits.parse(o.optJSONObject("units")),
            customers = list(o.optJSONArray("customers")) {
                CCustomer(
                    it.optString("id"), it.optString("name"), it.optString("phone"),
                    it.optString("barcode"), it.optDouble("balance", 0.0),
                    it.optDouble("credit", 0.0), it.optDouble("debt", 0.0),
                )
            },
        )
    }.getOrNull()

    private fun sales(o: JSONObject?): CSales = if (o == null) CSales() else CSales(
        o.optDouble("sales", 0.0), o.optDouble("returns", 0.0), o.optDouble("cash", 0.0),
        o.optDouble("card", 0.0), o.optDouble("credit", 0.0), o.optInt("invoices"), o.optDouble("profit", 0.0),
    )

    private fun <T> list(a: JSONArray?, f: (JSONObject) -> T): List<T> {
        if (a == null) return emptyList()
        val out = ArrayList<T>(a.length())
        for (i in 0 until a.length()) a.optJSONObject(i)?.let { out.add(f(it)) }
        return out
    }

    fun parseTime(s: String): Long? = runCatching {
        if (s.isBlank()) null else java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli()
    }.getOrNull()
}
