package com.clickwise.nutria

import org.json.JSONArray
import org.json.JSONObject
import java.io.Serializable
import java.time.LocalDate
import kotlin.math.roundToInt

/** Lo que suma al objetivo del día llegar a [STEP_GOAL] pasos. Una vez al día. */
const val STEP_CALORIES = 200

/** Fuente de las calorías de los pasos en [Training.days]; las rutinas usan su id. */
const val STEPS_SOURCE = "steps"

private const val DEFAULT_WEIGHT_KG = 70.0

data class Exercise(val name: String, val sets: Int, val reps: Int)

data class Routine(val id: Long, val name: String, val exercises: List<Exercise>) {
    /**
     * Estimación: 4 s por repetición y 90 s de descanso por serie, a 3,5 MET (pesas).
     * Se resta 1 MET, el gasto en reposo, porque el objetivo diario ya lo incluye.
     */
    // shortcut: no distingue ejercicios ni intensidad; pedir los minutos si se quieren registrar cardio o tiempos reales.
    fun calories(weightKg: Double?): Int {
        val hours = exercises.sumOf { it.sets * (it.reps * 4 + 90) } / 3600.0
        return (2.5 * (weightKg ?: DEFAULT_WEIGHT_KG) * hours).roundToInt().coerceAtLeast(1)
    }
}

/** Calorías recién ganadas que la pantalla principal aún no ha animado. */
data class Reward(val source: String, val title: String, val calories: Int)

/** Rutinas guardadas y, por día, las calorías ganadas con cada fuente; 0 es una rutina marcada como no hecha. */
data class Training(
    val routines: List<Routine> = emptyList(),
    val days: Map<LocalDate, Map<String, Int>> = emptyMap(),
) {
    fun extra(date: LocalDate): Int = days[date].orEmpty().values.sum()

    /** Con [calories] anotadas ese día, o null si no cambia nada: lo ya ganado no se vuelve a ganar. */
    fun record(date: LocalDate, source: String, calories: Int): Training? {
        val sources = days[date].orEmpty()
        val old = sources[source]
        if (old == calories || (old != null && old > 0 && calories > 0)) return null
        return copy(days = days + (date to sources + (source to calories)))
    }

    /** Sustituye la rutina con el mismo id o la añade al final. */
    fun save(routine: Routine) = copy(
        routines = if (routines.any { it.id == routine.id }) {
            routines.map { if (it.id == routine.id) routine else it }
        } else {
            routines + routine
        },
    )
}

/** Lo escrito en el formulario de una rutina; Serializable para sobrevivir a la rotación. [id] es null si es nueva. */
data class RoutineDraft(
    val id: Long? = null,
    val name: String = "",
    val exercises: List<ExerciseDraft> = listOf(ExerciseDraft()),
) : Serializable {
    /** La rutina, o null si falta algo. */
    fun toRoutine(): Routine? {
        val valid = exercises.mapNotNull { it.toExercise() }
        if (name.isBlank() || valid.isEmpty() || valid.size < exercises.size) return null
        return Routine(id ?: System.currentTimeMillis(), name.trim(), valid)
    }
}

data class ExerciseDraft(val name: String = "", val sets: String = "", val reps: String = "") : Serializable {
    val validSets get() = sets.trim().toIntOrNull()?.takeIf { it in 1..20 }
    val validReps get() = reps.trim().toIntOrNull()?.takeIf { it in 1..100 }

    fun toExercise(): Exercise? {
        if (name.isBlank()) return null
        return Exercise(name.trim(), validSets ?: return null, validReps ?: return null)
    }
}

fun Routine.toDraft() =
    RoutineDraft(id, name, exercises.map { ExerciseDraft(it.name, it.sets.toString(), it.reps.toString()) })

fun Training.toJson(): String = JSONObject()
    .put("routines", JSONArray(routines.map { routine ->
        JSONObject().put("id", routine.id).put("name", routine.name).put("exercises", JSONArray(routine.exercises.map {
            JSONObject().put("name", it.name).put("sets", it.sets).put("reps", it.reps)
        }))
    }))
    .put("days", JSONObject(days.entries.associate { (date, sources) -> date.toString() to JSONObject(sources) }))
    .toString()

/** Lanza JSONException o DateTimeException si el texto no es válido. */
fun trainingFromJson(text: String): Training = with(JSONObject(text)) {
    val days = getJSONObject("days")
    Training(
        getJSONArray("routines").objects().map { routine ->
            Routine(
                routine.getLong("id"), routine.getString("name"),
                routine.getJSONArray("exercises").objects().map {
                    Exercise(it.getString("name"), it.getInt("sets"), it.getInt("reps"))
                },
            )
        },
        days.keys().asSequence().associate { date ->
            val sources = days.getJSONObject(date)
            LocalDate.parse(date) to sources.keys().asSequence().associateWith { sources.getInt(it) }
        },
    )
}

private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
