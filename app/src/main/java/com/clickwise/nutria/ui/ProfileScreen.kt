package com.clickwise.nutria.ui

import android.os.SystemClock
import androidx.activity.OnBackPressedCallback
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clickwise.nutria.ActivityLevel
import com.clickwise.nutria.Field
import com.clickwise.nutria.MeasuresDraft
import com.clickwise.nutria.Profile
import com.clickwise.nutria.ProfileDraft
import com.clickwise.nutria.Sex
import com.clickwise.nutria.WeightGoal
import com.clickwise.nutria.toDraft
import com.clickwise.nutria.toMeasures
import com.clickwise.nutria.ui.theme.Card
import com.clickwise.nutria.ui.theme.NutrIATheme
import com.clickwise.nutria.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.io.Serializable
import kotlin.math.roundToInt
import kotlin.math.sign

/** Lo elegido en los pasos, sobre los datos ya validados del formulario. [direction] es -1 bajar, 0 mantener y 1 subir. */
data class ProfileSteps(
    val draft: ProfileDraft,
    val activity: ActivityLevel?,
    val goal: WeightGoal?,
    val step: Int = 0,
    val direction: Int? = goal?.percent?.sign,
    val rejected: Boolean = false,
) : Serializable

/**
 * Apartado «Mis datos»: calorías del perfil guardado, formulario y porcentaje de grasa. Va dentro de la lista de la
 * pantalla principal. [draft] y [measures] son lo escrito sin guardar.
 */
@Composable
fun ProfileContent(
    profile: Profile?,
    draft: ProfileDraft,
    onDraftChange: (ProfileDraft) -> Unit,
    onContinue: () -> Unit,
    measures: MeasuresDraft,
    onMeasuresChange: (MeasuresDraft?) -> Unit,
    onSaveMeasures: (Profile, onSaved: () -> Unit) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (profile != null) Results(profile)
        DataForm(draft, onDraftChange, onContinue)
        BodyFatCard(profile, measures, onMeasuresChange, onSaveMeasures)
        VersionText()
    }
}

/** Referencias de cada campo para llevar a la vista (y enfocar) el primero con error. */
private class FieldRefs {
    val views = Field.entries.associateWith { BringIntoViewRequester() }
    val focus = Field.entries.associateWith { FocusRequester() }
}

@Composable
private fun NumberField(
    refs: FieldRefs,
    field: Field,
    label: String,
    value: String,
    error: String?,
    hint: String? = null,
    keyboard: KeyboardType = KeyboardType.Decimal,
    last: Boolean = false,
    onChange: (String) -> Unit,
) {
    val help = error ?: hint
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth()
            .bringIntoViewRequester(refs.views.getValue(field))
            .focusRequester(refs.focus.getValue(field)),
        label = { Text(label) },
        supportingText = help?.let { { Text(it) } },
        isError = error != null,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = if (last) ImeAction.Done else ImeAction.Next),
        singleLine = true,
    )
}

@Composable
private fun DataForm(draft: ProfileDraft, onDraftChange: (ProfileDraft) -> Unit, onContinue: () -> Unit) {
    var validated by rememberSaveable { mutableStateOf(false) }
    val errors = if (validated) draft.errors() else emptyMap()
    val refs = remember { FieldRefs() }
    val scope = rememberCoroutineScope()

    fun next() {
        val first = draft.errors().keys.firstOrNull()
        validated = first != null
        if (first == null) {
            onContinue()
            return
        }
        // El sexo no es un campo de texto: solo se desplaza hasta él.
        if (first != Field.SEX) refs.focus.getValue(first).requestFocus()
        scope.launch { refs.views.getValue(first).bringIntoView() }
    }

    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.bringIntoViewRequester(refs.views.getValue(Field.SEX))) {
                SectionTitle("Sexo")
                Row(Modifier.selectableGroup()) {
                    Sex.entries.forEach {
                        Option(it.label, null, draft.sex == it, Modifier.weight(1f)) { onDraftChange(draft.copy(sex = it)) }
                    }
                }
                errors[Field.SEX]?.let { ErrorText(it) }
            }
            NumberField(refs, Field.AGE, "Edad", draft.age, errors[Field.AGE], keyboard = KeyboardType.Number) {
                onDraftChange(draft.copy(age = it))
            }
            NumberField(refs, Field.WEIGHT, "Peso (kg)", draft.weight, errors[Field.WEIGHT]) {
                onDraftChange(draft.copy(weight = it))
            }
            NumberField(refs, Field.HEIGHT, "Altura (cm)", draft.height, errors[Field.HEIGHT], last = true) {
                onDraftChange(draft.copy(height = it))
            }
            MainButton("Continuar", ::next)
        }
    }
}

