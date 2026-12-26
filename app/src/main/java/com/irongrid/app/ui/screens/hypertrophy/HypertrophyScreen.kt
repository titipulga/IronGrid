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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.irongrid.app.appViewModel
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.MuscleFamily
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SubMuscle
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.calculator.ExerciseStrength
import com.irongrid.app.domain.calculator.PatternStrength
import com.irongrid.app.domain.calculator.StrengthKind
import com.irongrid.app.domain.calculator.StrengthLevel
import com.irongrid.app.domain.hypertrophy.RegionVolume
import com.irongrid.app.domain.hypertrophy.SubMuscleVolume
import com.irongrid.app.domain.hypertrophy.VolumeZone
import com.irongrid.app.domain.hypertrophy.WeeklyVolume
import com.irongrid.app.ui.components.BodyweightSheet
import com.irongrid.app.ui.components.ChartPoint
import com.irongrid.app.ui.components.FieldLabel
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronSheet
import com.irongrid.app.ui.components.IronTopBar
import com.irongrid.app.ui.components.LineChart
import com.irongrid.app.ui.components.PillToggle
import com.irongrid.app.ui.components.ScreenPadding
import com.irongrid.app.ui.components.SecondaryButton
import com.irongrid.app.ui.components.SectionTitle
import com.irongrid.app.ui.components.SegmentedSwitcher
import com.irongrid.app.ui.components.StatTile
import com.irongrid.app.ui.components.Tag
import com.irongrid.app.ui.components.VolumePresetList
import com.irongrid.app.ui.components.body.BodyMap
import com.irongrid.app.ui.components.body.BodySide
import com.irongrid.app.ui.components.body.DetailBodyMap
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import com.irongrid.app.ui.theme.PillShape
import kotlin.math.roundToInt

private enum class MapMode(val label: String, val sides: List<BodySide>) {
    BOTH("Beide", BodySide.entries),
    FRONT("Vorderseite", listOf(BodySide.FRONT)),
    BACK("Rückseite", listOf(BodySide.BACK)),
}

private enum class DetailLevel(val label: String) { GROUPS("Grob (18)"), REGIONS("Detail (36)") }

