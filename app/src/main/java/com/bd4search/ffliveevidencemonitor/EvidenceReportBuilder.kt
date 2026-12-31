package com.bd4search.ffliveevidencemonitor

/**
 * Deterministic report built only from persisted companion-app evidence.
 * It deliberately avoids interpreting these readings as in-game telemetry.
 */
data class EvidenceReport(
    val session: SessionSummary,
    val totalRecords: Int,
    val okRecords: Int,
    val unavailableRecords: Int,
    val errorRecords: Int,
    val metrics: Map<String, List<String>>,
    val evidenceDetails: List<String>,
    val firstRecordUtcMs: Long?,
    val lastRecordUtcMs: Long?,
    val limitations: List<String>
) {
    fun toMarkdown(): String = buildString {
        appendLine("# AI4FFbd Diagnostic Report")
        appendLine()
        appendLine("- Session: ${session.sessionId}")
        appendLine("- Status: ${session.state}")
        appendLine("- Started (UTC ms): ${session.startedAtUtcMs}")
        appendLine("- Ended (UTC ms): ${session.endedAtUtcMs ?: "not recorded"}")
        appendLine("- Records: $totalRecords (OK $okRecords, unavailable $unavailableRecords, errors $errorRecords)")
        appendLine("- Evidence window (UTC ms): ${firstRecordUtcMs ?: "none"} — ${lastRecordUtcMs ?: "none"}")
        appendLine()
        appendLine("## Recorded app/device metrics")
        if (metrics.isEmpty()) appendLine("- No metric records were available.")
        metrics.toSortedMap().forEach { (metric, values) ->
            appendLine("- **$metric**: ${values.joinToString()}")
        }
        appendLine()
        appendLine("## Evidence provenance")
        if (evidenceDetails.isEmpty()) appendLine("- No evidence records.")
        evidenceDetails.forEach { appendLine("- $it") }
        appendLine()
        appendLine("## Interpretation limits")
        limitations.forEach { appendLine("- $it") }
        appendLine()
        appendLine("This report contains diagnostic records only; it does not prove game FPS, aim accuracy, hit registration, or causation.")
    }.trim()
}

object EvidenceReportBuilder {
    private val limitations = listOf(
        "Android companion-app frame timing describes this app, not the game's rendering pipeline.",
        "Thermal status is an Android device signal and does not establish why a gameplay symptom occurred.",
        "User notes are self-reported observations, not automatically detected gameplay facts.",
        "Missing or unavailable readings must not be treated as zero."
    )

    fun build(session: SessionSummary, records: List<EvidenceRecord>): EvidenceReport {
        require(records.all { it.sessionId == session.sessionId }) {
            "Every evidence record must belong to the selected session."
        }
        val ordered = records.sortedWith(compareBy<EvidenceRecord> { it.timestampUtcMs }.thenBy { it.evidenceId })
        val metrics = ordered.filter {
            it.status == EvidenceStatus.OK && it.value != null
        }.groupBy { it.metric }.mapValues { (_, values) ->
            values.map { record -> listOfNotNull(record.value, record.unit).joinToString(" ") }
        }
        return EvidenceReport(
            session = session,
            totalRecords = ordered.size,
            okRecords = ordered.count { it.status == EvidenceStatus.OK },
            unavailableRecords = ordered.count { it.status == EvidenceStatus.UNAVAILABLE },
            errorRecords = ordered.count { it.status == EvidenceStatus.ERROR },
            metrics = metrics,
            evidenceDetails = ordered.map { record ->
                val value = record.value?.let { raw -> listOfNotNull(raw, record.unit).joinToString(" ") } ?: "no value"
                "ID ${record.evidenceId}; ${record.metric}; $value; status ${record.status}; source ${record.source}; method ${record.method}; UTC ms ${record.timestampUtcMs}"
            },
            firstRecordUtcMs = ordered.firstOrNull()?.timestampUtcMs,
            lastRecordUtcMs = ordered.lastOrNull()?.timestampUtcMs,
            limitations = limitations
        )
    }
}
