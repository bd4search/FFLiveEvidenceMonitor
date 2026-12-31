package com.bd4search.ffliveevidencemonitor

import org.json.JSONArray
import org.json.JSONObject

/**
 * Bounded, validated local archive for user-created HUD screenshot annotations.
 * Rejects corrupt existing data rather than silently replacing the user's history.
 */
object HudAnnotationArchive {
    private const val MAX_ARCHIVES = 1_000
    private const val MAX_ARCHIVE_CHARS = 1_000_000

    fun append(existingJson: String, annotationJson: String): String {
        require(existingJson.length <= MAX_ARCHIVE_CHARS) { "Annotation archive exceeds the size limit" }
        val existing = JSONArray(existingJson)
        require(existing.length() < MAX_ARCHIVES) { "Annotation archive is full; export or clear old annotations first" }
        val annotation = JSONObject(annotationJson)
        validate(annotation)
        val updated = JSONArray(existing.toString()).put(annotation)
        val result = updated.toString()
        require(result.length <= MAX_ARCHIVE_CHARS) { "Annotation archive exceeds the size limit" }
        return result
    }

    fun validate(annotation: JSONObject) {
        require(annotation.optInt("schema_version", -1) == 2) { "Unsupported annotation schema" }
        require(annotation.optString("kind") == "user_annotated_hud_control_bounds") { "Unsupported annotation kind" }
        require(annotation.optString("source_sha256").matches(Regex("[a-fA-F0-9]{64}"))) { "Invalid screenshot SHA-256" }
        require(annotation.optInt("image_width_px", 0) > 0 && annotation.optInt("image_height_px", 0) > 0) {
            "Screenshot dimensions must be positive"
        }
        val regions = annotation.optJSONArray("regions") ?: error("Annotation regions are missing")
        require(regions.length() in 1..32) { "Annotation must contain 1 to 32 regions" }
        val labels = mutableSetOf<String>()
        for (index in 0 until regions.length()) {
            val region = regions.optJSONObject(index) ?: error("Invalid region at index $index")
            val label = region.optString("control_label").trim().lowercase()
            require(label.isNotEmpty() && labels.add(label)) { "Control labels must be non-empty and unique" }
            val rect = NormalizedHudRect(
                region.optDouble("left", Double.NaN).toFloat(),
                region.optDouble("top", Double.NaN).toFloat(),
                region.optDouble("right", Double.NaN).toFloat(),
                region.optDouble("bottom", Double.NaN).toFloat()
            )
            require(rect.isValid()) { "Invalid normalized bounds for $label" }
        }
    }
}
