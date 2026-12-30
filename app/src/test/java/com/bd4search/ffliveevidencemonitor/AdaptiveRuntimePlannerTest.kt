package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveRuntimePlannerTest {
    @Test
    fun lowRamDeviceAlwaysUsesConservativeLimits() {
        val plan = AdaptiveRuntimePlanner.plan(
            AdaptiveRuntimeSignals(availableRamBytes = 2L * 1024 * 1024 * 1024, isLowRamDevice = true)
        )
        assertEquals(RuntimeTier.CONSERVATIVE, plan.tier)
        assertEquals(480, plan.maxFrameDimensionPx)
        assertEquals(1, plan.maxQueuedFrames)
    }

    @Test
    fun lowAvailableMemorySelectsConservativeTier() {
        val plan = AdaptiveRuntimePlanner.plan(
            AdaptiveRuntimeSignals(availableRamBytes = 200L * 1024 * 1024, isLowRamDevice = false)
        )
        assertEquals(RuntimeTier.CONSERVATIVE, plan.tier)
    }

    @Test
    fun adequateResourcesSelectHighCapacityTierWithBoundedConcurrency() {
        val plan = AdaptiveRuntimePlanner.plan(
            AdaptiveRuntimeSignals(availableRamBytes = 2L * 1024 * 1024 * 1024, isLowRamDevice = false)
        )
        assertEquals(RuntimeTier.HIGH_CAPACITY, plan.tier)
        assertEquals(2, plan.maxConcurrentAnalysisTasks)
        assertTrue(plan.maxFrameDimensionPx <= 960)
    }

    @Test
    fun moderateThermalOrLowBatteryDowngradesToStandard() {
        val thermal = AdaptiveRuntimePlanner.plan(
            AdaptiveRuntimeSignals(2L * 1024 * 1024 * 1024, false, ThermalLevel.MODERATE)
        )
        val battery = AdaptiveRuntimePlanner.plan(
            AdaptiveRuntimeSignals(2L * 1024 * 1024 * 1024, false, batteryPercent = 10)
        )
        assertEquals(RuntimeTier.STANDARD, thermal.tier)
        assertEquals(RuntimeTier.STANDARD, battery.tier)
    }

    @Test
    fun severeThermalPressureDisablesVisionAnalysis() {
        val plan = AdaptiveRuntimePlanner.plan(
            AdaptiveRuntimeSignals(2L * 1024 * 1024 * 1024, false, ThermalLevel.SEVERE)
        )
        assertEquals(RuntimeTier.CONSERVATIVE, plan.tier)
        assertFalse(plan.allowOnDeviceVision)
        assertFalse(plan.allowCaptureSampling)
    }

    @Test
    fun lowStorageSelectsStandardTier() {
        val plan = AdaptiveRuntimePlanner.plan(
            AdaptiveRuntimeSignals(
                availableRamBytes = 2L * 1024 * 1024 * 1024,
                isLowRamDevice = false,
                availableStorageBytes = 128L * 1024 * 1024
            )
        )
        assertEquals(RuntimeTier.STANDARD, plan.tier)
    }
}
