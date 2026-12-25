package com.bd4search.ffliveevidencemonitor

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-only persistence for user-confirmed Free Fire settings profiles.
 * No network or game-process access is performed by this store.
 */
class FreeFireSettingsProfileStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext, "ff_evidence.db", null, 3
) {
    override fun onCreate(db: SQLiteDatabase) {
        createTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 3) createTable(db)
    }

    private fun createTable(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS freefire_settings_profiles (
                profile_id TEXT PRIMARY KEY NOT NULL,
                edition TEXT NOT NULL,
                game_version TEXT,
                device_manufacturer TEXT NOT NULL,
                device_model TEXT NOT NULL,
                android_api_level INTEGER NOT NULL,
                display_width_px INTEGER,
                display_height_px INTEGER,
                refresh_rate_hz REAL,
                capture_source TEXT NOT NULL,
                captured_at_utc_ms INTEGER NOT NULL,
                settings_json TEXT NOT NULL,
                notes TEXT
            )""".trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ff_profiles_captured ON freefire_settings_profiles(captured_at_utc_ms DESC)")
    }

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
        val result = writableDatabase.insertWithOnConflict(
            "freefire_settings_profiles", null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
        check(result != -1L) { "Unable to save settings profile" }
    }

    @Synchronized
    fun get(profileId: String): FreeFireSettingsProfile? =
        readableDatabase.query(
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
        readableDatabase.query(
            "freefire_settings_profiles", arrayOf("profile_id"), null, null,
            null, null, "captured_at_utc_ms DESC, profile_id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) ids += cursor.getString(0)
        }
        return ids.mapNotNull(::get)
    }

    @Synchronized
    fun delete(profileId: String): Boolean =
        writableDatabase.delete("freefire_settings_profiles", "profile_id = ?", arrayOf(profileId)) == 1
}
