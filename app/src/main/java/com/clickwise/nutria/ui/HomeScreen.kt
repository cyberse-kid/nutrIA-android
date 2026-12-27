package com.clickwise.nutria.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clickwise.nutria.DailyGoal
import com.clickwise.nutria.MAX_NOTES
import com.clickwise.nutria.Meal
import com.clickwise.nutria.MeasuresDraft
import com.clickwise.nutria.Profile
import com.clickwise.nutria.ProfileDraft
import com.clickwise.nutria.R
import com.clickwise.nutria.Reward
import com.clickwise.nutria.Routine
import com.clickwise.nutria.RoutineDraft
import com.clickwise.nutria.STEP_CALORIES
import com.clickwise.nutria.STEP_GOAL
import com.clickwise.nutria.Steps
import com.clickwise.nutria.Training
import com.clickwise.nutria.remaining
import com.clickwise.nutria.toDraft
import com.clickwise.nutria.toMeasures
import com.clickwise.nutria.ui.theme.Accent
import com.clickwise.nutria.ui.theme.Background
import com.clickwise.nutria.ui.theme.BackgroundTop
import com.clickwise.nutria.ui.theme.CarbsColor
import com.clickwise.nutria.ui.theme.Card
import com.clickwise.nutria.ui.theme.CardBorder
import com.clickwise.nutria.ui.theme.ExtraColor
import com.clickwise.nutria.ui.theme.FatColor
import com.clickwise.nutria.ui.theme.NutrIATheme
import com.clickwise.nutria.ui.theme.ProteinColor
import com.clickwise.nutria.ui.theme.TextSecondary
import com.clickwise.nutria.ui.theme.Track
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

internal val spanish = Locale.forLanguageTag("es")
private val dayFormat = DateTimeFormatter.ofPattern("d MMM", spanish)
internal val timeFormat = DateTimeFormatter.ofPattern("H:mm")

// Posición en la lista de la foto pendiente: cabecera, días, calorías, macros y título van antes.
private const val PHOTO_ITEM = 5

private enum class Section { DAY, EXERCISES, PROFILE }

