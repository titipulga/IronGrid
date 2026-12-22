package com.irongrid.app.ui.screens.machines

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.irongrid.app.appViewModel
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.domain.Format
import com.irongrid.app.ui.components.EmptyState
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronTopBar
import com.irongrid.app.ui.components.Pill
import com.irongrid.app.ui.components.PlainTextField
import com.irongrid.app.ui.components.ScreenPadding
import com.irongrid.app.ui.components.SegmentedSwitcher
import com.irongrid.app.ui.components.Tag
import com.irongrid.app.ui.theme.IronColors

private enum class MachinesPage(val label: String) { SETUPS("Geräte-Setups"), CALCULATOR("Rechner") }

private enum class CalculatorPage(val label: String) {
    PLATES("Scheiben"),
    ONE_RM("e1RM & Ziel"),
    WARMUP("Aufwärmen"),
}

@Composable
fun MachinesScreen(onOpenExercise: (Long) -> Unit, viewModel: MachinesViewModel = appViewModel { MachinesViewModel(it) }) {
    var page by rememberSaveable { mutableStateOf(MachinesPage.SETUPS) }
    Column {
        IronTopBar("Geräte & Rechner") {
            if (page == MachinesPage.SETUPS) {
                IconButton(onClick = { onOpenExercise(0) }) {
                    Icon(Icons.Rounded.Add, "Eigenes Gerät anlegen", tint = IronColors.Green)
                }
            }
        }
        SegmentedSwitcher(
            MachinesPage.entries,
            page,
            { it.label },
            { page = it },
            Modifier.padding(horizontal = ScreenPadding, vertical = 4.dp),
        )
        when (page) {
            MachinesPage.SETUPS -> CatalogPage(viewModel, onOpenExercise)
            MachinesPage.CALCULATOR -> CalculatorPage(viewModel)
        }
    }
}

@Composable
private fun CatalogPage(viewModel: MachinesViewModel, onOpenExercise: (Long) -> Unit) {
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    CatalogFilters(query, { viewModel.query.value = it }, Modifier.padding(top = 8.dp))
    val list = exercises ?: return
    LazyColumn(
        contentPadding = PaddingValues(ScreenPadding, 10.dp, ScreenPadding, 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (list.isEmpty()) {
            item {
                EmptyState(
                    Icons.Rounded.SearchOff,
                    "Nichts gefunden",
                    "Passe Suche oder Filter an oder lege mit + ein eigenes Gerät an.",
                )
            }
        }
        items(list, key = { it.id }) { exercise -> ExerciseRow(exercise, Modifier.animateItem()) { onOpenExercise(exercise.id) } }
    }
}

/** Search field and filter pills, shared with the exercise picker. */
@Composable
fun CatalogFilters(query: CatalogQuery, onChange: (CatalogQuery) -> Unit, modifier: Modifier = Modifier) {
    var muscleMenu by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PlainTextField(
            query.text,
            { onChange(query.copy(text = it)) },
            "Übung oder Gerät suchen",
            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding),
            placeholder = "Übung oder Gerät suchen",
            leadingIcon = Icons.Rounded.Search,
            trailing = {
                if (query.text.isNotEmpty()) {
                    IconButton(onClick = { onChange(query.copy(text = "")) }) {
                        Icon(Icons.Rounded.Close, "Suche löschen", tint = IronColors.TextSecondary)
                    }
                }
            },
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = ScreenPadding),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Pill(
                query.muscle?.label ?: "Muskelgruppe ▾",
                selected = query.muscle != null,
                accent = IronColors.Blue,
                onClick = { if (query.muscle != null) onChange(query.copy(muscle = null)) else muscleMenu = true },
            )
            DropdownMenu(muscleMenu, onDismissRequest = { muscleMenu = false }, containerColor = IronColors.Elevated) {
                MuscleGroup.entries.forEach { muscle ->
                    DropdownMenuItem(
                        text = { Text(muscle.label) },
                        onClick = {
                            onChange(query.copy(muscle = muscle))
                            muscleMenu = false
                        },
                    )
                }
            }
            CatalogFilter.entries.forEach { filter ->
                Pill(filter.label, query.filter == filter, { onChange(query.copy(filter = filter)) })
            }
        }
    }
}

/** Short form of the saved setup, for example "Sitz: 4 · Pin: 2". Null if nothing is saved. */
fun ExerciseEntity.setupSummary(): String? = listOfNotNull(
    seatHeight.takeIf { it.isNotBlank() }?.let { "Sitz: $it" },
    padPosition.takeIf { it.isNotBlank() }?.let { "Polster: $it" },
    pinPosition.takeIf { it.isNotBlank() }?.let { "Pin: $it" },
    grip.takeIf { it.isNotBlank() }?.let { "Griff: $it" },
).takeIf { it.isNotEmpty() }?.joinToString(" · ")

@Composable
private fun ExerciseRow(exercise: ExerciseEntity, modifier: Modifier, onClick: () -> Unit) {
    IronCard(modifier, onClick = onClick, padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(exercise.name, style = MaterialTheme.typography.titleSmall, color = IronColors.TextPrimary)
                Hint(
                    buildString {
                        append(exercise.equipmentType.label)
                        if (exercise.equipmentType.usesPlates && exercise.baseWeightKg > 0) {
                            append(" · leer ").append(Format.kg(exercise.baseWeightKg)).append(" kg")
                        }
                        if (exercise.primaryMuscles.isNotEmpty()) {
                            append(" · ").append(exercise.primaryMuscles.joinToString(", ") { it.label })
                        }
                    },
                    color = IronColors.TextSecondary,
                )
                exercise.setupSummary()?.let { Tag(it, IronColors.Blue, Modifier.padding(top = 3.dp)) }
            }
            if (exercise.isCustom) Tag("Eigene", IronColors.Green)
        }
    }
}

@Composable
private fun CalculatorPage(viewModel: MachinesViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val machines by viewModel.machines.collectAsStateWithLifecycle()
    val bodyweight by viewModel.bodyweight.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(CalculatorPage.PLATES) }
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CalculatorPage.entries.forEach { Pill(it.label, page == it, { page = it }) }
        }
        when (page) {
            CalculatorPage.PLATES -> PlateCalculatorPanel(settings, machines, viewModel::updateSettings)
            CalculatorPage.ONE_RM -> OneRepMaxPanel(settings, bodyweight)
            CalculatorPage.WARMUP -> WarmupPanel(settings)
        }
    }
}
