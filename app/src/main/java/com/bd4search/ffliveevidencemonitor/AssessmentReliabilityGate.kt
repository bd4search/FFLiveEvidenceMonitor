package com.bd4search.ffliveevidencemonitor

/**
 * Reliability gate for future visual-model output.
 * This does not classify game events. It validates whether a proposed assessment
 * has enough traceable evidence to be shown as a finding rather than an abstention.
 */
enum class AssessmentState { FINDING, ABSTAINED, INVALID }

data class VisualAssessment(
    val label: String?,
    val confidence: Float?,
    val evidenceIds: List<String>,
    val modelVersion: String?,
    val explanation: String?
)

data class AssessmentDecision(
    val state: AssessmentState,
    val displayLabel: String,
    val confidence: Float?,
    val reason: String,
    val evidenceIds: List<String>
)

object AssessmentReliabilityGate {
    fun evaluate(
        assessment: VisualAssessment,
        knownEvidenceIds: Set<String>,
        minimumConfidence: Float
    ): AssessmentDecision {
        if (minimumConfidence !in 0f..1f) {
            return invalid("Invalid confidence threshold")
        }
        val confidence = assessment.confidence
        if (confidence == null || !confidence.isFinite() || confidence !in 0f..1f) {
            return invalid("Missing or invalid confidence")
        }
        if (assessment.modelVersion.isNullOrBlank()) {
            return invalid("Model version is missing")
        }
        if (assessment.label.isNullOrBlank()) {
            return invalid("Assessment label is missing")
        }
        if (assessment.evidenceIds.isEmpty()) {
            return abstain("No linked evidence")
        }
        if (assessment.evidenceIds.any { it.isBlank() || it !in knownEvidenceIds }) {
            return invalid("Evidence reference is missing or unknown")
        }
        if (confidence < minimumConfidence) {
            return abstain("Confidence is below the configured display threshold", assessment.evidenceIds)
        }
        return AssessmentDecision(
            state = AssessmentState.FINDING,
            displayLabel = assessment.label,
            confidence = confidence,
            reason = assessment.explanation?.takeIf { it.isNotBlank() } ?: "Evidence-linked model output",
            evidenceIds = assessment.evidenceIds.distinct()
        )
    }

    private fun abstain(reason: String, evidenceIds: List<String> = emptyList()) =
        AssessmentDecision(AssessmentState.ABSTAINED, "Insufficient evidence", null, reason, evidenceIds)

    private fun invalid(reason: String) =
        AssessmentDecision(AssessmentState.INVALID, "Assessment unavailable", null, reason, emptyList())
}
