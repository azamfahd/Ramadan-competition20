package com.example.updates

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionComparatorTest {
    @Test
    fun comparesNumericSegmentsInsteadOfLexicographicText() {
        assertTrue(isRemoteVersionNewer("1.0.10", "1.0.9"))
        assertFalse(isRemoteVersionNewer("1.0.9", "1.0.10"))
        assertFalse(isRemoteVersionNewer("1.0.6", "1.0.6"))
    }

    @Test
    fun handlesDifferentSegmentCounts() {
        assertTrue(isRemoteVersionNewer("1.1", "1.0.99"))
        assertFalse(isRemoteVersionNewer("1.0.0", "1.0"))
    }
}
