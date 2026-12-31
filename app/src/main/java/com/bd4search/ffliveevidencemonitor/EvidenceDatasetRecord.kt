package com.bd4search.ffliveevidencemonitor

/** Metadata only: the record never embeds screenshot pixels or private game data. */
enum class EvidenceDatasetSplit { TRAIN, VALIDATION, TEST }

data class EvidenceDatasetRecord(
    val sampleId: String,
    val sourceSha256: String,
    val label: String,
    val split: EvidenceDatasetSplit,
    val createdAtUtcMs: Long,
    val userConsented: Boolean,
    val annotationVersion: String,
    val annotator: String
)

data class EvidenceDatasetValidation(
    val valid: Boolean,
    val errors: List<String>
)

object EvidenceDatasetValidator {
    private val idPattern = Regex("[A-Za-z0-9._-]{3,80}")
    private val digestPattern = Regex("[a-fA-F0-9]{64}")

    fun validate(record: EvidenceDatasetRecord, allowedLabels: Set<String>): EvidenceDatasetValidation {
        val errors = buildList {
            if (!idPattern.matches(record.sampleId)) add("Sample ID is invalid.")
            if (!digestPattern.matches(record.sourceSha256)) add("Source SHA-256 is invalid.")
            if (record.label !in allowedLabels) add("Label is not declared by the model manifest.")
            if (record.createdAtUtcMs <= 0L) add("Creation timestamp must be positive.")
            if (!record.userConsented) add("Dataset sample requires explicit user consent.")
            if (record.annotationVersion.isBlank() || record.annotationVersion.length > 40) add("Annotation version is invalid.")
            if (record.annotator.isBlank() || record.annotator.length > 80) add("Annotator identifier is invalid.")
        }
        return EvidenceDatasetValidation(errors.isEmpty(), errors)
    }

    fun validateCollection(records: List<EvidenceDatasetRecord>, allowedLabels: Set<String>): EvidenceDatasetValidation {
        val errors = mutableListOf<String>()
        if (records.isEmpty()) errors += "Dataset must contain at least one labelled sample."
        if (records.map { it.sampleId }.distinct().size != records.size) errors += "Sample IDs must be unique."
        if (records.map { it.sourceSha256.lowercase() }.distinct().size != records.size) {
            errors += "Duplicate source images are not allowed in one dataset manifest."
        }
        records.forEachIndexed { index, record ->
            validate(record, allowedLabels).errors.forEach { errors += "Sample $index: $it" }
        }
        val splits = records.map { it.split }.toSet()
        if (EvidenceDatasetSplit.TRAIN !in splits) errors += "Training split is missing."
        if (EvidenceDatasetSplit.VALIDATION !in splits) errors += "Validation split is missing."
        if (EvidenceDatasetSplit.TEST !in splits) errors += "Held-out test split is missing."
        return EvidenceDatasetValidation(errors.isEmpty(), errors)
    }
}
