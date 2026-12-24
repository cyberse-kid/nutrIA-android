package com.clickwise.nutria

import org.junit.Assert.assertEquals
import org.junit.Test

class StepsTest {
    @Test
    fun goalIsWorthTwoHundredCalories() {
        assertEquals(0, stepCalories(0))
        assertEquals(100, stepCalories(5_000))
        assertEquals(200, stepCalories(STEP_GOAL))
        assertEquals(300, stepCalories(15_000))
    }
}
