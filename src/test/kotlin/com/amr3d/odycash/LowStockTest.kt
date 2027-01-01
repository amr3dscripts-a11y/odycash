package com.amr3d.odycash

import com.amr3d.odycash.model.StockItem
import com.amr3d.odycash.model.isLow
import com.amr3d.odycash.model.isOut
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * «خلص» و«قرب يخلص» — قاعدة واحدة للعدّاد والبادج وطلب التوريد.
 * العطل اللي عمرو شافه: العدّاد قال ٣ والبادجات كانت ٦، لأن العدّاد كان بيشترط حد أدنى متسجّل
 * وبيخلط اللي خلص باللي قرب يخلص.
 */
class LowStockTest {

    private fun item(qty: Long, min: Long, warehouse: Long = 0) =
        StockItem(id = "x", name = "صنف", qtyMilli = qty, minMilli = min, warehouseMilli = warehouse)

    @Test
    fun zeroWithMinimumIsOutNotLow() {
        val i = item(qty = 0, min = 5000)
        assertTrue(i.isOut)
        assertFalse(i.isLow)
    }

    @Test
    fun zeroWithoutMinimumStillCountsAsOut() {
        // الحالة اللي كانت بتختفي من العدّاد قبل كده
        val i = item(qty = 0, min = 0)
        assertTrue(i.isOut)
        assertFalse(i.isLow)
    }

    @Test
    fun quantityEqualToMinimumIsLow() {
        val i = item(qty = 5000, min = 5000)
        assertFalse(i.isOut)
        assertTrue(i.isLow)
    }

    @Test
    fun quantityBelowMinimumIsLow() {
        val i = item(qty = 3000, min = 5000)
        assertTrue(i.isLow)
    }

    @Test
    fun quantityAboveMinimumIsNeither() {
        val i = item(qty = 6000, min = 5000)
        assertFalse(i.isOut)
        assertFalse(i.isLow)
    }

    @Test
    fun minimumZeroAndStockLeftIsNotLow() {
        // من غير حد أدنى مفيش «قرب يخلص» — بس خلص بيسجل
        val i = item(qty = 1000, min = 0)
        assertFalse(i.isOut)
        assertFalse(i.isLow)
    }

    @Test
    fun warehouseStockDoesNotHideShopOut() {
        // قرار مؤقت: الرصيد المعروض هو رصيد المحل، والمخزن ما بيمنعش «خلص»
        val i = item(qty = 0, min = 5000, warehouse = 20000)
        assertTrue(i.isOut)
        assertFalse(i.isLow)
    }

    @Test
    fun counterMatchesBadges() {
        // نفس القاعدة للاتنين: مجموع (خلص + قرب يخلص) لازم يساوي عدد الصفوف اللي عليها بادج
        val items = listOf(
            item(0, 5000), item(0, 0), item(5000, 5000), item(3000, 5000), item(6000, 5000), item(1000, 0),
        )
        val out = items.count { it.isOut }
        val low = items.count { it.isLow }
        assertEquals(2, out)
        assertEquals(2, low)
        assertEquals(4, out + low)   // ٤ أصناف عليها بادج من ٦
    }
}
