package com.odycash.app

import com.odycash.app.core.ShiftClose
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** قاعدة قفلة الوردية من ويندوز 572720e: فرق من غير سبب ٤ حروف = مرفوض. */
class ShiftCloseTest {

    @Test
    fun exactDrawerNeedsNoReason() {
        assertNull(ShiftClose.problem(1000.0, 1000.0, ""))
        assertNull(ShiftClose.problem(1000.004, 1000.0, null))
    }

    @Test
    fun shortfallWithoutReasonIsRejected() {
        val msg = ShiftClose.problem(993.0, 1000.0, "فرق")
        assertNotNull(msg)
        assertTrue(msg.contains("عجز"))
        assertTrue(msg.contains("7.00"))
    }

    @Test
    fun overageWithoutReasonIsRejected() {
        val msg = ShiftClose.problem(1007.0, 1000.0, "  ")
        assertNotNull(msg)
        assertTrue(msg.contains("زيادة"))
    }

    @Test
    fun fourCharacterReasonIsAccepted() {
        assertNull(ShiftClose.problem(1007.0, 1000.0, "فكة غلط"))
        assertNull(ShiftClose.problem(1007.0, 1000.0, "باقي عميل"))
    }

    @Test
    fun varianceRoundsToPiastres() {
        assertEquals(-7.0, ShiftClose.variance(993.0, 1000.0))
        assertEquals(0.01, ShiftClose.variance(1000.014, 1000.0))
    }
}
