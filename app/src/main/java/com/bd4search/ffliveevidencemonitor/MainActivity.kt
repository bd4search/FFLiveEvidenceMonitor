package com.bd4search.ffliveevidencemonitor

import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.os.SystemClock
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val sessionClock = SessionClock()
    private val evidenceStore = EvidenceSessionStore()
    private lateinit var sessionStatus: TextView
    private lateinit var evidenceStatus: TextView
    private lateinit var sessionButton: Button
    private lateinit var checkpointButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        renderDashboard()
    }

    private fun renderDashboard() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 28)
            setBackgroundColor(0xFFF4F6FA.toInt())
        }
        root.addView(TextView(this).apply {
            text = "FF Live Evidence Monitor"
            textSize = 24f
            setTextColor(0xFF152238.toInt())
        }, matchWrap())
        root.addView(TextView(this).apply {
            text = "Device diagnostics • Local session evidence"
            textSize = 14f
            setTextColor(0xFF526176.toInt())
            setPadding(0, 6, 0, 20)
        }, matchWrap())
        root.addView(sectionTitle("DEVICE PROFILE"), matchWrap())
        root.addView(infoCard(collectDeviceProfile().toDisplayText()), matchWrap())
        root.addView(sectionTitle("BATTERY").apply { setPadding(2, 18, 2, 8) }, matchWrap())
        root.addView(infoCard(readBatteryStatus()), matchWrap())
        root.addView(sectionTitle("SESSION").apply { setPadding(2, 18, 2, 8) }, matchWrap())
        sessionStatus = infoCard("No active session")
        root.addView(sessionStatus, matchWrap())
        sessionButton = Button(this).apply {
            text = "Start local session"
            setOnClickListener { toggleSession() }
        }
        root.addView(sessionButton, matchWrap().apply { topMargin = 10 })

        root.addView(sectionTitle("LOCAL EVIDENCE").apply { setPadding(2, 18, 2, 8) }, matchWrap())
        evidenceStatus = infoCard("0 records • Stored in memory for this app session")
        root.addView(evidenceStatus, matchWrap())
        checkpointButton = Button(this).apply {
            text = "Add manual checkpoint"
            isEnabled = false
            setOnClickListener {
                val nowElapsed = SystemClock.elapsedRealtime()
                val added = evidenceStore.addCheckpoint(System.currentTimeMillis(), nowElapsed)
                if (added) updateEvidenceStatus()
            }
        }
        root.addView(checkpointButton, matchWrap().apply { topMargin = 8 })

        root.addView(TextView(this).apply {
            text = "Evidence Engine foundation. Records are local and temporary; they are cleared when the app process ends. No screen capture, background monitoring, network access or game integration is enabled. A checkpoint is explicitly user-marked, not a verified game event."
            textSize = 12f
            setTextColor(0xFF65748A.toInt())
            setPadding(2, 20, 2, 0)
        }, matchWrap())
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun collectDeviceProfile(): DeviceProfile {
        val metrics = resources.displayMetrics
        val refreshRate = if (android.os.Build.VERSION.SDK_INT >= 30) {
            display?.refreshRate
        } else {
            legacyRefreshRate()
        }
        return DeviceProfile(
            manufacturer = android.os.Build.MANUFACTURER.orUnknown(),
            model = android.os.Build.MODEL.orUnknown(),
            androidRelease = android.os.Build.VERSION.RELEASE.orUnknown(),
            apiLevel = android.os.Build.VERSION.SDK_INT,
            displayWidthPx = metrics.widthPixels,
            displayHeightPx = metrics.heightPixels,
            densityDpi = metrics.densityDpi,
            refreshRateHz = refreshRate
        )
    }

    @Suppress("DEPRECATION")
    private fun legacyRefreshRate(): Float = windowManager.defaultDisplay.refreshRate

    private fun readBatteryStatus(): String {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return "Battery status unavailable"
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        if (level < 0 || scale <= 0) return "Battery level unavailable"
        val percent = (level * 100) / scale
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return "${percent}% • ${if (charging) "Charging or full" else "Not charging"}"
    }

    private fun toggleSession() {
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        if (sessionClock.start(nowElapsed)) {
            evidenceStore.startSession(nowWall, nowElapsed)
            sessionStatus.text = "Session active • Local timer running"
            sessionButton.text = "Stop session"
            checkpointButton.isEnabled = true
            updateEvidenceStatus()
        } else {
            val duration = sessionClock.stop(nowElapsed) ?: 0L
            evidenceStore.stopSession(nowWall, nowElapsed)
            sessionStatus.text = "Session stopped • Duration: ${duration / 1000}s"
            sessionButton.text = "Start local session"
            checkpointButton.isEnabled = false
            updateEvidenceStatus()
        }
    }

    private fun updateEvidenceStatus() {
        evidenceStatus.text = "${evidenceStore.recordCount} records • Temporary local memory"
    }

    private fun sectionTitle(value: String) = TextView(this).apply {
        text = value
        textSize = 12f
        letterSpacing = 0.08f
        setTextColor(0xFF526176.toInt())
    }

    private fun infoCard(value: String) = TextView(this).apply {
        text = value
        textSize = 16f
        setTextColor(0xFF202B3C.toInt())
        setPadding(16, 16, 16, 16)
        setBackgroundColor(0xFFFFFFFF.toInt())
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun String?.orUnknown(): String =
        this?.takeIf { it.isNotBlank() } ?: "Unknown"
}
