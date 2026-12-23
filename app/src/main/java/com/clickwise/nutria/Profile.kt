package com.clickwise.nutria

import org.json.JSONObject
import java.io.Serializable
import kotlin.math.log10
import kotlin.math.roundToInt

enum class Sex(val label: String) { MALE("Hombre"), FEMALE("Mujer") }

enum class ActivityLevel(val label: String, val detail: String, val factor: Double) {
    SEDENTARY("Sedentario", "Poco o ningún ejercicio", 1.2),
    LIGHT("Ligero", "1 a 3 días por semana", 1.375),
    MODERATE("Moderado", "3 a 5 días por semana", 1.55),
    INTENSE("Intenso", "6 a 7 días por semana", 1.725),
    VERY_INTENSE("Muy intenso", "Entreno doble o trabajo físico", 1.9),
}

/** Lo que se busca con el peso: [percent] se aplica sobre las calorías de mantenimiento. */
enum class WeightGoal(val label: String, val percent: Int) {
    LIGHT_DEFICIT("Déficit ligero", -10),
    MODERATE_DEFICIT("Déficit moderado", -20),
    AGGRESSIVE_DEFICIT("Déficit agresivo", -30),
    MAINTAIN("Mantener peso", 0),
    LIGHT_SURPLUS("Superávit ligero", 5),
    MODERATE_SURPLUS("Superávit moderado", 10),
    AGGRESSIVE_SURPLUS("Superávit agresivo", 20),
}

data class Profile(
    val sex: Sex,
    val age: Int,
    val weightKg: Double,
    val heightCm: Double,
    val activity: ActivityLevel,
    val neckCm: Double? = null,
    val waistCm: Double? = null,
    val hipCm: Double? = null,
    val goal: WeightGoal = WeightGoal.MAINTAIN,
) {
    /** Metabolismo basal en kcal: Mifflin-St Jeor. */
    val bmr: Double
        get() = 10 * weightKg + 6.25 * heightCm - 5 * age + if (sex == Sex.MALE) 5 else -161

    val maintenance: Int get() = (bmr * activity.factor).roundToInt()

    private val target: Int get() = (bmr * activity.factor * (100 + goal.percent) / 100).roundToInt()

    /** Por debajo de estas kcal no se recomienda un déficit. */
    val minimumCalories: Int get() = if (sex == Sex.MALE) 1500 else 1200

    /** El objetivo del día. El mínimo solo frena un déficit y nunca sube por encima del mantenimiento. */
    val calories: Int
        get() = if (goal.percent < 0) maxOf(target, minOf(minimumCalories, maintenance)) else target

    val minimumApplied: Boolean get() = calories == minimumCalories && calories > target

    /** IMC menor de 18,5: no se ofrece bajar de peso. */
    val underweight: Boolean get() = weightKg / (heightCm / 100 * (heightCm / 100)) < 18.5

    val hasMeasures: Boolean get() = neckCm != null && waistCm != null && (sex == Sex.MALE || hipCm != null)

    /** Porcentaje de grasa (Marina de EE. UU.), o null si faltan medidas o el resultado no es posible. */
    val bodyFat: Double?
        get() {
            if (neckCm == null || waistCm == null) return null
            val density = when (sex) {
                Sex.MALE -> 1.0324 - 0.19077 * log10(waistCm - neckCm) + 0.15456 * log10(heightCm)
                Sex.FEMALE -> 1.29579 - 0.35004 * log10(waistCm + (hipCm ?: return null) - neckCm) + 0.22100 * log10(heightCm)
            }
            // El rango también descarta NaN e infinitos.
            return (495 / density - 450).takeIf { it in 2.0..70.0 }
        }
}

enum class Field { SEX, AGE, WEIGHT, HEIGHT, NECK, WAIST, HIP }

private fun MutableMap<Field, String>.checkRange(field: Field, text: String, min: Int, max: Int) {
    val value = text.number()
    if (value == null || value < min || value > max || value.isNaN()) put(field, "Escribe un número entre $min y $max")
}

