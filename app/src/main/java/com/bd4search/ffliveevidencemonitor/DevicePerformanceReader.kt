package com.bd4search.ffliveevidencemonitor

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.os.SystemClock

data class DevicePerformanceSnapshot(
    val capturedAtUtcMs: Long,
    val elapsedRealtimeMs: Long,
    val batteryPercent: Int?,
    val batteryTemperatureC: Double?,
    val thermalStatus: String?,
    val appProcessCpuTimeMs: Long
)

data class AdaptiveRuntimeSnapshot(
    val signals: AdaptiveRuntimeSignals,
    val plan: AdaptiveRuntimePlan
)

/**
 * Reads public Android diagnostics for this app/device.
 * CPU time is cumulative for this app process, not a CPU percentage.
 */
class DevicePerformanceReader(private val context: Context) {
    fun capture(): DevicePerformanceSnapshot {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else null
        val tempTenths = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val temperature = if (tempTenths >= 0) tempTenths / 10.0 else null
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            power?.currentThermalStatus?.let(::thermalStatusLabel)
        } else null
        return DevicePerformanceSnapshot(
            capturedAtUtcMs = System.currentTimeMillis(),
            elapsedRealtimeMs = SystemClock.elapsedRealtime(),
            batteryPercent = percent,
            batteryTemperatureC = temperature,
            thermalStatus = thermal,
            appProcessCpuTimeMs = Process.getElapsedCpuTime()
        )
    }

    /**
     * Builds a fresh resource plan from public OS signals. Available RAM is
     * used instead of total RAM because it better reflects current headroom.
     */
    fun captureAdaptiveRuntime(): AdaptiveRuntimeSnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memory)
        val batteryPercent = capture().batteryPercent
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            power?.currentThermalStatus?.let(::thermalLevel) ?: ThermalLevel.UNKNOWN
        } else ThermalLevel.UNKNOWN
        val storage = runCatching { StatFs(context.filesDir.absolutePath).availableBytes }.getOrNull()
        val signals = AdaptiveRuntimeSignals(
            availableRamBytes = memory.availMem,
            isLowRamDevice = activityManager.isLowRamDevice,
            thermalStatus = thermal,
            batteryPercent = batteryPercent,
            availableStorageBytes = storage
        )
        return AdaptiveRuntimeSnapshot(signals, AdaptiveRuntimePlanner.plan(signals))
    }

    private fun thermalLevel(status: Int): ThermalLevel = when (status) {
        PowerManager.THERMAL_STATUS_NONE -> ThermalLevel.NONE
        PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.LIGHT
        PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
        PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
        PowerManager.THERMAL_STATUS_CRITICAL -> ThermalLevel.CRITICAL
        PowerManager.THERMAL_STATUS_EMERGENCY -> ThermalLevel.EMERGENCY
        PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalLevel.SHUTDOWN
        else -> ThermalLevel.UNKNOWN
    }

    private fun thermalStatusLabel(status: Int): String = thermalLevel(status).name
}
