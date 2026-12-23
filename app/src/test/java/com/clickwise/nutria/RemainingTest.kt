package com.clickwise.nutria

import org.junit.Assert.assertEquals
import org.junit.Test

class RemainingTest {
    @Test
    fun remaining_underAtAndOverGoal() {
        assertEquals(Remaining(50, isOver = false, progress = 0.5f), remaining(goal = 100, eaten = 50))
        assertEquals(Remaining(0, isOver = false, progress = 1f), remaining(goal = 100, eaten = 100))
        assertEquals(Remaining(45, isOver = true, progress = 1f), remaining(goal = 100, eaten = 145))
    }

    @Test
    fun macroPercents_shareOfCaloriesAddingUpTo100() {
        assertEquals(listOf(22, 28, 50), macroPercents(30, 38, 30))
        // Tres tercios exactos: el punto que sobra va a uno solo.
        assertEquals(listOf(34, 33, 33), macroPercents(9, 9, 4))
        assertEquals(listOf(0, 0, 0), macroPercents(0, 0, 0))
    }
}
