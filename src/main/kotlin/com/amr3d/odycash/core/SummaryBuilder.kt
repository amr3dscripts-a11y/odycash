package com.amr3d.odycash.core

import com.amr3d.odycash.data.AppData
import com.amr3d.odycash.model.Activities
import com.amr3d.odycash.model.Invoice
import com.amr3d.odycash.model.StockItem
import kotlinx.serialization.json.JsonObjectBuilder
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** الملفات اللي Odycash بيكتبها على الدرايف علشان تطبيق الموبايل يقراها (نفس شكل ملف كاشيرك القديم). */
object SummaryBuilder {
    private val measured = setOf("كيلو", "لتر", "متر", "جرام")

    /** ملخص الأصناف: الموبايل بيستخدمه يعرف الباركود موجود ولا لأ ورصيده. */
    fun summary(items: List<StockItem>, nowIso: String, today: String, shopName: String = "Odycash", warehouse: Boolean = false): String = buildJsonObject {
        put("schemaVersion", 1)
        put("generatedAt", nowIso)
        put("shopName", shopName)
        put("period", buildJsonObject { put("from", today); put("to", today) })
        put("daily", JsonArray(emptyList()))
        put("stock", buildJsonArray {
            items.forEach { i ->
                add(buildJsonObject {
                    put("id", i.id); put("name", i.name); put("barcode", i.barcode)
                    val q = i.qtyMilli / 1000.0
                    put("qty", q)
                    put("perPack", if (i.boxQty > 1) i.boxQty else 1)
                    put("minQty", i.minMilli / 1000.0)
                    put("lowStock", i.minMilli > 0 && i.qtyMilli <= i.minMilli)
                    put("sellPrice", i.price / 100.0)
                    put("packSellPrice", i.boxPrice / 100.0)
                    put("packBuyPrice", 0.0)
                    if (i.unit in measured) put("unitWord", i.unit)
                })
            }
        })
        listOf("shifts", "expenses", "deliveries", "invoices", "suppliers", "customers").forEach { put(it, JsonArray(emptyList())) }
        put("caps", buildJsonArray { if (warehouse) add(kotlinx.serialization.json.JsonPrimitive("warehouse")) })
    }.toString()

    private fun egp(v: Long) = v / 100.0
    private val payKey = mapOf("CASH" to "cash", "VISA" to "visa", "VODAFONE_CASH" to "vodafone", "INSTAPAY" to "instapay", "CREDIT" to "credit")

    private fun salesBlock(b: JsonObjectBuilder, d: AppData, from: Long) {
        val invs = d.invoices.filter { it.at >= from }; val live = invs.filter { !it.voided }; val rets = d.returns.filter { it.at >= from }
        val bm = Ledger.methodTotals(live)
        b.put("sales", egp(Ledger.sales(live))); b.put("returns", egp(rets.sumOf { it.amount }))
        b.put("cash", egp(bm["CASH"] ?: 0L)); b.put("card", egp((bm["VISA"] ?: 0L) + (bm["INSTAPAY"] ?: 0L) + (bm["VODAFONE_CASH"] ?: 0L)))
        b.put("credit", egp(bm["CREDIT"] ?: 0L)); b.put("invoices", live.size)
        b.put("profit", egp(Ledger.profit(live) - (rets.sumOf { it.amount - it.tax - it.cost })))
    }

