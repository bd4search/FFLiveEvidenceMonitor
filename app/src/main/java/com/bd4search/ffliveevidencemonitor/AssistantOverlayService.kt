package com.bd4search.ffliveevidencemonitor

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.abs

/**
 * User-invoked floating entry point. It only opens the app and never observes
 * touches or screen content belonging to another application.
 */
class AssistantOverlayService : Service() {
    private var windowManager: WindowManager? = null
    private var bubble: TextView? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        val manager = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = manager
        val preferences = getSharedPreferences(PREFS, MODE_PRIVATE)
        val width = dp(BUBBLE_SIZE_DP)
        val view = TextView(this).apply {
            text = "AI"
            textSize = 17f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setBackgroundColor(0xFF15516A.toInt())
            contentDescription = "Open AI4FFbd assistant"
            isClickable = true
        }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            width, width, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = preferences.getInt(KEY_X, dp(12))
            y = preferences.getInt(KEY_Y, dp(180))
        }

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.setTag(floatArrayOf(
                        event.rawX, event.rawY, params.x.toFloat(), params.y.toFloat(), 0f
                    ))
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val state = view.getTag() as? FloatArray ?: return@setOnTouchListener false
                    val dx = event.rawX - state[0]
                    val dy = event.rawY - state[1]
                    if (abs(dx) > touchSlop || abs(dy) > touchSlop) state[4] = 1f
                    if (state[4] > 0f) {
                        val bounds = displayBounds()
                        params.x = (state[2] + dx).toInt()
                            .coerceIn(0, (bounds.first - width).coerceAtLeast(0))
                        params.y = (state[3] + dy).toInt()
                            .coerceIn(0, (bounds.second - width).coerceAtLeast(0))
                        try {
                            manager.updateViewLayout(view, params)
                        } catch (_: IllegalArgumentException) {
                            // The view may have been detached while the gesture was ending.
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val state = view.getTag() as? FloatArray
                    if (state != null && state[4] == 0f) openAssistant()
                    savePosition(preferences, params)
                    view.setTag(null)
                    view.performClick()
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    savePosition(preferences, params)
                    view.setTag(null)
                    true
                }
                else -> false
            }
        }
        try {
            manager.addView(view, params)
            bubble = view
        } catch (_: SecurityException) {
            stopSelf()
        } catch (_: IllegalStateException) {
            stopSelf()
        }
    }

    private fun savePosition(
        preferences: android.content.SharedPreferences,
        params: WindowManager.LayoutParams
    ) {
        preferences.edit().putInt(KEY_X, params.x).putInt(KEY_Y, params.y).apply()
    }

    private fun openAssistant() {
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        launch.putExtra(EXTRA_OPEN_ASSISTANT, true)
        startActivity(launch)
    }

    @Suppress("DEPRECATION")
    private fun displayBounds(): Pair<Int, Int> {
        val metrics = resources.displayMetrics
        return Pair(metrics.widthPixels, metrics.heightPixels)
    }

    override fun onDestroy() {
        bubble?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
                // The window may already have been removed by the system.
            }
        }
        bubble = null
        windowManager = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_OPEN_ASSISTANT = "com.bd4search.ffliveevidencemonitor.OPEN_ASSISTANT"
        private const val PREFS = "assistant_overlay"
        private const val KEY_X = "x"
        private const val KEY_Y = "y"
        private const val BUBBLE_SIZE_DP = 54
    }
}
