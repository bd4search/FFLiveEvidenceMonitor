package com.bd4search.ffliveevidencemonitor.coach

enum class ObservationOrigin { USER_CAPTURE, USER_NOTE, APP_DERIVED }
enum class ObservationKind { VISUAL_EVENT, HUD_TEXT, SESSION_CONTEXT, PERFORMANCE_SIGNAL }

data class EvidenceReference(
    val evidenceId: String,
    val origin: ObservationOrigin,
    val description: String
)

data class CoachFinding(
    val findingId: String,
    val hypothesis: String,
    val explanation: String,
    val limitation: String,
    val evidenceIds: List<String>,
    val confidence: Float?,
    val suggestedExperiment: String
)

enum class CoachDecisionState { FINDING, ABSTAINED, INVALID }

data class CoachDecision(
    val state: CoachDecisionState,
    val finding: CoachFinding? = null,
    val reason: String? = null
)

object CoachDecisionGate {
    fun evaluate(
        finding: CoachFinding,
        availableEvidenceIds: Set<String>,
        minimumConfidence: Float
    ): CoachDecision {
        val confidence = finding.confidence
        if (!minimumConfidence.isFinite() || minimumConfidence !in 0f..1f ||
            confidence == null || !confidence.isFinite() || confidence !in 0f..1f
        ) {
            return CoachDecision(CoachDecisionState.INVALID, reason = "Confidence and threshold must be finite values between 0 and 1.")
        }
        if (finding.evidenceIds.isEmpty()) {
            return CoachDecision(CoachDecisionState.ABSTAINED, reason = "No supporting evidence was provided.")
        }
        if (!availableEvidenceIds.containsAll(finding.evidenceIds)) {
            return CoachDecision(CoachDecisionState.INVALID, reason = "One or more evidence references are unknown.")
        }
        if (confidence < minimumConfidence) {
            return CoachDecision(CoachDecisionState.ABSTAINED, reason = "Evidence confidence is below the decision threshold.")
        }
        if (finding.findingId.isBlank() || finding.hypothesis.isBlank() ||
            finding.explanation.isBlank() || finding.limitation.isBlank() ||
            finding.suggestedExperiment.isBlank()
        ) {
            return CoachDecision(CoachDecisionState.INVALID, reason = "Finding fields must not be blank.")
        }
        return CoachDecision(CoachDecisionState.FINDING, finding = finding)
    }
}
