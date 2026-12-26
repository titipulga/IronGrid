package com.irongrid.app.ui.screens.training

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.irongrid.app.AppContainer
import com.irongrid.app.appViewModel
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.TemplateExerciseEntity
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.Execution
import com.irongrid.app.data.model.IntensityDisplay
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.hypertrophy.ExecutionEngine
import com.irongrid.app.ui.components.ConfirmDialog
import com.irongrid.app.ui.components.EmptyState
import com.irongrid.app.ui.components.ExecutionChips
import com.irongrid.app.ui.components.ExecutionRow
import com.irongrid.app.ui.components.FieldLabel
import com.irongrid.app.ui.components.FocusShift
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IntensityPills
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronTopBar
import com.irongrid.app.ui.components.LabeledTextField
import com.irongrid.app.ui.components.PrimaryButton
import com.irongrid.app.ui.components.ScreenPadding
import com.irongrid.app.ui.components.SecondaryButton
import com.irongrid.app.ui.components.ValueStepper
import com.irongrid.app.ui.components.executionTags
import com.irongrid.app.ui.components.executionTitle
import com.irongrid.app.ui.theme.IronColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Progression targets that are configured per exercise, in templates and during a workout. */
data class ExerciseTargets(
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val rir: Int,
    val incrementKg: Double,
)

val INCREMENT_STEPS = listOf(0.5, 1.0, 1.25, 2.0, 2.5, 5.0, 7.5, 10.0, 15.0, 20.0)

/** Next larger or smaller usual increment. */
fun stepIncrement(current: Double, up: Boolean): Double =
    if (up) INCREMENT_STEPS.firstOrNull { it > current + 1e-6 } ?: current
    else INCREMENT_STEPS.lastOrNull { it < current - 1e-6 } ?: current

@Composable
fun TargetFields(targets: ExerciseTargets, asRpe: Boolean, onChange: (ExerciseTargets) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ValueStepper(
            "Sätze",
            targets.sets.toString(),
            { onChange(targets.copy(sets = (targets.sets - 1).coerceAtLeast(1))) },
            { onChange(targets.copy(sets = (targets.sets + 1).coerceAtMost(12))) },
        )
        ValueStepper(
            "Wiederholungen min.",
            targets.repMin.toString(),
            { onChange(targets.copy(repMin = (targets.repMin - 1).coerceAtLeast(1))) },
            {
                val min = (targets.repMin + 1).coerceAtMost(50)
                onChange(targets.copy(repMin = min, repMax = maxOf(min, targets.repMax)))
            },
        )
        ValueStepper(
            "Wiederholungen max.",
            targets.repMax.toString(),
            {
                val max = (targets.repMax - 1).coerceAtLeast(1)
                onChange(targets.copy(repMax = max, repMin = minOf(max, targets.repMin)))
            },
            { onChange(targets.copy(repMax = (targets.repMax + 1).coerceAtMost(50))) },
        )
        ValueStepper(
            "Steigerung",
            "${Format.kg(targets.incrementKg)} kg",
            { onChange(targets.copy(incrementKg = stepIncrement(targets.incrementKg, up = false))) },
            { onChange(targets.copy(incrementKg = stepIncrement(targets.incrementKg, up = true))) },
        )
        FieldLabel("Ziel-Intensität")
        IntensityPills(targets.rir, asRpe, { onChange(targets.copy(rir = it)) })
    }
}

class TemplateEditorViewModel(private val container: AppContainer, private val templateId: Long) : ViewModel() {
    data class Row(
        val key: Long,
        val exercise: ExerciseEntity,
        val targets: ExerciseTargets,
        /** What stays null is continued from the last workout. */
        val execution: Execution = Execution(),
    )

    var name by mutableStateOf("")
    val rows = mutableStateListOf<Row>()
    var loaded by mutableStateOf(false)
        private set
    private var savedState: Pair<String, List<Row>> = "" to emptyList()
    private var nextKey = 0L

