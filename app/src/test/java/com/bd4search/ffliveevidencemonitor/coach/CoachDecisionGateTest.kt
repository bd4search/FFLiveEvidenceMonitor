package com.bd4search.ffliveevidencemonitor.coach

import org.junit.Assert.assertEquals
import org.junit.Test

class CoachDecisionGateTest {
    private val finding = CoachFinding("Review", "A visible pattern was observed.", "Try one controlled practice change.")

    @Test fun acceptsFindingWithKnownEvidence() {
        val result = CoachDecisionGate.evaluate(0.9, 0.7, setOf("e1"), setOf("e1"), finding)
        assertEquals(CoachDecisionState.SUPPORTED, result.state)
    }

    @Test fun abstainsWithoutEvidence() {
        val result = CoachDecisionGate.evaluate(0.9, 0.7, emptySet(), emptySet(), finding)
        assertEquals(CoachDecisionState.ABSTAINED, result.state)
    }

    @Test fun rejectsUnknownEvidence() {
        val result = CoachDecisionGate.evaluate(0.9, 0.7, setOf("e2"), setOf("e1"), finding)
        assertEquals(CoachDecisionState.INVALID, result.state)
    }

    @Test fun abstainsBelowThreshold() {
        val result = CoachDecisionGate.evaluate(0.4, 0.7, setOf("e1"), setOf("e1"), finding)
        assertEquals(CoachDecisionState.ABSTAINED, result.state)
    }

    @Test fun rejectsNanConfidence() {
        val result = CoachDecisionGate.evaluate(Double.NaN, 0.7, setOf("e1"), setOf("e1"), finding)
        assertEquals(CoachDecisionState.INVALID, result.state)
    }

    @Test fun rejectsInvalidThreshold() {
        val result = CoachDecisionGate.evaluate(0.9, 1.5, setOf("e1"), setOf("e1"), finding)
        assertEquals(CoachDecisionState.INVALID, result.state)
    }
}
