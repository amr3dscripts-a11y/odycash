package com.amr3d.odycash.model

import com.amr3d.odycash.core.Item
import com.amr3d.odycash.core.OfferRule

data class Product(val item: Item, val barcode: String, val weighed: Boolean = false, val outOfStock: Boolean = false, val note: String = "", val boxQty: Int = 0, val boxPrice: Long = 0)

/** بيانات تجريبية لحد ما شاشة المخزون تتبني. */
object SampleCatalog {
    val super_ = listOf(
        Product(Item("milk", "لبن ١ لتر", 4500), "6221", note = "علبة"),
        Product(Item("yog", "زبادي", 1200), "6222"),
        Product(Item("cheese", "جبنة رومي", 32000), "6223", weighed = true, note = "بالكيلو"),
        Product(Item("tom", "طماطم", 2500), "6224", weighed = true, note = "بالكيلو"),
        Product(Item("bisc", "بسكوت", 500), "6225"),
        Product(Item("chips", "شيبسي", 700), "6226"),
        Product(Item("rice", "أرز ١ كيلو", 3900), "6227"),
        Product(Item("soap", "مسحوق غسيل", 9500), "6228", outOfStock = true),
    )
    val offers = listOf(OfferRule(setOf("milk"), 10))
}