    val isNew: Boolean get() = templateId == 0L
    val hasChanges: Boolean get() = savedState != name to rows.toList()
    val canSave: Boolean get() = name.isNotBlank() && rows.isNotEmpty()

    val catalog: StateFlow<List<ExerciseEntity>> =
        container.exercises.active.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val settings: StateFlow<AppSettings> =
        container.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    init {
        viewModelScope.launch {
            container.templates.get(templateId)?.let { template ->
                name = template.template.name
                rows += template.sortedExercises.map { (item, exercise) ->
                    Row(
                        nextKey++,
                        exercise,
                        ExerciseTargets(item.targetSets, item.repMin, item.repMax, item.targetRir, item.incrementKg),
                        item.execution,
                    )
                }
            }
            savedState = name to rows.toList()
            loaded = true
        }
    }

    fun add(ids: List<Long>) {
        viewModelScope.launch {
            val increment = container.settings.settings.first().defaultIncrementKg
            ids.mapNotNull { container.exercises.get(it) }.forEach {
                rows += Row(nextKey++, it, ExerciseTargets(sets = 3, repMin = 6, repMax = 10, rir = 0, incrementKg = increment))
            }
        }
    }

    suspend fun create(exercise: ExerciseEntity): Long = container.exercises.save(exercise)

    fun update(index: Int, targets: ExerciseTargets) {
        rows[index] = rows[index].copy(targets = targets)
    }

    fun updateExecution(index: Int, execution: Execution) {
        // An empty choice leaves the decision to the last workout, just like none.
        rows[index] = rows[index].copy(execution = execution.copy(config = execution.config?.takeIf { !it.isEmpty }))
    }

    fun move(index: Int, delta: Int) {
        val to = index + delta
        if (to in rows.indices) rows.add(to, rows.removeAt(index))
    }

    fun remove(index: Int) {
        rows.removeAt(index)
    }

    fun save(onDone: () -> Unit) {
        if (!canSave) return
        viewModelScope.launch {
            container.templates.save(
                templateId,
                name.trim(),
                rows.mapIndexed { index, row ->
                    TemplateExerciseEntity(
                        templateId = templateId,
                        exerciseId = row.exercise.id,
                        orderIndex = index,
                        targetSets = row.targets.sets,
                        repMin = row.targets.repMin,
                        repMax = row.targets.repMax,
                        targetRir = row.targets.rir,
                        incrementKg = row.targets.incrementKg,
                        executionConfig = row.execution.config,
                        stretchHoldSec = row.execution.stretchHoldSec,
                        contractionHoldSec = row.execution.contractionHoldSec,
                    )
                },
            )
            onDone()
        }
    }
}

