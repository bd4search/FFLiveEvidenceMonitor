package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceCapabilityProfileTest {
    @Test
    fun legacyAndroidKeepsCoreModeButDisablesProjectionBelowApi21() {
        val profile = DeviceCapabilityProfile.from(19, 2L * DeviceCapabilityProfile.GIB, 512L * DeviceCapabilityProfile.MIB, 4, true)
        assertFalse(profile.supportsScreenCapture)
        assertFalse(profile.supportsThermalStatus)
        assertEquals(AnalysisMode.BASIC, profile.analysisMode)
    }

    @Test
    fun androidFiveSupportsConsentBasedScreenCapture() {
        val profile = DeviceCapabilityProfile.from(21, 2L * DeviceCapabilityProfile.GIB, DeviceCapabilityProfile.MIB, 4, false)
        assertTrue(profile.supportsScreenCapture)
        assertFalse(profile.supportsThermalStatus)
    }

    @Test
    fun lowMemoryDeviceSelectsBasicAnalysisMode() {
        val profile = DeviceCapabilityProfile.from(34, 2L * DeviceCapabilityProfile.GIB, 700L * DeviceCapabilityProfile.MIB, 8, true)
        assertEquals(AnalysisMode.BASIC, profile.analysisMode)
    }

    @Test
    fun midTierDeviceSelectsBalancedAnalysisMode() {
        val profile = DeviceCapabilityProfile.from(34, 4L * DeviceCapabilityProfile.GIB, 2L * DeviceCapabilityProfile.GIB, 6, false)
        assertEquals(AnalysisMode.BALANCED, profile.analysisMode)
    }

    @Test
    fun capableDeviceSelectsAdvancedProfileWithoutClaimingModelSupport() {
        val profile = DeviceCapabilityProfile.from(35, 8L * DeviceCapabilityProfile.GIB, 4L * DeviceCapabilityProfile.GIB, 8, false)
        assertEquals(AnalysisMode.ADVANCED, profile.analysisMode)
        assertTrue(profile.supportsThermalStatus)
        assertTrue(profile.supportsAppWindowCaptureChoice)
    }
}
