package com.bd4search.ffliveevidencemonitor

/**
 * Metadata contract for an optional, locally packaged read-only evidence model.
 * This is a validation/readiness gate only: it does not train, download, or execute a model.
 */
enum class EvidenceModelTask { SCREENSHOT_SCENE_CLASSIFICATION, HUD_REGION_CLASSIFICATION }
enum class EvidenceModelFormat { TFLITE, ONNX }

data class EvidenceModelManifest(
    val modelId: String,
    val version: String,
    val task: EvidenceModelTask,
    val format: EvidenceModelFormat,
    val sha256: String,
    val sizeBytes: Long,
    val inputWidth: Int,
    val inputHeight: Int,
    val labels: List<String>,
    val minimumAndroidApi: Int,
    val maximumAndroidApi: Int? = null
)

data class EvidenceModelDevice(
    val androidApi: Int,
    val availableMemoryBytes: Long,
    val freeStorageBytes: Long,
    val severeThermal: Boolean,
    val userConsented: Boolean
)

enum class ModelReadinessState { READY, NOT_CONSENTED, INVALID_MANIFEST, UNSUPPORTED_DEVICE, INSUFFICIENT_RESOURCES, THERMAL_PAUSE }

data class ModelReadiness(
    val state: ModelReadinessState,
    val reason: String
)

object EvidenceModelManifestValidator {
    const val MAX_PACKAGED_MODEL_BYTES = 150L * 1024L * 1024L
    const val MIN_RUNTIME_MEMORY_BYTES = 256L * 1024L * 1024L
    private val digestPattern = Regex("[a-fA-F0-9]{64}")
    private val versionPattern = Regex("[0-9]+\\.[0-9]+\\.[0-9]+")

    fun validate(manifest: EvidenceModelManifest): List<String> = buildList {
        if (!manifest.modelId.matches(Regex("[a-z0-9][a-z0-9._-]{2,63}"))) add("Model ID is invalid.")
        if (!versionPattern.matches(manifest.version)) add("Model version must use semantic major.minor.patch form.")
        if (!digestPattern.matches(manifest.sha256)) add("Model SHA-256 is invalid.")
        if (manifest.sizeBytes !in 1..MAX_PACKAGED_MODEL_BYTES) add("Model size is outside the packaged-model limit.")
        if (manifest.inputWidth !in 32..2048 || manifest.inputHeight !in 32..2048) add("Model input dimensions are outside supported bounds.")
        if (manifest.labels.isEmpty() || manifest.labels.size > 128) add("Model must define between 1 and 128 labels.")
        if (manifest.labels.any { it.isBlank() || it.length > 80 }) add("Model labels must be non-empty and at most 80 characters.")
        if (manifest.labels.map { it.trim().lowercase() }.distinct().size != manifest.labels.size) add("Model labels must be unique.")
        if (manifest.minimumAndroidApi < 23) add("Minimum Android API cannot be below the app minimum.")
        if (manifest.maximumAndroidApi != null && manifest.maximumAndroidApi < manifest.minimumAndroidApi) add("Maximum Android API cannot be below minimum API.")
    }

    fun readiness(manifest: EvidenceModelManifest, device: EvidenceModelDevice): ModelReadiness {
        val errors = validate(manifest)
        if (errors.isNotEmpty()) return ModelReadiness(ModelReadinessState.INVALID_MANIFEST, errors.joinToString(" "))
        if (!device.userConsented) return ModelReadiness(ModelReadinessState.NOT_CONSENTED, "Model analysis requires explicit user consent.")
        if (device.severeThermal) return ModelReadiness(ModelReadinessState.THERMAL_PAUSE, "On-device analysis is paused during severe thermal conditions.")
        if (device.androidApi < manifest.minimumAndroidApi ||
            (manifest.maximumAndroidApi != null && device.androidApi > manifest.maximumAndroidApi)
        ) return ModelReadiness(ModelReadinessState.UNSUPPORTED_DEVICE, "This model does not support the current Android API level.")
        if (device.availableMemoryBytes < MIN_RUNTIME_MEMORY_BYTES ||
            device.freeStorageBytes < manifest.sizeBytes
        ) return ModelReadiness(ModelReadinessState.INSUFFICIENT_RESOURCES, "Available memory or storage is below the model readiness threshold.")
        return ModelReadiness(ModelReadinessState.READY, "Manifest and current device resource checks passed; model integrity and runtime compatibility must still be verified before execution.")
    }
}
