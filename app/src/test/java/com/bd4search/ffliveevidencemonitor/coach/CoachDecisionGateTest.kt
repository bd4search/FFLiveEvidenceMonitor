package com.bd4search.ffliveevidencemonitor.coach

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CoachDecisionGateTest {
    private fun finding(
        evidenceIds: List<String> = listOf("frame-1"),
        confidence: Float? = 0.9f
    ) = CoachFinding(
        findingId = "finding-1",
        hypothesis = "Possible over-drag pattern",
        explanation = "Repeated visible crosshair positions were above the reviewed target region.",
        limitation = "Screen frames do not reveal raw touch movement or server hit registration.",
        evidenceIds = evidenceIds,
        confidence = confidence,
        suggestedExperiment = "In a later practice session, test one small user-selected sensitivity change."
    )

    @Test fun acceptsKnownEvidenceAboveThreshold() {
        val result = CoachDecisionGate.evaluate(finding(), setOf("frame-1"), 0.7f)
        assertEquals(CoachDecisionState.FINDING, result.state)
        assertNotNull(result.finding)
    }

    @Test fun abstainsWithoutEvidence() {
        val result = CoachDecisionGate.evaluate(finding(evidenceIds = emptyList()), emptySet(), 0.7f)
        assertEquals(CoachDecisionState.ABSTAINED, result.state)
    }

    @Test fun rejectsUnknownEvidence() {
        val result = CoachDecisionGate.evaluate(finding(), setOf("different-frame"), 0.7f)
        assertEquals(CoachDecisionState.INVALID, result.state)
    }

    @Test fun abstainsBelowConfidenceThreshold() {
        val result = CoachDecisionGate.evaluate(finding(confidence = 0.4f), setOf("frame-1"), 0.7f)
        assertEquals(CoachDecisionState.ABSTAINED, result.state)
    }

    @Test fun rejectsNaNConfidence() {
        val result = CoachDecisionGate.evaluate(finding(confidence = Float.NaN), setOf("frame-1"), 0.7f)
        assertEquals(CoachDecisionState.INVALID, result.state)
    }

    @Test fun rejectsInvalidThreshold() {
        val result = CoachDecisionGate.evaluate(finding(), setOf("frame-1"), Float.NaN)
        assertEquals(CoachDecisionState.INVALID, result.state)
    }
}
