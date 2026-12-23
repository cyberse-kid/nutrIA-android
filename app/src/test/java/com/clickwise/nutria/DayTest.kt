package com.clickwise.nutria

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class DayTest {
    @Test
    fun dayStartsAtFive() {
        val day = LocalDate.of(2026, 12, 23)
        assertEquals(day.minusDays(1), nutriaDay(day.atTime(0, 0)))
        assertEquals(day.minusDays(1), nutriaDay(day.atTime(4, 59, 59)))
        assertEquals(day, nutriaDay(day.atTime(5, 0)))
        assertEquals(LocalDate.of(2026, 12, 31), nutriaDay(LocalDateTime.of(2027, 1, 1, 4, 59)))
    }

    @Test
    fun nextStartIsTheComingFiveOClock() {
        val five = LocalDateTime.of(2026, 12, 23, 5, 0)
        assertEquals(five, nextDayStart(five.minusMinutes(1)))
        assertEquals(five.plusDays(1), nextDayStart(five))
    }
}
