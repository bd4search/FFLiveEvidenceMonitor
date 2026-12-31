package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.assertTrue
import org.junit.Test

class HudAnnotationBatchValidatorTest {
    private val valid = NormalizedHudRect(0.1f, 0.2f, 0.3f, 0.4f)

    @Test fun acceptsMultipleDistinctControlRegions() {
        val regions = listOf(
            HudControlRegion("Fire Button", valid),
            HudControlRegion("Joystick", NormalizedHudRect(0.4f, 0.5f, 0.7f, 0.8f))
        )
        assertTrue(HudAnnotationBatchValidator.validate(regions).isEmpty())
    }

    @Test fun rejectsEmptyBatch() {
        assertTrue(HudAnnotationBatchValidator.validate(emptyList()).isNotEmpty())
    }

    @Test fun rejectsDuplicateLabelsIgnoringCaseAndWhitespace() {
        val regions = listOf(
            HudControlRegion("Fire Button", valid),
            HudControlRegion(" fire button ", valid)
        )
        assertTrue(HudAnnotationBatchValidator.validate(regions).any { it.contains("unique") })
    }

    @Test fun rejectsInvalidBoundsAndBlankLabels() {
        val regions = listOf(
            HudControlRegion(" ", valid),
            HudControlRegion("Joystick", NormalizedHudRect(-0.1f, 0f, 0.2f, 0.3f))
        )
        val issues = HudAnnotationBatchValidator.validate(regions)
        assertTrue(issues.any { it.contains("label") })
        assertTrue(issues.any { it.contains("bounds") })
    }

    @Test fun capsAnnotationCount() {
        val regions = (1..33).map { HudControlRegion("Control $it", valid) }
        assertTrue(HudAnnotationBatchValidator.validate(regions).any { it.contains("32") })
    }
}
