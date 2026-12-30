package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NormalizedHudRectTest {
    @Test fun acceptsNormalizedPositiveRectangle() {
        assertTrue(NormalizedHudRect(0.1f, 0.2f, 0.4f, 0.5f).isValid())
    }

    @Test fun rejectsCoordinatesOutsideImage() {
        assertFalse(NormalizedHudRect(-0.1f, 0.2f, 0.4f, 0.5f).isValid())
        assertFalse(NormalizedHudRect(0.1f, 0.2f, 1.1f, 0.5f).isValid())
    }

    @Test fun rejectsEmptyOrTinyRectangle() {
        assertFalse(NormalizedHudRect(0.4f, 0.2f, 0.4f, 0.5f).isValid())
        assertFalse(NormalizedHudRect(0.4f, 0.2f, 0.402f, 0.5f).isValid())
    }

    @Test fun rejectsNonFiniteCoordinates() {
        assertFalse(NormalizedHudRect(Float.NaN, 0.2f, 0.4f, 0.5f).isValid())
        assertFalse(NormalizedHudRect(0.1f, 0.2f, Float.POSITIVE_INFINITY, 0.5f).isValid())
    }
}