@Composable
fun TemplateEditorScreen(templateId: Long, onBack: () -> Unit) {
    val viewModel = appViewModel(key = "template-$templateId") { TemplateEditorViewModel(it, templateId) }
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var picking by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val leave = { if (viewModel.hasChanges) confirmDiscard = true else onBack() }
    BackHandler(enabled = viewModel.hasChanges) { confirmDiscard = true }

    Column(Modifier.imePadding()) {
        IronTopBar(if (viewModel.isNew) "Neue Vorlage" else "Vorlage bearbeiten", onBack = leave)
        if (!viewModel.loaded) return@Column
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(ScreenPadding, 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { LabeledTextField("Name", viewModel.name, { viewModel.name = it }, placeholder = "z. B. Oberkörper A") }
            if (viewModel.rows.isEmpty()) {
                item { EmptyState(Icons.Rounded.Add, "Noch keine Übungen", "Füge Übungen aus dem Katalog hinzu oder lege eigene an.") }
            }
            itemsIndexed(viewModel.rows, key = { _, row -> row.key }) { index, row ->
                TemplateExerciseCard(
                    row,
                    settings,
                    isFirst = index == 0,
                    isLast = index == viewModel.rows.lastIndex,
                    onChange = { viewModel.update(index, it) },
                    onExecution = { viewModel.updateExecution(index, it) },
                    onMove = { viewModel.move(index, it) },
                    onRemove = { viewModel.remove(index) },
                    modifier = Modifier.animateItem(),
                )
            }
            item {
                SecondaryButton("Übungen hinzufügen", { picking = true }, Modifier.fillMaxWidth(), Icons.Rounded.Add, IronColors.Blue)
            }
        }
        PrimaryButton(
            "Vorlage speichern",
            { viewModel.save(onBack) },
            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 10.dp),
            enabled = viewModel.canSave && viewModel.hasChanges,
        )
    }

    if (picking) {
        ExercisePicker(
            catalog,
            viewModel::create,
            onPicked = {
                viewModel.add(it)
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
    if (confirmDiscard) {
        ConfirmDialog(
            "Änderungen verwerfen?",
            "Deine Änderungen an dieser Vorlage sind noch nicht gespeichert.",
            "Verwerfen",
            onConfirm = onBack,
            onDismiss = { confirmDiscard = false },
            destructive = true,
        )
    }
}

fun targetSummary(targets: ExerciseTargets, asRpe: Boolean): String =
    "${targets.sets} × ${targets.repMin}–${targets.repMax} · ${Format.intensity(targets.rir, asRpe)} · +${Format.kg(targets.incrementKg)} kg"

@Composable
private fun TemplateExerciseCard(
    row: TemplateEditorViewModel.Row,
    settings: AppSettings,
    isFirst: Boolean,
    isLast: Boolean,
    onChange: (ExerciseTargets) -> Unit,
    onExecution: (Execution) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val asRpe = settings.intensityDisplay == IntensityDisplay.RPE
    IronCard(modifier, onClick = { expanded = !expanded }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(row.exercise.name, style = MaterialTheme.typography.titleSmall, color = IronColors.TextPrimary)
                Text(targetSummary(row.targets, asRpe), style = MaterialTheme.typography.bodySmall, color = IronColors.Green)
                val tags = executionTags(row.exercise, row.execution, settings)
                if (tags.isNotEmpty()) Hint(tags.joinToString(" · "), color = IronColors.TextSecondary)
            }
            IconButton(onClick = { onMove(-1) }, enabled = !isFirst) {
                Icon(Icons.Rounded.KeyboardArrowUp, "${row.exercise.name} nach oben", tint = if (isFirst) IronColors.Border else IronColors.TextSecondary)
            }
            IconButton(onClick = { onMove(1) }, enabled = !isLast) {
                Icon(Icons.Rounded.KeyboardArrowDown, "${row.exercise.name} nach unten", tint = if (isLast) IronColors.Border else IronColors.TextSecondary)
            }
        }
        if (expanded) {
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TargetFields(row.targets, asRpe, onChange)
                TemplateExecution(row, settings, onExecution)
                SecondaryButton("Aus Vorlage entfernen", onRemove, Modifier.fillMaxWidth(), Icons.Rounded.Delete, IronColors.Red)
            }
        }
    }
}

@Composable
private fun TemplateExecution(row: TemplateEditorViewModel.Row, settings: AppSettings, onChange: (Execution) -> Unit) {
    val choices = remember(row.exercise) { ExecutionEngine.choices(row.exercise) }
    val title = executionTitle(settings, choices) ?: return
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ExecutionRow(title, executionTags(row.exercise, row.execution, settings), expanded, { expanded = !expanded })
        if (expanded) {
            ExecutionChips(
                if (settings.showExecution) choices else emptyList(),
                row.execution,
                settings.showHolds,
                onOption = { onChange(row.execution.toggled(it)) },
                onHold = { kind, seconds -> onChange(row.execution.withHold(kind, seconds)) },
                showUsual = false,
            )
            if (settings.showExecution && choices.isNotEmpty()) FocusShift(ExecutionEngine.focusShift(row.exercise, row.execution.config))
            Hint("Was du offen lässt, übernimmt das Training vom letzten Mal.")
        }
    }
}
