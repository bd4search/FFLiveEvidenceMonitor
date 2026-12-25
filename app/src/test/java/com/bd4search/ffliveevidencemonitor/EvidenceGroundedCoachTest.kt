package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.*
import org.junit.Test

class EvidenceGroundedCoachTest {
    @Test fun missingEvidenceAbstains() {
        val report = EvidenceGroundedCoach.analyze(
            CoachInput(CoachObservation.AIM_OVERSHOOTS_REPORTED, emptyList(), "Xiaomi", FreeFireEdition.FREE_FIRE, "1.0")
        )
        assertEquals("INSUFFICIENT_EVIDENCE", report.status)
        assertTrue(report.recommendations.isEmpty())
    }

    @Test fun userReportedAimIssueProducesCautiousReversibleGuidance() {
        val report = EvidenceGroundedCoach.analyze(
            CoachInput(
                CoachObservation.AIM_OVERSHOOTS_REPORTED,
                listOf(CoachEvidence("ev-1", CoachEvidenceKind.USER_NOTE, "User reports aim overshoots.")),
                "Xiaomi 22111317I", FreeFireEdition.FREE_FIRE, "unknown"
            )
        )
        assertEquals("GUIDANCE_AVAILABLE", report.status)
        assertEquals(listOf("ev-1"), report.usedEvidenceIds)
        assertEquals(CoachConfidence.LOW, report.recommendations.single().confidence)
        assertTrue(report.recommendations.single().reversibleAction.contains("one"))
        assertTrue(report.limitations.any { it.contains("hit-registration") })
    }

    @Test fun invalidOrUnsuccessfulFrameTimingIsNotUsed() {
        val report = EvidenceGroundedCoach.analyze(
            CoachInput(
                CoachObservation.PERFORMANCE_FEELS_UNSTABLE,
                listOf(
                    CoachEvidence("bad", CoachEvidenceKind.APP_FRAME_TIMING, "NaN", "frame.ms", Double.NaN, "ms", EvidenceStatus.OK),
                    CoachEvidence("failed", CoachEvidenceKind.APP_FRAME_TIMING, "Unavailable", "frame.ms", 40.0, "ms", EvidenceStatus.ERROR)
                ),
                "Xiaomi", FreeFireEdition.FREE_FIRE_MAX, "1.0"
            )
        )
        assertEquals("INSUFFICIENT_EVIDENCE", report.status)
        assertTrue(report.usedEvidenceIds.isEmpty())
    }

    @Test fun validAppFrameTimingIsExplicitlyScopedToCompanionApp() {
        val report = EvidenceGroundedCoach.analyze(
            CoachInput(
                CoachObservation.PERFORMANCE_FEELS_UNSTABLE,
                listOf(CoachEvidence("frame-1", CoachEvidenceKind.APP_FRAME_TIMING, "Average frame interval", "app.frame.average_ms", 18.0, "ms", EvidenceStatus.OK)),
                "Xiaomi", FreeFireEdition.FREE_FIRE, "1.0"
            )
        )
        assertEquals("GUIDANCE_AVAILABLE", report.status)
        assertTrue(report.recommendations.single().explanation.contains("companion app"))
    }

    @Test fun duplicateEvidenceIdsAreDeduplicated() {
        val evidence = listOf(
            CoachEvidence("same", CoachEvidenceKind.USER_NOTE, "Aim issue"),
            CoachEvidence("same", CoachEvidenceKind.USER_NOTE, "Duplicate")
        )
        val report = EvidenceGroundedCoach.analyze(
            CoachInput(CoachObservation.AIM_STAYS_LOW_REPORTED, evidence, "Xiaomi", FreeFireEdition.FREE_FIRE, "1.0")
        )
        assertEquals(listOf("same"), report.usedEvidenceIds)
    }
}
