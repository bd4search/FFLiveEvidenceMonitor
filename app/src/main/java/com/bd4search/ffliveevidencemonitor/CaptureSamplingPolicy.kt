package com.bd4search.ffliveevidencemonitor

/**
 * Capture-only policy. Screen evidence sampling and future vision inference are
 * separate capabilities: thermal pressure may pause capture persistence, while
 * allowOnDeviceVision must only gate model inference.
 */
data class CaptureSamplingDecision(
    val shouldPersistFrame: Boolean,
    val minimumFrameIntervalMs: Long,
    val readerCapacity: Int
)

object CaptureSamplingPolicy {
    fun decide(plan: AdaptiveRuntimePlan): CaptureSamplingDecision {
        val severeThermal = plan.explanation.contains("severe thermal", ignoreCase = true) ||
            (plan.tier == RuntimeTier.CONSERVATIVE && !plan.allowOnDeviceVision)
        return CaptureSamplingDecision(
            shouldPersistFrame = !severeThermal,
            minimumFrameIntervalMs = plan.minimumFrameIntervalMs.coerceIn(500L, 10_000L),
            readerCapacity = (plan.maxQueuedFrames + 1).coerceIn(2, 4)
        )
    }
}
