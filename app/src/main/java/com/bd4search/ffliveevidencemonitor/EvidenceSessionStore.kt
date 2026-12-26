package com.bd4search.ffliveevidencemonitor

import java.util.UUID

enum class EvidenceSource { SYSTEM_API, APP_DIAGNOSTIC, USER_INPUT }
enum class EvidenceStatus { OK, UNAVAILABLE, ERROR }

data class EvidenceRecord(
    val evidenceId: String,
    val sessionId: String,
    val timestampUtcMs: Long,
    val elapsedRealtimeMs: Long,
    val source: EvidenceSource,
    val metric: String,
    val value: String?,
    val unit: String?,
    val status: EvidenceStatus,
    val method: String
)

class EvidenceSessionStore(private val database: EvidenceDatabase? = null) {
    init {
        // A process restart cannot resume monotonic timing safely; close stale sessions as incomplete.
        database?.recoverActiveSessions(System.currentTimeMillis())
    }
    private var activeSessionId: String? = null
    private var sessionStartedAtMs: Long? = null
    private val mutableRecords = mutableListOf<EvidenceRecord>()

    val records: List<EvidenceRecord> get() = mutableRecords.toList()
    val activeSession: Boolean get() = activeSessionId != null
    val activeSessionIdentifier: String? get() = activeSessionId
    val recordCount: Int get() = database?.count() ?: mutableRecords.size

    fun startSession(wallTimeMs: Long, elapsedRealtimeMs: Long, profile: DeviceProfile? = null): String? {
        if (activeSession) return null
        val id = UUID.randomUUID().toString()
        database?.createSession(id, wallTimeMs, elapsedRealtimeMs, profile)
        activeSessionId = id
        sessionStartedAtMs = elapsedRealtimeMs
        append(id, wallTimeMs, elapsedRealtimeMs, EvidenceSource.APP_DIAGNOSTIC,
            "session.started", "true", null, EvidenceStatus.OK, "EvidenceSessionStore")
        return id
    }

    fun addCheckpoint(wallTimeMs: Long, elapsedRealtimeMs: Long): Boolean {
        val id = activeSessionId ?: return false
        append(id, wallTimeMs, elapsedRealtimeMs, EvidenceSource.USER_INPUT,
            "session.checkpoint", "user_marked", null, EvidenceStatus.OK, "Manual checkpoint")
        return true
    }

    fun addSystemReading(
        metric: String,
        value: String?,
        unit: String?,
        status: EvidenceStatus,
        method: String,
        wallTimeMs: Long,
        elapsedRealtimeMs: Long
    ): Boolean {
        val id = activeSessionId ?: return false
        append(id, wallTimeMs, elapsedRealtimeMs, EvidenceSource.SYSTEM_API,
            metric, value, unit, status, method)
        return true
    }

    fun stopSession(wallTimeMs: Long, elapsedRealtimeMs: Long): Boolean {
        val id = activeSessionId ?: return false
        val duration = (elapsedRealtimeMs - (sessionStartedAtMs ?: elapsedRealtimeMs)).coerceAtLeast(0L)
        append(id, wallTimeMs, elapsedRealtimeMs, EvidenceSource.APP_DIAGNOSTIC,
            "session.duration", duration.toString(), "ms", EvidenceStatus.OK, "SystemClock.elapsedRealtime")
        append(id, wallTimeMs, elapsedRealtimeMs, EvidenceSource.APP_DIAGNOSTIC,
            "session.stopped", "true", null, EvidenceStatus.OK, "EvidenceSessionStore")
        database?.completeSession(id, wallTimeMs, elapsedRealtimeMs)
        activeSessionId = null
        sessionStartedAtMs = null
        return true
    }

    private fun append(
        sessionId: String, wallTimeMs: Long, elapsedRealtimeMs: Long,
        source: EvidenceSource, metric: String, value: String?, unit: String?,
        status: EvidenceStatus, method: String
    ) {
        val record = EvidenceRecord(
            evidenceId = UUID.randomUUID().toString(),
            sessionId = sessionId,
            timestampUtcMs = wallTimeMs,
            elapsedRealtimeMs = elapsedRealtimeMs,
            source = source,
            metric = metric,
            value = value,
            unit = unit,
            status = status,
            method = method
        )
        mutableRecords += record
        database?.insert(record)
    }
}
