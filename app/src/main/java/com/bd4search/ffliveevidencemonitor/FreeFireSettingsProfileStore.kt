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
                        .put("minimum", setting.minimum).put("maximum", setting.maximum)
                        .put("source_line", setting.sourceLine ?: JSONObject.NULL)
                        .put("ocr_confidence", setting.ocrConfidence ?: JSONObject.NULL))
                }
            }.toString())
            put("notes", profile.notes)
        }
        val db = database.writableDatabase
        db.beginTransaction()
        try {
            val result = db.insertWithOnConflict(
                "freefire_settings_profiles", null, values, SQLiteDatabase.CONFLICT_REPLACE
            )
            check(result != -1L) { "Unable to save settings profile" }
            db.insertOrThrow("freefire_profile_history", null, ContentValues().apply {
                put("history_id", java.util.UUID.randomUUID().toString())
                put("profile_id", profile.profileId)
                put("saved_at_utc_ms", System.currentTimeMillis())
                put("profile_json", profileToJson(profile).toString())
            })
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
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
                    item.getInt("minimum"), item.getInt("maximum"),
                    if (item.isNull("source_line")) null else item.optString("source_line"),
                    if (item.isNull("ocr_confidence")) null else item.optString("ocr_confidence"))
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
    fun delete(profileId: String): Boolean {
        val db = database.writableDatabase
        db.beginTransaction()
        val deleted = try {
            db.delete("freefire_profile_sessions", "profile_id = ?", arrayOf(profileId))
            db.delete("freefire_profile_history", "profile_id = ?", arrayOf(profileId))
            val count = db.delete("freefire_settings_profiles", "profile_id = ?", arrayOf(profileId))
            db.setTransactionSuccessful()
            count == 1
        } finally { db.endTransaction() }
        return deleted
    }

    @Synchronized
    fun history(profileId: String): List<String> {
        val snapshots = mutableListOf<String>()
        database.readableDatabase.query(
            "freefire_profile_history", arrayOf("profile_json"),
            "profile_id = ?", arrayOf(profileId), null, null, "saved_at_utc_ms DESC, history_id DESC"
        ).use { cursor -> while (cursor.moveToNext()) snapshots += cursor.getString(0) }
        return snapshots
    }

    @Synchronized
    fun linkToSession(profileId: String, sessionId: String) {
        val db = database.writableDatabase
        db.beginTransaction()
        try {
            val profileExists = db.rawQuery(
                "SELECT 1 FROM freefire_settings_profiles WHERE profile_id = ? LIMIT 1",
                arrayOf(profileId)
            ).use { it.moveToFirst() }
            require(profileExists) { "Settings profile not found" }
            val sessionExists = db.rawQuery(
                "SELECT 1 FROM evidence_sessions WHERE session_id = ? LIMIT 1",
                arrayOf(sessionId)
            ).use { it.moveToFirst() }
            require(sessionExists) { "Session not found" }
            val inserted = db.insertWithOnConflict(
                "freefire_profile_sessions", null, ContentValues().apply {
                    put("profile_id", profileId)
                    put("session_id", sessionId)
                    put("linked_at_utc_ms", System.currentTimeMillis())
                }, SQLiteDatabase.CONFLICT_REPLACE
            )
            check(inserted != -1L) { "Unable to link profile to session" }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun sessionsForProfile(profileId: String): List<String> {
        val ids = mutableListOf<String>()
        database.readableDatabase.query(
            "freefire_profile_sessions", arrayOf("session_id"),
            "profile_id = ?", arrayOf(profileId), null, null, "linked_at_utc_ms DESC"
        ).use { cursor -> while (cursor.moveToNext()) ids += cursor.getString(0) }
        return ids
    }

    private fun profileToJson(profile: FreeFireSettingsProfile) = JSONObject().apply {
        put("profile_id", profile.profileId)
        put("edition", profile.edition.name)
        put("game_version", profile.gameVersion ?: JSONObject.NULL)
        put("device_manufacturer", profile.deviceManufacturer)
        put("device_model", profile.deviceModel)
        put("android_api_level", profile.androidApiLevel)
        put("display_width_px", profile.displayWidthPx ?: JSONObject.NULL)
        put("display_height_px", profile.displayHeightPx ?: JSONObject.NULL)
        put("refresh_rate_hz", profile.refreshRateHz ?: JSONObject.NULL)
        put("capture_source", profile.captureSource.name)
        put("captured_at_utc_ms", profile.capturedAtUtcMs)
        put("settings", JSONArray().apply {
            profile.settings.forEach { item ->
                put(JSONObject().put("key", item.key).put("value", item.value)
                    .put("minimum", item.minimum).put("maximum", item.maximum)
                    .put("source_line", item.sourceLine ?: JSONObject.NULL)
                    .put("ocr_confidence", item.ocrConfidence ?: JSONObject.NULL))
            }
        })
        put("notes", profile.notes ?: JSONObject.NULL)
    }
}
