package com.amr3d.odycash.model

import kotlinx.serialization.Serializable

/** عرض يحطه المدير: بيتطبق تلقائي على الأصناف المختارة أو مجموعات كاملة. */
@Serializable
data class OfferDef(val id: String, val name: String, val pct: Int, val itemIds: Set<String> = emptySet(), val groups: Set<String> = emptySet(), val active: Boolean = true)

@Serializable data class RecipeLine(val itemId: String, val qtyMilli: Long)
/** تصنيع داخل المحل: دفعة واحدة بتستهلك lines وتطلّع outputMilli من الصنف outputId. */
@Serializable data class Recipe(val id: String, val name: String, val outputId: String, val outputMilli: Long, val lines: List<RecipeLine>)

@Serializable data class WasteRec(val id: String, val at: Long, val who: String, val itemId: String, val name: String, val qtyMilli: Long, val cost: Long, val reason: String)

@Serializable data class RetPart(val lineIdx: Int, val qtyMilli: Long, val amount: Long, val cost: Long, val baseMilli: Long)
@Serializable data class ReturnRec(val id: String, val at: Long, val invoiceId: String, val no: Int, val who: String, val parts: List<RetPart>, val amount: Long, val cost: Long, val method: String, val customerId: String = "")

@Serializable
data class Delivery(val id: String, val invoiceId: String, val no: Int, val at: Long, val customer: String, val phone: String, val address: String,
    val fee: Long = 0, val courier: String = "", val status: String = "pending", val note: String = "", val feeBooked: Boolean = false)

/** incoming = شيك استلمناه من عميل. وإلا شيك دفعناه لمورد. status = pending / cleared / bounced. */
@Serializable
data class Cheque(val id: String, val incoming: Boolean, val party: String, val partyId: String = "", val number: String, val bank: String = "",
    val amount: Long, val dueAt: Long, val status: String = "pending", val note: String = "")

@Serializable data class OrderLine(val itemId: String, val name: String, val qtyMilli: Long)
@Serializable data class SupplyOrder(val id: String, val at: Long, val supplierName: String, val lines: List<OrderLine>, val sent: Boolean = false)

/** الطابعة: عنوان IP + بورت 9100 (ESC/POS على الشبكة). mode = raster (صورة، بيطبع العربي صح) أو text. */
@Serializable
data class PrinterConfig(val enabled: Boolean = false, val ip: String = "", val port: Int = 9100, val widthDots: Int = 576, val autoPrint: Boolean = true,
    val mode: String = "raster", val openDrawer: Boolean = false, val header: String = "", val footer: String = "شكراً لزيارتكم")
