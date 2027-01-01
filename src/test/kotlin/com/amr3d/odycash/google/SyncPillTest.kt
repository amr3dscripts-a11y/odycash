package com.amr3d.odycash.google

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * شريط المزامنة: أهم شرط إن **الفشل يبان**.
 * قبل كده كان بيعرض «آخر استلام» بس، فنسخة مفاتيح جوجل فيها فاضية كانت بتفشل كل ٦٠ ثانية
 * والشريط يقول «آخر استلام ٤:١٣ص» — وده اللي ضيّع التشخيص على عمرو.
 */
class SyncPillTest {

    @Test
    fun unconfiguredBuildSaysSoLoudly() {
        assertEquals(
            "النسخة دي مش متظبطة بمفاتيح جوجل",
            syncPillText(configured = false, linked = true, busy = false, lastError = "", lastSyncLabel = "آخر استلام 16:30"),
        )
    }

    @Test
    fun notLinkedSaysSo() {
        assertEquals(
            "الموبايل مش مربوط",
            syncPillText(configured = true, linked = false, busy = false, lastError = "", lastSyncLabel = "لسه محصلش استلام"),
        )
    }

    @Test
    fun failureBeatsLastSuccess() {
        val t = syncPillText(
            configured = true, linked = true, busy = false,
            lastError = "client_secret is missing", lastSyncLabel = "آخر استلام 04:13",
        )
        assertTrue(t.startsWith("آخر محاولة فشلت"))
        assertTrue(t.contains("client_secret is missing"))
    }

    @Test
    fun longErrorIsTrimmed() {
        val t = syncPillText(configured = true, linked = true, busy = false, lastError = "x".repeat(200), lastSyncLabel = "")
        assertEquals(60, t.removePrefix("آخر محاولة فشلت: ").length)
    }

    @Test
    fun healthyShowsLastSuccess() {
        assertEquals(
            "مفيش جديد · آخر استلام 04:13",
            syncPillText(configured = true, linked = true, busy = false, lastError = "", lastSyncLabel = "مفيش جديد · آخر استلام 04:13"),
        )
    }
}
