package com.bd4search.ffliveevidencemonitor

/**
 * Conservative OCR parser for sensitivity labels and numeric values.
 * It returns candidates only; callers must ask the user to review every value.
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
        "general" to Regex("\\bgeneral\\b", RegexOption.IGNORE_CASE),
        "red_dot" to Regex("\\bred\\s*dot\\b", RegexOption.IGNORE_CASE),
        "2x_scope" to Regex("\\b2\\s*x\\s*scope\\b", RegexOption.IGNORE_CASE),
        "4x_scope" to Regex("\\b4\\s*x\\s*scope\\b", RegexOption.IGNORE_CASE),
        "sniper_scope" to Regex("\\bsniper\\s*scope\\b", RegexOption.IGNORE_CASE),
        "free_look" to Regex("\\bfree\\s*look\\b", RegexOption.IGNORE_CASE)
    )

    fun parse(text: String): List<OcrSettingCandidate> {
        val results = linkedMapOf<String, OcrSettingCandidate>()
        text.lineSequence().forEach { raw ->
            // Match labels against the untouched OCR line: replacing 'l' globally
            // corrupts words such as 'General' and 'Free Look'.
            val line = raw.trim()
            val match = labels.firstOrNull { (_, regex) -> regex.containsMatchIn(line) } ?: return@forEach
            val number = Regex("(?<![A-Za-z])([0-9]{1,3})(?![A-Za-z])")
                .findAll(line).mapNotNull { it.groupValues[1].toIntOrNull() }.lastOrNull()
                ?: return@forEach
            if (number !in 0..200) return@forEach
            val key = match.first
            if (key !in results) {
                results[key] = OcrSettingCandidate(
                    key = key,
                    value = number,
                    sourceLine = raw.trim(),
                    confidence = CandidateConfidence.REVIEW_REQUIRED
                )
            }
        }
        return results.values.toList()
    }
}
