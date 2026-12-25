package com.bd4search.ffliveevidencemonitor

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SessionSummary(
    val sessionId: String,
    val startedAtUtcMs: Long,
    val endedAtUtcMs: Long?,
    val state: String,
    val recordCount: Int
)

data class EvidenceSession(
    val sessionId: String,
    val startedAtUtcMs: Long,
    val startedElapsedRealtimeMs: Long,
    val endedAtUtcMs: Long?,
    val endedElapsedRealtimeMs: Long?,
    val state: String,
    val deviceProfileJson: String?
)

class EvidenceDatabase(context: Context) : SQLiteOpenHelper(
    context, "ff_evidence.db", null, 4
) {
    private val appContext: Context = context.applicationContext

    override fun onCreate(db: SQLiteDatabase) {
        createEvidenceTable(db)
        createSessionsTable(db)
        createFreeFireProfilesTable(db)
        createProfileHistoryTables(db)
    }

    private fun createEvidenceTable(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE evidence_records (
                evidence_id TEXT PRIMARY KEY NOT NULL,
                session_id TEXT NOT NULL,
                timestamp_utc_ms INTEGER NOT NULL,
                elapsed_realtime_ms INTEGER NOT NULL,
                source TEXT NOT NULL,
                metric TEXT NOT NULL,
                value TEXT,
                unit TEXT,
                status TEXT NOT NULL,
                method TEXT NOT NULL
            )""".trimIndent()
        )
        db.execSQL("CREATE INDEX idx_evidence_session_time ON evidence_records(session_id, timestamp_utc_ms)")
    }

    private fun createSessionsTable(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE evidence_sessions (
                session_id TEXT PRIMARY KEY NOT NULL,
                started_at_utc_ms INTEGER NOT NULL,
                started_elapsed_realtime_ms INTEGER NOT NULL,
                ended_at_utc_ms INTEGER,
                ended_elapsed_realtime_ms INTEGER,
                state TEXT NOT NULL CHECK(state IN ('ACTIVE','COMPLETED','INCOMPLETE')),
                device_profile_json TEXT
            )""".trimIndent()
        )
        db.execSQL("CREATE INDEX idx_sessions_state ON evidence_sessions(state)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createSessionsTable(db)
            // Preserve existing evidence. Reconstruct only metadata supported by
            // the existing records; old sessions without a stop marker are incomplete.
            db.execSQL(
                """INSERT INTO evidence_sessions (
                    session_id, started_at_utc_ms, started_elapsed_realtime_ms,
                    ended_at_utc_ms, ended_elapsed_realtime_ms, state, device_profile_json
                )
                SELECT e.session_id,
                    MIN(e.timestamp_utc_ms),
                    MIN(e.elapsed_realtime_ms),
                    CASE WHEN SUM(CASE WHEN e.metric = 'session.stopped' THEN 1 ELSE 0 END) > 0
                         THEN MAX(CASE WHEN e.metric = 'session.stopped' THEN e.timestamp_utc_ms END) ELSE NULL END,
                    CASE WHEN SUM(CASE WHEN e.metric = 'session.stopped' THEN 1 ELSE 0 END) > 0
                         THEN MAX(CASE WHEN e.metric = 'session.stopped' THEN e.elapsed_realtime_ms END) ELSE NULL END,
                    CASE WHEN SUM(CASE WHEN e.metric = 'session.stopped' THEN 1 ELSE 0 END) > 0
                         THEN 'COMPLETED' ELSE 'INCOMPLETE' END,
                    NULL
                FROM evidence_records e
                GROUP BY e.session_id""".trimIndent()
            )
        }
        if (oldVersion < 3) createFreeFireProfilesTable(db)
        if (oldVersion < 4) createProfileHistoryTables(db)
    }

    private fun createProfileHistoryTables(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS freefire_profile_history (
            history_id TEXT PRIMARY KEY NOT NULL,
            profile_id TEXT NOT NULL,
            saved_at_utc_ms INTEGER NOT NULL,
            profile_json TEXT NOT NULL
        )""".trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ff_profile_history ON freefire_profile_history(profile_id, saved_at_utc_ms DESC)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS freefire_profile_sessions (
            profile_id TEXT NOT NULL,
            session_id TEXT NOT NULL,
            linked_at_utc_ms INTEGER NOT NULL,
            PRIMARY KEY(profile_id, session_id)
        )""".trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ff_profile_sessions_session ON freefire_profile_sessions(session_id)")
    }

    private fun createFreeFireProfilesTable(db: SQLiteDatabase) {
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
    fun createSession(sessionId: String, wallTimeMs: Long, elapsedRealtimeMs: Long, profile: DeviceProfile?) {
        val profileJson = profile?.let {
            JSONObject().apply {
                put("manufacturer", it.manufacturer)
                put("model", it.model)
                put("android_release", it.androidRelease)
                put("api_level", it.apiLevel)
                put("display_width_px", it.displayWidthPx)
                put("display_height_px", it.displayHeightPx)
                put("density_dpi", it.densityDpi)
                put("refresh_rate_hz", it.refreshRateHz ?: JSONObject.NULL)
            }.toString()
        }
        val values = ContentValues().apply {
            put("session_id", sessionId)
            put("started_at_utc_ms", wallTimeMs)
            put("started_elapsed_realtime_ms", elapsedRealtimeMs)
            put("state", "ACTIVE")
            if (profileJson == null) putNull("device_profile_json") else put("device_profile_json", profileJson)
        }
        writableDatabase.insertOrThrow("evidence_sessions", null, values)
    }

    @Synchronized
    fun completeSession(sessionId: String, wallTimeMs: Long, elapsedRealtimeMs: Long) {
        val values = ContentValues().apply {
            put("ended_at_utc_ms", wallTimeMs)
            put("ended_elapsed_realtime_ms", elapsedRealtimeMs)
            put("state", "COMPLETED")
        }
        val changed = writableDatabase.update(
            "evidence_sessions", values, "session_id = ? AND state = 'ACTIVE'", arrayOf(sessionId)
        )
        check(changed == 1) { "Active session metadata not found: $sessionId" }
    }

    @Synchronized
    fun recoverActiveSessions(wallTimeMs: Long): Int {
        val values = ContentValues().apply {
            put("ended_at_utc_ms", wallTimeMs)
            putNull("ended_elapsed_realtime_ms")
            put("state", "INCOMPLETE")
        }
        return writableDatabase.update(
            "evidence_sessions", values, "state = 'ACTIVE'", null
        )
    }

    @Synchronized
    fun sessions(): List<EvidenceSession> {
        val result = mutableListOf<EvidenceSession>()
        readableDatabase.query(
            "evidence_sessions", null, null, null, null, null, "started_at_utc_ms ASC, session_id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                fun nullableLong(column: String): Long? {
                    val index = cursor.getColumnIndexOrThrow(column)
                    return if (cursor.isNull(index)) null else cursor.getLong(index)
                }
                val profileIndex = cursor.getColumnIndexOrThrow("device_profile_json")
                result += EvidenceSession(
                    sessionId = cursor.getString(cursor.getColumnIndexOrThrow("session_id")),
                    startedAtUtcMs = cursor.getLong(cursor.getColumnIndexOrThrow("started_at_utc_ms")),
                    startedElapsedRealtimeMs = cursor.getLong(cursor.getColumnIndexOrThrow("started_elapsed_realtime_ms")),
                    endedAtUtcMs = nullableLong("ended_at_utc_ms"),
                    endedElapsedRealtimeMs = nullableLong("ended_elapsed_realtime_ms"),
                    state = cursor.getString(cursor.getColumnIndexOrThrow("state")),
                    deviceProfileJson = if (cursor.isNull(profileIndex)) null else cursor.getString(profileIndex)
                )
            }
        }
        return result
    }

    @Synchronized
    fun insert(record: EvidenceRecord) {
        val values = ContentValues().apply {
            put("evidence_id", record.evidenceId)
            put("session_id", record.sessionId)
            put("timestamp_utc_ms", record.timestampUtcMs)
            put("elapsed_realtime_ms", record.elapsedRealtimeMs)
            put("source", record.source.name)
            put("metric", record.metric)
            if (record.value == null) putNull("value") else put("value", record.value)
            if (record.unit == null) putNull("unit") else put("unit", record.unit)
            put("status", record.status.name)
            put("method", record.method)
        }
        writableDatabase.insertOrThrow("evidence_records", null, values)
    }

    @Synchronized
    fun sessionSummaries(): List<SessionSummary> {
        val result = mutableListOf<SessionSummary>()
        readableDatabase.rawQuery(
            """SELECT s.session_id, s.started_at_utc_ms, s.ended_at_utc_ms, s.state,
                COUNT(e.evidence_id) AS record_count
                FROM evidence_sessions s
                LEFT JOIN evidence_records e ON e.session_id = s.session_id
                GROUP BY s.session_id
                ORDER BY s.started_at_utc_ms DESC, s.session_id DESC""".trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val endedIndex = cursor.getColumnIndexOrThrow("ended_at_utc_ms")
                result += SessionSummary(
                    sessionId = cursor.getString(cursor.getColumnIndexOrThrow("session_id")),
                    startedAtUtcMs = cursor.getLong(cursor.getColumnIndexOrThrow("started_at_utc_ms")),
                    endedAtUtcMs = if (cursor.isNull(endedIndex)) null else cursor.getLong(endedIndex),
                    state = cursor.getString(cursor.getColumnIndexOrThrow("state")),
                    recordCount = cursor.getInt(cursor.getColumnIndexOrThrow("record_count"))
                )
            }
        }
        return result
    }

    @Synchronized
    fun recordsForSession(sessionId: String): List<EvidenceRecord> {
        val result = mutableListOf<EvidenceRecord>()
        readableDatabase.query(
            "evidence_records", null, "session_id = ?", arrayOf(sessionId),
            null, null, "timestamp_utc_ms ASC, evidence_id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val valueIndex = cursor.getColumnIndexOrThrow("value")
                val unitIndex = cursor.getColumnIndexOrThrow("unit")
                result += EvidenceRecord(
                    evidenceId = cursor.getString(cursor.getColumnIndexOrThrow("evidence_id")),
                    sessionId = cursor.getString(cursor.getColumnIndexOrThrow("session_id")),
                    timestampUtcMs = cursor.getLong(cursor.getColumnIndexOrThrow("timestamp_utc_ms")),
                    elapsedRealtimeMs = cursor.getLong(cursor.getColumnIndexOrThrow("elapsed_realtime_ms")),
                    source = EvidenceSource.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("source"))),
                    metric = cursor.getString(cursor.getColumnIndexOrThrow("metric")),
                    value = if (cursor.isNull(valueIndex)) null else cursor.getString(valueIndex),
                    unit = if (cursor.isNull(unitIndex)) null else cursor.getString(unitIndex),
                    status = EvidenceStatus.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("status"))),
                    method = cursor.getString(cursor.getColumnIndexOrThrow("method"))
                )
            }
        }
        return result
    }

    @Synchronized
    fun deleteSession(sessionId: String): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        val deleted = try {
            db.delete("freefire_profile_sessions", "session_id = ?", arrayOf(sessionId))
            db.delete("evidence_records", "session_id = ?", arrayOf(sessionId))
            val count = db.delete("evidence_sessions", "session_id = ?", arrayOf(sessionId))
            db.setTransactionSuccessful()
            count == 1
        } finally {
            db.endTransaction()
        }
        if (deleted) {
            File(appContext.filesDir, "screen_evidence/$sessionId").deleteRecursively()
        }
        return deleted
    }

    @Synchronized
    fun exportSessionJson(sessionId: String): String {
        val session = sessions().firstOrNull { it.sessionId == sessionId }
            ?: throw IllegalArgumentException("Unknown session")
        val root = JSONObject().apply {
            put("schema_version", 2)
            put("exported_at_utc_ms", System.currentTimeMillis())
            put("sessions", JSONArray().put(JSONObject().apply {
                put("session_id", session.sessionId)
                put("started_at_utc_ms", session.startedAtUtcMs)
                put("started_elapsed_realtime_ms", session.startedElapsedRealtimeMs)
                put("ended_at_utc_ms", session.endedAtUtcMs ?: JSONObject.NULL)
                put("ended_elapsed_realtime_ms", session.endedElapsedRealtimeMs ?: JSONObject.NULL)
                put("state", session.state)
                put("device_profile", session.deviceProfileJson?.let { JSONObject(it) } ?: JSONObject.NULL)
            }))
            put("records", JSONArray().apply {
                recordsForSession(sessionId).forEach { record ->
                    put(JSONObject().apply {
                        put("evidence_id", record.evidenceId)
                        put("session_id", record.sessionId)
                        put("timestamp_utc_ms", record.timestampUtcMs)
                        put("elapsed_realtime_ms", record.elapsedRealtimeMs)
                        put("source", record.source.name)
                        put("metric", record.metric)
                        put("value", record.value ?: JSONObject.NULL)
                        put("unit", record.unit ?: JSONObject.NULL)
                        put("status", record.status.name)
                        put("method", record.method)
                    })
                }
            })
        }
        return root.toString(2)
    }

    @Synchronized
    fun count(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM evidence_records", null).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    @Synchronized
    fun exportJson(): String {
        val root = JSONObject()
        root.put("schema_version", 2)
        root.put("exported_at_utc_ms", System.currentTimeMillis())
        val sessionArray = JSONArray()
        sessions().forEach { session ->
            sessionArray.put(JSONObject().apply {
                put("session_id", session.sessionId)
                put("started_at_utc_ms", session.startedAtUtcMs)
                put("started_elapsed_realtime_ms", session.startedElapsedRealtimeMs)
                put("ended_at_utc_ms", session.endedAtUtcMs ?: JSONObject.NULL)
                put("ended_elapsed_realtime_ms", session.endedElapsedRealtimeMs ?: JSONObject.NULL)
                put("state", session.state)
                put("device_profile", session.deviceProfileJson?.let { JSONObject(it) } ?: JSONObject.NULL)
            })
        }
        root.put("sessions", sessionArray)
        val records = JSONArray()
        readableDatabase.query(
            "evidence_records", null, null, null, null, null,
            "timestamp_utc_ms ASC, evidence_id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                records.put(JSONObject().apply {
                    put("evidence_id", cursor.getString(cursor.getColumnIndexOrThrow("evidence_id")))
                    put("session_id", cursor.getString(cursor.getColumnIndexOrThrow("session_id")))
                    put("timestamp_utc_ms", cursor.getLong(cursor.getColumnIndexOrThrow("timestamp_utc_ms")))
                    put("elapsed_realtime_ms", cursor.getLong(cursor.getColumnIndexOrThrow("elapsed_realtime_ms")))
                    put("source", cursor.getString(cursor.getColumnIndexOrThrow("source")))
                    put("metric", cursor.getString(cursor.getColumnIndexOrThrow("metric")))
                    val valueIndex = cursor.getColumnIndexOrThrow("value")
                    val unitIndex = cursor.getColumnIndexOrThrow("unit")
                    put("value", if (cursor.isNull(valueIndex)) JSONObject.NULL else cursor.getString(valueIndex))
                    put("unit", if (cursor.isNull(unitIndex)) JSONObject.NULL else cursor.getString(unitIndex))
                    put("status", cursor.getString(cursor.getColumnIndexOrThrow("status")))
                    put("method", cursor.getString(cursor.getColumnIndexOrThrow("method")))
                })
            }
        }
        root.put("records", records)
        return root.toString(2)
    }
}
