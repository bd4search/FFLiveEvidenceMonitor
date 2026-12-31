package com.bd4search.ffliveevidencemonitor

/**
 * User-confirmed Free Fire settings snapshot.
 * Ranges come from the user's game UI; no universal sensitivity scale is assumed.
 * This model validates captured data only. It does not recommend or change settings.
 */
enum class FreeFireEdition { FREE_FIRE, FREE_FIRE_MAX, UNKNOWN }
enum class SettingsCaptureSource { MANUAL_ENTRY, USER_SCREENSHOT_REVIEW, IMPORTED }

data class NumericGameSetting(
    val key: String,
    val value: Int,
    val minimum: Int,
    val maximum: Int,
    val sourceLine: String? = null,
    val ocrConfidence: String? = null
)

data class FreeFireSettingsProfile(
    val profileId: String,
    val edition: FreeFireEdition,
    val gameVersion: String?,
    val deviceManufacturer: String,
    val deviceModel: String,
    val androidApiLevel: Int,
    val displayWidthPx: Int?,
    val displayHeightPx: Int?,
    val refreshRateHz: Float?,
    val captureSource: SettingsCaptureSource,
    val capturedAtUtcMs: Long,
    val settings: List<NumericGameSetting>,
    val notes: String? = null
)

enum class ProfileValidationCode {
    EMPTY_PROFILE_ID, UNKNOWN_DEVICE, INVALID_ANDROID_API, INVALID_DISPLAY,
    INVALID_REFRESH_RATE, INVALID_TIMESTAMP, EMPTY_SETTINGS, DUPLICATE_SETTING,
    INVALID_SETTING_KEY, INVALID_SETTING_RANGE, VALUE_OUT_OF_RANGE
}

data class ProfileValidationIssue(
    val code: ProfileValidationCode,
    val field: String,
    val message: String
)

object FreeFireSettingsProfileValidator {
    fun validate(profile: FreeFireSettingsProfile): List<ProfileValidationIssue> {
        val issues = mutableListOf<ProfileValidationIssue>()
        fun issue(code: ProfileValidationCode, field: String, message: String) {
            issues += ProfileValidationIssue(code, field, message)
        }
        if (profile.profileId.isBlank()) issue(ProfileValidationCode.EMPTY_PROFILE_ID, "profileId", "Profile ID is required")
        if (profile.deviceManufacturer.isBlank() || profile.deviceModel.isBlank()) {
            issue(ProfileValidationCode.UNKNOWN_DEVICE, "device", "Device manufacturer and model are required")
        }
        if (profile.androidApiLevel < 21) issue(ProfileValidationCode.INVALID_ANDROID_API, "androidApiLevel", "Android API level must be at least 21")
        if ((profile.displayWidthPx == null) != (profile.displayHeightPx == null) ||
            (profile.displayWidthPx != null && profile.displayWidthPx <= 0) ||
            (profile.displayHeightPx != null && profile.displayHeightPx <= 0)) {
            issue(ProfileValidationCode.INVALID_DISPLAY, "display", "Display dimensions must both be absent or both be positive")
        }
        if (profile.refreshRateHz != null && (!profile.refreshRateHz.isFinite() || profile.refreshRateHz <= 0f)) {
            issue(ProfileValidationCode.INVALID_REFRESH_RATE, "refreshRateHz", "Refresh rate must be finite and positive")
        }
        if (profile.capturedAtUtcMs <= 0L) issue(ProfileValidationCode.INVALID_TIMESTAMP, "capturedAtUtcMs", "Capture timestamp must be positive")
        if (profile.settings.isEmpty()) issue(ProfileValidationCode.EMPTY_SETTINGS, "settings", "At least one setting is required")
        val duplicateKeys = profile.settings.groupBy { it.key.trim().lowercase() }
            .filter { it.key.isNotEmpty() && it.value.size > 1 }.keys
        if (duplicateKeys.isNotEmpty()) issue(ProfileValidationCode.DUPLICATE_SETTING, "settings", "Setting keys must be unique")
        profile.settings.forEachIndexed { index, setting ->
            val field = "settings[$index]"
            if (setting.key.isBlank()) issue(ProfileValidationCode.INVALID_SETTING_KEY, "$field.key", "Setting key is required")
            if (setting.minimum > setting.maximum) {
                issue(ProfileValidationCode.INVALID_SETTING_RANGE, field, "Minimum must not exceed maximum")
            } else if (setting.value !in setting.minimum..setting.maximum) {
                issue(ProfileValidationCode.VALUE_OUT_OF_RANGE, "$field.value", "Value must be within the supplied game UI range")
            }
        }
        return issues
    }
    fun isValid(profile: FreeFireSettingsProfile): Boolean = validate(profile).isEmpty()
}
