package com.bd4search.ffliveevidencemonitor.coach

enum class ObservationOrigin { USER_CAPTURE, USER_NOTE, APP_DERIVED }
enum class ObservationKind { VISUAL_EVENT, HUD_TEXT, SESSION_CONTEXT, PERFORMANCE_SIGNAL }

data class EvidenceReference(
    val id: String,
    val origin: ObservationOrigin,
    val description: String
)

data class CoachObservation(
    val id: String,
    val kind: ObservationKind,
    val value: String,
    val confidence: Double,
    val evidenceId: String
)

enum class CoachDecisionState { SUPPORTED, ABSTAINED, INVALID }

data class CoachFinding(
    val title: String,
    val explanation: String,
    val recommendation: String
)

data class CoachDecision(
    val state: CoachDecisionState,
    val finding: CoachFinding? = null,
    val reason: String? = null
)

object CoachDecisionGate {
    fun evaluate(
        confidence: Double,
        threshold: Double,
        evidenceIds: Set<String>,
        requiredEvidenceIds: Set<String>,
        finding: CoachFinding?
    ): CoachDecision {
        if (!confidence.isFinite() || confidence !in 0.0..1.0 ||
            !threshold.isFinite() || threshold !in 0.0..1.0
        ) {
            return CoachDecision(CoachDecisionState.INVALID, reason = "Confidence and threshold must be finite values between 0 and 1.")
        }
        if (requiredEvidenceIds.isEmpty()) {
            return CoachDecision(CoachDecisionState.ABSTAINED, reason = "No supporting evidence was provided.")
        }
        if (!evidenceIds.containsAll(requiredEvidenceIds)) {
            return CoachDecision(CoachDecisionState.INVALID, reason = "One or more evidence references are missing.")
        }
        if (confidence < threshold) {
            return CoachDecision(CoachDecisionState.ABSTAINED, reason = "Evidence confidence is below the decision threshold.")
        }
        if (finding == null || finding.title.isBlank() || finding.explanation.isBlank() || finding.recommendation.isBlank()) {
            return CoachDecision(CoachDecisionState.INVALID, reason = "A complete finding is required.")
        }
        return CoachDecision(CoachDecisionState.SUPPORTED, finding = finding)
    }
}
