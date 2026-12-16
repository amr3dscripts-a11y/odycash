package com.amr3d.odycash.model

import com.amr3d.odycash.core.Method
import com.amr3d.odycash.core.Method.*

/** كل نشاط بيعلن اللي ليه: وحدات وطرق دفع وهل بيستخدم باركود. أي حاجة مش معلنة مابتظهرش. */
data class BusinessType(
    val id: String, val nameAr: String, val units: List<String>,
    val payMethods: List<Method>, val usesBarcode: Boolean, val serviceChargeOptional: Boolean = false,
)

object Activities {
    val all = listOf(
        BusinessType("super", "سوبر ماركت", listOf("قطعة", "علبة", "كيلو", "لتر"), listOf(CASH, VODAFONE_CASH, INSTAPAY, CREDIT), true),
        BusinessType("rest", "مطعم وكافيه", listOf("قطعة"), listOf(CASH, VODAFONE_CASH, INSTAPAY, VISA), false, true),
        BusinessType("ps", "بلايستيشن كافيه", listOf("قطعة", "جلسة"), listOf(CASH, VODAFONE_CASH, INSTAPAY), true),
        BusinessType("cloth", "ملابس وأحذية", listOf("قطعة"), listOf(CASH, VODAFONE_CASH, INSTAPAY, VISA), true),
        BusinessType("gold", "ذهب ومجوهرات", listOf("قطعة", "جرام"), listOf(CASH, VODAFONE_CASH, INSTAPAY, VISA), false),
    )
    fun byId(id: String) = all.first { it.id == id }
}
