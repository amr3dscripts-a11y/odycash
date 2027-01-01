package com.odycash.app

import com.odycash.app.core.CItem
import com.odycash.app.core.StockLevel
import com.odycash.app.core.StockLevels
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** تعريف واحد لـ«خلص» و«قرب يخلص»: العدّاد والبادج وسطر الملخص بيقروا من نفس المكان. */
class StockLevelTest {

    private fun item(name: String, qty: Double, min: Double, low: Boolean = false) =
        CItem(id = name, name = name, barcode = "", qty = qty, perPack = 1, minQty = min, lowStock = low, sellPrice = 10.0, packSellPrice = 10.0)

    @Test
    fun zeroWithNoMinimumIsOut() {
        val i = item("أ", 0.0, 0.0)
        assertTrue(StockLevels.isOut(i), "صفر بلا حد أدنى لازم يبقى «خلص»")
        assertFalse(StockLevels.isLow(i), "الصفر مش «قرب يخلص»")
        assertEquals(StockLevel.OUT, StockLevels.of(i))
        assertEquals("خلص", StockLevels.label(i))
    }

    @Test
    fun zeroWithMinimumIsOutNotLow() {
        val i = item("ب", 0.0, 6.0, low = true)
        assertTrue(StockLevels.isOut(i))
        assertFalse(StockLevels.isLow(i))
    }

    @Test
    fun quantityEqualsMinimumIsLow() {
        val i = item("ج", 6.0, 6.0)
        assertFalse(StockLevels.isOut(i))
        assertTrue(StockLevels.isLow(i))
        assertEquals("قرب يخلص", StockLevels.label(i))
    }

    @Test
    fun belowMinimumIsLow() {
        val i = item("د", 3.0, 6.0)
        assertTrue(StockLevels.isLow(i))
    }

    @Test
    fun aboveMinimumIsOk() {
        val i = item("ه", 20.0, 6.0)
        assertFalse(StockLevels.isOut(i))
        assertFalse(StockLevels.isLow(i))
        assertEquals(StockLevel.OK, StockLevels.of(i))
        assertEquals("", StockLevels.label(i))
    }

    @Test
    fun cashierLowFlagCountsEvenAboveMinimum() {
        val i = item("و", 20.0, 6.0, low = true)
        assertTrue(StockLevels.isLow(i), "لو كاشيرك قال ناقص، يبقى ناقص")
    }

    @Test
    fun counterEqualsRowsWithSameLabel() {
        val items = listOf(
            item("1", 0.0, 0.0), item("2", 0.0, 6.0), item("3", 0.0, 6.0),
            item("4", 4.0, 12.0), item("5", 3.0, 8.0),
            item("6", 18.0, 10.0), item("7", 40.0, 15.0),
        )
        val out = StockLevels.outCount(items)
        val low = StockLevels.lowCount(items)
        assertEquals(3, out)
        assertEquals(2, low)
        // العدّاد = عدد الصفوف اللي هتتعرض بنفس الكلمة، مفيش اختلاف
        assertEquals(out, items.count { StockLevels.label(it) == "خلص" })
        assertEquals(low, items.count { StockLevels.label(it) == "قرب يخلص" })
    }

    @Test
    fun measuredItemWithFractionIsNotOut() {
        val i = CItem(id = "ك", name = "كيلو", barcode = "", qty = 0.4, perPack = 1, minQty = 1.0, lowStock = false, sellPrice = 50.0, packSellPrice = 50.0, unitWord = "كيلو", scale = 1000)
        assertFalse(StockLevels.isOut(i), "نص كيلو مش صفر")
        assertTrue(StockLevels.isLow(i))
    }
}