/** Lo escrito en el formulario de datos; Serializable para sobrevivir a la rotación. */
data class ProfileDraft(
    val sex: Sex? = null,
    val age: String = "",
    val weight: String = "",
    val height: String = "",
) : Serializable {
    /** Errores por campo, en el orden del formulario. */
    fun errors(): Map<Field, String> = buildMap {
        if (sex == null) put(Field.SEX, "Elige una opción")
        if (age.trim().toIntOrNull() !in 18..100) put(Field.AGE, "Escribe una edad entre 18 y 100, sin decimales")
        checkRange(Field.WEIGHT, weight, 30, 300)
        checkRange(Field.HEIGHT, height, 120, 230)
    }

    /** El perfil con estos datos y las medidas ya guardadas, o null si algún campo tiene un error. */
    fun toProfile(activity: ActivityLevel, goal: WeightGoal, saved: Profile?): Profile? {
        if (errors().isNotEmpty()) return null
        return Profile(
            sex!!, age.trim().toInt(), weight.number()!!, height.number()!!, activity,
            saved?.neckCm, saved?.waistCm, saved?.hipCm, goal,
        )
    }
}

/** Lo escrito en las medidas para el porcentaje de grasa. */
data class MeasuresDraft(val neck: String = "", val waist: String = "", val hip: String = "") : Serializable {
    private fun isBlank(sex: Sex) = neck.isBlank() && waist.isBlank() && (sex == Sex.MALE || hip.isBlank())

    /** Se piden todas las medidas del sexo de [saved], salvo para borrar las que tuviera dejándolas vacías. */
    fun errors(saved: Profile): Map<Field, String> = buildMap {
        if (isBlank(saved.sex) && listOfNotNull(saved.neckCm, saved.waistCm, saved.hipCm).isNotEmpty()) return@buildMap
        checkRange(Field.NECK, neck, 20, 80)
        checkRange(Field.WAIST, waist, 40, 200)
        val neckValue = neck.number()
        val waistValue = waist.number()
        if (Field.WAIST !in this && neckValue != null && waistValue != null && waistValue <= neckValue) {
            put(Field.WAIST, "La cintura debe ser mayor que el cuello")
        }
        if (saved.sex == Sex.FEMALE) checkRange(Field.HIP, hip, 50, 200)
    }

    /** [saved] con estas medidas; solo vale si [errors] está vacío. */
    fun applyTo(saved: Profile) = saved.copy(
        neckCm = neck.number(),
        waistCm = waist.number(),
        // A un hombre no se le pide la cadera: se conserva la que hubiera.
        hipCm = when {
            saved.sex == Sex.FEMALE -> hip.number()
            isBlank(saved.sex) -> null
            else -> saved.hipCm
        },
    )
}

fun Profile.toDraft() = ProfileDraft(sex, age.toString(), weightKg.toInput(), heightCm.toInput())

fun Profile.toMeasures() =
    MeasuresDraft(neckCm?.toInput().orEmpty(), waistCm?.toInput().orEmpty(), hipCm?.toInput().orEmpty())

private fun String.number() = trim().replace(',', '.').toDoubleOrNull()

private fun Double.toInput() = toBigDecimal().stripTrailingZeros().toPlainString().replace('.', ',')

fun Profile.toJson(): String = JSONObject()
    .put("sex", sex.name)
    .put("age", age)
    .put("weightKg", weightKg)
    .put("heightCm", heightCm)
    .put("activity", activity.name)
    .put("goal", goal.name)
    // Con null, put no escribe la clave.
    .put("neckCm", neckCm)
    .put("waistCm", waistCm)
    .put("hipCm", hipCm)
    .toString()

/** Lanza JSONException o IllegalArgumentException si el texto no es un perfil. */
fun profileFromJson(text: String): Profile = with(JSONObject(text)) {
    fun optional(name: String) = if (has(name)) getDouble(name) else null
    Profile(
        Sex.valueOf(getString("sex")), getInt("age"), getDouble("weightKg"), getDouble("heightCm"),
        ActivityLevel.valueOf(getString("activity")), optional("neckCm"), optional("waistCm"), optional("hipCm"),
        // Los perfiles guardados antes no tienen objetivo.
        if (has("goal")) WeightGoal.valueOf(getString("goal")) else WeightGoal.MAINTAIN,
    )
}
