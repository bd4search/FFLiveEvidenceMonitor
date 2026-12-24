package com.bd4search.ffliveevidencemonitor

data class DeviceProfile(
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val apiLevel: Int,
    val displayWidthPx: Int,
    val displayHeightPx: Int,
    val densityDpi: Int,
    val refreshRateHz: Float?
) {
    fun toDisplayText(): String = buildString {
        appendLine("$"+"manufacturer $model")
        appendLine("Android $ "+"androidRelease (API $ "+"apiLevel)")
        appendLine("Display: $ "+"displayWidthPx × $ "+"displayHeightPx px")
        appendLine("Density: $ "+"densityDpi dpi")
        val refresh = refreshRateHz?.let { "%.1f Hz".format(it) } ?: "Unavailable"
        append("Refresh capability: $ "+"refresh")
    }.replace("$ ", "$")
}
