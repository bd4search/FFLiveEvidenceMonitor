package com.bd4search.ffliveevidencemonitor

import org.json.JSONArray
import org.json.JSONObject

/**
 * Portable, versioned JSON format for user-controlled settings profiles.
 * Import validates every field before it can be persisted.
 */
object FreeFireSettingsProfileCodec {
    const val SCHEMA_VERSION = 1

    fun export(profile: FreeFireSettingsProfile): String {
        val issues = FreeFireSettingsProfileValidator.validate(profile)
        require(issues.isEmpty()) { issues.joinToString { "${it.field}: ${it.message}" } }
        return encode(profile).toString()
    }

    fun import(json: String, newProfileId: String? = null): FreeFireSettingsProfile {
        val root = JSONObject(json)
        require(root.optInt("schema_version", -1) == SCHEMA_VERSION) { "Unsupported profile export schema" }
        val item = root.getJSONObject("profile")
        val settingsJson = item.getJSONArray("settings")
        val settings = (0 until settingsJson.length()).map { index ->
            val setting = settingsJson.getJSONObject(index)
            NumericGameSetting(
                key = setting.getString("key"),
                value = setting.getInt("value"),
                minimum = setting.getInt("minimum"),
                maximum = setting.getInt("maximum"),
                sourceLine = setting.optNullableString("source_line"),
                ocrConfidence = setting.optNullableString("ocr_confidence")
            )
        }
        val profile = FreeFireSettingsProfile(
            profileId = newProfileId ?: item.getString("profile_id"),
            edition = FreeFireEdition.valueOf(item.getString("edition")),
            gameVersion = item.optNullableString("game_version"),
            deviceManufacturer = item.getString("device_manufacturer"),
            deviceModel = item.getString("device_model"),
            androidApiLevel = item.getInt("android_api_level"),
            displayWidthPx = item.optNullableInt("display_width_px"),
            displayHeightPx = item.optNullableInt("display_height_px"),
            refreshRateHz = item.optNullableDouble("refresh_rate_hz")?.toFloat(),
            captureSource = SettingsCaptureSource.valueOf(item.getString("capture_source")),
            capturedAtUtcMs = item.getLong("captured_at_utc_ms"),
            settings = settings,
            notes = item.optNullableString("notes")
        )
        val issues = FreeFireSettingsProfileValidator.validate(profile)
        require(issues.isEmpty()) { issues.joinToString { "${it.field}: ${it.message}" } }
        return profile
    }

    private fun encode(profile: FreeFireSettingsProfile) = JSONObject().apply {
        put("schema_version", SCHEMA_VERSION)
        put("profile", JSONObject().apply {
            put("profile_id", profile.profileId)
            put("edition", profile.edition.name)
            put("game_version", profile.gameVersion ?: JSONObject.NULL)
            put("device_manufacturer", profile.deviceManufacturer)
            put("device_model", profile.deviceModel)
            put("android_api_level", profile.androidApiLevel)
            put("display_width_px", profile.displayWidthPx ?: JSONObject.NULL)
            put("display_height_px", profile.displayHeightPx ?: JSONObject.NULL)
            put("refresh_rate_hz", profile.refreshRateHz?.toDouble() ?: JSONObject.NULL)
            put("capture_source", profile.captureSource.name)
            put("captured_at_utc_ms", profile.capturedAtUtcMs)
            put("settings", JSONArray().apply {
                profile.settings.forEach { value ->
                    put(JSONObject().put("key", value.key).put("value", value.value)
                        .put("minimum", value.minimum).put("maximum", value.maximum)
                        .put("source_line", value.sourceLine ?: JSONObject.NULL)
                        .put("ocr_confidence", value.ocrConfidence ?: JSONObject.NULL))
                }
            })
            put("notes", profile.notes ?: JSONObject.NULL)
        })
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else getString(key)

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (!has(key) || isNull(key)) null else getInt(key)

    private fun JSONObject.optNullableDouble(key: String): Double? =
        if (!has(key) || isNull(key)) null else getDouble(key)
}
