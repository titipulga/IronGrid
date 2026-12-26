package com.irongrid.app.ui.screens.training

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.automirrored.rounded.ShowChart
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.irongrid.app.AppContainer
import com.irongrid.app.appViewModel
import com.irongrid.app.data.db.SessionExerciseWithSets
import com.irongrid.app.data.db.SessionWithExercises
import com.irongrid.app.data.db.SetEntity
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.IntensityDisplay
import com.irongrid.app.data.model.SetType
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.calculator.PersonalRecord
import com.irongrid.app.domain.calculator.PersonalRecords
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronSheet
import com.irongrid.app.ui.components.IronTopBar
import com.irongrid.app.ui.components.LabeledTextField
import com.irongrid.app.ui.components.MutedTags
import com.irongrid.app.ui.components.PrimaryButton
import com.irongrid.app.ui.components.ScreenPadding
import com.irongrid.app.ui.components.SecondaryButton
import com.irongrid.app.ui.components.SectionTitle
import com.irongrid.app.ui.components.StatTile
import com.irongrid.app.ui.components.executionTags
import com.irongrid.app.ui.screens.hypertrophy.WeekCheckSheet
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionDetailViewModel(private val container: AppContainer, private val sessionId: Long) : ViewModel() {
    val session: StateFlow<SessionWithExercises?> =
        container.workouts.session(sessionId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val settings: StateFlow<AppSettings> =
        container.settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    /** Only needed right after the workout, so nothing is calculated before it is asked for. */
    val records: StateFlow<List<PersonalRecord>?> = combine(
        container.workouts.loggedSets(),
        container.exercises.byId,
        container.bodyweights.history,
    ) { sets, exercises, bodyweights -> PersonalRecords.of(sessionId, sets, exercises, bodyweights) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun rename(name: String, note: String) {
        viewModelScope.launch { container.workouts.rename(sessionId, name.trim(), note.trim()) }
    }
}

@Composable
fun SessionDetailScreen(
    sessionId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpenChart: (Long) -> Unit,
    /** Shows the summary of the workout that has just ended. */
    justFinished: Boolean = false,
) {
    val viewModel = appViewModel(key = "session-$sessionId") { SessionDetailViewModel(it, sessionId) }
    val session by viewModel.session.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var renaming by rememberSaveable { mutableStateOf(false) }
    var checkWeek by rememberSaveable { mutableStateOf(false) }
    val workout = session

    Column {
        IronTopBar(workout?.session?.name.orEmpty(), onBack) {
            IconButton(onClick = { renaming = true }) { Icon(Icons.Rounded.Edit, "Name und Notiz bearbeiten") }
        }
        if (workout == null) return@Column
        val sets = workout.completedSets.filter { it.type != SetType.WARMUP }
        LazyColumn(
            contentPadding = PaddingValues(ScreenPadding, 0.dp, ScreenPadding, 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    Format.fullDate(Format.toDate(workout.session.startedAt)),
                    Modifier.fillMaxWidth(),
                    style = NumberStyles.Small,
                    color = IronColors.TextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            item {
                val duration = Format.shortDuration((workout.session.finishedAt ?: workout.session.startedAt) - workout.session.startedAt)
                val volume = Format.volume(sets.sumOf { it.totalKg * (it.reps ?: 0) })
                if (justFinished) {
                    val records by viewModel.records.collectAsStateWithLifecycle()
                    FinishedCard(duration, volume, records) { checkWeek = true }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile(duration, "Dauer", Modifier.weight(1f))
                        StatTile(sets.size.toString(), "Arbeitssätze", Modifier.weight(1f))
                        StatTile(volume, "Volumen (kg)", Modifier.weight(1f))
                    }
                }
            }
            if (workout.session.note.isNotBlank()) {
                item { IronCard { Text(workout.session.note, style = MaterialTheme.typography.bodyMedium, color = IronColors.TextPrimary) } }
            }
            items(workout.sortedExercises, key = { it.item.id }) { entry ->
                SessionExerciseCard(entry, settings) { onOpenChart(entry.exercise.id) }
            }
            item { SecondaryButton("Sätze bearbeiten", { onEdit(sessionId) }, Modifier.fillMaxWidth(), Icons.Rounded.Edit) }
        }
    }

    // The workout belongs to the running week.
    if (checkWeek) WeekCheckSheet(weekOffset = 0) { checkWeek = false }
    if (renaming && workout != null) {
        var name by remember { mutableStateOf(workout.session.name) }
        var note by remember { mutableStateOf(workout.session.note) }
        IronSheet("Training", { renaming = false }) {
            LabeledTextField("Name", name, { name = it })
            LabeledTextField("Notiz", note, { note = it }, placeholder = "Wie lief es?", singleLine = false)
            PrimaryButton(
                "Speichern",
                {
                    viewModel.rename(name, note)
                    renaming = false
                },
                Modifier.fillMaxWidth(),
                enabled = name.isNotBlank(),
            )
        }
    }
}

/** Short and quiet: what the workout was, new records and an optional look at the week. */
@Composable
private fun FinishedCard(duration: String, volume: String, records: List<PersonalRecord>?, onCheckWeek: () -> Unit) {
    IronCard {
        SectionTitle("Training gespeichert")
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(duration to "Dauer", "$volume kg" to "Volumen", (records?.size?.toString() ?: "–") to "Neue PRs").forEach { (value, label) ->
                Column(Modifier.weight(1f)) {
                    Text(value, style = NumberStyles.Large, color = IronColors.TextPrimary, maxLines = 1)
                    Hint(label, color = IronColors.TextSecondary)
                }
            }
        }
        records.orEmpty().take(MAX_RECORDS).forEach { record ->
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, Modifier.size(16.dp), tint = IronColors.Green)
                Text(
                    record.exerciseName,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("${record.value} (${record.change})", style = NumberStyles.Small, color = IronColors.TextSecondary)
            }
        }
        val more = records.orEmpty().size - MAX_RECORDS
        if (more > 0) Hint("und $more weitere", Modifier.padding(top = 6.dp))
        SecondaryButton("Wochen-Check ansehen", onCheckWeek, Modifier.fillMaxWidth().padding(top = 12.dp), contentColor = IronColors.TextSecondary)
    }
}

