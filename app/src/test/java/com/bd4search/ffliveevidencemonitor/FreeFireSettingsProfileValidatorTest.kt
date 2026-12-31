package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.*
import org.junit.Test

class FreeFireSettingsProfileValidatorTest {
    private fun profile(settings: List<NumericGameSetting> = listOf(NumericGameSetting("general", 90, 0, 200))) =
        FreeFireSettingsProfile(
            profileId = "profile-1", edition = FreeFireEdition.FREE_FIRE, gameVersion = "user-reported",
            deviceManufacturer = "Example", deviceModel = "Device", androidApiLevel = 34,
            displayWidthPx = 1080, displayHeightPx = 2400, refreshRateHz = 120f,
            captureSource = SettingsCaptureSource.MANUAL_ENTRY, capturedAtUtcMs = 1_767_000_000_000,
            settings = settings
        )

    @Test fun acceptsUserSuppliedScaleWithoutAssumingUniversalRange() {
        assertTrue(FreeFireSettingsProfileValidator.validate(profile()).isEmpty())
        assertTrue(FreeFireSettingsProfileValidator.validate(profile(listOf(NumericGameSetting("general", 35, 0, 100)))).isEmpty())
    }

    @Test fun acceptsOcrValueWhenUserConfirmsMatchingDeviceSpecificRange() {
        val reviewed = profile(listOf(NumericGameSetting(
            "general", value = 999, minimum = 0, maximum = 999,
            sourceLine = "General 999", ocrConfidence = CandidateConfidence.REVIEW_REQUIRED.name
        ))).copy(captureSource = SettingsCaptureSource.USER_SCREENSHOT_REVIEW)
        assertTrue(FreeFireSettingsProfileValidator.validate(reviewed).isEmpty())
    }

    @Test fun rejectsOutOfRangeValue() {
        val issues = FreeFireSettingsProfileValidator.validate(profile(listOf(NumericGameSetting("general", 201, 0, 200))))
        assertTrue(issues.any { it.code == ProfileValidationCode.VALUE_OUT_OF_RANGE })
    }

    @Test fun rejectsDuplicateSettingKeysIgnoringCase() {
        val issues = FreeFireSettingsProfileValidator.validate(profile(listOf(
            NumericGameSetting("General", 90, 0, 200), NumericGameSetting("general", 80, 0, 200)
        )))
        assertTrue(issues.any { it.code == ProfileValidationCode.DUPLICATE_SETTING })
    }

    @Test fun rejectsInvalidRangeAndRefreshRate() {
        val issues = FreeFireSettingsProfileValidator.validate(profile(listOf(NumericGameSetting("red_dot", 50, 100, 0))).copy(refreshRateHz = Float.NaN))
        assertTrue(issues.any { it.code == ProfileValidationCode.INVALID_SETTING_RANGE })
        assertTrue(issues.any { it.code == ProfileValidationCode.INVALID_REFRESH_RATE })
    }

    @Test fun rejectsIncompleteDisplayDimensions() {
        val issues = FreeFireSettingsProfileValidator.validate(profile().copy(displayHeightPx = null))
        assertTrue(issues.any { it.code == ProfileValidationCode.INVALID_DISPLAY })
    }
}