@Composable
fun HypertrophyScreen(onOpenExercise: (Long) -> Unit, viewModel: HypertrophyViewModel = appViewModel { HypertrophyViewModel(it) }) {
    val volume by viewModel.volume.collectAsStateWithLifecycle()
    val strength by viewModel.strength.collectAsStateWithLifecycle()
    var level by rememberSaveable { mutableStateOf(DetailLevel.GROUPS) }
    var inspectedGroup by rememberSaveable { mutableStateOf<MuscleGroup?>(null) }
    var inspectedMuscle by rememberSaveable { mutableStateOf<SubMuscle?>(null) }
    var checkWeek by rememberSaveable { mutableStateOf(false) }
    var logWeight by rememberSaveable { mutableStateOf(false) }
    var choosePreset by rememberSaveable { mutableStateOf(false) }

    Column {
        IronTopBar("Hypertrophie")
        LazyColumn(
            contentPadding = PaddingValues(ScreenPadding, 4.dp, ScreenPadding, 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            volume?.let { ui ->
                item { PresetPill(ui.settings) { choosePreset = true } }
                item { WeekSwitcher(ui, viewModel::previousWeek, viewModel::nextWeek) }
                item { WeekCheckCard { checkWeek = true } }
                item { VolumeSummary(ui, level) }
                item { BodyCard(ui, level, { level = it }, { inspectedGroup = it }, { inspectedMuscle = it }) }
                item {
                    if (level == DetailLevel.GROUPS) MuscleGrid(ui.volume) { inspectedGroup = it }
                    else SubMuscleGrid(ui.volume) { inspectedMuscle = it }
                }
            }
            strength?.let { ui ->
                item { BodyweightCard(ui) { logWeight = true } }
                item { StrengthCard(ui) }
                if (ui.exercises.isNotEmpty()) item { ExerciseStrengthCard(ui.exercises, onOpenExercise) }
            }
        }
    }

    volume?.let { ui ->
        if (inspectedGroup != null || inspectedMuscle != null) {
            RegionSheet(ui, inspectedGroup, inspectedMuscle) {
                inspectedGroup = null
                inspectedMuscle = null
            }
        }
        if (checkWeek) WeekCheckSheet(ui.offset) { checkWeek = false }
    }
    if (choosePreset) {
        volume?.let { ui ->
            IronSheet("Volumen-Preset", { choosePreset = false }, subtitle = "Legt fest, wie viele Sätze pro Woche als optimal gelten.") {
                VolumePresetList(ui.settings, {
                    viewModel.applyPreset(it)
                    choosePreset = false
                })
                Hint("Einzelne Muskeln passt du unter Einstellungen an.")
            }
        }
    }
    if (logWeight) {
        BodyweightSheet(strength?.bodyweightKg, viewModel::logBodyweight) { logWeight = false }
    }
}

/** Shows the active volume preset and opens the selection. */
@Composable
private fun PresetPill(settings: AppSettings, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .minimumInteractiveComponentSize()
                .clip(PillShape)
                .background(IronColors.Elevated)
                .clickable(onClickLabel = "Volumen-Preset wechseln", role = Role.Button, onClick = onClick)
                .padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(settings.volumePreset.label, style = MaterialTheme.typography.labelMedium, color = IronColors.Green, maxLines = 1)
            Text(
                if (settings.landmarks.isEmpty()) VolumeZone.OPTIMAL.range(settings.volumePreset.landmarks) else "angepasst",
                style = MaterialTheme.typography.labelMedium,
                color = IronColors.TextSecondary,
                maxLines = 1,
            )
            Icon(Icons.Rounded.ExpandMore, null, Modifier.size(18.dp), tint = IronColors.TextSecondary)
        }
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
                weekLabel(ui.offset),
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

/** The check only runs when it is asked for, there are no reminders during the week. */
@Composable
private fun WeekCheckCard(onClick: () -> Unit) {
    IronCard(onClick = onClick, padding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.Checklist, null, Modifier.size(22.dp), tint = IronColors.Green)
            Column(Modifier.weight(1f)) {
                Text("Wochen-Check", style = MaterialTheme.typography.titleSmall, color = IronColors.TextPrimary)
                Hint("Status, Lücken und Verteilung ansehen")
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = IronColors.TextMuted)
        }
    }
}

@Composable
private fun VolumeSummary(ui: VolumeUi, level: DetailLevel) {
    val volume = ui.volume
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(volume.workingSets.toString(), "Effektive Sätze", Modifier.weight(1f))
        if (level == DetailLevel.GROUPS) StatTile("${volume.trainedMuscles}/${MuscleGroup.entries.size}", "Muskelgruppen", Modifier.weight(1f))
        else StatTile("${volume.trainedSubMuscles}/${SubMuscle.entries.size}", "Teilmuskeln", Modifier.weight(1f))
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
private fun BodyCard(
    ui: VolumeUi,
    level: DetailLevel,
    onLevel: (DetailLevel) -> Unit,
    onGroup: (MuscleGroup) -> Unit,
    onMuscle: (SubMuscle) -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf(MapMode.BOTH) }
    IronCard(padding = PaddingValues(10.dp)) {
        Box(Modifier.fillMaxWidth().padding(bottom = 10.dp), contentAlignment = Alignment.Center) {
            PillToggle(DetailLevel.entries, level, { it.label }, onLevel)
        }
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
                    val map = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                    if (level == DetailLevel.GROUPS) BodyMap(side, ui.volume.muscles, onGroup, map)
                    else DetailBodyMap(side, ui.volume.subMuscles, onMuscle, map)
                    if (mode == MapMode.BOTH) Hint(side.label, Modifier.padding(top = 6.dp))
                }
            }
        }
        Legend(ui.settings)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(settings: AppSettings) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        VolumeZone.entries.forEach { zone ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ZoneDot(zone)
                Hint("${zone.label} ${zone.range(settings.volumePreset.landmarks)}", color = IronColors.TextSecondary)
            }
        }
    }
    if (settings.landmarks.isNotEmpty()) {
        Hint(
            "Eigene Grenzen gelten für: ${settings.landmarks.keys.sorted().joinToString { it.label }}",
            Modifier.fillMaxWidth().padding(top = 6.dp),
            textAlign = TextAlign.Center,
        )
    }
}

