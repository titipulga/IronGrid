package com.irongrid.app.ui.screens.training

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.irongrid.app.appViewModel
import com.irongrid.app.data.db.SetEntity
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.IntensityDisplay
import com.irongrid.app.data.model.SetType
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.hypertrophy.ExecutionEngine
import com.irongrid.app.domain.hypertrophy.ProgressionResult
import com.irongrid.app.domain.hypertrophy.ProgressionStatus
import com.irongrid.app.ui.components.ConfirmDialog
import com.irongrid.app.ui.components.EmptyState
import com.irongrid.app.ui.components.ExecutionChips
import com.irongrid.app.ui.components.ExecutionRow
import com.irongrid.app.ui.components.FocusShift
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IntensityPills
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronSheet
import com.irongrid.app.ui.components.IronTopBar
import com.irongrid.app.ui.components.NumberField
import com.irongrid.app.ui.components.Pill
import com.irongrid.app.ui.components.PrimaryButton
import com.irongrid.app.ui.components.ScreenPadding
import com.irongrid.app.ui.components.SecondaryButton
import com.irongrid.app.ui.components.StepButton
import com.irongrid.app.ui.components.executionTags
import com.irongrid.app.ui.components.executionTitle
import com.irongrid.app.ui.screens.machines.MachinePhoto
import com.irongrid.app.ui.screens.machines.PlateCalculatorPanel
import com.irongrid.app.ui.screens.machines.SetupFields
import com.irongrid.app.ui.screens.machines.WarmupPanel
import com.irongrid.app.ui.screens.machines.setupSummary
import com.irongrid.app.ui.theme.FieldShape
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import com.irongrid.app.ui.theme.PillShape
import kotlinx.coroutines.delay

const val REST_TIMER_TAG = "rest_timer"

/** With larger text the last set and the RIR selection no longer fit into one row. */
private const val MAX_FONT_SCALE_SIDE_BY_SIDE = 1.2f

private enum class WorkoutSheet { SETUP, WARMUP, PLATES, TARGETS }

