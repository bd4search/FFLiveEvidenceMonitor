package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitivityOcrParserTest {
    @Test fun extractsKnownSensitivityLabelsAndValues() {
        val parsed = SensitivityOcrParser.parse(
            "General 95\nRed Dot 88\n2x Scope 80\n4x Scope 72\nSniper Scope 45\nFree Look 60"
        )
        assertEquals(6, parsed.size)
        assertEquals(listOf(95, 88, 80, 72, 45, 60), parsed.map { it.value })
        assertTrue(parsed.all { it.confidence == CandidateConfidence.REVIEW_REQUIRED })
    }

    @Test fun ignoresUnknownLabelsAndPreservesNumericCandidateForUiRangeReview() {
        val parsed = SensitivityOcrParser.parse("Unknown 99\nGeneral 999\nRed Dot 45")
        assertEquals(listOf("general", "red_dot"), parsed.map { it.key })
        assertEquals(listOf(999, 45), parsed.map { it.value })
    }

    @Test fun usesFirstValueAfterLabelNotTrailingUiMaximum() {
        val parsed = SensitivityOcrParser.parse("General 95 / 200")
        assertEquals(95, parsed.single().value)
    }

    @Test fun omitsDuplicateLabelsAsAmbiguous() {
        val parsed = SensitivityOcrParser.parse("General 95\nGeneral 90\nRed Dot 80")
        assertEquals(listOf("red_dot"), parsed.map { it.key })
    }

    @Test fun doesNotInventMissingValues() {
        assertTrue(SensitivityOcrParser.parse("General").isEmpty())
    }
    @Test fun rejectsNegativeAndDecimalValuesInsteadOfSilentlyTruncating() {
        assertTrue(SensitivityOcrParser.parse("General -5").isEmpty())
        assertTrue(SensitivityOcrParser.parse("General 95.5").isEmpty())
    }

    @Test fun rejectsNumbersAttachedToLetters() {
        assertTrue(SensitivityOcrParser.parse("General 95abc").isEmpty())
        assertTrue(SensitivityOcrParser.parse("General abc95").isEmpty())
    }

    @Test fun acceptsValuesOutsideLegacyDefaultRangeForUserSuppliedUiValidation() {
        val parsed = SensitivityOcrParser.parse("General 999")
        assertEquals(999, parsed.single().value)
    }

    @Test fun rejectsValuesBeyondSupportedNumericTokenSize() {
        assertTrue(SensitivityOcrParser.parse("General 10000").isEmpty())
    }

    @Test fun acceptsZeroAndMaximumBoundary() {
        val parsed = SensitivityOcrParser.parse("General 0\nRed Dot 200")
        assertEquals(listOf(0, 200), parsed.map { it.value })
    }

    @Test fun extractsMultipleSettingsFromOneOcrLineWithoutCrossAssigningValues() {
        val parsed = SensitivityOcrParser.parse("General 95   Red Dot 80   2x Scope 70")
        assertEquals(listOf("general", "red_dot", "2x_scope"), parsed.map { it.key })
        assertEquals(listOf(95, 80, 70), parsed.map { it.value })
    }

    @Test fun keepsDuplicateLabelsAmbiguousEvenWhenTheyShareOneLine() {
        val parsed = SensitivityOcrParser.parse("General 95 General 90 Red Dot 80")
        assertEquals(listOf("red_dot"), parsed.map { it.key })
        assertEquals(80, parsed.single().value)
    }

    @Test fun doesNotUseNextLabelValueWhenCurrentLabelHasNoValue() {
        val parsed = SensitivityOcrParser.parse("General Red Dot 80")
        assertEquals(listOf("red_dot"), parsed.map { it.key })
        assertEquals(80, parsed.single().value)
    }

    @Test fun retainsOriginalLineForHumanReview() {
        val source = "General: 95 / 200"
        assertEquals(source, SensitivityOcrParser.parse(source).single().sourceLine)
    }

}
