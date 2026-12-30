package com.bd4search.ffliveevidencemonitor

/**
 * Conservative OCR parser for sensitivity labels and numeric values.
 * It returns candidates only; callers must ask the user to review every value.
 * Ambiguous duplicate labels are omitted rather than silently choosing one.
 */
data class OcrSettingCandidate(
    val key: String,
    val value: Int,
    val sourceLine: String,
    val confidence: CandidateConfidence
)

enum class CandidateConfidence { HIGH, REVIEW_REQUIRED }

object SensitivityOcrParser {
    private val labels = listOf(
        "general" to Regex("\\b general \\b".replace(" ", ""), RegexOption.IGNORE_CASE),
        "red_dot" to Regex("\\bred\\s*dot\\b", RegexOption.IGNORE_CASE),
        "2x_scope" to Regex("\\b2\\s*x\\s*scope\\b", RegexOption.IGNORE_CASE),
        "4x_scope" to Regex("\\b4\\s*x\\s*scope\\b", RegexOption.IGNORE_CASE),
        "sniper_scope" to Regex("\\bsniper\\s*scope\\b", RegexOption.IGNORE_CASE),
        "free_look" to Regex("\\bfree\\s*look\\b", RegexOption.IGNORE_CASE)
    )
    private val number = Regex("(?<![A-Za-z])([0-9]{1,3})(?![A-Za-z])")

    fun parse(text: String): List<OcrSettingCandidate> {
        val byKey = linkedMapOf<String, MutableList<OcrSettingCandidate>>()
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            val matched = labels.firstOrNull { (_, regex) -> regex.containsMatchIn(line) } ?: return@forEach
            val labelMatch = matched.second.find(line) ?: return@forEach
            // Read the first number after the label. A trailing UI maximum must
            // never be mistaken for the displayed current value.
            val value = number.find(line.substring(labelMatch.range.last + 1))
                ?.groupValues?.get(1)?.toIntOrNull() ?: return@forEach
            if (value !in 0..200) return@forEach
            byKey.getOrPut(matched.first) { mutableListOf() } += OcrSettingCandidate(
                matched.first, value, raw.trim(), CandidateConfidence.REVIEW_REQUIRED
            )
        }
        return byKey.values.filter { it.size == 1 }.map { it.single() }
    }
}
