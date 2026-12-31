package com.bd4search.ffliveevidencemonitor

import java.nio.ByteBuffer

sealed interface EvidenceInferenceResult {
    data class Success(val predictions: List<EvidencePrediction>) : EvidenceInferenceResult
    data class Rejected(val reason: String) : EvidenceInferenceResult
    data class Failed(val reason: String) : EvidenceInferenceResult
}

/** Owns a consented runtime and re-checks device gates before each inference. */
class EvidenceModelOrchestrator(
    private val manifest: EvidenceModelManifest,
    private val runtime: EvidenceModelRuntime
) : AutoCloseable {
    @Volatile private var closed = false

    fun infer(input: ByteBuffer, device: EvidenceModelDevice): EvidenceInferenceResult {
        if (closed) return EvidenceInferenceResult.Rejected("Model runtime is closed.")
        val readiness = EvidenceModelManifestValidator.readiness(manifest, device)
        if (readiness.state != ModelReadinessState.READY) {
            return EvidenceInferenceResult.Rejected(readiness.reason)
        }
        return try {
            val predictions = runtime.classify(input)
            if (predictions.isEmpty() ||
                predictions.any { it.label !in manifest.labels || !it.confidence.isFinite() || it.confidence !in 0.0..1.0 } ||
                predictions.map { it.label }.distinct().size != predictions.size
            ) {
                EvidenceInferenceResult.Failed("Runtime returned invalid or duplicate class predictions.")
            } else {
                EvidenceInferenceResult.Success(predictions.sortedByDescending { it.confidence })
            }
        } catch (failure: Exception) {
            EvidenceInferenceResult.Failed("Local inference failed: ${failure.javaClass.simpleName}")
        }
    }

    override fun close() {
        if (!closed) {
            synchronized(this) {
                if (!closed) {
                    closed = true
                    runtime.close()
                }
            }
        }
    }
}
