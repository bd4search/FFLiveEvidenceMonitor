package com.bd4search.ffliveevidencemonitor

/**
 * Conservative resource policy for consented, passive evidence analysis.
 *
 * This planner selects processing limits only. It does not load a model, capture
 * the screen, or interact with another app. Callers must still obtain capture
 * consent and check runtime/model availability independently.
 */
data class AdaptiveRuntimeSignals(
    val availableRamBytes: Long,
    val isLowRamDevice: Boolean,
    val thermalStatus: ThermalLevel = ThermalLevel.UNKNOWN,
    val batteryPercent: Int? = null,
    val availableStorageBytes: Long? = null
)

enum class ThermalLevel { NONE, LIGHT, MODERATE, SEVERE, CRITICAL, EMERGENCY, SHUTDOWN, UNKNOWN }
enum class RuntimeTier { CONSERVATIVE, STANDARD, HIGH_CAPACITY }

data class AdaptiveRuntimePlan(
    val tier: RuntimeTier,
    val maxFrameDimensionPx: Int,
    val minimumFrameIntervalMs: Long,
    val maxQueuedFrames: Int,
    val maxConcurrentAnalysisTasks: Int,
    val allowOnDeviceVision: Boolean,
    val explanation: String,
    val allowCaptureSampling: Boolean = true
)

/**
 * Deterministic, testable policy. It intentionally avoids treating total RAM
 * as free memory and reduces work under thermal or low-battery pressure.
 */
object AdaptiveRuntimePlanner {
    private const val MIB = 1024L * 1024L

    fun plan(signals: AdaptiveRuntimeSignals): AdaptiveRuntimePlan {
        val ram = signals.availableRamBytes.coerceAtLeast(0L)
        val storageTight = signals.availableStorageBytes?.let { it < 256L * MIB } == true
        val batteryLow = signals.batteryPercent?.let { it < 15 } == true
        val thermalRestricted = signals.thermalStatus in setOf(
            ThermalLevel.MODERATE, ThermalLevel.SEVERE, ThermalLevel.CRITICAL,
            ThermalLevel.EMERGENCY, ThermalLevel.SHUTDOWN
        )
        val severeThermal = signals.thermalStatus in setOf(
            ThermalLevel.SEVERE, ThermalLevel.CRITICAL, ThermalLevel.EMERGENCY,
            ThermalLevel.SHUTDOWN
        )

        val tier = when {
            signals.isLowRamDevice || ram < 384L * MIB || severeThermal ->
                RuntimeTier.CONSERVATIVE
            ram < 1024L * MIB || thermalRestricted || batteryLow || storageTight ->
                RuntimeTier.STANDARD
            else -> RuntimeTier.HIGH_CAPACITY
        }

        val base = when (tier) {
            RuntimeTier.CONSERVATIVE -> AdaptiveRuntimePlan(
                tier, 480, 1_500L, 1, 1, !severeThermal,
                "Low available memory, low-RAM hardware, or severe thermal pressure."
            )
            RuntimeTier.STANDARD -> AdaptiveRuntimePlan(
                tier, 720, 900L, 2, 1, true,
                "Balanced processing limits based on current device resources."
            )
            RuntimeTier.HIGH_CAPACITY -> AdaptiveRuntimePlan(
                tier, 960, 500L, 3, 2, true,
                "Sufficient currently available resources; limits remain bounded."
            )
        }

        return if (severeThermal) base.copy(
            allowOnDeviceVision = false,
            allowCaptureSampling = false,
            explanation = "Capture persistence and vision analysis paused by severe thermal status; resume only after conditions improve."
        ) else base
    }
}
