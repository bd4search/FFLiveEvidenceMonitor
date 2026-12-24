package com.bd4search.ffliveevidencemonitor

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock

data class DevicePerformanceSnapshot(
    val capturedAtUtcMs: Long,
    val elapsedRealtimeMs: Long,
    val batteryPercent: Int?,
    val batteryTemperatureC: Double?,
    val thermalStatus: String?,
    val appProcessCpuTimeMs: Long
)

/**
 * Reads public Android diagnostics for this app/device.
 * CPU time is cumulative for this app process, not a CPU percentage.
 */
class DevicePerformanceReader(private val context: Context) {
    fun capture(): DevicePerformanceSnapshot {
        val battery = context.registerReceiver(
            null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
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

    private fun thermalStatusLabel(status: Int): String = when (status) {
        PowerManager.THERMAL_STATUS_NONE -> "NONE"
        PowerManager.THERMAL_STATUS_LIGHT -> "LIGHT"
        PowerManager.THERMAL_STATUS_MODERATE -> "MODERATE"
        PowerManager.THERMAL_STATUS_SEVERE -> "SEVERE"
        PowerManager.THERMAL_STATUS_CRITICAL -> "CRITICAL"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "EMERGENCY"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "SHUTDOWN"
        else -> "UNKNOWN"
    }
}