@Composable
fun WorkoutScreen(
    sessionId: Long,
    onBack: () -> Unit,
    onFinished: (Long) -> Unit,
    onOpenChart: (Long) -> Unit,
) {
    val viewModel = appViewModel(key = "workout-$sessionId") { WorkoutViewModel(it, sessionId) }
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val timer by viewModel.restTimer.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var picking by rememberSaveable { mutableStateOf(false) }
    var confirmFinish by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var sheet by rememberSaveable { mutableStateOf<Pair<WorkoutSheet, Long>?>(null) }

    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    val state = ui ?: return
    if (state.isRunning && state.settings.autoStartTimer) RequestNotificationPermission()

    val list = rememberLazyListState()
    var timerBarHeight by remember { mutableIntStateOf(0) }
    val timerSpace = if (timer != null) timerBarHeight else 0
    LaunchedEffect(timerSpace) {
        // The bar appears over the end of the list: keep what was visible there visible.
        val info = list.layoutInfo
        if (timerSpace > 0 && info.visibleItemsInfo.lastOrNull()?.index == info.totalItemsCount - 1) {
            list.animateScrollToItem(info.totalItemsCount - 1)
        }
    }

    Box(Modifier.fillMaxSize().imePadding()) {
        Column {
            WorkoutTopBar(
                state,
                onBack = onBack,
                onStartTimer = viewModel::startTimer,
                onFinish = { if (state.isRunning || state.openSets > 0) confirmFinish = true else onBack() },
                onDiscard = { confirmDiscard = true },
            )
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 24.dp + with(LocalDensity.current) { timerSpace.toDp() }),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.exercises.isEmpty()) {
                    item { EmptyState(Icons.Rounded.FitnessCenter, "Bereit?", "Füge deine erste Übung hinzu und leg los.") }
                }
                items(state.exercises, key = { it.item.id }) { exercise ->
                    ExerciseCard(
                        exercise,
                        state.settings,
                        viewModel,
                        onSheet = { sheet = it to exercise.item.id },
                        onOpenChart = { onOpenChart(exercise.exercise.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
                item {
                    SecondaryButton(
                        "Übung hinzufügen",
                        { picking = true },
                        Modifier.fillMaxWidth(),
                        Icons.Rounded.Add,
                        IronColors.Blue,
                    )
                }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(12.dp)) {
            SnackbarHost(snackbar)
            timer?.let {
                RestTimerBar(
                    it,
                    viewModel.restTimer::adjust,
                    viewModel.restTimer::skip,
                    Modifier.testTag(REST_TIMER_TAG).onSizeChanged { size -> timerBarHeight = size.height },
                )
            }
        }
    }

    sheet?.let { (kind, id) ->
        state.exercises.firstOrNull { it.item.id == id }?.let { WorkoutSheetContent(kind, it, state, viewModel) { sheet = null } }
    }
    if (picking) {
        ExercisePicker(
            catalog,
            viewModel::createExercise,
            onPicked = {
                viewModel.addExercises(it)
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
    if (confirmFinish) {
        ConfirmDialog(
            if (state.isRunning) "Training beenden?" else "Bearbeitung abschließen?",
            when {
                state.completedSets == 0 && state.isRunning -> "Du hast noch keinen Satz abgehakt. Das Training wird nicht gespeichert."
                state.openSets == 1 -> "1 offener Satz wird entfernt."
                state.openSets > 0 -> "${state.openSets} offene Sätze werden entfernt."
                else -> "Alle Sätze sind abgehakt. Stark!"
            },
            if (state.isRunning) "Beenden" else "Fertig",
            onConfirm = { viewModel.finish { kept -> if (kept) onFinished(sessionId) else onBack() } },
            onDismiss = { confirmFinish = false },
        )
    }
    if (confirmDiscard) {
        ConfirmDialog(
            if (state.isRunning) "Training verwerfen?" else "Training löschen?",
            "Alle Sätze dieses Trainings werden endgültig gelöscht.",
            if (state.isRunning) "Verwerfen" else "Löschen",
            onConfirm = { viewModel.discard(onBack) },
            onDismiss = { confirmDiscard = false },
            destructive = true,
        )
    }
}

/** Asked once per workout screen, the timer also works without the notification. */
@Composable
private fun RequestNotificationPermission() {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(RequestPermission()) { }
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted && !asked) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun WorkoutTopBar(
    state: WorkoutUi,
    onBack: () -> Unit,
    onStartTimer: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    IronTopBar(state.session.name, onBack) {
        TextButton(onClick = onFinish) { Text(if (state.isRunning) "Beenden" else "Fertig") }
        IconButton(onClick = { menu = true }) {
            Icon(Icons.Rounded.MoreVert, "Weitere Optionen")
            DropdownMenu(menu, onDismissRequest = { menu = false }, containerColor = IronColors.Elevated) {
                DropdownMenuItem(
                    text = { Text(if (state.isRunning) "Training verwerfen" else "Training löschen", color = IronColors.Red) },
                    onClick = {
                        menu = false
                        onDiscard()
                    },
                )
            }
        }
    }
    if (state.isRunning) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding).padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val elapsed = rememberElapsedSeconds(state.session.startedAt)
            Text(Format.clock(elapsed), style = NumberStyles.Medium, color = IronColors.TextPrimary)
            Text(
                "  ·  ${state.completedSets} ${if (state.completedSets == 1) "Satz" else "Sätze"}",
                Modifier.weight(1f),
                style = NumberStyles.Small,
                color = IronColors.TextSecondary,
            )
            Row(
                Modifier.clip(PillShape).clickable(onClick = onStartTimer, role = Role.Button).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Rounded.Timer, contentDescription = null, Modifier.size(18.dp), tint = IronColors.Blue)
                Text(
                    "Pause ${Format.clock(state.settings.restTimerSeconds.toLong())}",
                    style = MaterialTheme.typography.labelMedium,
                    color = IronColors.Blue,
                )
            }
        }
    }
}

@Composable
fun rememberElapsedSeconds(startedAt: Long): Long {
    val elapsed by produceState((System.currentTimeMillis() - startedAt) / 1000, startedAt) {
        while (true) {
            value = (System.currentTimeMillis() - startedAt) / 1000
            delay(1000)
        }
    }
    return elapsed
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseCard(
    exercise: ExerciseUi,
    settings: AppSettings,
    viewModel: WorkoutViewModel,
    onSheet: (WorkoutSheet) -> Unit,
    onOpenChart: () -> Unit,
    modifier: Modifier,
) {
    val asRpe = settings.intensityDisplay == IntensityDisplay.RPE
    IronCard(modifier, padding = PaddingValues(12.dp)) {
        ExerciseHeader(exercise, asRpe, viewModel, onSheet, onOpenChart)
        ExecutionSection(exercise, settings, viewModel)
        ProgressionBanner(exercise, onApply = { viewModel.applySuggestion(exercise) })
        FlowRow(
            Modifier.padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Pill("Aufwärmen", selected = false, onClick = { onSheet(WorkoutSheet.WARMUP) })
            Pill(
                if (exercise.exercise.equipmentType.hasStack) "Gewicht-Rechner" else "Scheiben",
                selected = false,
                onClick = { onSheet(WorkoutSheet.PLATES) },
            )
            if (exercise.exercise.equipmentType.hasStack) {
                Pill("+ Extra", exercise.showExtra, { viewModel.toggleExtra(exercise) }, accent = IronColors.Blue)
            }
        }
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            exercise.sets.forEach { set ->
                androidx.compose.runtime.key(set.set.id) { SetRow(set, exercise, settings, viewModel) }
            }
        }
        SecondaryButton(
            "Satz hinzufügen",
            { viewModel.addSet(exercise) },
            Modifier.fillMaxWidth().padding(top = 10.dp),
            Icons.Rounded.Add,
            IronColors.TextSecondary,
        )
    }
}

@Composable
private fun ExerciseHeader(
    exercise: ExerciseUi,
    asRpe: Boolean,
    viewModel: WorkoutViewModel,
    onSheet: (WorkoutSheet) -> Unit,
    onOpenChart: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clickable(onClickLabel = "Verlauf öffnen", onClick = onOpenChart)) {
            Text(exercise.exercise.name, style = MaterialTheme.typography.titleMedium, color = IronColors.TextPrimary)
            Text(targetSummary(exercise.targets, asRpe), style = MaterialTheme.typography.bodySmall, color = IronColors.TextSecondary)
        }
        IconButton(onClick = { menu = true }) {
            Icon(Icons.Rounded.MoreVert, "Optionen für ${exercise.exercise.name}", tint = IronColors.TextSecondary)
            DropdownMenu(menu, onDismissRequest = { menu = false }, containerColor = IronColors.Elevated) {
                listOf<Pair<String, () -> Unit>>(
                    "Ziele anpassen" to { onSheet(WorkoutSheet.TARGETS) },
                    "Verlauf anzeigen" to onOpenChart,
                    "Nach oben" to { viewModel.moveExercise(exercise, -1) },
                    "Nach unten" to { viewModel.moveExercise(exercise, 1) },
                    "Übung entfernen" to { viewModel.removeExercise(exercise) },
                ).forEach { (label, action) ->
                    DropdownMenuItem(
                        text = { Text(label, color = if (label == "Übung entfernen") IronColors.Red else IronColors.TextPrimary) },
                        onClick = {
                            menu = false
                            action()
                        },
                    )
                }
            }
        }
    }
    val setup = exercise.exercise.setupSummary()
    Row(
        Modifier
            .padding(top = 4.dp)
            .clip(PillShape)
            .background(IronColors.Blue.copy(alpha = if (setup != null) 0.15f else 0.08f))
            .clickable(role = Role.Button, onClickLabel = "Setup bearbeiten") { onSheet(WorkoutSheet.SETUP) }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.Tune, contentDescription = null, Modifier.size(14.dp), tint = IronColors.Blue)
        Text(
            setup ?: "Setup eintragen",
            style = MaterialTheme.typography.labelMedium,
            color = IronColors.Blue,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Grip, stance, angle and pauses: one quiet line until it is opened. */
@Composable
private fun ExecutionSection(exercise: ExerciseUi, settings: AppSettings, viewModel: WorkoutViewModel) {
    val title = executionTitle(settings, exercise.choices) ?: return
    var expanded by rememberSaveable { mutableStateOf(false) }
    // Null edits the whole exercise.
    var setId by rememberSaveable { mutableStateOf<Long?>(null) }
    val set = exercise.sets.firstOrNull { it.set.id == setId }?.set
    val execution = set?.ownExecution?.orElse(exercise.item.execution) ?: exercise.item.execution
    ExecutionRow(title, executionTags(exercise.exercise, exercise.item.execution, settings), expanded, {
        expanded = !expanded
        setId = null
    }, Modifier.padding(top = 2.dp))
    if (!expanded) return
    val choices = if (settings.showExecution) exercise.choices else emptyList()
    Column(Modifier.padding(top = 4.dp, bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val working = exercise.sets.filter { it.set.type != SetType.WARMUP }
        if (working.size > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Pill("Alle Sätze", set == null, { setId = null }, accent = IronColors.Blue, horizontalPadding = 11)
                working.forEach { row ->
                    val own = if (row.set.hasOwnExecution) " •" else ""
                    val label = if (row.set.type == SetType.DROP) "Dropsatz" else "Satz ${row.badge}"
                    Pill(label + own, row.set.id == set?.id, { setId = row.set.id }, accent = IronColors.Blue, horizontalPadding = 11)
                }
            }
        }
        ExecutionChips(
            choices,
            execution,
            settings.showHolds,
            onOption = { viewModel.toggleOption(exercise, set?.id, it) },
            onHold = { kind, seconds -> viewModel.setHold(exercise, set?.id, kind, seconds ?: 0) },
        )
        if (choices.isNotEmpty()) FocusShift(ExecutionEngine.focusShift(exercise.exercise, execution.config))
        if (set?.hasOwnExecution == true) {
            Pill("Wieder wie alle Sätze", selected = false, onClick = { viewModel.clearSetExecution(set.id) })
        }
    }
}

@Composable
private fun ProgressionBanner(exercise: ExerciseUi, onApply: () -> Unit) {
    val live = exercise.progression
    val result = live ?: exercise.lastProgression ?: return
    val color = when (result.status) {
        ProgressionStatus.INCREASE -> IronColors.Green
        ProgressionStatus.HOLD -> IronColors.Blue
        ProgressionStatus.DECREASE -> IronColors.Amber
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(FieldShape)
            .background(color.copy(alpha = 0.13f))
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 2.dp)) {
            Text(progressionText(result), style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = color)
            val detail = when {
                live == null -> "Ergebnis vom letzten Mal"
                result.isProvisional -> "Zwischenstand nach ${result.completedSets} von ${result.targetSets} Sätzen"
                result.suggestedWeightKg != null -> "Nächstes Mal ${Format.kg(result.suggestedWeightKg)} kg"
                else -> null
            }
            if (detail != null) Text(detail, style = MaterialTheme.typography.labelSmall, color = IronColors.TextSecondary)
        }
        // Only useful before the first set, afterwards the recommendation is for the next workout.
        if (live == null && result.suggestedWeightKg != null) {
            TextButton(onClick = onApply) {
                Text("${Format.kg(result.suggestedWeightKg)} kg übernehmen", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun progressionText(result: ProgressionResult): String = when (result.status) {
    ProgressionStatus.INCREASE -> "↑ Gewicht steigern (+${Format.kg(result.incrementKg)} kg)"
    ProgressionStatus.HOLD -> "→ Gewicht halten · mehr Wdh"
    ProgressionStatus.DECREASE -> "↓ Gewicht prüfen"
}

@Composable
private fun SetRow(row: SetUi, exercise: ExerciseUi, settings: AppSettings, viewModel: WorkoutViewModel) {
    val set = row.set
    val asRpe = settings.intensityDisplay == IntensityDisplay.RPE
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val label = "Satz ${row.badge}"
    Column(
        Modifier
            .fillMaxWidth()
            .clip(FieldShape)
            .background(if (set.completed) IronColors.GreenPill.copy(alpha = 0.75f) else Color.Transparent)
            .padding(vertical = if (set.completed) 6.dp else 2.dp, horizontal = if (set.completed) 4.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SetBadge(row, onCycle = { viewModel.cycleType(set.id) }, onDelete = { viewModel.deleteSet(set.id) })
            NumberField(
                value = set.weightKg,
                onValueChange = { viewModel.setWeight(set.id, it) },
                label = "$label Gewicht",
                modifier = Modifier.weight(1f),
                placeholder = row.ghost?.weightKg?.let(Format::kg) ?: if (exercise.exercise.equipmentType == EquipmentType.BODYWEIGHT) "+0" else "kg",
                suffix = "kg",
            )
            StepButton(Icons.Rounded.Remove, "$label Wiederholung weniger", {
                focusManager.clearFocus()
                viewModel.stepReps(row, -1, exercise.item)
            })
            NumberField(
                value = set.reps?.toDouble(),
                onValueChange = { viewModel.setReps(set.id, it?.toInt()) },
                label = "$label Wiederholungen",
                modifier = Modifier.width(46.dp),
                placeholder = row.ghost?.reps?.toString() ?: "Wdh",
                integer = true,
            )
            StepButton(Icons.Rounded.Add, "$label Wiederholung mehr", {
                focusManager.clearFocus()
                viewModel.stepReps(row, 1, exercise.item)
            })
            CheckButton(set.completed, label) {
                focusManager.clearFocus()
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.toggleCompleted(row, exercise)
            }
        }
        if (exercise.showExtra) ExtraRow(set, row.ghost, label) { viewModel.setExtra(set.id, it) }
        val intensity = @Composable {
            if (set.type != SetType.WARMUP) IntensityPills(set.rir, asRpe, { viewModel.setRir(set.id, it) })
        }
        if (LocalDensity.current.fontScale > MAX_FONT_SCALE_SIDE_BY_SIDE) {
            GhostValue(row.ghost, asRpe, Modifier.fillMaxWidth())
            intensity()
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GhostValue(row.ghost, asRpe, Modifier.weight(1f).padding(end = 6.dp))
                intensity()
            }
        }
        if (set.hasOwnExecution && (settings.showExecution || settings.showHolds)) {
            val tags = executionTags(exercise.exercise, set.ownExecution.orElse(exercise.item.execution), settings)
            Hint("Nur dieser Satz: ${tags.joinToString(" · ").ifEmpty { "wie üblich" }}", Modifier.padding(start = 2.dp), IronColors.TextSecondary)
        }
    }
}

/** Tap cycles the type, a long press opens all options. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SetBadge(row: SetUi, onCycle: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val color = when (row.set.type) {
        SetType.WORKING -> IronColors.TextPrimary
        SetType.WARMUP -> IronColors.Blue
        SetType.DROP -> IronColors.Amber
    }
    Box(
        Modifier
            .size(34.dp, 44.dp)
            .clip(FieldShape)
            .background(color.copy(alpha = 0.12f))
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Satzart wechseln",
                onLongClickLabel = "Satz löschen",
                onLongClick = { menu = true },
                onClick = onCycle,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(row.badge, style = NumberStyles.Medium, color = color)
        DropdownMenu(menu, onDismissRequest = { menu = false }, containerColor = IronColors.Elevated) {
            DropdownMenuItem(
                text = { Text("${row.set.type.label} löschen", color = IronColors.Red) },
                onClick = {
                    menu = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun CheckButton(checked: Boolean, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(FieldShape)
            .background(if (checked) IronColors.Green else IronColors.Elevated)
            .clickable(role = Role.Checkbox, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.Check,
            if (checked) "$label wieder öffnen" else "$label abhaken",
            tint = if (checked) IronColors.Background else IronColors.TextMuted,
        )
    }
}

private val QUICK_EXTRAS = listOf(1.25, 2.5, 5.0)

@Composable
private fun ExtraRow(set: SetEntity, ghost: SetEntity?, label: String, onChange: (Double) -> Unit) {
    // Checking off an untouched set takes over the add-on plates together with the weight.
    val ghostExtra = ghost?.extraKg?.takeIf { it > 0 && set.weightKg == null }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("+", Modifier.width(34.dp), style = NumberStyles.Medium, color = IronColors.Blue, textAlign = TextAlign.Center)
        NumberField(
            value = set.extraKg.takeIf { it > 0 },
            onValueChange = { onChange(it ?: 0.0) },
            label = "$label Zusatzgewicht",
            modifier = Modifier.width(72.dp),
            placeholder = ghostExtra?.let(Format::kg) ?: "Extra",
            height = 36.dp,
            textStyle = NumberStyles.Small,
        )
        QUICK_EXTRAS.forEach { kg ->
            Text(
                Format.kg(kg),
                Modifier
                    .clip(PillShape)
                    .background(if (set.extraKg == kg) IronColors.Blue.copy(alpha = 0.2f) else IronColors.Elevated)
                    .clickable(onClickLabel = "Zusatzgewicht setzen") { onChange(if (set.extraKg == kg) 0.0 else kg) }
                    .padding(horizontal = 9.dp, vertical = 9.dp),
                style = NumberStyles.Tiny,
                color = if (set.extraKg == kg) IronColors.Blue else IronColors.TextSecondary,
            )
        }
        Spacer(Modifier.weight(1f))
        if (set.weightKg != null) {
            Text("= ${Format.kg(set.totalKg)} kg", style = NumberStyles.Small, color = IronColors.TextPrimary, maxLines = 1)
        }
    }
}

@Composable
private fun GhostValue(ghost: SetEntity?, asRpe: Boolean, modifier: Modifier) {
    Column(modifier) {
        if (ghost == null) {
            Text("–", style = NumberStyles.Tiny, color = IronColors.TextMuted)
            return@Column
        }
        val weight = Format.kg(ghost.weightKg ?: 0.0) + if (ghost.extraKg > 0) "+${Format.kg(ghost.extraKg)}" else ""
        Text(
            "Zuletzt $weight ×\u00A0${ghost.reps ?: 0}",
            style = NumberStyles.Tiny,
            color = IronColors.TextSecondary,
            maxLines = 2,
        )
        ghost.rir?.let { Text(Format.intensity(it, asRpe), style = NumberStyles.Tiny, color = IronColors.TextMuted) }
    }
}

@Composable
private fun WorkoutSheetContent(
    kind: WorkoutSheet,
    exercise: ExerciseUi,
    state: WorkoutUi,
    viewModel: WorkoutViewModel,
    onDismiss: () -> Unit,
) {
    val entity = exercise.exercise
    when (kind) {
        WorkoutSheet.SETUP -> {
            var draft by remember { mutableStateOf(entity) }
            IronSheet("Setup", onDismiss, subtitle = entity.name) {
                entity.photoFileName?.let { MachinePhoto(viewModel.photoFile(it)) }
                SetupFields(draft, update = { draft = it(draft) })
                PrimaryButton(
                    "Speichern",
                    {
                        viewModel.saveSetup(draft)
                        onDismiss()
                    },
                    Modifier.fillMaxWidth(),
                )
            }
        }

        WorkoutSheet.WARMUP -> IronSheet("Aufwärmsatz-Rechner", onDismiss, subtitle = entity.name) {
            WarmupPanel(state.settings, entity, exercise.workingWeightKg) {
                viewModel.insertWarmups(exercise, it)
                onDismiss()
            }
        }

        WorkoutSheet.PLATES -> IronSheet("Gewicht-Rechner", onDismiss, subtitle = entity.name) {
            val machines by viewModel.catalog.collectAsStateWithLifecycle()
            PlateCalculatorPanel(state.settings, machines, viewModel::updateSettings, entity, exercise.workingWeightKg)
        }

        WorkoutSheet.TARGETS -> IronSheet("Ziele anpassen", onDismiss, subtitle = "Gilt nur für dieses Training") {
            TargetFields(exercise.targets, state.asRpe) { viewModel.updateTargets(exercise, it) }
        }
    }
}
