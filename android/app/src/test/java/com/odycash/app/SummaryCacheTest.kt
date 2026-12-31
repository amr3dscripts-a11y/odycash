package com.odycash.app

import com.odycash.app.data.SummaryCache
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * الكاش المحفوظ على الجهاز: الفتح الفوري بيعتمد عليه، فلو فكّ الترميز غلط
 * الواجهة تفتح فاضية. الاختبار بيغطي اللف والدوران والحالات البايظة.
 */
class SummaryCacheTest {

    private fun snap() = SummaryCache.Snapshot(
        savedAt = 1_700_000_000_000L,
        summary = SummaryCache.Entry("sum-1", "2026-12-31T01:02:03Z", """{"shop":"محل عمرو"}"""),
        po = listOf(SummaryCache.Entry("po-1", "mt1", "PO 1")),
        counts = listOf(SummaryCache.Entry("c-1", "mt2", "COUNT 1"), SummaryCache.Entry("c-2", "mt3", "COUNT 2")),
        items = listOf(SummaryCache.Entry("ni-1", "mt4", "ITEM 1")),
        suppliers = listOf(SummaryCache.Entry("ns-1", "mt5", "SUP 1")),
    )

    @Test
    fun roundTripKeepsEverything() {
        val back = SummaryCache.decode(SummaryCache.encode(snap()))!!
        assertEquals(1_700_000_000_000L, back.savedAt)
        assertEquals("sum-1", back.summary?.id)
        assertEquals("2026-12-31T01:02:03Z", back.summary?.modifiedTime)
        assertEquals("""{"shop":"محل عمرو"}""", back.summary?.text)
        assertEquals(listOf("po-1"), back.po.map { it.id })
        assertEquals(listOf("c-1", "c-2"), back.counts.map { it.id })
        assertEquals("COUNT 2", back.counts[1].text)
        assertEquals(listOf("ni-1"), back.items.map { it.id })
        assertEquals(listOf("ns-1"), back.suppliers.map { it.id })
        assertEquals(6, back.all.size)
    }

    @Test
    fun summaryCanBeMissing() {
        val s = snap().copy(summary = null, po = emptyList(), counts = emptyList(), items = emptyList(), suppliers = emptyList())
        val back = SummaryCache.decode(SummaryCache.encode(s))!!
        assertNull(back.summary)
        assertTrue(back.all.isEmpty())
    }

    @Test
    fun garbageOrOtherVersionIsIgnored() {
        assertNull(SummaryCache.decode("مش جيسون"))
        assertNull(SummaryCache.decode("""{"v":999,"savedAt":1}"""))
        assertNull(SummaryCache.decode("{}"))
    }

    @Test
    fun entriesWithoutTextAreDropped() {
        val text = """{"v":1,"savedAt":5,"po":[{"id":"a","mt":"m","text":""},{"id":"b","mt":"m","text":"x"}]}"""
        val back = SummaryCache.decode(text)!!
        assertEquals(listOf("b"), back.po.map { it.id })
    }
}
