package com.irongrid.app.ui.screens.hypertrophy

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.irongrid.app.appViewModel
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.VolumeLandmarks
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.calculator.ExerciseStrength
import com.irongrid.app.domain.calculator.PatternStrength
import com.irongrid.app.domain.calculator.StrengthLevel
import com.irongrid.app.domain.hypertrophy.MuscleVolume
import com.irongrid.app.domain.hypertrophy.VolumeZone
import com.irongrid.app.ui.components.BodyweightSheet
import com.irongrid.app.ui.components.ChartPoint
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronSheet
import com.irongrid.app.ui.components.IronTopBar
import com.irongrid.app.ui.components.LineChart
import com.irongrid.app.ui.components.ScreenPadding
import com.irongrid.app.ui.components.SecondaryButton
import com.irongrid.app.ui.components.SectionTitle
import com.irongrid.app.ui.components.SegmentedSwitcher
import com.irongrid.app.ui.components.StatTile
import com.irongrid.app.ui.components.Tag
import com.irongrid.app.ui.components.body.BodyMap
import com.irongrid.app.ui.components.body.BodySide
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import com.irongrid.app.ui.theme.PillShape
import kotlin.math.roundToInt

private enum class MapMode(val label: String, val sides: List<BodySide>) {
    BOTH("Beide", BodySide.entries),
    FRONT("Vorderseite", listOf(BodySide.FRONT)),
    BACK("Rückseite", listOf(BodySide.BACK)),
}

@Composable
fun HypertrophyScreen(onOpenExercise: (Long) -> Unit, viewModel: HypertrophyViewModel = appViewModel { HypertrophyViewModel(it) }) {
    val volume by viewModel.volume.collectAsStateWithLifecycle()
    val strength by viewModel.strength.collectAsStateWithLifecycle()
    var inspected by rememberSaveable { mutableStateOf<MuscleGroup?>(null) }
    var logWeight by rememberSaveable { mutableStateOf(false) }

    Column {
        IronTopBar("Hypertrophie")
        LazyColumn(
            contentPadding = PaddingValues(ScreenPadding, 4.dp, ScreenPadding, 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            volume?.let { ui ->
                item { WeekSwitcher(ui, viewModel::previousWeek, viewModel::nextWeek) }
                item { VolumeSummary(ui) }
                item { BodyCard(ui, inspected) { inspected = it } }
                item { MuscleGrid(ui.volume.muscles) { inspected = it } }
            }
            strength?.let { ui ->
                item { BodyweightCard(ui) { logWeight = true } }
                item { StrengthCard(ui) }
                if (ui.exercises.isNotEmpty()) item { ExerciseStrengthCard(ui.exercises, onOpenExercise) }
            }
        }
    }

    inspected?.let { muscle ->
        volume?.volume?.muscles?.get(muscle)?.let { MuscleSheet(it) { inspected = null } }
    }
    if (logWeight) {
        BodyweightSheet(strength?.bodyweightKg, viewModel::logBodyweight) { logWeight = false }
    }
}

@Composable
private fun WeekSwitcher(ui: VolumeUi, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Vorherige Woche", tint = IronColors.TextSecondary)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                when (ui.offset) {
                    0 -> "Diese Woche"
                    -1 -> "Letzte Woche"
                    else -> "Vor ${-ui.offset} Wochen"
                },
                style = MaterialTheme.typography.titleMedium,
                color = IronColors.TextPrimary,
            )
            Text(
                "${Format.shortDate(ui.week.monday)} – ${Format.numericDate(ui.week.sunday)}",
                style = NumberStyles.Small,
                color = IronColors.TextSecondary,
            )
        }
        IconButton(onClick = onNext, enabled = ui.offset < 0) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                "Nächste Woche",
                tint = if (ui.offset < 0) IronColors.TextSecondary else IronColors.Border,
            )
        }
    }
}

@Composable
private fun VolumeSummary(ui: VolumeUi) {
    val volume = ui.volume
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(volume.workingSets.toString(), "Effektive Sätze", Modifier.weight(1f))
        StatTile("${volume.trainedMuscles}/${MuscleGroup.entries.size}", "Muskelgruppen", Modifier.weight(1f))
        StatTile(
            "${volume.balanceScore} %",
            "Balance",
            Modifier.weight(1f),
            valueColor = when {
                volume.workingSets == 0 -> IronColors.TextPrimary
                volume.balanceScore >= 75 -> IronColors.Green
                volume.balanceScore >= 40 -> IronColors.Amber
                else -> IronColors.Blue
            },
        )
    }
}

