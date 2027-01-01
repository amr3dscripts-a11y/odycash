package com.odycash.app.core

/**
 * تعريف واحد لحالة الصنف في تطبيق الأندرويد: **خلص** / **قرب يخلص** / تمام.
 *
 * قبل كده كان كل مكان بيحسبها بطريقته: العدّاد بيعدّ `lowStock` الجاي من الكمبيوتر،
 * والبادج جنب الصف كان بيحسب بـ`minQty` — فطلع عدّاد بيقول ٣ و٦ صفوف مكتوب عليها «خلص».
 * دلوقتي الاتنين بيقروا من هنا، فأي رقم في الشاشة بيساوي عدد الصفوف اللي بنفس الحالة.
 */
enum class StockLevel { OUT, LOW, OK }

object StockLevels {

    /** خلص = الكمية صفر أو أقل، حتى لو الصنف ملوش حد أدنى في كاشيرك. */
    fun isOut(item: CItem): Boolean = item.qty <= 0.0

    /**
     * قرب يخلص = فيه كمية، وكاشيرك شايفه ناقص، أو الكمية وصلت الحد الأدنى أو أقل منه.
     * (الصفر مش «قرب يخلص»، ده «خلص».)
     */
    fun isLow(item: CItem): Boolean = !isOut(item) && (item.lowStock || (item.minQty > 0 && item.qty <= item.minQty))

    fun of(item: CItem): StockLevel = when {
        isOut(item) -> StockLevel.OUT
        isLow(item) -> StockLevel.LOW
        else -> StockLevel.OK
    }

    /** الأصناف اللي خلصت فعلًا. */
    fun outItems(items: List<CItem>): List<CItem> = items.filter { isOut(it) }

    /** الأصناف اللي قربت تخلص. */
    fun lowItems(items: List<CItem>): List<CItem> = items.filter { isLow(it) }

    /** أي صنف محتاج نظر: خلص أو قرب يخلص. */
    fun needsAttention(items: List<CItem>): List<CItem> = items.filter { isOut(it) || isLow(it) }

    fun outCount(items: List<CItem>): Int = items.count { isOut(it) }
    fun lowCount(items: List<CItem>): Int = items.count { isLow(it) }

    /** نص الحالة اللي بيتكتب جنب الصنف — نفس الكلمة اللي العدّاد بيعدّها. */
    fun label(item: CItem): String = when (of(item)) {
        StockLevel.OUT -> "خلص"
        StockLevel.LOW -> "قرب يخلص"
        StockLevel.OK -> ""
    }
}
