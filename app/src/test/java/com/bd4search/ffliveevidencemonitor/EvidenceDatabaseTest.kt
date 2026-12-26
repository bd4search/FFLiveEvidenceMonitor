package com.bd4search.ffliveevidencemonitor

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EvidenceDatabaseTest {
    private val context = RuntimeEnvironment.getApplication()
    private lateinit var database: EvidenceDatabase

    @Before
    fun setUp() {
        context.deleteDatabase("ff_evidence.db")
        database = EvidenceDatabase(context)
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase("ff_evidence.db")
    }

    @Test
    fun interruptedActiveSessionBecomesIncomplete() {
        database.createSession("session-a", 1_000L, 500L, null)

        assertEquals("ACTIVE", database.sessions().single().state)
        assertEquals(1, database.recoverActiveSessions(2_000L))

        val recovered = database.sessions().single()
        assertEquals("INCOMPLETE", recovered.state)
        assertEquals(2_000L, recovered.endedAtUtcMs)
        assertNull(recovered.endedElapsedRealtimeMs)
    }

    @Test
    fun normalStopMarksSessionCompleted() {
        database.createSession("session-b", 1_000L, 500L, null)
        database.completeSession("session-b", 4_000L, 3_500L)

        val completed = database.sessions().single()
        assertEquals("COMPLETED", completed.state)
        assertEquals(4_000L, completed.endedAtUtcMs)
        assertEquals(3_500L, completed.endedElapsedRealtimeMs)
    }

    @Test
    fun exportContainsSessionsAndPreservesNullValues() {
        database.createSession("session-c", 1_000L, 500L, null)
        database.insert(
            EvidenceRecord(
                evidenceId = "record-c",
                sessionId = "session-c",
                timestampUtcMs = 1_100L,
                elapsedRealtimeMs = 600L,
                source = EvidenceSource.SYSTEM_API,
                metric = "device.thermal.status",
                value = null,
                unit = null,
                status = EvidenceStatus.UNAVAILABLE,
                method = "PowerManager"
            )
        )

        val export = JSONObject(database.exportJson())
        assertEquals(2, export.getInt("schema_version"))
        assertEquals("ACTIVE", export.getJSONArray("sessions").getJSONObject(0).getString("state"))
        val record = export.getJSONArray("records").getJSONObject(0)
        assertTrue(record.isNull("value"))
        assertTrue(record.isNull("unit"))
    }

    @Test
    fun sessionHistoryReturnsCountsAndTimelineInTimestampOrder() {
        database.createSession("session-history", 1_000L, 500L, null)
        database.insert(EvidenceRecord(
            "record-later", "session-history", 1_300L, 800L,
            EvidenceSource.USER_INPUT, "session.checkpoint", "user_marked", null,
            EvidenceStatus.OK, "Manual checkpoint"
        ))
        database.insert(EvidenceRecord(
            "record-earlier", "session-history", 1_100L, 600L,
            EvidenceSource.APP_DIAGNOSTIC, "session.started", "true", null,
            EvidenceStatus.OK, "EvidenceSessionStore"
        ))

        val summary = database.sessionSummaries().single()
        assertEquals(2, summary.recordCount)
        val timeline = database.recordsForSession("session-history")
        assertEquals(listOf("record-earlier", "record-later"), timeline.map { it.evidenceId })

        val sessionExport = JSONObject(database.exportSessionJson("session-history"))
        assertEquals(1, sessionExport.getJSONArray("sessions").length())
        assertEquals(2, sessionExport.getJSONArray("records").length())
    }

    @Test
    fun deletingSessionRemovesItsRecordsAndMetadataOnly() {
        database.createSession("delete-me", 1_000L, 500L, null)
        database.createSession("keep-me", 2_000L, 1_500L, null)
        database.insert(EvidenceRecord(
            "delete-record", "delete-me", 1_100L, 600L,
            EvidenceSource.USER_INPUT, "session.checkpoint", "user_marked", null,
            EvidenceStatus.OK, "Manual checkpoint"
        ))
        database.insert(EvidenceRecord(
            "keep-record", "keep-me", 2_100L, 1_600L,
            EvidenceSource.USER_INPUT, "session.checkpoint", "user_marked", null,
            EvidenceStatus.OK, "Manual checkpoint"
        ))

        assertTrue(database.deleteSession("delete-me"))
        assertEquals(listOf("keep-me"), database.sessions().map { it.sessionId })
        assertEquals(listOf("keep-record"), database.recordsForSession("keep-me").map { it.evidenceId })
        assertEquals(1, database.count())
    }

    @Test
    fun deletingSessionAlsoRemovesItsPrivateScreenEvidenceDirectory() {
        database.createSession("sample-session", 1_000L, 500L, null)
        val folder = java.io.File(context.filesDir, "screen_evidence/sample-session")
        assertTrue(folder.mkdirs())
        java.io.File(folder, "frame.jpg").writeBytes(byteArrayOf(1, 2, 3))

        assertTrue(database.deleteSession("sample-session"))
        assertTrue(!folder.exists())
    }

    @Test
    fun versionThreeDatabaseMigrationAddsProfileHistoryAndSessionLinks() {
        database.close()
        context.deleteDatabase("ff_evidence.db")
        val legacy = object : SQLiteOpenHelper(context, "ff_evidence.db", null, 3) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL("""CREATE TABLE freefire_settings_profiles (
                    profile_id TEXT PRIMARY KEY NOT NULL, edition TEXT NOT NULL, game_version TEXT,
                    device_manufacturer TEXT NOT NULL, device_model TEXT NOT NULL,
                    android_api_level INTEGER NOT NULL, display_width_px INTEGER,
                    display_height_px INTEGER, refresh_rate_hz REAL, capture_source TEXT NOT NULL,
                    captured_at_utc_ms INTEGER NOT NULL, settings_json TEXT NOT NULL, notes TEXT
                )""")
            }
            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        legacy.writableDatabase
        legacy.close()
        database = EvidenceDatabase(context)
        val historyTable = database.readableDatabase.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name='freefire_profile_history'", null
        ).use { it.moveToFirst() }
        val linksTable = database.readableDatabase.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name='freefire_profile_sessions'", null
        ).use { it.moveToFirst() }
        assertTrue(historyTable)
        assertTrue(linksTable)
    }

    @Test
    fun versionOneDatabaseMigrationPreservesRecordsAndReconstructsSession() {
        database.close()
        context.deleteDatabase("ff_evidence.db")
        val legacy = object : SQLiteOpenHelper(context, "ff_evidence.db", null, 1) {
            override fun onCreate(db: SQLiteDatabase) {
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
            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val oldDb = legacy.writableDatabase
        fun insertLegacy(id: String, time: Long, elapsed: Long, metric: String) {
            oldDb.insertOrThrow("evidence_records", null, ContentValues().apply {
                put("evidence_id", id)
                put("session_id", "legacy-session")
                put("timestamp_utc_ms", time)
                put("elapsed_realtime_ms", elapsed)
                put("source", "APP_DIAGNOSTIC")
                put("metric", metric)
                put("status", "OK")
                put("method", "legacy-test")
            })
        }
        insertLegacy("legacy-start", 100L, 50L, "session.started")
        insertLegacy("legacy-stop", 200L, 150L, "session.stopped")
        legacy.close()

        database = EvidenceDatabase(context)
        assertEquals(2, database.count())
        val migrated = database.sessions().single()
        assertEquals("COMPLETED", migrated.state)
        assertEquals(100L, migrated.startedAtUtcMs)
        assertEquals(200L, migrated.endedAtUtcMs)
        assertNull(migrated.deviceProfileJson)
    }
}
