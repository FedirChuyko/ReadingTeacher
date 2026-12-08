package com.example.readingteacher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DifficultyTest {
    @Test
    fun startsAtEasyAndPromotesToMedium() {
        assertEquals(Difficulty.MEDIUM, Difficulty.EASY.nextLevel())
    }

    @Test
    fun nextLevelIsAlwaysHarderAndImplemented() {
        Difficulty.entries.forEach { level ->
            level.nextLevel()?.let { next ->
                assertTrue(next.implemented)
                assertTrue(next.ordinal > level.ordinal)
            }
        }
    }
}