private const val MAX_RECORDS = 3

/** "100 + 2,5 = 102,5 kg" with an add-on weight, otherwise just the weight. */
fun weightText(set: SetEntity): String {
    val weight = Format.kg(set.weightKg ?: 0.0)
    return if (set.extraKg > 0) "$weight + ${Format.kg(set.extraKg)} = ${Format.kg(set.totalKg)} kg" else "$weight kg"
}

@Composable
private fun SessionExerciseCard(entry: SessionExerciseWithSets, settings: AppSettings, onClick: () -> Unit) {
    val asRpe = settings.intensityDisplay == IntensityDisplay.RPE
    // The switch for grip and stance is about the running workout, logged values stay visible.
    val shown = settings.copy(showExecution = true)
    IronCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(entry.exercise.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = IronColors.TextPrimary)
            Icon(Icons.AutoMirrored.Rounded.ShowChart, "Verlauf öffnen", tint = IronColors.Green)
        }
        MutedTags(executionTags(entry.exercise, entry.item.execution, shown), Modifier.padding(top = 2.dp))
        var working = 0
        entry.sortedSets.filter { it.completed }.forEach { set ->
            if (set.type == SetType.WORKING) working++
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (set.type == SetType.WORKING) "$working" else set.type.badge,
                    Modifier.width(28.dp),
                    style = NumberStyles.Small,
                    color = when (set.type) {
                        SetType.WORKING -> IronColors.TextSecondary
                        SetType.WARMUP -> IronColors.Blue
                        SetType.DROP -> IronColors.Amber
                    },
                )
                Text("${weightText(set)} × ${set.reps ?: 0}", Modifier.weight(1f), style = NumberStyles.Medium, color = IronColors.TextPrimary)
                if (set.type != SetType.WARMUP) set.rir?.let { Hint(Format.intensity(it, asRpe), color = IronColors.TextSecondary) }
            }
            if (set.hasOwnExecution) {
                val tags = executionTags(entry.exercise, set.ownExecution.orElse(entry.item.execution), shown)
                MutedTags(tags.ifEmpty { listOf("wie üblich") }, Modifier.padding(start = 28.dp, top = 3.dp))
            }
        }
    }
}
