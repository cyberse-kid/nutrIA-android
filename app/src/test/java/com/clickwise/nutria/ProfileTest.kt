package com.clickwise.nutria

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileTest {
    private val man = Profile(Sex.MALE, 30, 80.0, 180.0, ActivityLevel.MODERATE)
    private val woman = Profile(Sex.FEMALE, 30, 60.0, 165.0, ActivityLevel.SEDENTARY)

    @Test
    fun bmrAndCalories() {
        assertEquals(1780.0, man.bmr, 0.01)
        assertEquals(2759, man.calories)
        assertEquals(1320.25, woman.bmr, 0.01)
        assertEquals(1584, woman.calories)
    }

    @Test
    fun weightGoals() {
        assertEquals(2759, man.maintenance)
        assertEquals(
            listOf(2483, 2207, 1931, 2759, 2897, 3035, 3311),
            WeightGoal.entries.map { man.copy(goal = it).calories },
        )
    }

    /** Tabla de la calculadora web que el usuario toma como referencia. */
    @Test
    fun deficits_matchReferenceTable() {
        val profile = Profile(Sex.MALE, 23, 76.0, 170.0, ActivityLevel.MODERATE)
        val deficits = WeightGoal.entries.filter { it.percent < 0 }
        assertEquals(listOf(2389, 2124, 1858), deficits.map { profile.copy(goal = it).calories })
    }

    @Test
    fun deficit_stopsAtMinimum() {
        // Mantenimientos: 1506 el hombre y 1209 la mujer.
        val smallMan = Profile(Sex.MALE, 60, 55.0, 160.0, ActivityLevel.SEDENTARY, goal = WeightGoal.AGGRESSIVE_DEFICIT)
        val smallWoman = Profile(Sex.FEMALE, 60, 50.0, 155.0, ActivityLevel.SEDENTARY, goal = WeightGoal.MODERATE_DEFICIT)
        assertEquals(1500, smallMan.calories)
        assertTrue(smallMan.minimumApplied)
        assertEquals(1200, smallWoman.calories)
        assertTrue(smallWoman.minimumApplied)
    }

    @Test
    fun deficit_neverExceedsMaintenance() {
        val tiny = Profile(Sex.FEMALE, 90, 40.0, 140.0, ActivityLevel.SEDENTARY, goal = WeightGoal.LIGHT_DEFICIT)
        assertTrue(tiny.maintenance < 1200)
        assertEquals(tiny.maintenance, tiny.calories)
        assertFalse(tiny.minimumApplied)
    }

    @Test
    fun underweight_belowBmi18point5() {
        assertTrue(woman.copy(weightKg = 45.0, heightCm = 170.0).underweight)
        assertFalse(woman.underweight)
    }

    @Test
    fun bodyFat() {
        assertEquals(18.37, man.copy(neckCm = 40.0, waistCm = 90.0).bodyFat!!, 0.05)
        assertEquals(24.86, woman.copy(neckCm = 32.0, waistCm = 70.0, hipCm = 95.0).bodyFat!!, 0.05)
    }

    @Test
    fun bodyFat_missingOrImpossibleMeasures() {
        assertNull(man.bodyFat)
        assertNull(woman.copy(neckCm = 32.0, waistCm = 70.0).bodyFat)
        assertNull(man.copy(neckCm = 40.0, waistCm = 40.0).bodyFat)
        assertNull(man.copy(neckCm = 50.0, waistCm = 40.0).bodyFat)
        assertNull(man.copy(neckCm = 40.0, waistCm = 41.0).bodyFat)
    }

    @Test
    fun dailyGoal_keepsMacroSplit() {
        assertEquals(listOf(150, 300, 78), DailyGoal().run { listOf(proteinG, carbsG, fatG) })
        assertEquals(listOf(172, 345, 90), DailyGoal(2873).run { listOf(proteinG, carbsG, fatG) })
    }

    @Test
    fun dataForm_acceptsCommaAndShowsItBack() {
        val draft = ProfileDraft(Sex.MALE, "30", "80,5", "180.0")
        val profile = draft.toProfile(ActivityLevel.MODERATE, WeightGoal.MAINTAIN, null)!!
        assertEquals(80.5, profile.weightKg, 0.0)
        assertEquals(draft.copy(height = "180"), profile.toDraft())
    }

    @Test
    fun dataForm_reportsInvalidFieldsInOrder() {
        val fields = listOf(Field.SEX, Field.AGE, Field.WEIGHT, Field.HEIGHT)
        assertEquals(fields, ProfileDraft().errors().keys.toList())
        val draft = ProfileDraft(Sex.FEMALE, "30,5", "NaN", "231")
        assertEquals(fields.drop(1), draft.errors().keys.toList())
        assertNull(draft.toProfile(ActivityLevel.LIGHT, WeightGoal.MAINTAIN, null))
    }

    @Test
    fun savingSteps_keepsSavedMeasures() {
        val saved = woman.copy(neckCm = 32.0, waistCm = 70.0, hipCm = 95.0)
        val profile = ProfileDraft(Sex.FEMALE, "31", "59", "165")
            .toProfile(ActivityLevel.INTENSE, WeightGoal.LIGHT_SURPLUS, saved)
        assertEquals(
            saved.copy(age = 31, weightKg = 59.0, activity = ActivityLevel.INTENSE, goal = WeightGoal.LIGHT_SURPLUS),
            profile,
        )
    }

    @Test
    fun measures_requireEveryFieldForTheSex() {
        assertEquals(listOf(Field.NECK, Field.WAIST), MeasuresDraft().errors(man).keys.toList())
        assertEquals(listOf(Field.HIP), MeasuresDraft("32", "70").errors(woman).keys.toList())
        assertEquals(listOf(Field.WAIST), MeasuresDraft("45", "44").errors(man).keys.toList())
        assertTrue(MeasuresDraft("40", "90,5").errors(man).isEmpty())
    }

    @Test
    fun measures_changeOnlyMeasures() {
        val saved = man.copy(goal = WeightGoal.LIGHT_DEFICIT, hipCm = 95.0)
        assertEquals(saved.copy(neckCm = 40.0, waistCm = 90.5), MeasuresDraft("40", "90,5").applyTo(saved))
    }

    @Test
    fun measures_emptyFieldsClearSavedOnes() {
        val saved = man.copy(neckCm = 40.0, waistCm = 90.0)
        assertTrue(MeasuresDraft().errors(saved).isEmpty())
        assertEquals(man, MeasuresDraft().applyTo(saved))
    }
}