@Composable
private fun BodyCard(ui: VolumeUi, selected: MuscleGroup?, onSelect: (MuscleGroup) -> Unit) {
    var mode by rememberSaveable { mutableStateOf(MapMode.BOTH) }
    IronCard(padding = PaddingValues(10.dp)) {
        SegmentedSwitcher(MapMode.entries, mode, { it.label }, { mode = it })
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            mode.sides.forEach { side ->
                Column(
                    // A single view is enlarged, but stays narrow enough to fit on the screen with its labels.
                    if (mode == MapMode.BOTH) Modifier.weight(1f) else Modifier.fillMaxWidth(0.74f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BodyMap(side, ui.volume.muscles, onSelect, Modifier.fillMaxWidth().padding(horizontal = 4.dp), selected)
                    if (mode == MapMode.BOTH) Hint(side.label, Modifier.padding(top = 6.dp))
                }
            }
        }
        Legend()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        VolumeZone.entries.forEach { zone ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ZoneDot(zone)
                Hint(zone.label, color = IronColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun ZoneDot(zone: VolumeZone) {
    val color = if (zone == VolumeZone.UNTRAINED) IronColors.MuscleOutline else IronColors.zone(zone)
    Box(Modifier.size(9.dp).clip(CircleShape).background(color))
}

/** Every muscle as text: the accessible counterpart of the body map. */
@Composable
private fun MuscleGrid(muscles: Map<MuscleGroup, MuscleVolume>, onSelect: (MuscleGroup) -> Unit) {
    IronCard(padding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)) {
        SectionTitle("Alle Muskelgruppen", Modifier.padding(horizontal = 8.dp).padding(bottom = 4.dp))
        MuscleGroup.entries.chunked(2).forEach { pair ->
            Row {
                pair.forEach { muscle -> MuscleCell(muscles.getValue(muscle), Modifier.weight(1f)) { onSelect(muscle) } }
            }
        }
    }
}

@Composable
private fun MuscleCell(volume: MuscleVolume, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "${volume.muscle.label}: ${Format.sets(volume.sets)} Sätze, ${volume.zone.label}"
            }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                volume.muscle.label,
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = IronColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                Format.sets(volume.sets),
                style = NumberStyles.Small,
                color = if (volume.sets > 0) IronColors.TextPrimary else IronColors.TextMuted,
            )
        }
        VolumeBar(volume)
    }
}

/** Fills up towards the lower end of the optimal range, full means optimal or more. */
@Composable
private fun VolumeBar(volume: MuscleVolume) {
    val share = (volume.sets / volume.landmarks.optimalMin).coerceIn(0.0, 1.0).toFloat()
    Box(Modifier.fillMaxWidth().height(4.dp).clip(PillShape).background(IronColors.Border)) {
        if (share > 0) Box(Modifier.fillMaxWidth(share).height(4.dp).clip(PillShape).background(IronColors.zone(volume.zone)))
    }
}

private fun range(landmarks: VolumeLandmarks) = "${Format.sets(landmarks.optimalMin)}–${Format.sets(landmarks.optimalMax)}"

@Composable
private fun MuscleSheet(volume: MuscleVolume, onDismiss: () -> Unit) {
    val color = if (volume.zone == VolumeZone.UNTRAINED) IronColors.TextSecondary else IronColors.zone(volume.zone)
    IronSheet(volume.muscle.label, onDismiss) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(Format.sets(volume.sets), style = NumberStyles.Hero, color = IronColors.TextPrimary)
            Text(
                "/ ${range(volume.landmarks)} Sätze",
                Modifier.padding(bottom = 6.dp).weight(1f),
                style = NumberStyles.Medium,
                color = IronColors.TextSecondary,
            )
            Tag(volume.zone.label, color, Modifier.padding(bottom = 8.dp))
        }
        VolumeBar(volume)
        Text(volume.recommendation, style = MaterialTheme.typography.bodyMedium, color = IronColors.TextPrimary)
        if (volume.contributions.isEmpty()) {
            Hint("In dieser Woche hat noch keine Übung zu diesem Muskel beigetragen.")
        } else {
            SectionTitle("Beitragende Übungen")
            volume.contributions.forEach { part ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(part.exerciseName, style = MaterialTheme.typography.bodyMedium, color = IronColors.TextPrimary)
                        Hint(
                            "${part.sets} ${if (part.sets == 1) "Satz" else "Sätze"} × ${Format.sets(part.factor)}" +
                                if (part.factor >= 1.0) " · primär" else " · sekundär",
                        )
                    }
                    Text(Format.sets(part.effectiveSets), style = NumberStyles.Medium, color = IronColors.TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun BodyweightCard(ui: StrengthUi, onLog: () -> Unit) {
    IronCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Körpergewicht", style = MaterialTheme.typography.bodySmall, color = IronColors.TextSecondary)
                Text(
                    ui.bodyweightKg?.let { "${Format.kg(it)} kg" } ?: "–",
                    style = NumberStyles.Hero,
                    color = IronColors.TextPrimary,
                )
                val average = ui.weeklyAverageKg
                Hint(
                    when {
                        ui.bodyweightKg == null -> "Nötig für die relative Kraft"
                        average == null -> "Kein Eintrag in den letzten 7 Tagen"
                        ui.averageChangeKg == null -> "Ø 7 Tage: ${Format.oneDecimal(average)} kg"
                        else -> "Ø 7 Tage: ${Format.oneDecimal(average)} kg (${Format.signedKg((ui.averageChangeKg * 10).roundToInt() / 10.0)} zur Vorwoche)"
                    },
                    color = IronColors.TextSecondary,
                )
            }
            SecondaryButton("Gewicht loggen", onLog, icon = Icons.Rounded.Add)
        }
    }
}

