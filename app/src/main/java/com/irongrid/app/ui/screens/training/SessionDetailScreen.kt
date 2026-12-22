package com.irongrid.app.ui.screens.training

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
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
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronSheet
import com.irongrid.app.ui.components.IronTopBar
import com.irongrid.app.ui.components.LabeledTextField
import com.irongrid.app.ui.components.PrimaryButton
import com.irongrid.app.ui.components.ScreenPadding
import com.irongrid.app.ui.components.SecondaryButton
import com.irongrid.app.ui.components.StatTile
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionDetailViewModel(private val container: AppContainer, private val sessionId: Long) : ViewModel() {
    val session: StateFlow<SessionWithExercises?> =
        container.workouts.session(sessionId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val settings: StateFlow<AppSettings> =
        container.settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun rename(name: String, note: String) {
        viewModelScope.launch { container.workouts.rename(sessionId, name.trim(), note.trim()) }
    }
}

@Composable
fun SessionDetailScreen(sessionId: Long, onBack: () -> Unit, onEdit: (Long) -> Unit, onOpenChart: (Long) -> Unit) {
    val viewModel = appViewModel(key = "session-$sessionId") { SessionDetailViewModel(it, sessionId) }
    val session by viewModel.session.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var renaming by rememberSaveable { mutableStateOf(false) }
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val end = workout.session.finishedAt ?: workout.session.startedAt
                    StatTile(Format.duration(end - workout.session.startedAt), "Dauer", Modifier.weight(1f))
                    StatTile(sets.size.toString(), "Arbeitssätze", Modifier.weight(1f))
                    StatTile(Format.volume(sets.sumOf { it.totalKg * (it.reps ?: 0) }), "Volumen (kg)", Modifier.weight(1f))
                }
            }
            if (workout.session.note.isNotBlank()) {
                item { IronCard { Text(workout.session.note, style = MaterialTheme.typography.bodyMedium, color = IronColors.TextPrimary) } }
            }
            items(workout.sortedExercises, key = { it.item.id }) { entry ->
                SessionExerciseCard(entry, settings.intensityDisplay == IntensityDisplay.RPE) { onOpenChart(entry.exercise.id) }
            }
            item { SecondaryButton("Sätze bearbeiten", { onEdit(sessionId) }, Modifier.fillMaxWidth(), Icons.Rounded.Edit) }
        }
    }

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

/** "100 + 2,5 = 102,5 kg" with an add-on weight, otherwise just the weight. */
fun weightText(set: SetEntity): String {
    val weight = Format.kg(set.weightKg ?: 0.0)
    return if (set.extraKg > 0) "$weight + ${Format.kg(set.extraKg)} = ${Format.kg(set.totalKg)} kg" else "$weight kg"
}

@Composable
private fun SessionExerciseCard(entry: SessionExerciseWithSets, asRpe: Boolean, onClick: () -> Unit) {
    IronCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(entry.exercise.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = IronColors.TextPrimary)
            Icon(Icons.AutoMirrored.Rounded.ShowChart, "Verlauf öffnen", tint = IronColors.Green)
        }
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
        }
    }
}
