package com.bd4search.ffliveevidencemonitor

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class EvidenceModelOrchestratorTest {
    private class FakeRuntime : EvidenceModelRuntime {
        var closed = false
        var calls = 0
        override fun classify(input: ByteBuffer): List<EvidencePrediction> {
            calls++
            return listOf(EvidencePrediction("gameplay", 0.8), EvidencePrediction("menu", 0.2))
        }
        override fun close() { closed = true }
    }

    private fun manifest() = EvidenceModelManifest(
        "ai4ffbd.scene.test", "1.0.0", EvidenceModelTask.SCREENSHOT_SCENE_CLASSIFICATION,
        EvidenceModelFormat.TFLITE, "a".repeat(64), 1024, 224, 224,
        listOf("menu", "gameplay"), 23
    )

    private fun device(consent: Boolean = true, thermal: Boolean = false) = EvidenceModelDevice(
        34, 1024L * 1024L * 1024L, 1024L * 1024L * 1024L, thermal, consent
    )

    @Test fun inferenceRequiresFreshConsentAndHealthyThermalState() {
        val runtime = FakeRuntime()
        val orchestrator = EvidenceModelOrchestrator(manifest(), runtime)
        val input = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder())
        assertTrue(orchestrator.infer(input, device(consent = false)) is EvidenceInferenceResult.Rejected)
        assertTrue(orchestrator.infer(input, device(thermal = true)) is EvidenceInferenceResult.Rejected)
        assertEquals(0, runtime.calls)
        orchestrator.close()
    }

    @Test fun validInferenceIsSortedAndRuntimeIsClosed() {
        val runtime = FakeRuntime()
        val orchestrator = EvidenceModelOrchestrator(manifest(), runtime)
        val result = orchestrator.infer(
            ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder()), device()
        )
        assertTrue(result is EvidenceInferenceResult.Success)
        assertEquals("gameplay", (result as EvidenceInferenceResult.Success).predictions.first().label)
        orchestrator.close()
        assertTrue(runtime.closed)
        assertTrue(orchestrator.infer(ByteBuffer.allocateDirect(1), device()) is EvidenceInferenceResult.Rejected)
    }
}
