package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeFireSettingsProfileComparatorTest {
    private fun profile(
        id: String,
        edition: FreeFireEdition = FreeFireEdition.FREE_FIRE_MAX,
        device: String = "Device A",
        settings: List<NumericGameSetting>
    ) = FreeFireSettingsProfile(
        profileId = id, edition = edition, gameVersion = "1.2.3",
        deviceManufacturer = "Maker", deviceModel = device, androidApiLevel = 34,
        displayWidthPx = 1080, displayHeightPx = 2400, refreshRateHz = 120f,
        captureSource = SettingsCaptureSource.MANUAL_ENTRY, capturedAtUtcMs = 1_767_000_000_000,
        settings = settings
    )

    @Test fun comparesSameSettingAndReportsOnlyInOneProfile() {
        val result = FreeFireSettingsProfileComparator.compare(
            profile("a", settings = listOf(NumericGameSetting("General", 90, 0, 200), NumericGameSetting("Red Dot", 80, 0, 200))),
            profile("b", settings = listOf(NumericGameSetting("general", 90, 0, 200), NumericGameSetting("Scope", 70, 0, 200)))
        )
        assertEquals(3, result.differences.size)
        assertEquals(ProfileComparisonStatus.SAME, result.differences.first { it.key.equals("general", true) }.status)
        assertEquals(ProfileComparisonStatus.ONLY_IN_FIRST, result.differences.first { it.key == "Red Dot" }.status)
        assertEquals(ProfileComparisonStatus.ONLY_IN_SECOND, result.differences.first { it.key == "Scope" }.status)
    }

    @Test fun differentValuesAndRangesAreDescriptiveAndContextMismatchIsFlagged() {
        val result = FreeFireSettingsProfileComparator.compare(
            profile("a", settings = listOf(NumericGameSetting("General", 90, 0, 200))),
            profile("b", edition = FreeFireEdition.FREE_FIRE, device = "Device B",
                settings = listOf(NumericGameSetting("General", 100, 1, 150)))
        )
        assertFalse(result.compatibleContext)
        assertTrue(result.contextNotes.any { it.contains("editions") })
        assertTrue(result.contextNotes.any { it.contains("device") })
        assertEquals(ProfileComparisonStatus.DIFFERENT, result.differences.single().status)
        assertEquals(90, result.differences.single().firstValue)
        assertEquals(100, result.differences.single().secondValue)
    }
}
