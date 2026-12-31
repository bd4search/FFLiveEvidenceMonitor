package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureSamplingPolicyTest {
    @Test
    fun normalPlanAllowsBoundedCaptureEvenWhenVisionIsDisabled() {
        val plan = AdaptiveRuntimePlan(
            RuntimeTier.STANDARD, 720, 900L, 2, 1,
            allowOnDeviceVision = false,
            explanation = "Model is unavailable.",
            allowCaptureSampling = true
        )
        val decision = CaptureSamplingPolicy.decide(plan)
        assertTrue(decision.shouldPersistFrame)
        assertEquals(900L, decision.minimumFrameIntervalMs)
        assertEquals(3, decision.readerCapacity)
    }

    @Test
    fun severeThermalPlanPausesCapturePersistence() {
        val plan = AdaptiveRuntimePlan(
            RuntimeTier.CONSERVATIVE, 480, 1_500L, 1, 1,
            allowOnDeviceVision = false,
            explanation = "Severe thermal pressure.",
            allowCaptureSampling = false
        )
        assertFalse(CaptureSamplingPolicy.decide(plan).shouldPersistFrame)
    }

    @Test
    fun intervalAndQueueAreAlwaysBounded() {
        val plan = AdaptiveRuntimePlan(
            RuntimeTier.HIGH_CAPACITY, 960, 1L, 100, 2,
            allowOnDeviceVision = true,
            explanation = "test"
        )
        val decision = CaptureSamplingPolicy.decide(plan)
        assertEquals(500L, decision.minimumFrameIntervalMs)
        assertEquals(4, decision.readerCapacity)
    }
}
