package com.example.domain.scoring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringRulesTest {

    @Test
    fun `S1 correct points are positive`() {
        assertTrue(ScoringRules.S1_CORRECT_CONTESTANT > 0)
        assertTrue(ScoringRules.S1_CORRECT_TEAM > 0)
    }

    @Test
    fun `S1 wrong points are negative`() {
        assertTrue(ScoringRules.S1_WRONG_CONTESTANT < 0)
        assertTrue(ScoringRules.S1_WRONG_TEAM < 0)
    }

    @Test
    fun `S2 values match spec`() {
        assertEquals(1, ScoringRules.S2_CORRECT_CONTESTANT)
        assertEquals(1, ScoringRules.S2_CORRECT_TEAM)
        assertEquals(-1, ScoringRules.S2_WRONG_CONTESTANT)
        assertEquals(-1, ScoringRules.S2_WRONG_TEAM)
        assertEquals(4, ScoringRules.S2_FULL_SESSION_BONUS)
        assertEquals(-3, ScoringRules.S2_FULL_SESSION_PENALTY)
    }

    @Test
    fun `S3 S5 S6 S9 values match spec`() {
        assertEquals(3, ScoringRules.S3_CORRECT_POINTS)
        assertEquals(3, ScoringRules.S3_WRONG_TRANSFER_POINTS)
        assertEquals(1, ScoringRules.S5_CORRECT)
        assertEquals(5, ScoringRules.S6_FIRST_CORRECT_TEAM)
        assertEquals(1, ScoringRules.S6_FIRST_CORRECT_BONUS)
        assertEquals(10, ScoringRules.S9_CORRECT)
        assertEquals(-5, ScoringRules.S9_WRONG)
    }
}
