package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.*
import org.junit.Test

class EvidenceModelManifestValidatorTest {
    private fun manifest() = EvidenceModelManifest(
        modelId = "ai4ffbd.scene.v1",
        version = "1.0.0",
        task = EvidenceModelTask.SCREENSHOT_SCENE_CLASSIFICATION,
        format = EvidenceModelFormat.TFLITE,
        sha256 = "a".repeat(64),
        sizeBytes = 8L * 1024L * 1024L,
        inputWidth = 224,
        inputHeight = 224,
        labels = listOf("menu", "gameplay", "results"),
        minimumAndroidApi = 23
    )

    private fun device(consent: Boolean = true, thermal: Boolean = false) = EvidenceModelDevice(
        androidApi = 34,
        availableMemoryBytes = 1024L * 1024L * 1024L,
        freeStorageBytes = 2L * 1024L * 1024L * 1024L,
        severeThermal = thermal,
        userConsented = consent
    )

    @Test fun validManifestPassesValidation() {
        assertTrue(EvidenceModelManifestValidator.validate(manifest()).isEmpty())
    }

    @Test fun invalidDigestSizeDimensionsAndDuplicateLabelsAreRejected() {
        val invalid = manifest().copy(
            sha256 = "not-a-digest",
            sizeBytes = EvidenceModelManifestValidator.MAX_PACKAGED_MODEL_BYTES + 1,
            inputWidth = 12,
            labels = listOf("gameplay", " Gameplay ")
        )
        val errors = EvidenceModelManifestValidator.validate(invalid)
        assertTrue(errors.any { it.contains("SHA-256") })
        assertTrue(errors.any { it.contains("size") })
        assertTrue(errors.any { it.contains("dimensions") })
        assertTrue(errors.any { it.contains("unique") })
    }

    @Test fun readinessRequiresConsentAndPausesForSevereThermal() {
        assertEquals(ModelReadinessState.NOT_CONSENTED, EvidenceModelManifestValidator.readiness(manifest(), device(consent = false)).state)
        assertEquals(ModelReadinessState.THERMAL_PAUSE, EvidenceModelManifestValidator.readiness(manifest(), device(thermal = true)).state)
    }

    @Test fun readinessRejectsUnsupportedApiAndInsufficientResources() {
        val oldDevice = device().copy(androidApi = 22)
        assertEquals(ModelReadinessState.UNSUPPORTED_DEVICE, EvidenceModelManifestValidator.readiness(manifest(), oldDevice).state)
        val lowMemory = device().copy(availableMemoryBytes = 64L * 1024L * 1024L)
        assertEquals(ModelReadinessState.INSUFFICIENT_RESOURCES, EvidenceModelManifestValidator.readiness(manifest(), lowMemory).state)
    }

    @Test fun readyStateDoesNotClaimModelIntegrityOrExecution() {
        val result = EvidenceModelManifestValidator.readiness(manifest(), device())
        assertEquals(ModelReadinessState.READY, result.state)
        assertTrue(result.reason.contains("integrity"))
    }
}
