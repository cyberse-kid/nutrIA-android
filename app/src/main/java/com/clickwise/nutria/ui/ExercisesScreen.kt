package com.clickwise.nutria.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clickwise.nutria.ExerciseDraft
import com.clickwise.nutria.R
import com.clickwise.nutria.Routine
import com.clickwise.nutria.RoutineDraft
import com.clickwise.nutria.toDraft
import com.clickwise.nutria.ui.theme.Background
import com.clickwise.nutria.ui.theme.ExtraColor
import com.clickwise.nutria.ui.theme.TextSecondary
import com.clickwise.nutria.ui.theme.Track

/**
 * Apartado «Ejercicios»: rutinas guardadas o, con [draft], el formulario de una. Va dentro de la lista de la pantalla
 * principal. [marks] son las calorías de hoy por id de rutina; 0 es que se marcó como no hecha.
 */
@Composable
fun ExercisesContent(
    routines: List<Routine>,
    marks: Map<String, Int>,
    weightKg: Double?,
    draft: RoutineDraft?,
    onDraftChange: (RoutineDraft?) -> Unit,
    onSave: (Routine) -> Unit,
    onDelete: (id: Long) -> Unit,
    onMark: (Routine, done: Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (draft != null) {
            RoutineForm(draft, onDraftChange, onSave, onDelete)
            return@Column
        }
        if (routines.isEmpty()) {
            Text("Guarda tu primera rutina, por ejemplo «Día de pecho», y márcala cada día que la hagas.", color = TextSecondary)
        }
        routines.forEach { routine ->
            RoutineCard(
                routine, marks[routine.id.toString()], weightKg,
                onEdit = { onDraftChange(routine.toDraft()) },
                onMark = { onMark(routine, it) },
            )
        }
        Button(onClick = { onDraftChange(RoutineDraft()) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text("Nueva rutina", fontSize = 16.sp)
        }
        if (routines.isNotEmpty()) {
            Text("Las calorías son una estimación según tu peso, las series y las repeticiones.", color = TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun RoutineCard(routine: Routine, mark: Int?, weightKg: Double?, onEdit: () -> Unit, onMark: (Boolean) -> Unit) {
    val done = mark != null && mark > 0
    Panel(Modifier.fillMaxWidth()) {
        Column {
            Column(
                Modifier.fillMaxWidth()
                    .clickable(onClickLabel = "Editar rutina", role = Role.Button, onClick = onEdit)
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(routine.name, Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Editar", Modifier.padding(start = 8.dp), color = TextSecondary, fontSize = 13.sp)
                }
                routine.exercises.forEach {
                    Row {
                        Text(it.name, Modifier.weight(1f), color = TextSecondary, fontSize = 14.sp)
                        Text("${it.sets} × ${it.reps}", Modifier.padding(start = 8.dp), fontSize = 14.sp)
                    }
                }
            }
            Row(
                Modifier.padding(start = 20.dp, end = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (done) "Hecha hoy" else "¿Hiciste esta rutina hoy?", fontSize = 14.sp)
                    Text(
                        if (done) "+$mark kcal" else "≈ ${routine.calories(weightKg)} kcal",
                        color = if (done) ExtraColor else TextSecondary, fontSize = 14.sp,
                    )
                }
                MarkButton(R.drawable.ic_close, "No la hice", mark == 0, Color.White) { onMark(false) }
                MarkButton(R.drawable.ic_check, "Sí, la hice", done, ExtraColor) { onMark(true) }
            }
        }
    }
}

@Composable
private fun MarkButton(icon: Int, label: String, checked: Boolean, color: Color, onClick: () -> Unit) {
    FilledIconToggleButton(
        checked, onCheckedChange = { onClick() }, Modifier.size(48.dp),
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = Track, contentColor = color,
            checkedContainerColor = color, checkedContentColor = Background,
        ),
    ) {
        Icon(painterResource(icon), label)
    }
}

@Composable
private fun RoutineForm(
    draft: RoutineDraft,
    onChange: (RoutineDraft?) -> Unit,
    onSave: (Routine) -> Unit,
    onDelete: (id: Long) -> Unit,
) {
    var validated by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val invalid = validated && draft.toRoutine() == null

    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (draft.id == null) "Nueva rutina" else "Editar rutina",
                Modifier.semantics { heading() }, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
            )
            FormField("Nombre de la rutina", draft.name, validated && draft.name.isBlank(), Modifier.fillMaxWidth()) {
                onChange(draft.copy(name = it))
            }
            draft.exercises.forEachIndexed { index, exercise ->
                ExerciseFields(
                    index + 1, exercise, validated,
                    onChange = { new -> onChange(draft.copy(exercises = draft.exercises.mapIndexed { i, old -> if (i == index) new else old })) },
                    // Siempre queda al menos uno.
                    onRemove = if (draft.exercises.size == 1) {
                        null
                    } else {
                        { onChange(draft.copy(exercises = draft.exercises.filterIndexed { i, _ -> i != index })) }
                    },
                )
            }
            TextButton(onClick = { onChange(draft.copy(exercises = draft.exercises + ExerciseDraft())) }) {
                Icon(painterResource(R.drawable.ic_add), null, Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Añadir ejercicio")
            }
            if (invalid) ErrorText("Pon un nombre a la rutina y a cada ejercicio, de 1 a 20 series y de 1 a 100 repeticiones.")
            Button(
                onClick = {
                    validated = true
                    draft.toRoutine()?.let(onSave)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text("Guardar rutina", fontSize = 16.sp) }
            Row {
                TextButton(onClick = { onChange(null) }) { Text("Cancelar") }
                Spacer(Modifier.weight(1f))
                if (draft.id != null) TextButton(onClick = { deleting = true }) { Text("Eliminar rutina") }
            }
        }
    }
    if (deleting && draft.id != null) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("¿Eliminar esta rutina?") },
            text = { Text("Las calorías de los días que ya la hiciste se conservan.") },
            confirmButton = { TextButton(onClick = { onDelete(draft.id) }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun ExerciseFields(
    number: Int,
    exercise: ExerciseDraft,
    validated: Boolean,
    onChange: (ExerciseDraft) -> Unit,
    onRemove: (() -> Unit)?,
) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FormField("Ejercicio $number", exercise.name, validated && exercise.name.isBlank(), Modifier.weight(1f)) {
                onChange(exercise.copy(name = it))
            }
            if (onRemove != null) {
                IconButton(onRemove) { Icon(painterResource(R.drawable.ic_close), "Quitar ejercicio $number", Modifier.size(20.dp)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormField("Series", exercise.sets, validated && exercise.validSets == null, Modifier.weight(1f), KeyboardType.Number) {
                onChange(exercise.copy(sets = it))
            }
            FormField("Repeticiones", exercise.reps, validated && exercise.validReps == null, Modifier.weight(1f), KeyboardType.Number) {
                onChange(exercise.copy(reps = it))
            }
        }
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    isError: Boolean,
    modifier: Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value, onChange, modifier,
        label = { Text(label, maxLines = 1) },
        isError = isError,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, keyboardType = keyboard, imeAction = ImeAction.Next),
        singleLine = true,
    )
}
