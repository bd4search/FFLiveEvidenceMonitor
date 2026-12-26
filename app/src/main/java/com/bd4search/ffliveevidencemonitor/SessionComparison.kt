package com.bd4search.ffliveevidencemonitor

data class MetricDelta(
    val metric: String,
    val unit: String?,
    val earlierValue: Double,
    val laterValue: Double,
    val absoluteDelta: Double,
    val percentDelta: Double?
)

object SessionComparison {
    /**
     * Compares only numeric OK measurements present in both sessions with matching units.
     * This is descriptive, not a causal or gameplay-performance verdict.
     */
    fun compare(earlier: List<EvidenceRecord>, later: List<EvidenceRecord>): List<MetricDelta> {
        fun latest(records: List<EvidenceRecord>): Map<String, Pair<EvidenceRecord, Double>> =
            records.asSequence()
                .filter { it.status == EvidenceStatus.OK && it.value != null }
                .mapNotNull { record ->
                    val number = record.value?.toDoubleOrNull()?.takeIf { it.isFinite() }
                        ?: return@mapNotNull null
                    record.metric to (record to number)
                }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, values) -> values.maxBy { it.first.timestampUtcMs } }

        val before = latest(earlier)
        val after = latest(later)
        return before.keys.intersect(after.keys).sorted().mapNotNull { metric ->
            val (oldRecord, oldValue) = before.getValue(metric)
            val (newRecord, newValue) = after.getValue(metric)
            if (oldRecord.unit != newRecord.unit) return@mapNotNull null
            val delta = newValue - oldValue
            MetricDelta(
                metric = metric,
                unit = oldRecord.unit,
                earlierValue = oldValue,
                laterValue = newValue,
                absoluteDelta = delta,
                percentDelta = if (oldValue == 0.0) null else delta / kotlin.math.abs(oldValue) * 100.0
            )
        }
    }
}
