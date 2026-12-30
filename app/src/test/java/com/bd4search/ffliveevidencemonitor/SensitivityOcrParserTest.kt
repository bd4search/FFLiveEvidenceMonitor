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

    @Test fun ignoresUnknownLabelsAndOutOfRangeValues() {
        val parsed = SensitivityOcrParser.parse("Unknown 99\nGeneral 999\nRed Dot 45")
        assertEquals(listOf("red_dot"), parsed.map { it.key })
    }

    @Test fun usesFirstValueAfterLabelNotTrailingUiMaximum() {
        val parsed = SensitivityOcrParser.parse("General 95 / 200")
        assertEquals(95, parsed.single().value)
    }

    @Test fun omitsDuplicateLabelsAsAmbiguous() {
        val parsed = SensitivityOcrParser.parse("General 95\\nGeneral 90\\nRed Dot 80")
        assertEquals(listOf("red_dot"), parsed.map { it.key })
    }

    @Test fun doesNotInventMissingValues() {
        assertTrue(SensitivityOcrParser.parse("General").isEmpty())
    }
}
