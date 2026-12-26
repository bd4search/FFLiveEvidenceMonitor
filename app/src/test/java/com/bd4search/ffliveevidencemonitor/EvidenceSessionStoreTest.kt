package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.*
import org.junit.Test

class EvidenceSessionStoreTest {
    @Test fun sessionCreatesStartAndStopEvidence() {
        val store = EvidenceSessionStore()
        assertNotNull(store.startSession(1_000L, 500L))
        assertTrue(store.activeSession)
        assertTrue(store.stopSession(4_000L, 3_500L))
        assertFalse(store.activeSession)
        assertEquals(listOf("session.started", "session.duration", "session.stopped"),
            store.records.map { it.metric })
        assertEquals("3000", store.records[1].value)
        assertTrue(store.records.all { it.sessionId == store.records.first().sessionId })
    }

    @Test fun duplicateStartAndStopWithoutSessionAreRejected() {
        val store = EvidenceSessionStore()
        assertFalse(store.activeSession)
        assertFalse(store.stopSession(2L, 2L))
        assertNotNull(store.startSession(3L, 3L))
        assertNull(store.startSession(4L, 4L))
        assertTrue(store.activeSession)
    }

    @Test fun checkpointAndSystemReadingAreSessionScoped() {
        val store = EvidenceSessionStore()
        assertFalse(store.addCheckpoint(1L, 1L))
        store.startSession(2L, 2L)
        assertTrue(store.addCheckpoint(3L, 3L))
        assertTrue(store.addSystemReading("device.battery.level", "53", "percent",
            EvidenceStatus.OK, "BatteryManager", 4L, 4L))
        assertEquals(EvidenceSource.USER_INPUT, store.records[1].source)
        assertEquals(EvidenceSource.SYSTEM_API, store.records[2].source)
    }

    @Test fun negativeElapsedDurationIsClampedToZero() {
        val store = EvidenceSessionStore()
        store.startSession(10L, 100L)
        store.stopSession(20L, 50L)
        assertEquals("0", store.records[1].value)
    }
}
