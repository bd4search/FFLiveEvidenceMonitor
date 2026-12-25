package com.bd4search.ffliveevidencemonitor

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-only repository for user-confirmed Free Fire settings profiles.
 * Uses the app's single EvidenceDatabase so schema upgrades have one owner.
 * No network or game-process access is performed by this store.
 */
class FreeFireSettingsProfileStore(
    private val database: EvidenceDatabase
) {
    @Synchronized
    fun save(profile: FreeFireSettingsProfile) {
        val issues = FreeFireSettingsProfileValidator.validate(profile)
        require(issues.isEmpty()) { issues.joinToString { "${it.field}: ${it.message}" } }
        val values = ContentValues().apply {
            put("profile_id", profile.profileId)
            put("edition", profile.edition.name)
            put("game_version", profile.gameVersion)
            put("device_manufacturer", profile.deviceManufacturer)
            put("device_model", profile.deviceModel)
            put("android_api_level", profile.androidApiLevel)
            if (profile.displayWidthPx == null) putNull("display_width_px") else put("display_width_px", profile.displayWidthPx)
            if (profile.displayHeightPx == null) putNull("display_height_px") else put("display_height_px", profile.displayHeightPx)
            if (profile.refreshRateHz == null) putNull("refresh_rate_hz") else put("refresh_rate_hz", profile.refreshRateHz)
            put("capture_source", profile.captureSource.name)
            put("captured_at_utc_ms", profile.capturedAtUtcMs)
            put("settings_json", JSONArray().apply {
                profile.settings.forEach { setting ->
                    put(JSONObject().put("key", setting.key).put("value", setting.value)
                        .put("minimum", setting.minimum).put("maximum", setting.maximum))
                }
            }.toString())
            put("notes", profile.notes)
        }
        val result = database.writableDatabase.insertWithOnConflict(
            "freefire_settings_profiles", null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
        check(result != -1L) { "Unable to save settings profile" }
    }

    @Synchronized
    fun get(profileId: String): FreeFireSettingsProfile? =
        database.readableDatabase.query(
            "freefire_settings_profiles", null, "profile_id = ?", arrayOf(profileId),
            null, null, null, "1"
        ).use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            fun nullableInt(column: String): Int? {
                val index = cursor.getColumnIndexOrThrow(column)
                return if (cursor.isNull(index)) null else cursor.getInt(index)
            }
            fun nullableString(column: String): String? {
                val index = cursor.getColumnIndexOrThrow(column)
                return if (cursor.isNull(index)) null else cursor.getString(index)
            }
            val settings = JSONArray(cursor.getString(cursor.getColumnIndexOrThrow("settings_json")))
            val parsed = (0 until settings.length()).map { index ->
                val item = settings.getJSONObject(index)
                NumericGameSetting(item.getString("key"), item.getInt("value"),
                    item.getInt("minimum"), item.getInt("maximum"))
            }
            val refreshIndex = cursor.getColumnIndexOrThrow("refresh_rate_hz")
            FreeFireSettingsProfile(
                profileId = cursor.getString(cursor.getColumnIndexOrThrow("profile_id")),
                edition = FreeFireEdition.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("edition"))),
                gameVersion = nullableString("game_version"),
                deviceManufacturer = cursor.getString(cursor.getColumnIndexOrThrow("device_manufacturer")),
                deviceModel = cursor.getString(cursor.getColumnIndexOrThrow("device_model")),
                androidApiLevel = cursor.getInt(cursor.getColumnIndexOrThrow("android_api_level")),
                displayWidthPx = nullableInt("display_width_px"),
                displayHeightPx = nullableInt("display_height_px"),
                refreshRateHz = if (cursor.isNull(refreshIndex)) null else cursor.getFloat(refreshIndex),
                captureSource = SettingsCaptureSource.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("capture_source"))),
                capturedAtUtcMs = cursor.getLong(cursor.getColumnIndexOrThrow("captured_at_utc_ms")),
                settings = parsed,
                notes = nullableString("notes")
            )
        }

    @Synchronized
    fun all(): List<FreeFireSettingsProfile> {
        val ids = mutableListOf<String>()
        database.readableDatabase.query(
            "freefire_settings_profiles", arrayOf("profile_id"), null, null,
            null, null, "captured_at_utc_ms DESC, profile_id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) ids += cursor.getString(0)
        }
        return ids.mapNotNull(::get)
    }

    @Synchronized
    fun delete(profileId: String): Boolean =
        database.writableDatabase.delete("freefire_settings_profiles", "profile_id = ?", arrayOf(profileId)) == 1
}
