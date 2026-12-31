package com.bd4search.ffliveevidencemonitor
import org.junit.Assert.*
import org.junit.Test
class SessionClockTest {
    @Test fun startsAndStopsWithElapsedDuration() {
        val clock = SessionClock()
        assertTrue(clock.start(1_000L))
        assertEquals(2_500L, clock.elapsed(3_500L))
        assertEquals(4_000L, clock.stop(5_000L))
        assertFalse(clock.isRunning)
    }
    @Test fun rejectsSecondStartWhileRunning() {
        val clock = SessionClock()
        assertTrue(clock.start(100L))
        assertFalse(clock.start(200L))
        assertEquals(500L, clock.stop(600L))
    }
    @Test fun stopWithoutStartReturnsNull() { assertNull(SessionClock().stop(500L)) }
    @Test fun negativeClockDeltaIsClampedToZero() {
        val clock = SessionClock()
        assertTrue(clock.start(500L))
        assertEquals(0L, clock.stop(400L))
    }
}
