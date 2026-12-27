package com.amr3d.odycash.model

import kotlinx.serialization.Serializable

/** طلب صنف جاي من تطبيق الموبايل. الكمية والأسعار نصوص زي ما اتبعتت (بتتحوّل لقروش/ألف وقت الاعتماد). */
@Serializable
data class MobileRequest(
    val id: String, val name: String, val barcode: String = "",
    val qty: String = "", val sell: String = "", val buy: String = "", val at: Long = 0,
    /** مكان الصنف لو المحل عنده مخزن: shop أو warehouse (فاضي = المحل). */
    val place: String = "",
    /** الوحدة (كيلو/لتر/متر) وبيانات العلبة وكود الميزان. فاضي = قطعة عادية. */
    val unit: String = "", val boxQty: String = "", val boxSell: String = "", val boxBuy: String = "", val plu: String = "",
)
