package com.amr3d.odycash.ui

import com.amr3d.odycash.core.Item
import com.amr3d.odycash.core.OfferRule

/** بيانات تجريبية لحد ما نوصل المخزون الحقيقي. */
data class Product(val item: Item, val barcode: String, val byWeight: Boolean = false, val boxSize: Int = 0, val boxPrice: Long = 0, val out: Boolean = false)

object DemoData {
    val products = listOf(
        Product(Item("milk", "لبن ١ لتر", 4500), "6221"), Product(Item("yog", "زبادي", 1200), "6222"),
        Product(Item("cheese", "جبنة رومي", 32000), "6223", byWeight = true), Product(Item("tom", "طماطم", 2500), "6224", byWeight = true),
        Product(Item("bis", "بسكوت", 500), "6225", boxSize = 12, boxPrice = 5400), Product(Item("chips", "شيبسي", 700), "6226"),
        Product(Item("det", "مسحوق غسيل", 9500), "6227", out = true),
    )
    val byId = products.associateBy { it.item.id }
    /** المدير حاطط عرض ١٠٪ على اللبن، بينزل لوحده. */
    val offers = listOf(OfferRule(setOf("milk"), 10))
}
