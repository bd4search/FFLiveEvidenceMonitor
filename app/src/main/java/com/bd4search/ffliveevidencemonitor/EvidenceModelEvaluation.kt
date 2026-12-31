package com.bd4search.ffliveevidencemonitor

data class EvidenceClassMetrics(
    val label: String,
    val support: Int,
    val precision: Double,
    val recall: Double,
    val f1: Double
)

data class EvidenceModelEvaluation(
    val sampleCount: Int,
    val accuracy: Double,
    val macroPrecision: Double,
    val macroRecall: Double,
    val macroF1: Double,
    val perClass: List<EvidenceClassMetrics>,
    val passed: Boolean,
    val limitations: List<String>
)

/**
 * Evaluates predictions against a held-out, user-labelled test set.
 * It deliberately reports metrics, not gameplay skill or hit-registration claims.
 */
object EvidenceModelEvaluator {
    fun evaluate(
        labels: List<String>,
        actual: List<String>,
        predicted: List<String>,
        minimumMacroF1: Double = 0.80
    ): EvidenceModelEvaluation {
        require(labels.isNotEmpty() && labels.distinct().size == labels.size) { "Labels must be non-empty and unique." }
        require(actual.isNotEmpty() && actual.size == predicted.size) { "Actual and predicted samples must be non-empty and equally sized." }
        require(actual.all { it in labels } && predicted.all { it in labels }) { "Every class must be declared." }
        require(minimumMacroF1 in 0.0..1.0) { "Minimum macro F1 must be between 0 and 1." }

        val metrics = labels.map { label ->
            val tp = actual.indices.count { actual[it] == label && predicted[it] == label }
            val fp = actual.indices.count { actual[it] != label && predicted[it] == label }
            val fn = actual.indices.count { actual[it] == label && predicted[it] != label }
            val support = actual.count { it == label }
            val precision = if (tp + fp == 0) 0.0 else tp.toDouble() / (tp + fp)
            val recall = if (tp + fn == 0) 0.0 else tp.toDouble() / (tp + fn)
            val f1 = if (precision + recall == 0.0) 0.0 else 2.0 * precision * recall / (precision + recall)
            EvidenceClassMetrics(label, support, precision, recall, f1)
        }
        val accuracy = actual.indices.count { actual[it] == predicted[it] }.toDouble() / actual.size
        val macroPrecision = metrics.map { it.precision }.average()
        val macroRecall = metrics.map { it.recall }.average()
        val macroF1 = metrics.map { it.f1 }.average()
        val represented = metrics.all { it.support > 0 }
        return EvidenceModelEvaluation(
            actual.size, accuracy, macroPrecision, macroRecall, macroF1, metrics,
            represented && macroF1 >= minimumMacroF1,
            buildList {
                if (!represented) add("At least one declared class has no held-out test examples.")
                add("Metrics describe only this labelled test set; they do not establish general gameplay accuracy.")
                add("A passing score is a release gate, not proof of calibration on every device or game version.")
            }
        )
    }
}