@Composable
private fun BodyFatCard(
    profile: Profile?,
    measures: MeasuresDraft,
    onMeasuresChange: (MeasuresDraft?) -> Unit,
    onSave: (Profile, onSaved: () -> Unit) -> Unit,
) {
    var validated by rememberSaveable { mutableStateOf(false) }
    val errors = if (validated && profile != null) measures.errors(profile) else emptyMap()
    val refs = remember { FieldRefs() }
    val result = remember { BringIntoViewRequester() }
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    fun calculate(saved: Profile) {
        val first = measures.errors(saved).keys.firstOrNull()
        validated = first != null
        if (first != null) {
            refs.focus.getValue(first).requestFocus()
            scope.launch { refs.views.getValue(first).bringIntoView() }
            return
        }
        onSave(measures.applyTo(saved)) {
            onMeasuresChange(null)
            focusManager.clearFocus()
            scope.launch {
                // Un fotograma para que el resultado ya esté en pantalla.
                withFrameNanos {}
                result.bringIntoView()
            }
        }
    }

    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.fillMaxWidth().bringIntoViewRequester(result)) {
                SectionTitle("Porcentaje de grasa")
                if (profile != null) BodyFatResult(profile)
            }
            if (profile == null) {
                Text("Completa primero tus datos", color = TextSecondary)
                return@Column
            }
            val female = profile.sex == Sex.FEMALE
            NumberField(refs, Field.NECK, "Cuello (cm)", measures.neck, errors[Field.NECK], "Justo debajo de la nuez") {
                onMeasuresChange(measures.copy(neck = it))
            }
            val waistHint = if (female) "En la parte más estrecha" else "A la altura del ombligo"
            NumberField(refs, Field.WAIST, "Cintura (cm)", measures.waist, errors[Field.WAIST], waistHint, last = !female) {
                onMeasuresChange(measures.copy(waist = it))
            }
            if (female) {
                NumberField(refs, Field.HIP, "Cadera (cm)", measures.hip, errors[Field.HIP], "En la parte más ancha", last = true) {
                    onMeasuresChange(measures.copy(hip = it))
                }
            }
            MainButton("Calcular") { calculate(profile) }
        }
    }
}

@Composable
private fun BodyFatResult(profile: Profile) {
    val fat = profile.bodyFat
    Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        if (fat != null) {
            val fatKg = profile.weightKg * fat / 100
            Text("${fat.oneDecimal()} %", fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
            Text("Masa grasa: ${fatKg.oneDecimal()} kg")
            Text("Masa magra: ${(profile.weightKg - fatKg).oneDecimal()} kg")
        } else if (profile.hasMeasures) {
            Text("Revisa las medidas: el resultado no es posible.")
        }
    }
}

