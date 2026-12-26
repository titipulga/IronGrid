package com.irongrid.app.ui.screens.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.irongrid.app.AppContainer
import com.irongrid.app.appViewModel
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.SetType
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.calculator.BodyweightHistory
import com.irongrid.app.domain.calculator.StrengthCalculator
import com.irongrid.app.ui.components.ChartPoint
import com.irongrid.app.ui.components.EmptyState
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronTopBar
import com.irongrid.app.ui.components.LineChart
import com.irongrid.app.ui.components.ScreenPadding
import com.irongrid.app.ui.components.SectionTitle
import com.irongrid.app.ui.components.SegmentedSwitcher
import com.irongrid.app.ui.components.StatTile
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

/** Key figures of one exercise in one workout. */
data class ExerciseProgress(
    val sessionId: Long,
    val date: LocalDate,
    val topSetKg: Double,
    val topSetReps: Int,
    val e1rmKg: Double?,
    val volumeKg: Double,
    val ratio: Double?,
)

fun exerciseProgress(exercise: ExerciseEntity, sets: List<LoggedSet>, bodyweights: BodyweightHistory): List<ExerciseProgress> =
    sets.filter { it.exerciseId == exercise.id && it.type != SetType.WARMUP }
        .groupBy { it.sessionId }
        .map { (sessionId, logged) ->
            val date = Format.toDate(logged.first().startedAt)
            val bodyweight = bodyweights.at(date.toEpochDay())
            val top = logged.maxWith(compareBy<LoggedSet> { it.totalKg }.thenBy { it.reps })
            val e1rm = logged.mapNotNull { StrengthCalculator.e1rm(exercise, it, bodyweight) }.maxOrNull()
            ExerciseProgress(
                sessionId = sessionId,
                date = date,
                topSetKg = top.totalKg,
                topSetReps = top.reps,
                e1rmKg = e1rm,
                volumeKg = logged.sumOf { it.totalKg * it.reps },
                ratio = if (e1rm != null && bodyweight != null) e1rm / bodyweight else null,
            )
        }

/** Crunches with 0 kg or planks: only the reps say something about the progress. */
private fun isUnloaded(progress: List<ExerciseProgress>) = progress.all { it.topSetKg <= 0.0 && it.e1rmKg == null }

private const val NO_VALUE = "—"

private enum class Metric(val label: String, val value: (ExerciseProgress) -> Double?, val format: (Double) -> String) {
    TOP_SET("Top-Satz", { it.topSetKg }, { "${Format.kg(it)} kg" }),
    E1RM("e1RM", { it.e1rmKg }, { "${Format.oneDecimal(it)} kg" }),
    VOLUME("Volumen", { it.volumeKg }, { "${Format.volume(it)} kg" }),
    RATIO("× BW", { it.ratio }, { "${Format.ratio(it)} BW" }),
    REPS("Wdh.", { it.topSetReps.toDouble() }, { "${Format.sets(it)} Wdh." });

    companion object {
        val loaded = listOf(TOP_SET, E1RM, VOLUME, RATIO)
        val unloaded = listOf(REPS, E1RM)
    }
}

class ExerciseChartViewModel(container: AppContainer, exerciseId: Long) : ViewModel() {
    data class Ui(val exercise: ExerciseEntity, val progress: List<ExerciseProgress>)

    val ui: StateFlow<Ui?> = combine(
        container.exercises.observe(exerciseId),
        container.workouts.loggedSets(),
        container.bodyweights.history,
    ) { exercise, sets, bodyweights -> exercise?.let { Ui(it, exerciseProgress(it, sets, bodyweights)) } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun ExerciseChartScreen(exerciseId: Long, onBack: () -> Unit) {
    val viewModel = appViewModel(key = "chart-$exerciseId") { ExerciseChartViewModel(it, exerciseId) }
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var chosen by rememberSaveable { mutableStateOf<Metric?>(null) }

    Column {
        IronTopBar(ui?.exercise?.name.orEmpty(), onBack)
        val progress = ui?.progress ?: return@Column
        if (progress.isEmpty()) {
            EmptyState(Icons.AutoMirrored.Rounded.ShowChart, "Noch keine Daten", "Logge den ersten Arbeitssatz dieser Übung, dann siehst du hier deinen Verlauf.")
            return@Column
        }
        val unloaded = isUnloaded(progress) && ui?.exercise?.usesBodyweightLoad != true
        val metrics = if (unloaded) Metric.unloaded else Metric.loaded
        val metric = chosen?.takeIf { it in metrics } ?: if (unloaded) Metric.REPS else Metric.E1RM
        LazyColumn(
            contentPadding = PaddingValues(ScreenPadding, 4.dp, ScreenPadding, 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (unloaded) StatTile(progress.maxOf { it.topSetReps }.toString(), "Meiste Wdh.", Modifier.weight(1f))
                    else StatTile("${Format.kg(progress.maxOf { it.topSetKg })} kg", "Schwerster Satz", Modifier.weight(1f))
                    StatTile(
                        progress.mapNotNull { it.e1rmKg }.maxOrNull()?.let { "${Format.oneDecimal(it)} kg" } ?: NO_VALUE,
                        "Bestes e1RM",
                        Modifier.weight(1f),
                    )
                    StatTile(
                        progress.mapNotNull { it.ratio }.maxOrNull()?.let(Format::ratio) ?: NO_VALUE,
                        "Beste rel. Kraft",
                        Modifier.weight(1f),
                    )
                }
            }
            item {
                IronCard {
                    SegmentedSwitcher(metrics, metric, { it.label }, { chosen = it })
                    val points = progress.mapNotNull { entry -> metric.value(entry)?.let { ChartPoint(entry.date, it) } }
                    if (points.isEmpty()) {
                        Hint(
                            if (unloaded) "Ohne Zusatzgewicht gibt es kein e1RM. Deine Wiederholungen und Sätze zählen trotzdem."
                            else "Für diesen Wert fehlt dein Körpergewicht. Logge es unter Einstellungen.",
                            Modifier.padding(top = 14.dp),
                        )
                    } else {
                        LineChart(points, metric.format, Modifier.padding(top = 14.dp), height = 220.dp)
                    }
                }
            }
            item { ProgressTable(progress.asReversed()) }
        }
    }
}

@Composable
private fun ProgressTable(progress: List<ExerciseProgress>) {
    IronCard {
        SectionTitle("Alle Einheiten")
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Hint("Datum", Modifier.weight(1f), color = IronColors.TextSecondary)
            listOf("Top-Satz" to 100, "e1RM" to 64, "× BW" to 56).forEach { (label, width) ->
                Text(label, Modifier.width(width.dp), style = MaterialTheme.typography.bodySmall, color = IronColors.TextSecondary, textAlign = TextAlign.End)
            }
        }
        progress.forEach { entry ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(Format.numericDate(entry.date), Modifier.weight(1f), style = NumberStyles.Small, color = IronColors.TextPrimary, maxLines = 1)
                listOf(
                    "${Format.kg(entry.topSetKg)} × ${entry.topSetReps}" to 100,
                    (entry.e1rmKg?.let(Format::oneDecimal) ?: NO_VALUE) to 64,
                    (entry.ratio?.let(Format::ratio) ?: NO_VALUE) to 56,
                ).forEach { (text, width) ->
                    Text(text, Modifier.width(width.dp), style = NumberStyles.Small, color = IronColors.TextPrimary, textAlign = TextAlign.End, maxLines = 1)
                }
            }
        }
    }
}
