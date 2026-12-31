package com.bd4search.ffliveevidencemonitor

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HudAnnotationArchiveTest {
    private fun annotation(label: String = "Fire Button") = JSONObject().apply {
        put("schema_version", 2)
        put("kind", "user_annotated_hud_control_bounds")
        put("source_sha256", "a".repeat(64))
        put("image_width_px", 1080)
        put("image_height_px", 2400)
        put("saved_at_utc_ms", 1234L)
        put("review_required", true)
        put("regions", JSONArray().put(JSONObject().apply {
            put("control_label", label)
            put("left", 0.1); put("top", 0.2); put("right", 0.3); put("bottom", 0.4)
        }))
    }

    @Test fun appendsValidatedAnnotationWithoutChangingExistingEntries() {
        val first = HudAnnotationArchive.append("[]", annotation().toString())
        val second = HudAnnotationArchive.append(first, annotation("Joystick").toString())
        assertEquals(2, JSONArray(second).length())
        assertEquals("Fire Button", JSONArray(second).getJSONObject(0)
            .getJSONArray("regions").getJSONObject(0).getString("control_label"))
    }

    @Test fun rejectsCorruptExistingArchiveInsteadOfDiscardingHistory() {
        assertThrows(Exception::class.java) {
            HudAnnotationArchive.append("{broken", annotation().toString())
        }
    }

    @Test fun rejectsInvalidScreenshotFingerprintAndDimensions() {
        val badHash = annotation().put("source_sha256", "not-a-hash")
        assertThrows(IllegalArgumentException::class.java) { HudAnnotationArchive.validate(badHash) }
        val badSize = annotation().put("image_width_px", 0)
        assertThrows(IllegalArgumentException::class.java) { HudAnnotationArchive.validate(badSize) }
    }

    @Test fun rejectsDuplicateLabelsAndInvalidBounds() {
        val duplicate = annotation()
        duplicate.put("regions", JSONArray().put(
            JSONObject().put("control_label", "Fire").put("left", 0.1).put("top", 0.1).put("right", 0.4).put("bottom", 0.4)
        ).put(
            JSONObject().put("control_label", " fire ").put("left", 0.5).put("top", 0.5).put("right", 0.8).put("bottom", 0.8)
        ))
        assertThrows(IllegalArgumentException::class.java) { HudAnnotationArchive.validate(duplicate) }
        val invalidBounds = annotation()
        invalidBounds.getJSONArray("regions").getJSONObject(0).put("right", 1.2)
        assertThrows(IllegalArgumentException::class.java) { HudAnnotationArchive.validate(invalidBounds) }
    }

    @Test fun rejectsUnsupportedSchemaAndEmptyRegions() {
        assertThrows(IllegalArgumentException::class.java) {
            HudAnnotationArchive.validate(annotation().put("schema_version", 1))
        }
        assertThrows(IllegalArgumentException::class.java) {
            HudAnnotationArchive.validate(annotation().put("regions", JSONArray()))
        }
    }
}
