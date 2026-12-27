package com.amr3d.odycash.core

import com.amr3d.odycash.model.CostLayer
import com.amr3d.odycash.model.Inv
import com.amr3d.odycash.model.MobileRequest
import com.amr3d.odycash.model.StockItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/** استلام الأصناف اللي اتسجلت من الموبايل (ملفات casherk-newitem-*.json). */
object MobileImport {
    /** يقرا ملف واحد. بيرجّع null لو الملف باظ أو من غير اسم/رقم، أو لو الصنف اتعالج قبل كده (حالته مش submitted). */
    fun parse(text: String, now: Long = System.currentTimeMillis()): MobileRequest? = runCatching {
        val o = Json.parseToJsonElement(text).jsonObject
        fun s(k: String): String = o[k]?.jsonPrimitive?.contentOrNull ?: ""
        val st = s("status")
        if (s("id").isBlank() || s("name").isBlank() || (st.isNotBlank() && st != "submitted")) return@runCatching null
        MobileRequest(s("id"), s("name").trim(), s("barcode").trim(), s("qty"), s("sellPrice"), s("buyPrice"), now, s("place"), s("unit"), s("boxQty"), s("boxSellPrice"), s("boxBuyPrice"), s("plu"))
    }.getOrNull()

    /** يغيّر حالة ملف الطلب (added / discarded) ويزوّد رقم النسخة، عشان الموبايل يعرف اللي حصل. */
    fun withStatus(json: String, status: String, nowIso: String): String {
        val o = Json.parseToJsonElement(json).jsonObject
        val rev = (o["rev"]?.jsonPrimitive?.intOrNull ?: 1) + 1
        return JsonObject(o + mapOf("status" to JsonPrimitive(status), "rev" to JsonPrimitive(rev), "updatedAt" to JsonPrimitive(nowIso))).toString()
    }

    fun readFolder(dir: File): List<MobileRequest> =
        dir.listFiles { f -> f.isFile && f.name.startsWith("casherk-newitem-") && f.extension == "json" }
            ?.sortedBy { it.name }?.mapNotNull { f -> runCatching { parse(f.readText()) }.getOrNull() } ?: emptyList()

    /** يحوّل الطلب لصنف: السعر بالقروش، والكمية بالألف، ولو فيه كمية وسعر شراء بتتعمل طبقة تكلفة. */
    fun toItem(r: MobileRequest, now: Long): StockItem {
        val qty = (Inv.parse(r.qty, 3) ?: 0L).coerceAtLeast(0L)
        val bq = (r.boxQty.toDoubleOrNull()?.toInt() ?: 0).let { if (it >= 2) it else 0 }
        val boxSell = (Inv.parse(r.boxSell, 2) ?: 0L).coerceAtLeast(0L); val boxBuy = (Inv.parse(r.boxBuy, 2) ?: 0L).coerceAtLeast(0L)
        var sell = (Inv.parse(r.sell, 2) ?: 0L).coerceAtLeast(0L)
        var buy = (Inv.parse(r.buy, 2) ?: 0L).coerceAtLeast(0L)
        // لو اتكتب سعر العلبة بس، سعر القطعة = سعر العلبة ÷ عدد القطع
        if (sell == 0L && bq > 0 && boxSell > 0) sell = boxSell / bq
        if (buy == 0L && bq > 0 && boxBuy > 0) buy = boxBuy / bq
        val layers = if (qty > 0 && buy > 0) listOf(CostLayer(now, qty, Money.lineTotal(buy, qty))) else emptyList()
        val wh = r.place == "warehouse"
        return StockItem(id = "m$now-${r.id.takeLast(6)}", name = r.name, barcode = r.barcode, unit = r.unit.trim().ifBlank { "قطعة" }, boxQty = bq, boxPrice = if (bq > 0) boxSell else 0L, plu = r.plu.trim(), cost = buy, price = sell,
            qtyMilli = if (wh) 0 else qty, warehouseMilli = if (wh) qty else 0, layers = layers)
    }
}
