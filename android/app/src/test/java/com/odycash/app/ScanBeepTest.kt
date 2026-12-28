package com.odycash.app

import com.odycash.app.ui.scanBeepPcm
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * نغمة تأكيد المسح: الطول والظرف الصوتي. المشكلة الأصلية كانت إن الصوت بيتقصف،
 * فمهم إن النغمة تبقى كاملة (مش قصيرة) ومابدأش وتنتهي على صوت مفاجئ (طقطقة).
 */
class ScanBeepTest {
    @Test
    fun lengthMatchesTheRequestedDuration() {
        val pcm = scanBeepPcm(44100, 160)
        assertEquals(44100 * 160 / 1000, pcm.size)
    }

    @Test
    fun startsAndEndsQuietSoThereIsNoClick() {
        val pcm = scanBeepPcm(44100, 160)
        assertTrue(abs(pcm.first().toInt()) < 500, "أول عيّنة ${pcm.first()}")
        assertTrue(abs(pcm.last().toInt()) < 2000, "آخر عيّنة ${pcm.last()}")
    }

    @Test
    fun peaksInTheMiddleWithoutClipping() {
        val pcm = scanBeepPcm(44100, 160)
        val mid = pcm.copyOfRange(pcm.size / 3, pcm.size * 2 / 3)
        val peak = mid.maxOf { abs(it.toInt()) }
        assertTrue(peak > Short.MAX_VALUE / 3, "الذروة ضعيفة: $peak")
        assertTrue(peak < Short.MAX_VALUE, "في clipping: $peak")
    }

    @Test
    fun everySampleIsInsideThePcmRange() {
        val pcm = scanBeepPcm(44100, 160)
        assertTrue(pcm.all { it > Short.MIN_VALUE && it < Short.MAX_VALUE })
    }
}
