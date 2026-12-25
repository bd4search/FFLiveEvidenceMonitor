package com.bd4search.ffliveevidencemonitor

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

class EvidenceDatabase(context: Context) : SQLiteOpenHelper(
    context, "ff_evidence.db", null, 1
) {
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

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Schema migrations must be additive. No destructive fallback.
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
            put("value", record.value)
            put("unit", record.unit)
            put("status", record.status.name)
            put("method", record.method)
        }
        writableDatabase.insertOrThrow("evidence_records", null, values)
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
        root.put("schema_version", 1)
        root.put("exported_at_utc_ms", System.currentTimeMillis())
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
                    put("value", cursor.getString(cursor.getColumnIndexOrThrow("value")))
                    put("unit", cursor.getString(cursor.getColumnIndexOrThrow("unit")))
                    put("status", cursor.getString(cursor.getColumnIndexOrThrow("status")))
                    put("method", cursor.getString(cursor.getColumnIndexOrThrow("method")))
                })
            }
        }
        root.put("records", records)
        return root.toString(2)
    }
}
