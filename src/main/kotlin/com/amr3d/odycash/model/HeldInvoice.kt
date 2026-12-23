package com.amr3d.odycash.model

import kotlinx.serialization.Serializable

@Serializable
data class HeldLine(val id: String, val name: String, val price: Long, val qtyMilli: Long)

/** فاتورة معلّقة: بتتحفظ على الجهاز علشان ما تضيعش لو اتنقلت لصفحة تانية أو اتقفل البرنامج. */
@Serializable
data class HeldInvoice(val at: Long, val lines: List<HeldLine>)
