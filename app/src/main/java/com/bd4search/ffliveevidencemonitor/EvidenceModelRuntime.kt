package com.bd4search.ffliveevidencemonitor

import android.content.Context
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter

data class EvidencePrediction(val label: String, val confidence: Double)

interface EvidenceModelRuntime : AutoCloseable {
    /** Input is normalized RGB float32 NHWC tensor data in native byte order. */
    fun classify(input: ByteBuffer): List<EvidencePrediction>
}

class TensorFlowLiteEvidenceRuntime private constructor(
    private val interpreter: Interpreter,
    private val labels: List<String>
) : EvidenceModelRuntime {
    override fun classify(input: ByteBuffer): List<EvidencePrediction> {
        require(input.isDirect) { "Input tensor must be a direct ByteBuffer." }
        require(input.order() == ByteOrder.nativeOrder()) { "Input tensor must use native byte order." }
        val inputTensor = interpreter.getInputTensor(0)
        require(inputTensor.dataType() == DataType.FLOAT32) { "Only FLOAT32 input models are supported." }
        val expectedShape = inputTensor.shape()
        require(expectedShape.contentEquals(intArrayOf(1, inputTensor.shape()[1], inputTensor.shape()[2], 3))) {
            "Model input must be [1,height,width,3] RGB."
        }
        require(input.remaining() == inputTensor.numBytes()) { "Input tensor byte count does not match the model." }

        val outputTensor = interpreter.getOutputTensor(0)
        require(outputTensor.dataType() == DataType.FLOAT32) { "Only FLOAT32 output models are supported." }
        require(outputTensor.numElements() == labels.size) { "Output count does not match manifest labels." }
        val output = ByteBuffer.allocateDirect(outputTensor.numBytes()).order(ByteOrder.nativeOrder())
        interpreter.run(input, output)
        output.rewind()
        val logits = FloatArray(labels.size) { output.float }
        require(logits.all { it.isFinite() }) { "Model output contains non-finite values." }
        val max = logits.maxOrNull() ?: 0f
        val exps = logits.map { kotlin.math.exp((it - max).toDouble()) }
        val total = exps.sum()
        require(total.isFinite() && total > 0.0) { "Model output cannot be normalized." }
        return labels.indices.map { EvidencePrediction(labels[it], exps[it] / total) }
            .sortedByDescending { it.confidence }
    }

    override fun close() = interpreter.close()

    companion object {
        fun open(modelFile: File, manifest: EvidenceModelManifest): TensorFlowLiteEvidenceRuntime {
            require(manifest.format == EvidenceModelFormat.TFLITE) { "This adapter supports TFLite manifests only." }
            val interpreter = Interpreter(modelFile, Interpreter.Options().setNumThreads(1))
            try {
                val inputShape = interpreter.getInputTensor(0).shape()
                require(inputShape.contentEquals(intArrayOf(1, manifest.inputHeight, manifest.inputWidth, 3))) {
                    "Model input shape does not match the manifest."
                }
                require(interpreter.getInputTensor(0).dataType() == DataType.FLOAT32) {
                    "Model input must be FLOAT32."
                }
                require(interpreter.getOutputTensor(0).numElements() == manifest.labels.size) {
                    "Model output count does not match manifest labels."
                }
                require(interpreter.getOutputTensor(0).dataType() == DataType.FLOAT32) {
                    "Model output must be FLOAT32."
                }
                return TensorFlowLiteEvidenceRuntime(interpreter, manifest.labels)
            } catch (failure: Throwable) {
                interpreter.close()
                throw failure
            }
        }
    }
}

/**
 * Copies, verifies and opens one model in app-private cache. The verified copy,
 * not the caller's mutable source, is passed to the interpreter.
 */
object EvidenceModelRuntimeLoader {
    fun load(
        context: Context,
        source: InputStream,
        manifest: EvidenceModelManifest,
        device: EvidenceModelDevice
    ): EvidenceModelRuntime {
        val readiness = EvidenceModelManifestValidator.readiness(manifest, device)
        check(readiness.state == ModelReadinessState.READY) { readiness.reason }
        check(manifest.format == EvidenceModelFormat.TFLITE) { "No runtime adapter is installed for this model format." }

        val file = File.createTempFile("ai4ffbd-model-", ".tflite", context.cacheDir)
        try {
            source.use { input -> file.outputStream().use { output -> input.copyTo(output, 32 * 1024) } }
            val verification = file.inputStream().use { EvidenceModelArtifactVerifier.verify(it, manifest) }
            check(verification.valid) { verification.reason }
            return TensorFlowLiteEvidenceRuntime.open(file, manifest).also {
                // Interpreter owns its mapped model; keep file until runtime closes.
            }.let { runtime -> DeletingRuntime(runtime, file) }
        } catch (failure: Throwable) {
            file.delete()
            throw failure
        }
    }

    private class DeletingRuntime(
        private val delegate: EvidenceModelRuntime,
        private val file: File
    ) : EvidenceModelRuntime {
        override fun classify(input: ByteBuffer): List<EvidencePrediction> = delegate.classify(input)
        override fun close() {
            try { delegate.close() } finally { file.delete() }
        }
    }
}
