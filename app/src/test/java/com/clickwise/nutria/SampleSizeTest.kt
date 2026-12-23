package com.clickwise.nutria

import org.junit.Assert.assertEquals
import org.junit.Test

class SampleSizeTest {
    @Test
    fun sampleSize_neverGoesBelowTargetSide() {
        assertEquals(1, sampleSize(800))
        assertEquals(1, sampleSize(3135))
        assertEquals(2, sampleSize(3136))
        assertEquals(4, sampleSize(8160))
    }
}
