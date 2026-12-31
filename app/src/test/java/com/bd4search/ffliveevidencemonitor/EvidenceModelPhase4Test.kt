package com.bd4search.ffliveevidencemonitor

import java.io.ByteArrayInputStream
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test

class EvidenceModelPhase4Test {
    private fun manifest(bytes: ByteArray): EvidenceModelManifest {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
        return EvidenceModelManifest(
            modelId = "ai4ffbd.scene.test", version = "1.0.0",
            task = EvidenceModelTask.SCREENSHOT_SCENE_CLASSIFICATION,
            format = EvidenceModelFormat.TFLITE, sha256 = digest,
            sizeBytes = bytes.size.toLong(), inputWidth = 224, inputHeight = 224,
            labels = listOf("menu", "gameplay"), minimumAndroidApi = 23
        )
    }

    @Test fun artifactVerifierAcceptsExactBytesAndRejectsTampering() {
        val original = "model-bytes-for-test".toByteArray()
        val manifest = manifest(original)
        assertTrue(EvidenceModelArtifactVerifier.verify(ByteArrayInputStream(original), manifest).valid)
        val tampered = "model-bytes-was-changed".toByteArray()
        assertFalse(EvidenceModelArtifactVerifier.verify(ByteArrayInputStream(tampered), manifest).valid)
    }

    @Test fun artifactVerifierRejectsTruncatedArtifact() {
        val original = "complete-model".toByteArray()
        val manifest = manifest(original)
        val truncated = original.copyOf(original.size - 2)
        assertFalse(EvidenceModelArtifactVerifier.verify(ByteArrayInputStream(truncated), manifest).valid)
    }

    @Test fun datasetRequiresConsentDeclaredLabelAndValidProvenance() {
        val record = EvidenceDatasetRecord(
            "sample-001", "b".repeat(64), "gameplay", EvidenceDatasetSplit.TRAIN,
            1_735_689_600_000L, true, "annotation-v1", "user-confirmed"
        )
        assertTrue(EvidenceDatasetValidator.validate(record, setOf("menu", "gameplay")).valid)
        assertFalse(EvidenceDatasetValidator.validate(record.copy(userConsented = false), setOf("menu", "gameplay")).valid)
        assertFalse(EvidenceDatasetValidator.validate(record.copy(label = "unknown"), setOf("menu", "gameplay")).valid)
    }

    @Test fun datasetCollectionRequiresAllSplitsAndUniqueSources() {
        val common = EvidenceDatasetRecord(
            "sample-001", "c".repeat(64), "gameplay", EvidenceDatasetSplit.TRAIN,
            1_735_689_600_000L, true, "annotation-v1", "user-confirmed"
        )
        assertFalse(EvidenceDatasetValidator.validateCollection(listOf(common), setOf("menu", "gameplay")).valid)
        val complete = listOf(
            common,
            common.copy(sampleId = "sample-002", sourceSha256 = "d".repeat(64), split = EvidenceDatasetSplit.VALIDATION),
            common.copy(sampleId = "sample-003", sourceSha256 = "e".repeat(64), split = EvidenceDatasetSplit.TEST)
        )
        assertTrue(EvidenceDatasetValidator.validateCollection(complete, setOf("menu", "gameplay")).valid)
    }

    @Test fun evaluatorReportsMacroMetricsAndRequiresEveryClassInTestSet() {
        val result = EvidenceModelEvaluator.evaluate(
            labels = listOf("menu", "gameplay"),
            actual = listOf("menu", "menu", "gameplay", "gameplay"),
            predicted = listOf("menu", "menu", "gameplay", "menu"),
            minimumMacroF1 = 0.50
        )
        assertEquals(4, result.sampleCount)
        assertEquals(0.75, result.accuracy, 0.0001)
        assertEquals(2, result.perClass.size)
        assertTrue(result.passed)
        assertTrue(result.limitations.isNotEmpty())
    }

    @Test fun evaluatorFailsWhenADeclaredClassIsAbsentFromHeldOutSet() {
        val result = EvidenceModelEvaluator.evaluate(
            labels = listOf("menu", "gameplay"),
            actual = listOf("menu", "menu"),
            predicted = listOf("menu", "menu")
        )
        assertFalse(result.passed)
        assertTrue(result.limitations.any { it.contains("no held-out") })
    }
}
