package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EvidenceReportBuilderTest {
    private val session = SessionSummary("session-r", 1_000L, 2_000L, "COMPLETED", 3)

    @Test
    fun reportCountsStatusesAndOrdersEvidenceWindow() {
        val records = listOf(
            EvidenceRecord("b", "session-r", 1_300L, 300L, EvidenceSource.SYSTEM_API,
                "device.thermal.status", "2", null, EvidenceStatus.UNAVAILABLE, "PowerManager"),
            EvidenceRecord("a", "session-r", 1_100L, 100L, EvidenceSource.APP_DIAGNOSTIC,
                "app.frame.average_ms", "16.5", "ms", EvidenceStatus.OK, "FrameTimingTracker"),
            EvidenceRecord("c", "session-r", 1_500L, 500L, EvidenceSource.SYSTEM_API,
                "device.memory.available", null, "bytes", EvidenceStatus.ERROR, "ActivityManager")
        )

        val report = EvidenceReportBuilder.build(session, records)

        assertEquals(3, report.totalRecords)
        assertEquals(1, report.okRecords)
        assertEquals(1, report.unavailableRecords)
        assertEquals(1, report.errorRecords)
        assertEquals(1_100L, report.firstRecordUtcMs)
        assertEquals(1_500L, report.lastRecordUtcMs)
        assertEquals(listOf("16.5 ms"), report.metrics["app.frame.average_ms"])
        assertTrue(report.evidenceDetails.first().contains("ID a"))
        assertTrue(report.evidenceDetails.first().contains("APP_DIAGNOSTIC"))
        assertFalse(report.metrics.containsKey("device.thermal.status"))
    }

    @Test
    fun markdownReportStatesCompanionAppLimitations() {
        val report = EvidenceReportBuilder.build(session, emptyList())
        val markdown = report.toMarkdown()

        assertTrue(markdown.contains("AI4FFbd Diagnostic Report"))
        assertTrue(markdown.contains("No metric records were available"))
        assertTrue(markdown.contains("does not prove game FPS"))
        assertTrue(markdown.contains("Missing or unavailable readings must not be treated as zero."))
        assertTrue(markdown.contains("Evidence provenance"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun reportRejectsRecordsFromAnotherSession() {
        EvidenceReportBuilder.build(session, listOf(
            EvidenceRecord("foreign", "other-session", 1L, 1L, EvidenceSource.USER_INPUT,
                "session.checkpoint", "user_marked", null, EvidenceStatus.OK, "Manual")
        ))
    }
}
