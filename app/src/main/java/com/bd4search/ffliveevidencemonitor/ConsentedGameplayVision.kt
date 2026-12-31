package com.bd4search.ffliveevidencemonitor

/**
 * Stable boundary between consented screen-frame collection and a future
 * evaluated on-device vision model. No classifier is shipped by this contract.
 */
enum class VisualRegion {
    ABOVE_TARGET,
    BELOW_TARGET,
    LEFT_OF_TARGET,
    RIGHT_OF_TARGET,
    OVERLAPPING_TARGET,
    TARGET_NOT_VISIBLE,
    UNCERTAIN
}

enum class VisibleTargetZone {
    HEAD_REGION,
    TORSO_REGION,
    LOWER_BODY_REGION,
    UNKNOWN
}

enum class VisualEventKind {
    CROSSHAIR_TARGET_RELATION,
    VISIBLE_RECOIL_MOTION,
    TARGET_TRACKING,
    FRAME_UNREADABLE
}

data class FrameEvidenceRef(
    val evidenceId: String,
    val sessionId: String,
    val frameTimestampUtcMs: Long,
    val localFramePath: String
)

data class VisualEventCandidate(
    val kind: VisualEventKind,
    val region: VisualRegion,
    val targetZone: VisibleTargetZone,
    val confidence: Float,
    val frameEvidenceIds: List<String>,
    val modelVersion: String?,
    val explanation: String?
)

data class VisionBatchInput(
    val sessionId: String,
    val frames: List<FrameEvidenceRef>,
    val deviceModel: String,
    val gameEdition: FreeFireEdition,
    val gameVersion: String?
)

data class VisionBatchReport(
    val state: VisionPipelineState,
    val modelVersion: String?,
    val events: List<VisualEventCandidate>,
    val abstentionReason: String?
)

enum class VisionPipelineState {
    MODEL_NOT_INSTALLED,
    NEEDS_LABELLED_DATASET,
    READY_FOR_EVALUATION,
    ANALYSIS_COMPLETE,
    ABSTAINED
}

/**
 * Implementations must run only on frames captured with explicit Android
 * MediaProjection consent. They must not inspect game memory, inject input,
 * infer server hit registration, or silently upload frames.
 */
interface ConsentedGameplayVisionAnalyzer {
    fun analyze(input: VisionBatchInput): VisionBatchReport
}

object VisionContractValidator {
    fun validate(input: VisionBatchInput): List<String> = buildList {
        if (input.sessionId.isBlank()) add("Session ID is required.")
        if (input.deviceModel.isBlank()) add("Device model is required.")
        if (input.gameEdition == FreeFireEdition.UNKNOWN) add("Known game edition is required.")
        if (input.frames.isEmpty()) add("At least one consented frame is required.")
        if (input.frames.any { it.sessionId != input.sessionId }) add("Every frame must belong to the requested session.")
        if (input.frames.any { it.evidenceId.isBlank() || it.localFramePath.isBlank() || it.frameTimestampUtcMs <= 0L }) {
            add("Frame evidence references must contain an ID, local path and positive timestamp.")
        }
        if (input.frames.map { it.evidenceId }.distinct().size != input.frames.size) {
            add("Frame evidence IDs must be unique.")
        }
    }

    fun validateEvent(event: VisualEventCandidate, knownEvidenceIds: Set<String>): List<String> = buildList {
        if (!event.confidence.isFinite() || event.confidence !in 0f..1f) add("Confidence must be finite and between 0 and 1.")
        if (event.modelVersion.isNullOrBlank()) add("Model version is required.")
        if (event.frameEvidenceIds.isEmpty()) add("At least one frame evidence reference is required.")
        if (event.frameEvidenceIds.any { it !in knownEvidenceIds }) add("Unknown frame evidence reference.")
        if (event.kind == VisualEventKind.FRAME_UNREADABLE && event.region != VisualRegion.UNCERTAIN) {
            add("Unreadable frames must use an uncertain region.")
        }
        if (event.region == VisualRegion.UNCERTAIN && event.confidence > 0.5f) {
            add("An uncertain visual region cannot be reported with confidence above 0.5.")
        }
    }
}
