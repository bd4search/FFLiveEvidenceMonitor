package com.bd4search.ffliveevidencemonitor

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

object AssistantOverlayPermission {
    fun isGranted(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun settingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

    fun start(context: Context): Boolean {
        if (!isGranted(context)) return false
        return try {
            context.startService(Intent(context, AssistantOverlayService::class.java))
            true
        } catch (_: RuntimeException) {
            false
        }
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, AssistantOverlayService::class.java))
    }
}
