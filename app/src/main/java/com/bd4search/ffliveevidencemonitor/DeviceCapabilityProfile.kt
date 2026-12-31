package com.bd4search.ffliveevidencemonitor

/**
 * Advisory capability profile. It never assumes access to another app's private telemetry.
 */
data class DeviceCapabilityProfile(
    val apiLevel: Int,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val processorCount: Int,
    val isLowRamDevice: Boolean
) {
    val supportsScreenCapture: Boolean get() = apiLevel >= 21
    val supportsThermalStatus: Boolean get() = apiLevel >= 29
    val supportsAppWindowCaptureChoice: Boolean get() = apiLevel >= 34

    val analysisMode: AnalysisMode
        get() = when {
            isLowRamDevice || totalRamBytes < 3L * GIB || processorCount < 4 -> AnalysisMode.BASIC
            totalRamBytes < 6L * GIB || processorCount < 8 -> AnalysisMode.BALANCED
            else -> AnalysisMode.ADVANCED
        }

    fun toDisplayText(): String = buildString {
        appendLine("RAM: ${totalRamBytes / MIB} MB total • ${availableRamBytes / MIB} MB available")
        appendLine("CPU cores: $processorCount • Low-RAM device: ${if (isLowRamDevice) "Yes" else "No"}")
        appendLine("Resource tier: ${analysisMode.name} (heuristic; not model compatibility)")
        appendLine("App-window sharing: ${if (supportsAppWindowCaptureChoice) "OS may offer it; device UI varies" else "Not indicated by API level"}")
        appendLine("Screen evidence: ${if (supportsScreenCapture) "Supported (system consent required)" else "Unsupported"}")
        append("Thermal API: ${if (supportsThermalStatus) "Available" else "Unavailable on this Android version"}")
    }

    companion object {
        const val MIB = 1024L * 1024L
        const val GIB = 1024L * MIB

        fun from(
            apiLevel: Int,
            totalRamBytes: Long,
            availableRamBytes: Long,
            processorCount: Int,
            isLowRamDevice: Boolean
        ): DeviceCapabilityProfile = DeviceCapabilityProfile(
            apiLevel = apiLevel,
            totalRamBytes = totalRamBytes.coerceAtLeast(0L),
            availableRamBytes = availableRamBytes.coerceAtLeast(0L),
            processorCount = processorCount.coerceAtLeast(1),
            isLowRamDevice = isLowRamDevice
        )
    }
}

enum class AnalysisMode { BASIC, BALANCED, ADVANCED }
