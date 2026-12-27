package com.clickwise.nutria

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TrainingTest {
    private val day = LocalDate.of(2026, 12, 27)
    private val chest = Routine(1, "Día de pecho", listOf(Exercise("Press banca", 4, 10), Exercise("Aperturas", 3, 12)))

    @Test
    fun caloriesDependOnWorkAndWeight() {
        // 4 × 130 s + 3 × 138 s = 934 s a 2,5 kcal por kilo y hora.
        assertEquals(52, chest.calories(80.0))
        assertEquals(45, chest.calories(null))
    }

    @Test
    fun sameSourceCountsOncePerDayAndCanBeUndone() {
        val steps = Training().record(day, STEPS_SOURCE, STEP_CALORIES)!!
        assertNull(steps.record(day, STEPS_SOURCE, STEP_CALORIES))
        val both = steps.record(day, "1", 50)!!
        assertEquals(250, both.extra(day))
        assertNull(both.record(day, "1", 60))
        assertEquals(200, both.record(day, "1", 0)!!.extra(day))
        assertEquals(0, both.extra(day.plusDays(1)))
    }

    @Test
    fun draftNeedsNameSetsAndReps() {
        assertEquals(chest, chest.toDraft().toRoutine())
        assertNull(chest.toDraft().copy(name = " ").toRoutine())
        assertNull(RoutineDraft(name = "Pierna", exercises = emptyList()).toRoutine())
        assertNull(RoutineDraft(name = "Pierna", exercises = listOf(ExerciseDraft("Sentadilla", "0", "10"))).toRoutine())
        assertNull(RoutineDraft(name = "Pierna", exercises = listOf(ExerciseDraft("Sentadilla", "4", ""))).toRoutine())
    }

    @Test
    fun savingReplacesSameRoutine() {
        val training = Training().save(chest).save(chest.copy(id = 2)).save(chest.copy(name = "Pecho"))
        assertEquals(listOf("Pecho", "Día de pecho"), training.routines.map { it.name })
    }
}
