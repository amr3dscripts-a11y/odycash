package com.amr3d.odycash.core

import com.amr3d.odycash.model.StockItem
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

    /** نبضة: "الكمبيوتر شغال". الموبايل بيعتبرها حديثة لو أقل من ٥ دقايق. */
    fun heartbeat(nowIso: String, version: String): String = buildJsonObject {
        put("schemaVersion", "1"); put("ts", nowIso); put("version", version); put("caps", JsonArray(emptyList()))
    }.toString()
}
