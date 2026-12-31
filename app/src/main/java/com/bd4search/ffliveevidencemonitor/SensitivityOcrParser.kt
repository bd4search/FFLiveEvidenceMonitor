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
        "general" to Regex("\\bgeneral\\b", RegexOption.IGNORE_CASE),
        "red_dot" to Regex("\\bred\\s*dot\\b", RegexOption.IGNORE_CASE),
        "2x_scope" to Regex("\\b2\\s*x\\s*scope\\b", RegexOption.IGNORE_CASE),
        "4x_scope" to Regex("\\b4\\s*x\\s*scope\\b", RegexOption.IGNORE_CASE),
        "sniper_scope" to Regex("\\bsniper\\s*scope\\b", RegexOption.IGNORE_CASE),
        "free_look" to Regex("\\bfree\\s*look\\b", RegexOption.IGNORE_CASE)
    )
    private val number = Regex("(?<![A-Za-z0-9.\\-])([0-9]{1,4})(?![A-Za-z0-9.])")

    fun parse(text: String): List<OcrSettingCandidate> {
        val byKey = linkedMapOf<String, MutableList<OcrSettingCandidate>>()
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            val matches = labels.flatMap { (key, regex) ->
                regex.findAll(line).map { match -> Triple(key, match.range.first, match.range.last + 1) }
            }.sortedBy { it.second }
            matches.forEachIndexed { index, (key, _, valueStart) ->
                val valueEnd = matches.getOrNull(index + 1)?.second ?: line.length
                if (valueStart > valueEnd) return@forEachIndexed
                // Limit numeric extraction to this label's segment so the next
                // setting's value cannot be assigned to the preceding label.
                val value = number.find(line.substring(valueStart, valueEnd))
                    ?.groupValues?.get(1)?.toIntOrNull() ?: return@forEachIndexed
                if (value !in 0..9999) return@forEachIndexed
                byKey.getOrPut(key) { mutableListOf() } += OcrSettingCandidate(
                    key, value, raw.trim(), CandidateConfidence.REVIEW_REQUIRED
                )
            }
        }
        return byKey.values.filter { it.size == 1 }.map { it.single() }
    }
}
