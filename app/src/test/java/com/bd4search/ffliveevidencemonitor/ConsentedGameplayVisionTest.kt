package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.*
import org.junit.Test

class ConsentedGameplayVisionTest {
    private fun frame(id: String = "frame-1", session: String = "session-1") =
        FrameEvidenceRef(id, session, 1000L, "screen_evidence/$session/$id.jpg")

    @Test fun rejectsEmptyOrMismatchedFrameBatch() {
        val empty = VisionBatchInput("session-1", emptyList(), "Xiaomi", FreeFireEdition.FREE_FIRE, "1")
        assertTrue(VisionContractValidator.validate(empty).any { it.contains("At least one") })

        val mismatch = VisionBatchInput("session-1", listOf(frame(session = "other")), "Xiaomi", FreeFireEdition.FREE_FIRE, "1")
        assertTrue(VisionContractValidator.validate(mismatch).any { it.contains("belong") })
    }

    @Test fun acceptsValidConsentedFrameBatchMetadata() {
        val input = VisionBatchInput("session-1", listOf(frame()), "Xiaomi 22111317I", FreeFireEdition.FREE_FIRE_MAX, "1")
        assertTrue(VisionContractValidator.validate(input).isEmpty())
    }

    @Test fun rejectsDuplicateFrameIds() {
        val input = VisionBatchInput("session-1", listOf(frame(), frame()), "Xiaomi", FreeFireEdition.FREE_FIRE, "1")
        assertTrue(VisionContractValidator.validate(input).any { it.contains("unique") })
    }

    @Test fun visualEventsMustReferenceKnownFramesAndValidConfidence() {
        val event = VisualEventCandidate(
            VisualEventKind.CROSSHAIR_TARGET_RELATION,
            VisualRegion.ABOVE_TARGET,
            VisibleTargetZone.HEAD_REGION,
            0.8f,
            listOf("missing"),
            "test-model-0",
            "Example candidate only"
        )
        assertTrue(VisionContractValidator.validateEvent(event, setOf("frame-1")).any { it.contains("Unknown") })
    }

    @Test fun uncertainEventsCannotClaimHighConfidence() {
        val event = VisualEventCandidate(
            VisualEventKind.FRAME_UNREADABLE,
            VisualRegion.UNCERTAIN,
            VisibleTargetZone.UNKNOWN,
            0.9f,
            listOf("frame-1"),
            "test-model-0",
            null
        )
        assertTrue(VisionContractValidator.validateEvent(event, setOf("frame-1")).any { it.contains("uncertain") })
    }
}
