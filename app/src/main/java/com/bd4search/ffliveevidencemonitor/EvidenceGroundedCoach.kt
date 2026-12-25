package com.bd4search.ffliveevidencemonitor

/**
 * Deterministic, offline-first coaching rules.
 *
 * This engine does not inspect the game, infer hit registration, or promise outcomes.
 * It only turns user-reported observations and app-collected evidence into cautious,
 * reversible next steps. Missing or incompatible evidence produces abstention.
 */
enum class CoachObservation {
    AIM_OVERSHOOTS_REPORTED,
    AIM_STAYS_LOW_REPORTED,
    PERFORMANCE_FEELS_UNSTABLE,
    NO_SPECIFIC_ISSUE
}

enum class CoachEvidenceKind {
    USER_NOTE,
    APP_FRAME_TIMING,
    APP_THERMAL_STATUS,
    DEVICE_CAPABILITY,
    SETTINGS_PROFILE
}

data class CoachEvidence(
    val evidenceId: String,
    val kind: CoachEvidenceKind,
    val summary: String,
    val metric: String? = null,
    val value: Double? = null,
    val unit: String? = null,
    val status: EvidenceStatus? = null
)

data class CoachInput(
    val observation: CoachObservation,
    val evidence: List<CoachEvidence>,
    val deviceModel: String?,
    val gameEdition: FreeFireEdition?,
    val gameVersion: String?
)

enum class CoachConfidence { LOW, MODERATE, HIGH }

data class CoachRecommendation(
    val title: String,
    val explanation: String,
    val reversibleAction: String,
    val evidenceIds: List<String>,
    val confidence: CoachConfidence
)

data class CoachReport(
    val status: String,
    val summary: String,
    val recommendations: List<CoachRecommendation>,
    val usedEvidenceIds: List<String>,
    val limitations: List<String>
)

object EvidenceGroundedCoach {
    fun analyze(input: CoachInput): CoachReport {
        val valid = input.evidence.filter { it.evidenceId.isNotBlank() && it.summary.isNotBlank() }
            .distinctBy { it.evidenceId }
        val limitations = buildList {
            if (input.deviceModel.isNullOrBlank()) add("Device model was not supplied.")
            if (input.gameEdition == null || input.gameEdition == FreeFireEdition.UNKNOWN) add("Game edition is unknown.")
            if (input.gameVersion.isNullOrBlank()) add("Game version was not supplied.")
            add("This report cannot verify game-server outcomes or determine whether a shot registered.")
            add("Recommendations are hypotheses to test, not guaranteed performance improvements.")
        }

        if (input.observation == CoachObservation.NO_SPECIFIC_ISSUE || valid.isEmpty()) {
            return CoachReport(
                status = "INSUFFICIENT_EVIDENCE",
                summary = "There is not enough specific, traceable evidence to make a useful recommendation.",
                recommendations = emptyList(),
                usedEvidenceIds = emptyList(),
                limitations = limitations
            )
        }

        val recommendations = mutableListOf<CoachRecommendation>()
        val userEvidence = valid.filter { it.kind == CoachEvidenceKind.USER_NOTE }
        val timingEvidence = valid.filter {
            it.kind == CoachEvidenceKind.APP_FRAME_TIMING &&
                it.status == EvidenceStatus.OK &&
                it.value != null && it.value.isFinite() && it.value >= 0.0
        }
        val thermalEvidence = valid.filter { it.kind == CoachEvidenceKind.APP_THERMAL_STATUS }

        when (input.observation) {
            CoachObservation.AIM_OVERSHOOTS_REPORTED,
            CoachObservation.AIM_STAYS_LOW_REPORTED -> {
                if (userEvidence.isNotEmpty()) {
                    val direction = if (input.observation == CoachObservation.AIM_OVERSHOOTS_REPORTED)
                        "overshoots the intended area" else "stays below the intended area"
                    recommendations += CoachRecommendation(
                        title = "Run a controlled settings comparison",
                        explanation = "You reported that aim $direction. The app has no independent access to in-game touch or hit-registration data, so this remains a user-reported observation.",
                        reversibleAction = "Save the current settings profile, change only one user-controlled setting in the game UI, then compare another session. Restore the saved profile if the result is worse.",
                        evidenceIds = userEvidence.map { it.evidenceId },
                        confidence = CoachConfidence.LOW
                    )
                }
            }
            CoachObservation.PERFORMANCE_FEELS_UNSTABLE -> {
                if (timingEvidence.isNotEmpty()) {
                    recommendations += CoachRecommendation(
                        title = "Compare app-observed frame timing",
                        explanation = "The supplied frame-timing samples are observations of this companion app, not the game's frame rate. They cannot establish game performance.",
                        reversibleAction = "Repeat a session under similar conditions and compare the same app metric; avoid changing multiple device settings at once.",
                        evidenceIds = timingEvidence.map { it.evidenceId },
                        confidence = CoachConfidence.LOW
                    )
                }
                if (thermalEvidence.isNotEmpty()) {
                    recommendations += CoachRecommendation(
                        title = "Review thermal context",
                        explanation = "Thermal status evidence is available, but it does not by itself prove that heat caused the reported instability.",
                        reversibleAction = "Allow the device to return to a comfortable operating temperature before a later comparison; do not force cooling or disable safety protections.",
                        evidenceIds = thermalEvidence.map { it.evidenceId },
                        confidence = CoachConfidence.LOW
                    )
                }
            }
            CoachObservation.NO_SPECIFIC_ISSUE -> Unit
        }

        if (recommendations.isEmpty()) {
            return CoachReport(
                status = "INSUFFICIENT_EVIDENCE",
                summary = "The available records do not support a recommendation for this observation.",
                recommendations = emptyList(),
                usedEvidenceIds = emptyList(),
                limitations = limitations
            )
        }
        return CoachReport(
            status = "GUIDANCE_AVAILABLE",
            summary = "Guidance is based only on the supplied evidence and user-reported observation.",
            recommendations = recommendations,
            usedEvidenceIds = recommendations.flatMap { it.evidenceIds }.distinct(),
            limitations = limitations
        )
    }
}
