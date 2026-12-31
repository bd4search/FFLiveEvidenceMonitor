package com.bd4search.ffliveevidencemonitor

import java.io.InputStream
import java.security.MessageDigest

data class ModelArtifactVerification(
    val valid: Boolean,
    val actualSizeBytes: Long,
    val actualSha256: String,
    val reason: String
)

/** Verifies the exact packaged model bytes before any runtime may open them. */
object EvidenceModelArtifactVerifier {
    private const val BUFFER_BYTES = 32 * 1024

    fun verify(input: InputStream, manifest: EvidenceModelManifest): ModelArtifactVerification {
        val manifestErrors = EvidenceModelManifestValidator.validate(manifest)
        if (manifestErrors.isNotEmpty()) {
            return ModelArtifactVerification(false, 0L, "", "Invalid manifest: ${manifestErrors.joinToString(" ")}")
        }

        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_BYTES)
        var total = 0L
        try {
            input.use { stream ->
                while (true) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    if (read == 0) continue
                    total += read.toLong()
                    if (total > EvidenceModelManifestValidator.MAX_PACKAGED_MODEL_BYTES ||
                        total > manifest.sizeBytes
                    ) {
                        return ModelArtifactVerification(false, total, "", "Artifact exceeds the declared or supported size.")
                    }
                    digest.update(buffer, 0, read)
                }
            }
        } catch (failure: Exception) {
            return ModelArtifactVerification(false, total, "", "Artifact read failed: ${failure.javaClass.simpleName}")
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        val valid = total == manifest.sizeBytes && actual.equals(manifest.sha256, ignoreCase = true)
        return ModelArtifactVerification(
            valid, total, actual,
            if (valid) "Artifact size and SHA-256 match the manifest."
            else "Artifact size or SHA-256 does not match the manifest."
        )
    }
}
