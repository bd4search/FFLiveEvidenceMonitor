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
