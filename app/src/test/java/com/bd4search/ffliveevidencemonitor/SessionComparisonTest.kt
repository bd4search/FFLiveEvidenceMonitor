package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.*
import org.junit.Test

class SessionComparisonTest {
    private fun record(id: String, metric: String, value: String?, unit: String? = "ms",
                       status: EvidenceStatus = EvidenceStatus.OK, time: Long = 1L) =
        EvidenceRecord(id, id, time, time, EvidenceSource.SYSTEM_API, metric, value, unit, status, "test")

    @Test fun comparesLatestNumericValuesWithSameUnits() {
        val result = SessionComparison.compare(
            listOf(record("a1", "metric.x", "10", time = 1), record("a2", "metric.x", "12", time = 2)),
            listOf(record("b1", "metric.x", "15", time = 3))
        ).single()
        assertEquals(12.0, result.earlierValue, 0.0)
        assertEquals(15.0, result.laterValue, 0.0)
        assertEquals(25.0, result.percentDelta!!, 0.0001)
    }

    @Test fun ignoresUnavailableNonnumericAndUnitMismatches() {
        val result = SessionComparison.compare(
            listOf(record("a", "x", "10"), record("b", "y", "unknown"),
                record("c", "z", "4", status = EvidenceStatus.UNAVAILABLE)),
            listOf(record("d", "x", "12", unit = "seconds"), record("e", "y", "5"), record("f", "z", "8"))
        )
        assertTrue(result.isEmpty())
    }

    @Test fun zeroBaselineHasNoPercentDelta() {
        val result = SessionComparison.compare(
            listOf(record("a", "x", "0")), listOf(record("b", "x", "2"))
        ).single()
        assertEquals(2.0, result.absoluteDelta, 0.0)
        assertNull(result.percentDelta)
    }

    @Test fun emptyOverlapReturnsNoComparison() {
        assertTrue(SessionComparison.compare(listOf(record("a", "x", "1")), listOf(record("b", "y", "2"))).isEmpty())
    }
}
