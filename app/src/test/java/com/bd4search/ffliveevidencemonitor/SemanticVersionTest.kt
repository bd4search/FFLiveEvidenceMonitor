package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.*
import org.junit.Test

class SemanticVersionTest {
    @Test fun comparesNumericComponentsNotLexicographically() {
        assertTrue(SemanticVersion.compare("v0.10.0", "0.9.9")!! > 0)
        assertTrue(SemanticVersion.compare("1.0.0", "0.99.99")!! > 0)
    }

    @Test fun recognizesEqualVersionsWithOptionalTagPrefixAndSuffix() {
        assertEquals(0, SemanticVersion.compare("v1.2.3", "1.2.3-debug"))
    }

    @Test fun returnsNullForUnsupportedVersions() {
        assertNull(SemanticVersion.compare("latest", "1.0.0"))
        assertNull(SemanticVersion.compare("1.0", "1.0.0"))
    }

    @Test fun comparesPatchVersions() {
        assertTrue(SemanticVersion.compare("1.0.2", "1.0.1")!! > 0)
        assertTrue(SemanticVersion.compare("1.0.0", "1.0.1")!! < 0)
    }
}
