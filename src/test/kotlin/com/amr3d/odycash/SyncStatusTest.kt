package com.amr3d.odycash

import com.amr3d.odycash.google.syncStatusText
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertTrue

/** نص «آخر استلام» في الشريط العلوي وشاشة الموبايل: لازم يقول الوقت دايمًا، ويقول «مفيش جديد» لما صفر. */
class SyncStatusTest {
    private val cairo = ZoneId.of("Africa/Cairo")
    private val at = OffsetDateTime.parse("2026-12-27T14:05:00+02:00").toInstant().toEpochMilli()

    @Test fun saysNothingNewWithTheTime() {
        val t = syncStatusText(0, at, cairo)
        assertTrue("مفيش جديد" in t, t)
        assertTrue("14:05" in t, t)
    }

    @Test fun saysHowManyArrived() {
        val t = syncStatusText(3, at, cairo)
        assertTrue("3" in t, t)
        assertTrue("14:05" in t, t)
    }
}