@Composable
fun HomeScreen(
    today: LocalDate,
    day: LocalDate,
    meals: List<Meal>,
    loading: Boolean,
    dayError: String?,
    photo: ImageBitmap?,
    preparing: Boolean,
    notes: String,
    sending: Boolean,
    photoError: String?,
    profile: Profile?,
    stepCount: Steps?,
    training: Training,
    rewards: List<Reward>,
    photoFile: (mealId: Int) -> File,
    onSelectDay: (LocalDate) -> Unit,
    onReloadDay: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit,
    onNotesChange: (String) -> Unit,
    onSendPhoto: () -> Unit,
    onDiscardPhoto: () -> Unit,
    onSaveProfile: (Profile, onSaved: () -> Unit) -> Unit,
    onAllowSteps: () -> Unit,
    onSaveRoutine: (Routine) -> Unit,
    onDeleteRoutine: (id: Long) -> Unit,
    onMarkRoutine: (Routine, done: Boolean) -> Unit,
    onRewardShown: () -> Unit,
    onLogout: () -> Unit,
) {
    var pickingDay by rememberSaveable { mutableStateOf(false) }
    var confirmingLogout by rememberSaveable { mutableStateOf(false) }
    var choosingSource by rememberSaveable { mutableStateOf(false) }
    var openMealId by rememberSaveable { mutableStateOf<Int?>(null) }
    val openMeal = meals.find { it.id == openMealId }
    // Si ya no está en la lista cargada se olvida, para que no se reabra al volver a su día.
    LaunchedEffect(openMeal, loading) {
        if (openMeal == null && !loading) openMealId = null
    }
    var section by rememberSaveable { mutableStateOf(Section.DAY) }
    var routineDraft by rememberSaveable { mutableStateOf<RoutineDraft?>(null) }
    // Null hasta que se escribe algo: mientras tanto el formulario muestra lo guardado.
    var draft by rememberSaveable { mutableStateOf<ProfileDraft?>(null) }
    var measures by rememberSaveable { mutableStateOf<MeasuresDraft?>(null) }
    var steps by rememberSaveable { mutableStateOf<ProfileSteps?>(null) }
    val form = draft ?: profile?.toDraft() ?: ProfileDraft()
    val goal = profile?.let { DailyGoal(it.calories) } ?: DailyGoal()
    val shownPhoto = photo.takeIf { section == Section.DAY && day == today && !preparing }
    val preparingToday = preparing && day == today
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val selectDay = { date: LocalDate ->
        section = Section.DAY
        onSelectDay(date)
    }
    val busyPhoto = preparing || sending
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val list = rememberLazyListState()
    LaunchedEffect(shownPhoto) {
        if (shownPhoto != null) list.animateScrollToItem(PHOTO_ITEM)
    }

    BackHandler(section == Section.EXERCISES && routineDraft != null) { routineDraft = null }

    Scaffold(
        modifier = Modifier.background(Brush.verticalGradient(listOf(BackgroundTop, Background))),
        containerColor = Color.Transparent,
        contentColor = Color.White,
        floatingActionButton = {
            // Con una foto pendiente a la vista taparía sus botones; para cambiarla se descarta primero.
            if (section == Section.DAY && shownPhoto == null && !preparingToday) {
                FloatingActionButton(
                    onClick = {
                        if (!busyPhoto) {
                            if (day != today) onSelectDay(today)
                            choosingSource = true
                        }
                    },
                    modifier = Modifier.size(64.dp).alpha(if (busyPhoto) 0.4f else 1f)
                        .semantics { if (busyPhoto) disabled() },
                    shape = CircleShape,
                    containerColor = Accent,
                    contentColor = Background,
                ) {
                    Icon(painterResource(R.drawable.ic_add), "Añadir comida", Modifier.size(28.dp))
                }
            }
        },
    ) { insets ->
        val direction = LocalLayoutDirection.current
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = insets.calculateTopPadding()).imePadding(),
            state = list,
            contentPadding = PaddingValues(
                start = insets.calculateStartPadding(direction) + 20.dp,
                end = insets.calculateEndPadding(direction) + 20.dp,
                top = 12.dp,
                // Hueco para que el botón flotante no tape la última comida.
                // Con el teclado abierto, imePadding ya cubre la barra de navegación.
                bottom = if (keyboardOpen) 12.dp else insets.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Header(onPickDay = { pickingDay = true }, onLogout = { confirmingLogout = true }) }
            item {
                DayTabs(day, today, section, onSelect = selectDay, onSection = { section = it })
            }
            if (section == Section.EXERCISES) {
                item(key = "exercises") {
                    ExercisesContent(
                        training.routines,
                        training.days[today].orEmpty(),
                        profile?.weightKg,
                        routineDraft,
                        onDraftChange = {
                            // Al abrir o cerrar el formulario cambia todo el contenido: se empieza por arriba.
                            if ((it == null) != (routineDraft == null)) scope.launch { list.scrollToItem(0) }
                            routineDraft = it
                        },
                        onSave = {
                            focusManager.clearFocus()
                            routineDraft = null
                            onSaveRoutine(it)
                            scope.launch { list.scrollToItem(0) }
                        },
                        onDelete = {
                            routineDraft = null
                            onDeleteRoutine(it)
                            scope.launch { list.scrollToItem(0) }
                        },
                        onMark = { routine, done ->
                            onMarkRoutine(routine, done)
                            // A la pantalla principal, donde se ve sumar.
                            if (done) {
                                section = Section.DAY
                                if (day != today) onSelectDay(today)
                                scope.launch { list.scrollToItem(0) }
                            }
                        },
                    )
                }
            } else if (section == Section.PROFILE) {
                item(key = "profile") {
                    ProfileContent(
                        profile,
                        form,
                        onDraftChange = { draft = it },
                        onContinue = {
                            focusManager.clearFocus()
                            steps = ProfileSteps(form, profile?.activity, profile?.goal)
                        },
                        measures ?: profile?.toMeasures() ?: MeasuresDraft(),
                        onMeasuresChange = { measures = it },
                        onSaveMeasures = onSaveProfile,
                    )
                }
            } else {
                item {
                    Column {
                        // Otro día empieza de cero, sin animar la diferencia.
                        key(day) {
                            CaloriesCard(
                                goal.calories, meals.sumOf { it.calories }, training.extra(day),
                                if (day == today) rewards else emptyList(), onRewardShown,
                            )
                        }
                        // Dentro del mismo elemento para no mover la posición de la foto pendiente.
                        if (profile == null) {
                            TextButton(onClick = { section = Section.PROFILE }) {
                                Text("Objetivo genérico. Completa tus datos para calcular el tuyo", color = TextSecondary)
                            }
                        }
                    }
                }
                item {
                    // En el mismo elemento, también para no mover la posición de la foto pendiente.
                    if (day == today && stepCount != null) {
                        StepsCard(stepCount, onAllowSteps, Modifier.padding(bottom = 12.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val card = Modifier.weight(1f)
                        MacroCard("Proteínas", goal.proteinG, meals.sumOf { it.proteinG }, R.drawable.ic_protein, ProteinColor, card)
                        MacroCard("Carbos", goal.carbsG, meals.sumOf { it.carbsG }, R.drawable.ic_carbs, CarbsColor, card)
                        MacroCard("Grasas", goal.fatG, meals.sumOf { it.fatG }, R.drawable.ic_fat, FatColor, card)
                    }
                }
                item {
                    Text(
                        "Comidas",
                        Modifier.padding(top = 16.dp).semantics { heading() },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (preparingToday) {
                    item { Progress("Preparando foto…") }
                } else if (shownPhoto != null) {
                    item {
                        PendingPhotoCard(shownPhoto, notes, sending, photoError, onNotesChange, onSendPhoto, onDiscardPhoto)
                    }
                }
                when {
                    loading -> item {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.semantics { contentDescription = "Cargando comidas" })
                        }
                    }
                    dayError != null -> item {
                        Column {
                            ErrorText(dayError)
                            TextButton(onClick = onReloadDay) { Text("Reintentar") }
                        }
                    }
                    meals.isEmpty() -> item { Text("No hay comidas registradas este día.", color = TextSecondary) }
                }
                // La API las devuelve de la más antigua a la más reciente.
                items(meals.asReversed(), key = { it.id }) { meal ->
                    MealCard(meal, photoFile(meal.id), onClick = { openMealId = meal.id })
                }
            }
        }
    }

    if (openMeal != null) {
        MealDetailSheet(openMeal, photoFile(openMeal.id), onDismiss = { openMealId = null })
    }
    steps?.let { current ->
        ProfileStepsSheet(
            current,
            onChange = { steps = it },
            onDismiss = { steps = null },
            onSave = { activity, weightGoal ->
                steps = null
                current.draft.toProfile(activity, weightGoal, profile)?.let {
                    onSaveProfile(it) {
                        draft = null
                        scope.launch { list.animateScrollToItem(0) }
                    }
                }
            },
        )
    }
    if (choosingSource) {
        PhotoSourceSheet(
            onDismiss = { choosingSource = false },
            onTakePhoto = {
                choosingSource = false
                onTakePhoto()
            },
            onPickPhoto = {
                choosingSource = false
                onPickPhoto()
            },
        )
    }
    if (pickingDay) {
        DayPicker(day, today, onPick = selectDay, onDismiss = { pickingDay = false })
    }
    if (confirmingLogout) {
        AlertDialog(
            onDismissRequest = { confirmingLogout = false },
            title = { Text("¿Cerrar sesión?") },
            text = { Text("Se borrarán tus datos personales, tus rutinas, las calorías ganadas con ejercicio y la foto que no se haya enviado.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmingLogout = false
                    onLogout()
                }) { Text("Cerrar sesión") }
            },
            dismissButton = { TextButton(onClick = { confirmingLogout = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Header(onPickDay: () -> Unit, onLogout: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_leaf), null, Modifier.size(32.dp), tint = Accent)
        Spacer(Modifier.width(6.dp))
        Text("NutrIA", Modifier.weight(1f), fontSize = 28.sp, fontWeight = FontWeight.Bold)
        IconButton(
            onClick = onPickDay,
            colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.4f)),
        ) {
            Icon(painterResource(R.drawable.ic_calendar), "Elegir otro día", Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        IconButton(
            onClick = onLogout,
            colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.4f)),
        ) {
            Icon(painterResource(R.drawable.ic_logout), "Cerrar sesión", Modifier.size(20.dp))
        }
    }
}