/** Every muscle as text: the accessible counterpart of the body map. */
@Composable
private fun MuscleGrid(volume: WeeklyVolume, onSelect: (MuscleGroup) -> Unit) {
    IronCard(padding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)) {
        SectionTitle("Alle Muskelgruppen", Modifier.padding(horizontal = 8.dp).padding(bottom = 4.dp))
        CellRows(MuscleGroup.entries.map(volume.muscles::getValue)) { onSelect(it.muscle) }
    }
}

@Composable
private fun SubMuscleGrid(volume: WeeklyVolume, onSelect: (SubMuscle) -> Unit) {
    IronCard(padding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)) {
        SectionTitle("Alle Teilmuskeln", Modifier.padding(horizontal = 8.dp))
        MuscleFamily.entries.forEach { family ->
            FieldLabel(family.label, Modifier.padding(horizontal = 8.dp).padding(top = 10.dp))
            CellRows(volume.families.getValue(family).muscles) { onSelect(it.muscle) }
        }
    }
}

@Composable
private fun <T : RegionVolume> CellRows(volumes: List<T>, onSelect: (T) -> Unit) {
    volumes.chunked(2).forEach { pair ->
        Row {
            pair.forEach { volume -> MuscleCell(volume, Modifier.weight(1f)) { onSelect(volume) } }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun MuscleCell(volume: RegionVolume, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "${volume.label}: ${Format.sets(volume.sets)} Sätze, ${volume.zone.label}"
            }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (volume is SubMuscleVolume) volume.muscle.listLabel else volume.label,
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
                if (ui.bodyweightKg == null) "Logge dein Körpergewicht und einen Arbeitssatz mit Bewegungsmuster, dann erscheint hier dein Kraft-Index."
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
        if (ui.patterns.any { it.best != null && it.best.kind != StrengthKind.FREE_WEIGHT }) {
            Hint(
                "Maschinen übersetzen das Gewicht unterschiedlich. Ihr Level ist deshalb vorsichtiger geschätzt, " +
                    "× BW taugt dort vor allem als dein persönlicher Vergleichswert.",
                Modifier.padding(top = 12.dp),
            )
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Hint(best.exercise.name, Modifier.weight(1f, fill = false), color = IronColors.TextSecondary)
                best.kind.label?.let { Tag(it, IronColors.TextSecondary) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Hint("${Format.oneDecimal(best.e1rmKg)} kg e1RM · ${Format.ratio(best.ratio)} BW", Modifier.weight(1f))
                best.progressPercent?.let { ProgressDelta(it) }
            }
        }
    }
}

/** e1RM of the last workout against the first one of the last 12 weeks. */
@Composable
private fun ProgressDelta(percent: Double) {
    val text = Format.signedPercent(percent)
    Text(
        text,
        Modifier.semantics { contentDescription = "$text seit dem ersten Training der letzten 12 Wochen" },
        style = NumberStyles.Small,
        color = if (percent.roundToInt() > 0) IronColors.Green else IronColors.TextSecondary,
        maxLines = 1,
    )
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
        SectionTitle("e1RM pro Übung", Modifier.padding(horizontal = 14.dp))
        Hint(
            "Bestwerte der letzten 12 Wochen. Prozent: letztes gegen erstes Training in dieser Zeit.",
            Modifier.padding(horizontal = 14.dp).padding(top = 2.dp, bottom = 4.dp),
        )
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        strength.level?.let { level -> Hint(listOfNotNull(level.label, strength.kind.label).joinToString(" · ")) }
                        strength.progressPercent?.let { ProgressDelta(it) }
                    }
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
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}
