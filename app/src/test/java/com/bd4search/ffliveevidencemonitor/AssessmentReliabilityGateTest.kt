package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.*
import org.junit.Test

class AssessmentReliabilityGateTest {
    private val known = setOf("frame-1", "frame-2")

    @Test fun acceptsOnlyEvidenceLinkedHighConfidenceFinding() {
        val result = AssessmentReliabilityGate.evaluate(
            VisualAssessment("Possible visual event", 0.92f, listOf("frame-1"), "model-0.1", "Visible in frame"),
            known, 0.8f
        )
        assertEquals(AssessmentState.FINDING, result.state)
        assertEquals(listOf("frame-1"), result.evidenceIds)
    }

    @Test fun abstainsWhenConfidenceIsLow() {
        val result = AssessmentReliabilityGate.evaluate(
            VisualAssessment("Possible event", 0.4f, listOf("frame-1"), "model-0.1", null),
            known, 0.8f
        )
        assertEquals(AssessmentState.ABSTAINED, result.state)
        assertNull(result.confidence)
    }

    @Test fun abstainsWhenEvidenceIsAbsent() {
        val result = AssessmentReliabilityGate.evaluate(
            VisualAssessment("Possible event", 0.9f, emptyList(), "model-0.1", null),
            known, 0.8f
        )
        assertEquals(AssessmentState.ABSTAINED, result.state)
    }

    @Test fun rejectsUnknownEvidenceReference() {
        val result = AssessmentReliabilityGate.evaluate(
            VisualAssessment("Possible event", 0.9f, listOf("not-real"), "model-0.1", null),
            known, 0.8f
        )
        assertEquals(AssessmentState.INVALID, result.state)
    }

    @Test fun rejectsNonFiniteConfidence() {
        val result = AssessmentReliabilityGate.evaluate(
            VisualAssessment("Possible event", Float.NaN, listOf("frame-1"), "model-0.1", null),
            known, 0.8f
        )
        assertEquals(AssessmentState.INVALID, result.state)
    }

    @Test fun rejectsMissingModelVersion() {
        val result = AssessmentReliabilityGate.evaluate(
            VisualAssessment("Possible event", 0.9f, listOf("frame-1"), null, null),
            known, 0.8f
        )
        assertEquals(AssessmentState.INVALID, result.state)
    }
}
