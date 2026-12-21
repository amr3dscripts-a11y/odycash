package com.odycash.app

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LockPolicyTest {
    private val now = 1_000_000L
    @Test fun noScreenLockNeverLocks() { assertFalse(LockPolicy.shouldLock(false, true, 1L, now)) }
    @Test fun firstOpenIsLocked() { assertTrue(LockPolicy.shouldLock(true, true, 0L, now)) }
    @Test fun shortBackgroundStaysOpen() { assertFalse(LockPolicy.shouldLock(true, false, now - 59_000, now)) }
    @Test fun overOneMinuteLocks() { assertTrue(LockPolicy.shouldLock(true, false, now - 61_000, now)) }
    @Test fun neverStoppedStaysOpen() { assertFalse(LockPolicy.shouldLock(true, false, 0L, now)) }
    @Test fun customDelay() {
        assertFalse(LockPolicy.shouldLock(true, false, now - 4 * 60_000, now, 5 * 60_000L))
        assertTrue(LockPolicy.shouldLock(true, false, now - 6 * 60_000, now, 5 * 60_000L))
        assertFalse(LockPolicy.shouldLock(true, false, now - 14 * 60_000, now, 15 * 60_000L))
    }
}