@Composable
private fun StrengthCard(ui: StrengthUi) {
    IronCard {
        SectionTitle("Relative Kraft")
        val index = ui.index
        if (index == null) {
            Hint(
                if (ui.bodyweightKg == null) "Logge dein Körpergewicht und einen Arbeitssatz einer Grundübung, dann erscheint hier dein Kraft-Index."
                else "Sobald du Drück-, Zieh- oder Beinübungen loggst, erscheint hier dein Kraft-Index.",
                Modifier.padding(top = 6.dp),
                color = IronColors.TextSecondary,
            )
            return@IronCard
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(index.roundToInt().toString(), style = NumberStyles.Hero, color = IronColors.TextPrimary)
            Text("/ 100", Modifier.padding(bottom = 6.dp).weight(1f), style = NumberStyles.Medium, color = IronColors.TextSecondary)
            Tag(StrengthLevel.fromScore(index).label, IronColors.Green, Modifier.padding(bottom = 8.dp))
        }
        Hint("Mittel deiner trainierten Bewegungsmuster, Bestwerte der letzten 12 Wochen")
        if (ui.trend.size > 1) {
            LineChart(
                ui.trend.map { ChartPoint(it.date, it.score) },
                formatValue = { Format.oneDecimal(it) },
                modifier = Modifier.padding(top = 12.dp),
                height = 150.dp,
            )
        }
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ui.patterns.forEach { PatternRow(it) }
        }
    }
}

@Composable
private fun PatternRow(strength: PatternStrength) {
    val best = strength.best
    val level = best?.level
    Column(
        Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row {
            Text(strength.pattern.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = IronColors.TextPrimary)
            Text(
                level?.label ?: "Keine Daten",
                style = MaterialTheme.typography.labelMedium,
                color = if (level != null) IronColors.Green else IronColors.TextMuted,
            )
        }
        LevelBar(best?.score ?: 0.0)
        if (best?.ratio != null) {
            Hint("${best.exercise.name} · ${Format.oneDecimal(best.e1rmKg)} kg e1RM · ${Format.ratio(best.ratio)} BW")
        }
    }
}

/** Five segments, one per strength level. */
@Composable
private fun LevelBar(score: Double) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        StrengthLevel.entries.forEachIndexed { index, _ ->
            val share = ((score - index * 20) / 20).coerceIn(0.0, 1.0).toFloat()
            Box(Modifier.weight(1f).height(6.dp).clip(PillShape).background(IronColors.Border)) {
                if (share > 0) Box(Modifier.fillMaxWidth(share).height(6.dp).background(IronColors.Green))
            }
        }
    }
}

@Composable
private fun ExerciseStrengthCard(exercises: List<ExerciseStrength>, onOpen: (Long) -> Unit) {
    IronCard(padding = PaddingValues(vertical = 12.dp)) {
        SectionTitle("e1RM pro Übung", Modifier.padding(horizontal = 14.dp).padding(bottom = 4.dp))
        exercises.forEach { strength ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = "Verlauf öffnen") { onOpen(strength.exercise.id) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        strength.exercise.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = IronColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    strength.level?.let { Hint(it.label) }
                }
                Text(
                    "${Format.oneDecimal(strength.e1rmKg)} kg",
                    style = NumberStyles.Medium,
                    color = IronColors.TextPrimary,
                )
                Text(
                    strength.ratio?.let { "${Format.ratio(it)} BW" } ?: "–",
                    Modifier.width(84.dp),
                    style = NumberStyles.Small,
                    color = IronColors.Blue,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                )
            }
        }
    }
}
