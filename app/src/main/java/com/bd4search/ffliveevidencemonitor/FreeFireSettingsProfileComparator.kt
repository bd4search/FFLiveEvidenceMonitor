package com.bd4search.ffliveevidencemonitor

data class ProfileSettingDifference(
    val key: String,
    val firstValue: Int?,
    val secondValue: Int?,
    val firstRange: IntRange?,
    val secondRange: IntRange?,
    val status: ProfileComparisonStatus
)

enum class ProfileComparisonStatus { SAME, DIFFERENT, ONLY_IN_FIRST, ONLY_IN_SECOND }

data class FreeFireProfileComparison(
    val firstProfileId: String,
    val secondProfileId: String,
    val compatibleContext: Boolean,
    val contextNotes: List<String>,
    val differences: List<ProfileSettingDifference>
)

/**
 * Descriptive comparison only. It does not predict aim quality or recommend a setting.
 * Setting names are matched case-insensitively; values are never normalized across games.
 */
object FreeFireSettingsProfileComparator {
    fun compare(first: FreeFireSettingsProfile, second: FreeFireSettingsProfile): FreeFireProfileComparison {
        val notes = buildList {
            if (first.edition != second.edition) add("Different game editions")
            if (first.gameVersion != second.gameVersion) add("Different or unknown game versions")
            if (!first.deviceManufacturer.equals(second.deviceManufacturer, true) ||
                !first.deviceModel.equals(second.deviceModel, true)) add("Different device models")
            if (first.androidApiLevel != second.androidApiLevel) add("Different Android API levels")
            if (first.displayWidthPx != second.displayWidthPx || first.displayHeightPx != second.displayHeightPx) {
                add("Different display dimensions")
            }
        }
        val firstMap = first.settings.associateBy { it.key.trim().lowercase() }
        val secondMap = second.settings.associateBy { it.key.trim().lowercase() }
        val keys = (firstMap.keys + secondMap.keys).toSortedSet()
        val rows = keys.map { key ->
            val a = firstMap[key]
            val b = secondMap[key]
            val status = when {
                a == null -> ProfileComparisonStatus.ONLY_IN_SECOND
                b == null -> ProfileComparisonStatus.ONLY_IN_FIRST
                a.value == b.value && a.minimum == b.minimum && a.maximum == b.maximum -> ProfileComparisonStatus.SAME
                else -> ProfileComparisonStatus.DIFFERENT
            }
            ProfileSettingDifference(
                key = a?.key ?: b!!.key,
                firstValue = a?.value,
                secondValue = b?.value,
                firstRange = a?.let { it.minimum..it.maximum },
                secondRange = b?.let { it.minimum..it.maximum },
                status = status
            )
        }
        return FreeFireProfileComparison(
            firstProfileId = first.profileId,
            secondProfileId = second.profileId,
            compatibleContext = notes.isEmpty(),
            contextNotes = notes,
            differences = rows
        )
    }
}