    /** الملخص الكامل اللي الموبايل بيعرضه: النهاردة وآخر ٣٠ يوم والورديات والمصروفات والفواتير والموردين والعملاء والتوصيل والأصناف. */
    fun full(d: AppData, now: Long, zone: ZoneId = ZoneId.of("Africa/Cairo"), shopName: String = "Odycash"): String {
        fun iso(ms: Long) = OffsetDateTime.ofInstant(Instant.ofEpochMilli(ms), zone).toString()
        fun day(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toString()
        val todayStart = Ledger.startOfDay(now, zone); val from30 = todayStart - 29 * 86_400_000L
        val names = d.customers.associate { it.id to it.name }
        return buildJsonObject {
            put("schemaVersion", 1); put("generatedAt", iso(now)); put("shopName", d.shopName.ifBlank { shopName })
            put("today", buildJsonObject { salesBlock(this, d, todayStart) })
            put("period", buildJsonObject { put("from", LocalDate.now(zone).minusDays(29).toString()); put("to", LocalDate.now(zone).toString()); salesBlock(this, d, from30) })
            put("daily", buildJsonArray {
                d.invoices.filter { it.at >= from30 && !it.voided }.groupBy { day(it.at) }.toSortedMap().forEach { (dt, l) ->
                    add(buildJsonObject { put("date", dt); put("sales", egp(Ledger.sales(l))); put("profit", egp(Ledger.profit(l))); put("invoices", l.size) })
                }
            })
            put("stock", buildJsonArray { d.items.forEach { add(stockObj(it)) } })
            put("shifts", buildJsonArray {
                d.shifts.takeLast(30).forEach { s ->
                    val li = d.invoices.filter { it.shiftId == s.id && !it.voided }
                    val exp = if (s.closedAt == 0L) Ledger.expectedCash(s, d.invoices, d.moves) else s.expectedCash
                    add(buildJsonObject {
                        put("id", s.id); put("employee", s.employee); put("start", iso(s.openedAt))
                        if (s.closedAt == 0L) put("end", kotlinx.serialization.json.JsonNull) else put("end", iso(s.closedAt))
                        put("sales", egp(Ledger.sales(li))); put("cashExpected", egp(exp))
                        put("cashCounted", egp(if (s.closedAt == 0L) 0L else s.countedCash)); put("diff", egp(if (s.closedAt == 0L) 0L else s.countedCash - exp))
                    })
                }
            })
            put("expenses", buildJsonArray {
                d.moves.filter { it.kind == "expense" && it.at >= todayStart - 89 * 86_400_000L }.takeLast(200).forEach { m ->
                    add(buildJsonObject { put("id", m.id); put("date", iso(m.at)); put("category", m.ref); put("amount", egp(-m.amount)); put("note", m.note) })
                }
            })
            put("deliveries", buildJsonArray {
                d.deliveries.takeLast(100).forEach { dl ->
                    add(buildJsonObject {
                        put("invoiceNo", dl.no.toString()); put("date", iso(dl.at)); put("customer", dl.customer)
                        put("amount", egp(d.invoices.firstOrNull { it.id == dl.invoiceId }?.total ?: 0L))
                        put("status", when (dl.status) { "done" -> "delivered"; "failed" -> "failed"; else -> "pending" }); put("lossAmount", 0.0)
                    })
                }
            })
            put("invoices", buildJsonArray { d.invoices.filter { !it.voided }.takeLast(200).forEach { add(invObj(it, names, d)) } })
            put("suppliers", buildJsonArray { d.suppliers.forEach { s -> add(buildJsonObject { put("id", s.id); put("name", s.name); put("phone", s.phone); put("owed", egp(s.owed.coerceAtLeast(0))); put("credit", egp((-s.owed).coerceAtLeast(0))) }) } })
            put("customers", buildJsonArray {
                d.customers.forEach { c -> add(buildJsonObject { put("id", c.id); put("name", c.name); put("phone", c.phone); put("barcode", c.barcode); put("balance", egp(c.balance)); put("credit", egp((-c.balance).coerceAtLeast(0))); put("debt", egp(c.balance.coerceAtLeast(0))) }) }
            })
            put("units", unitsBlock(d))
            put("caps", buildJsonArray {
                add(kotlinx.serialization.json.JsonPrimitive("units.v1"))   // كتلة units تحت: الوحدات المفعّلة للمحل + المخزن + المقاييس
                if (d.features.warehouse) add(kotlinx.serialization.json.JsonPrimitive("warehouse"))
            })
        }.toString()
    }

    private fun stockObj(i: StockItem): JsonObject = buildJsonObject {
        put("id", i.id); put("name", i.name); put("barcode", i.barcode)
        put("qty", i.qtyMilli / 1000.0); put("perPack", if (i.boxQty > 1) i.boxQty else 1); put("minQty", i.minMilli / 1000.0)
        put("lowStock", i.minMilli > 0 && i.qtyMilli <= i.minMilli)
        put("sellPrice", i.price / 100.0); put("packSellPrice", i.boxPrice / 100.0); put("packBuyPrice", 0.0)
        if (i.unit in measured) put("unitWord", i.unit)
    }

    private fun invObj(i: Invoice, names: Map<String, String>, d: AppData): JsonObject = buildJsonObject {
        val dl = d.deliveries.firstOrNull { it.invoiceId == i.id }
        val owes = i.onCredit > 0
        val custBal = d.customers.firstOrNull { it.id == i.customerId }?.balance ?: 0L
        put("invoiceNo", i.no.toString()); put("date", OffsetDateTime.ofInstant(Instant.ofEpochMilli(i.at), ZoneId.of("Africa/Cairo")).toString())
        put("total", egp(i.total)); put("employee", i.cashier)
        put("payment", if (owes) "credit" else payKey[i.parts.firstOrNull()?.method ?: "CASH"] ?: "cash")
        put("lines", buildJsonArray { i.lines.forEach { l ->
            add(buildJsonObject {
                put("name", l.name); put("qty", l.qtyMilli / 1000.0); put("unit", if (l.box) "pack" else "piece"); put("price", egp(l.unit))
                put("unitKind", if (l.box) "pack" else "piece")
            })
        } })
        put("customer", names[i.customerId] ?: "")
        put("settled", owes && custBal <= 0); put("remaining", if (owes && custBal > 0) egp(minOf(i.onCredit, custBal)) else 0.0)
        put("discount", egp(i.lines.sumOf { if (it.offerPct > 0 && it.offerPct < 100) it.total * it.offerPct / (100 - it.offerPct) else 0L }))
        put("offerName", ""); put("delivery", dl != null); put("deliveryFee", egp(dl?.fee ?: 0L)); put("deliveryName", dl?.customer ?: ""); put("deliveryPhone", dl?.phone ?: "")
        put("commission", 0.0); put("paid", egp(i.parts.filter { it.method == "CASH" }.sumOf { it.amount }))
        put("parts", buildJsonArray { i.parts.forEach { p -> add(buildJsonObject { put("method", payKey[p.method] ?: p.method.lowercase()); put("amount", egp(p.amount)); put("commission", 0.0) }) } })
    }

    /**
     * الوحدات اللي المحل شغال بيها فعلًا، اللي الموبايل بيعرضها (cap units.v1).
     * المصدر: وحدات النشاط (BusinessType.units) + أي وحدة مستخدمة في الأصناف الموجودة.
     * المفاتيح اللي الموبايل فاهمها: piece | kg | l | m، والمقياس: قطعة 1، كيلو/لتر 1000، متر 100.
     * لو مفيش أي وحدة معروفة، بننشر كتلة فاضية صريحة (enabled: []) — مش بنسيب الكتلة غايبة،
     * عشان الموبايل يفرّق بين «المحل مفعّل قطعة بس» و«النسخة قديمة ومش بتبعت وحدات».
     */
    fun unitsBlock(d: AppData): JsonObject = buildJsonObject {
        val keys = LinkedHashSet<String>()
        (runCatching { Activities.byId(d.activityId).units }.getOrNull() ?: emptyList()).forEach { keys += unitKey(it) }
        d.items.forEach { keys += unitKey(it.unit) }
        keys.remove("")
        put("enabled", buildJsonArray { keys.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
        put("warehouse", d.features.warehouse)
        put("scale", buildJsonObject {
            put("piece", 1); put("kg", 1000); put("l", 1000); put("m", 100)
        })
    }

    /** كلمة الوحدة عندنا → مفتاح الموبايل. أي كلمة مش معروفة (علبة/جلسة/جرام) مالهاش مفتاح. */
    fun unitKey(word: String): String = when (word.trim()) {
        "قطعة" -> "piece"
        "كيلو" -> "kg"
        "لتر" -> "l"
        "متر" -> "m"
        else -> ""
    }

    /** نبضة: "الكمبيوتر شغال". الموبايل بيعتبرها حديثة لو أقل من ٥ دقايق. */
    fun heartbeat(nowIso: String, version: String): String = buildJsonObject {
        put("schemaVersion", "1"); put("ts", nowIso); put("version", version); put("caps", JsonArray(emptyList()))
    }.toString()
}