@Composable
private fun DayTabs(
    day: LocalDate,
    today: LocalDate,
    section: Section,
    onSelect: (LocalDate) -> Unit,
    onSection: (Section) -> Unit,
) {
    val showingDay = section == Section.DAY
    Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Tab("Hoy", showingDay && day == today) { onSelect(today) }
        if (day != today) {
            val label = if (day == today.minusDays(1)) "Ayer" else day.format(dayFormat)
            Tab(label, showingDay) { onSelect(day) }
        }
        Tab("Ejercicios", section == Section.EXERCISES) { onSection(Section.EXERCISES) }
        Tab("Mis datos", section == Section.PROFILE) { onSection(Section.PROFILE) }
    }
}

@Composable
private fun Tab(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            label,
            color = if (selected) Color.White else TextSecondary,
            fontSize = 17.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        Box(
            Modifier
                .padding(top = 4.dp)
                .size(5.dp)
                .background(if (selected) Accent else Color.Transparent, CircleShape),
        )
    }
}

@Composable
private fun CaloriesCard(goal: Int, eaten: Int, extra: Int, rewards: List<Reward>, onRewardShown: () -> Unit) {
    val reward = rewards.firstOrNull()
    // Lo que se ve sumado: empieza sin lo pendiente de animar.
    val shown = remember { Animatable((extra - rewards.sumOf { it.calories }).toFloat()) }
    val badge = remember { Animatable(0f) }
    LaunchedEffect(reward, extra) {
        if (reward != null) {
            badge.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
            delay(1_000)
            badge.animateTo(0f, tween(300))
        }
        shown.animateTo((extra - rewards.drop(1).sumOf { it.calories }).toFloat(), tween(1_200))
        if (reward != null) onRewardShown()
    }
    val added = shown.value.roundToInt()
    val left = remaining(goal + added, eaten)
    Panel(Modifier.fillMaxWidth()) {
        Row(
            Modifier.graphicsLayer { alpha = 1f - 0.85f * badge.value.coerceIn(0f, 1f) }
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("${left.amount}", fontSize = 48.sp, lineHeight = 52.sp, fontWeight = FontWeight.Bold)
                Text(if (left.isOver) "Calorías de más" else "Calorías restantes", color = TextSecondary, fontSize = 14.sp)
                if (added > 0) Text("+$added kcal ganadas", color = ExtraColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Ring(
                left.progress, Accent, R.drawable.ic_calories, size = 112.dp, stroke = 12.dp,
                extra = shown.value / (goal + shown.value),
            )
        }
        if (reward != null) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 16.dp)
                    .graphicsLayer {
                        alpha = badge.value.coerceIn(0f, 1f)
                        scaleX = badge.value
                        scaleY = badge.value
                    }
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(reward.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("+${reward.calories} kcal", color = ExtraColor, fontSize = 40.sp, lineHeight = 48.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StepsCard(steps: Steps, onAllow: () -> Unit, modifier: Modifier) {
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_steps), null, Modifier.size(22.dp), tint = Accent)
                Spacer(Modifier.width(8.dp))
                if (steps is Steps.Count) {
                    Text("%,d".format(spanish, steps.value), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        " / ${"%,d".format(spanish, STEP_GOAL)} pasos",
                        Modifier.weight(1f), color = TextSecondary, fontSize = 14.sp,
                    )
                    val reached = steps.value >= STEP_GOAL
                    Text("+$STEP_CALORIES kcal", color = if (reached) ExtraColor else TextSecondary, fontSize = 14.sp)
                } else {
                    Text("Pasos", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            when (steps) {
                is Steps.Count -> LinearProgressIndicator(
                    { (steps.value / STEP_GOAL.toFloat()).coerceAtMost(1f) },
                    Modifier.fillMaxWidth().height(10.dp).semantics { contentDescription = "Pasos de hoy" },
                    trackColor = Track, drawStopIndicator = {},
                )
                Steps.NeedsPermission -> Button(onAllow, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Activar contador de pasos")
                }
                Steps.Unavailable -> Text(
                    "No se pueden contar los pasos. Comprueba que los Servicios de Google Play estén actualizados.",
                    color = TextSecondary, fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun MacroCard(name: String, goal: Int, eaten: Int, @DrawableRes icon: Int, color: Color, modifier: Modifier) {
    val left = remaining(goal, eaten)
    Panel(modifier) {
        Column(Modifier.padding(14.dp)) {
            Text("${left.amount} g", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(name, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (left.isOver) "de más" else "restantes", color = TextSecondary, fontSize = 12.sp, maxLines = 1)
            Ring(
                left.progress, color, icon, size = 68.dp, stroke = 7.dp,
                modifier = Modifier.padding(top = 12.dp).align(Alignment.CenterHorizontally),
            )
        }
    }
}

/** [extra] es la parte final del círculo, en azul, que se ha ganado con pasos y ejercicios. */
@Composable
private fun Ring(
    progress: Float,
    color: Color,
    @DrawableRes icon: Int,
    size: Dp,
    stroke: Dp,
    modifier: Modifier = Modifier,
    extra: Float = 0f,
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val line = Stroke(stroke.toPx(), cap = StrokeCap.Round)
            inset(stroke.toPx() / 2) {
                drawCircle(Track, style = line)
                if (extra > 0f) drawArc(ExtraColor, -90f - 360f * extra, 360f * extra, useCenter = false, style = line)
                if (progress > 0f) drawArc(color, -90f, 360f * progress, useCenter = false, style = line)
            }
        }
        Icon(
            painterResource(icon), null,
            Modifier.background(Track, CircleShape).padding(size * 0.08f).size(size * 0.2f),
            tint = color,
        )
    }
}

@Composable
private fun PendingPhotoCard(
    photo: ImageBitmap,
    notes: String,
    sending: Boolean,
    error: String?,
    onNotesChange: (String) -> Unit,
    onSend: () -> Unit,
    onDiscard: () -> Unit,
) {
    val controls = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboardHeight = WindowInsets.ime.getBottom(LocalDensity.current)
    // Mientras sube el teclado, mantiene a la vista el campo y los botones, no solo el cursor.
    LaunchedEffect(keyboardHeight, focused) {
        if (focused && keyboardHeight > 0) controls.bringIntoView()
    }
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    photo, "Foto de la comida",
                    Modifier.size(84.dp).clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Crop,
                )
                Spacer(Modifier.width(14.dp))
                if (sending) {
                    Progress("Analizando…")
                } else {
                    Text("Nueva comida", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Column(
                Modifier.bringIntoViewRequester(controls).onFocusChanged { focused = it.hasFocus },
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OutlinedTextField(
                    value = notes,
                    onValueChange = onNotesChange,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !sending,
                    label = { Text("Descripción (opcional)") },
                    placeholder = { Text("Ej.: 150 g de arroz, 2 huevos, 1 cucharada de aceite") },
                    supportingText = if (notes.length >= 400) {
                        { Text("${notes.length}/$MAX_NOTES", Modifier.fillMaxWidth(), textAlign = TextAlign.End) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    minLines = 3,
                    maxLines = 6,
                )
                if (error != null && !sending) ErrorText(error)
                Button(onClick = onSend, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !sending) {
                    Text(if (error == null) "Analizar comida" else "Reintentar")
                }
                TextButton(onClick = onDiscard, enabled = !sending) { Text("Descartar") }
            }
        }
    }
}

@Composable
private fun Progress(text: String) {
    Row(
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoSourceSheet(onDismiss: () -> Unit, onTakePhoto: () -> Unit, onPickPhoto: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Card) {
        SourceRow(R.drawable.ic_camera, "Hacer una foto", onTakePhoto)
        SourceRow(R.drawable.ic_gallery, "Elegir de la galería", onPickPhoto)
        Spacer(Modifier.heightIn(min = 16.dp))
    }
}

@Composable
private fun SourceRow(@DrawableRes icon: Int, text: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(text) },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp),
        leadingContent = { Icon(painterResource(icon), null, tint = Accent) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
internal fun ErrorText(message: String) {
    Text(
        message,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error,
        fontSize = 14.sp,
    )
}

@Composable
private fun MealCard(meal: Meal, photoFile: File, onClick: () -> Unit) {
    val side = 84.dp
    val image = rememberPhoto(photoFile, with(LocalDensity.current) { side.roundToPx() })?.image
    Panel(Modifier.fillMaxWidth()) {
        Row(
            Modifier.clickable(onClickLabel = "Ver detalle", role = Role.Button, onClick = onClick).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(side).clip(RoundedCornerShape(16.dp)).background(Track),
                contentAlignment = Alignment.Center,
            ) {
                if (image != null) {
                    Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(painterResource(R.drawable.ic_meal), null, Modifier.size(32.dp), tint = TextSecondary)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        meal.name, Modifier.weight(1f),
                        fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        meal.eatenAt.atZone(ZoneId.systemDefault()).format(timeFormat),
                        Modifier
                            .padding(start = 8.dp)
                            .background(Background, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                        fontSize = 12.sp,
                    )
                }
                Amount(R.drawable.ic_calories, Accent, "${meal.calories} kcal", "calorías")
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Amount(R.drawable.ic_protein, ProteinColor, "${meal.proteinG} g", "proteínas")
                    Amount(R.drawable.ic_carbs, CarbsColor, "${meal.carbsG} g", "carbohidratos")
                    Amount(R.drawable.ic_fat, FatColor, "${meal.fatG} g", "grasas")
                }
            }
        }
    }
}

@Composable
private fun Amount(@DrawableRes icon: Int, color: Color, text: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), label, Modifier.size(16.dp), tint = color)
        Spacer(Modifier.width(4.dp))
        Text(text, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
internal fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier, RoundedCornerShape(24.dp), color = Card, border = BorderStroke(1.dp, CardBorder), content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPicker(day: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    // DatePicker trabaja con la medianoche UTC del día elegido.
    fun LocalDate.utcMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = day.utcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today.utcMillis()
            override fun isSelectableYear(year: Int) = year <= today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onDismiss()
            }) { Text("Ver día") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    ) {
        DatePicker(state)
    }
}

@Preview
@Composable
private fun HomeScreenPreview() {
    NutrIATheme {
        HomeScreen(
            today = LocalDate.now(), day = LocalDate.now(), meals = emptyList(), loading = false, dayError = null,
            photo = ImageBitmap(400, 300), preparing = false, notes = "150 g de arroz", sending = false, photoError = null, profile = null, stepCount = Steps.Count(3250),
            training = Training(), rewards = emptyList(), photoFile = { File("") },
            onSelectDay = {}, onReloadDay = {}, onTakePhoto = {}, onPickPhoto = {}, onNotesChange = {},
            onSendPhoto = {}, onDiscardPhoto = {}, onSaveProfile = { _, _ -> }, onAllowSteps = {}, onSaveRoutine = {},
            onDeleteRoutine = {}, onMarkRoutine = { _, _ -> }, onRewardShown = {}, onLogout = {},
        )
    }
}
