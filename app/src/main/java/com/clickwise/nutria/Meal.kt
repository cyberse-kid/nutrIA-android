package com.clickwise.nutria

import java.time.Instant
import kotlin.math.abs
import kotlin.math.roundToInt

/** Mismos campos que devuelve la API en `POST /meals` y `GET /days/{fecha}`. */
data class Meal(
    val id: Int,
    val eatenAt: Instant,
    val name: String,
    val description: String,
    val calories: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
)

/** Objetivos del día; los macros guardan la proporción de 150/300/78 g para 2500 kcal, que es el objetivo sin perfil. */
data class DailyGoal(val calories: Int = 2500) {
    val proteinG = (calories * 150 / 2500.0).roundToInt()
    val carbsG = (calories * 300 / 2500.0).roundToInt()
    val fatG = (calories * 78 / 2500.0).roundToInt()
}

/** Lo que falta para el objetivo o, si ya se superó, lo que sobra. */
data class Remaining(val amount: Int, val isOver: Boolean, val progress: Float)

fun remaining(goal: Int, eaten: Int) = Remaining(
    amount = abs(goal - eaten),
    isOver = eaten > goal,
    progress = (eaten.toFloat() / goal).coerceIn(0f, 1f),
)

/** Parte de las calorías de proteínas, carbohidratos y grasas (4/4/9 kcal por gramo), en enteros que suman 100. */
fun macroPercents(proteinG: Int, carbsG: Int, fatG: Int): List<Int> {
    val kcal = listOf(proteinG * 4, carbsG * 4, fatG * 9)
    val total = kcal.sum()
    if (total == 0) return listOf(0, 0, 0)
    val percents = kcal.map { it * 100 / total }.toMutableList()
    // Lo que falta hasta 100 va a los de mayor decimal.
    kcal.indices.sortedByDescending { kcal[it] * 100 % total }.take(100 - percents.sum()).forEach { percents[it]++ }
    return percents
}