/** Pasos para elegir actividad y objetivo. Al elegir en el último llama a [onSave]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileStepsSheet(
    steps: ProfileSteps,
    onChange: (ProfileSteps) -> Unit,
    onDismiss: () -> Unit,
    onSave: (ActivityLevel, WeightGoal) -> Unit,
) {
    // Ignora el segundo toque de un doble toque, que caería sobre el paso siguiente.
    var lastTap by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    fun tap(action: () -> Unit) {
        val now = SystemClock.uptimeMillis()
        if (now - lastTap < 400) return
        lastTap = now
        action()
    }
    val back = { if (steps.step == 0) onDismiss() else onChange(steps.copy(step = steps.step - 1, rejected = false)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Card,
        contentColor = Color.White,
    ) {
        // En el primer paso, atrás cierra la hoja como siempre.
        if (steps.step > 0) DialogBackHandler(back)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Paso ${steps.step + 1}", color = TextSecondary, fontSize = 13.sp)
            val title = when {
                steps.step == 0 -> "¿Qué actividad física haces?"
                steps.step == 1 -> "¿Qué objetivo tienes?"
                steps.direction == -1 -> "¿Qué déficit quieres hacer?"
                else -> "¿Qué superávit quieres hacer?"
            }
            Text(
                title, Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
            )
            Column(Modifier.selectableGroup()) {
                when (steps.step) {
                    0 -> ActivityLevel.entries.forEach {
                        Option(it.label, it.detail, steps.activity == it, Modifier.fillMaxWidth()) {
                            tap { onChange(steps.copy(activity = it, step = 1)) }
                        }
                    }
                    1 -> listOf(-1 to "Bajar de peso", 0 to "Mantener peso", 1 to "Subir de peso").forEach { (direction, label) ->
                        Option(label, null, steps.direction == direction, Modifier.fillMaxWidth()) {
                            tap {
                                val activity = steps.activity!!
                                val underweight = steps.draft.toProfile(activity, WeightGoal.MAINTAIN, null)!!.underweight
                                when {
                                    direction == 0 -> onSave(activity, WeightGoal.MAINTAIN)
                                    direction < 0 && underweight -> onChange(steps.copy(rejected = true))
                                    else -> onChange(steps.copy(direction = direction, step = 2, rejected = false))
                                }
                            }
                        }
                    }
                    else -> WeightGoal.entries.filter { it.percent.sign == steps.direction }.forEach { goal ->
                        Option(goal.label.substringAfter(' ').replaceFirstChar(Char::uppercase), goal.detail, steps.goal == goal, Modifier.fillMaxWidth()) {
                            tap { onSave(steps.activity!!, goal) }
                        }
                    }
                }
            }
            if (steps.rejected) ErrorText("Tu peso ya es bajo para tu altura: elige mantener o subir.")
            TextButton(onClick = { tap(back) }) { Text("Atrás") }
        }
    }
}

private val WeightGoal.detail: String
    get() = when {
        percent < 0 -> "${-percent} % menos de tu mantenimiento"
        else -> "$percent % más de tu mantenimiento"
    } + when (this) {
        WeightGoal.AGGRESSIVE_DEFICIT -> ": mejor por pocas semanas"
        WeightGoal.AGGRESSIVE_SURPLUS -> ": ganarás más grasa"
        else -> ""
    }

/** Atrás dentro de una hoja: hay que registrarlo en el diálogo de la hoja, no en la actividad. */
@Composable
private fun DialogBackHandler(onBack: () -> Unit) {
    val owner = LocalView.current.findViewTreeOnBackPressedDispatcherOwner()
    val current by rememberUpdatedState(onBack)
    DisposableEffect(owner) {
        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = current()
        }
        // Ligado al ciclo de vida para quedar por delante del que cierra la hoja, que se registra igual.
        owner?.onBackPressedDispatcher?.addCallback(owner, callback)
        onDispose { callback.remove() }
    }
}

@Composable
private fun Results(profile: Profile) {
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Tus calorías diarias")
            Text("${profile.calories} kcal", fontSize = 48.sp, lineHeight = 52.sp, fontWeight = FontWeight.Bold)
            Text(profile.goal.label, fontWeight = FontWeight.SemiBold)
            Text("Actividad: ${profile.activity.label}", color = TextSecondary)
            Text("Mantenimiento: ${profile.maintenance} kcal", color = TextSecondary)
            Text("Metabolismo basal: ${profile.bmr.roundToInt()} kcal", color = TextSecondary)
            if (profile.minimumApplied) {
                Text("Ajustado al mínimo recomendado de ${profile.minimumCalories} kcal")
            } else if (profile.goal.percent < 0 && profile.calories == profile.maintenance) {
                Text("Déficit no aplicado: tu mantenimiento ya está por debajo del mínimo recomendado")
            }
            Text("Son estimaciones; no sustituyen una valoración profesional.", color = TextSecondary, fontSize = 12.sp)
        }
    }
}

private fun Double.oneDecimal() = String.format(spanish, "%.1f", this)

@Composable
private fun MainButton(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(text, fontSize = 16.sp)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.padding(top = 4.dp).semantics { heading() }, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Option(label: String, detail: String?, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label)
            if (detail != null) Text(detail, color = TextSecondary, fontSize = 13.sp)
        }
    }
}

@Preview
@Composable
private fun ProfileContentPreview() {
    val profile = Profile(Sex.MALE, 30, 80.0, 180.0, ActivityLevel.MODERATE, neckCm = 40.0, waistCm = 90.0)
    NutrIATheme {
        ProfileContent(
            profile, profile.toDraft(), onDraftChange = {}, onContinue = {},
            profile.toMeasures(), onMeasuresChange = {}, onSaveMeasures = { _, _ -> },
        )
    }
}
