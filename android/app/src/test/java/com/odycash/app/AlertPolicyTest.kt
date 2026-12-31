package com.odycash.app

import com.odycash.app.data.AlertChecker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * الفقاعة الواحدة المجمّعة: قرار عمرو إن كل التنبيهات تطلع فقاعة واحدة،
 * وكلها بصوت، وتفتح على شاشة «محتاج مراجعة».
 */
class AlertPolicyTest {

    @Test
    fun everyKindBubblesAndRings() {
        for (k in AlertChecker.Kind.values()) {
            val p = AlertChecker.policyFor(k)
            assertTrue(p.bubble, "$k لازم فقاعة")
            assertTrue(p.sound, "$k لازم صوت")
        }
    }

    @Test
    fun oneChannelWithSoundVibrationAndBubbles() {
        val ch = AlertChecker.channelSpec()
        assertEquals("casherk_alerts_v2", ch.id)
        assertEquals(4, ch.importance)   // IMPORTANCE_HIGH
        assertTrue(ch.sound)
        assertTrue(ch.vibrate)
        assertTrue(ch.bubbles)
    }

    @Test
    fun reviewCountsEverythingWaiting() {
        val b = AlertChecker.Baseline(
            submittedIds = setOf("c1", "c2"),
            lowIds = setOf("p1", "p2", "p3"),
            lowNames = mapOf("p1" to "شاي", "p2" to "سكر", "p3" to "لبن"),
            poStates = mapOf("po1" to "sent", "po2" to "received", "po3" to "draft"),
            poNumbers = mapOf("po1" to "12"),
        )
        val r = AlertChecker.reviewOf(b)
        assertEquals(3, r.lowCount)
        assertEquals(2, r.stocktakeCount)
        assertEquals(2, r.poOpenCount)   // المستلم مش محتاج مراجعة
        assertEquals(7, r.total)
    }

    @Test
    fun titleAndBodyReadLikeArabicNotNumbers() {
        val one = AlertChecker.Review(lowCount = 0, stocktakeCount = 1, poOpenCount = 0, lowNames = emptyList())
        assertEquals("فيه حاجة واحدة محتاجة مراجعتك", AlertChecker.reviewTitle(one))
        assertEquals("ورقة جرد مستنية", AlertChecker.reviewBody(one))

        val many = AlertChecker.Review(lowCount = 5, stocktakeCount = 1, poOpenCount = 2, lowNames = listOf("شاي", "سكر", "لبن", "عيش"))
        assertEquals("فيه 8 حاجات محتاجة مراجعتك", AlertChecker.reviewTitle(many))
        assertEquals("5 صنف ناقص (شاي، سكر، لبن وغيرهم) · ورقة جرد مستنية · 2 طلبات توريد مفتوحة", AlertChecker.reviewBody(many))
    }

    @Test
    fun emptyReviewHasNoBubble() {
        val r = AlertChecker.reviewOf(AlertChecker.Baseline(emptySet(), emptySet(), emptyMap(), emptyMap(), emptyMap()))
        assertTrue(r.empty)
        assertEquals(0, r.total)
    }

    @Test
    fun allAlertsShareTheOneNotificationId() {
        val old = AlertChecker.Baseline(emptySet(), emptySet(), emptyMap(), emptyMap(), emptyMap())
        val new = AlertChecker.Baseline(
            submittedIds = setOf("c1"),
            lowIds = setOf("p1"),
            lowNames = mapOf("p1" to "شاي"),
            poStates = mapOf("po1" to "sent"),
            poNumbers = mapOf("po1" to "12"),
        )
        val alerts = AlertChecker.diffPure(old, new)
        assertEquals(3, alerts.size)
        assertEquals(setOf(AlertChecker.REVIEW_ID), alerts.map { it.notifId }.toSet())
    }
}
