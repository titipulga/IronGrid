package com.irongrid.app.ui.screens.hypertrophy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.irongrid.app.AppContainer
import com.irongrid.app.appViewModel
import com.irongrid.app.data.model.HoldKind
import com.irongrid.app.data.model.IntensityDisplay
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.Week
import com.irongrid.app.domain.hypertrophy.Gap
import com.irongrid.app.domain.hypertrophy.HoldUsage
import com.irongrid.app.domain.hypertrophy.IntensityCheck
import com.irongrid.app.domain.hypertrophy.VolumeZone
import com.irongrid.app.domain.hypertrophy.WeekCheck
import com.irongrid.app.domain.hypertrophy.WeekChecker
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronSheet
import com.irongrid.app.ui.components.Pill
import com.irongrid.app.ui.components.PillToggle
import com.irongrid.app.ui.components.SectionTitle
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class WeekCheckUi(val from: LocalDate, val to: LocalDate, val rolling: Boolean, val asRpe: Boolean, val check: WeekCheck)

/** Checks one calendar week or the last seven days, only while the sheet is open. */
@OptIn(ExperimentalCoroutinesApi::class)
class WeekCheckViewModel(container: AppContainer, weekOffset: Int) : ViewModel() {
    val rolling = MutableStateFlow(false)

    val ui: StateFlow<WeekCheckUi?> = rolling.flatMapLatest { rolling ->
        val today = LocalDate.now()
        val week = Week.relative(weekOffset, today)
        val from = if (rolling) today.minusDays(ROLLING_DAYS - 1) else week.monday
        val to = if (rolling) today else week.sunday
        combine(
            container.workouts.loggedSets(millis(from), millis(to.plusDays(1))),
            container.exercises.byId,
            container.settings.settings,
        ) { sets, exercises, settings ->
            WeekCheckUi(from, to, rolling, settings.intensityDisplay == IntensityDisplay.RPE, WeekChecker.check(sets, exercises, settings))
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun millis(date: LocalDate) = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private companion object {
        const val ROLLING_DAYS = 7L
    }
}

/** "Diese Woche", "Letzte Woche", "Vor 3 Wochen" */
fun weekLabel(offset: Int): String = when (offset) {
    0 -> "Diese Woche"
    -1 -> "Letzte Woche"
    else -> "Vor ${-offset} Wochen"
}

@Composable
fun WeekCheckSheet(weekOffset: Int, onDismiss: () -> Unit) {
    val viewModel = appViewModel(key = "week-check-$weekOffset") { WeekCheckViewModel(it, weekOffset) }
    val rolling by viewModel.rolling.collectAsStateWithLifecycle()
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val ui = state
    IronSheet("Wochen-Check", onDismiss, subtitle = ui?.let { "${Format.shortDate(it.from)} – ${Format.numericDate(it.to)}" }) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            PillToggle(listOf(false, true), rolling, { if (it) "Letzte 7 Tage" else weekLabel(weekOffset) }, { viewModel.rolling.value = it })
        }
        if (ui == null) return@IronSheet
        val check = ui.check
        if (!check.hasSets) {
            Text(
                "In diesem Zeitraum sind noch keine Arbeitssätze geloggt. Danach siehst du hier, was gut lief und wo Lücken sind.",
                style = MaterialTheme.typography.bodyMedium,
                color = IronColors.TextSecondary,
            )
            return@IronSheet
        }
        StatusSection(check)
        HorizontalDivider(color = IronColors.Border)
        GapSection(check.gaps)
        HorizontalDivider(color = IronColors.Border)
        SectionTitle("Verteilung")
        if (check.hints.isEmpty()) Bullet("Keine auffälligen Ungleichgewichte innerhalb der Muskeln.", IronColors.Green)
        else check.hints.forEach { Bullet(it) }
        HorizontalDivider(color = IronColors.Border)
        IntensitySection(check.intensity, ui.asRpe)
    }
}

@Composable
private fun StatusSection(check: WeekCheck) {
    SectionTitle("Gesamt-Status")
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${check.onTarget}", style = NumberStyles.Hero, color = IronColors.TextPrimary)
        Text(
            "von ${check.volume.muscles.size} Muskelgruppen im Zielbereich",
            Modifier.weight(1f).padding(bottom = 7.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = IronColors.TextSecondary,
        )
    }
    ShareStrip(
        VolumeZone.entries.reversed().mapNotNull { zone ->
            check.zones[zone]?.let { count ->
                Segment(count, "$count ${zone.label}", if (zone == VolumeZone.UNTRAINED) IronColors.MuscleOutline else IronColors.zone(zone))
            }
        },
        Modifier.semantics(mergeDescendants = true) {},
    )
    val balance = check.balanced.joinToString(", ") { it.label }
    Hint(
        "Preset: ${check.preset.label}\n${check.volume.workingSets} effektive Sätze · Balance ${check.volume.balanceScore} %" +
            if (balance.isEmpty()) "" else "\nAm besten ausgewogen: $balance",
        color = IronColors.TextSecondary,
    )
}

/** The most urgent gaps, more on request. */
@Composable
private fun GapSection(gaps: List<Gap>) {
    var all by rememberSaveable { mutableStateOf(false) }
    SectionTitle("Unterversorgte Teilmuskeln") { if (gaps.isNotEmpty()) Hint("${gaps.size}") }
    if (gaps.isEmpty()) {
        Bullet("Keine Lücken: Alle Regionen bekommen genug Arbeit.", IronColors.Green)
        return
    }
    (if (all) gaps else gaps.take(GAPS_SHOWN)).forEach { gap ->
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZoneDot(gap.zone)
                Text(gap.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = IronColors.TextPrimary)
                Text(
                    when {
                        gap.isWholeFamily -> "nicht trainiert"
                        gap.sets == 1.0 -> "1 Satz"
                        else -> "${Format.sets(gap.sets)} Sätze"
                    },
                    style = NumberStyles.Small,
                    color = IronColors.TextSecondary,
                )
            }
            val tips = gap.suggestions.take(if (gap.isWholeFamily) 3 else 2)
            if (tips.isNotEmpty()) {
                Hint("→ " + tips.joinToString(if (gap.isWholeFamily) ", " else " oder ") { it.title }, Modifier.padding(start = 17.dp), IronColors.TextSecondary)
            }
        }
    }
    if (gaps.size > GAPS_SHOWN) Pill(if (all) "Weniger anzeigen" else "Alle ${gaps.size} anzeigen", selected = false, onClick = { all = !all })
}

private const val GAPS_SHOWN = 6

@Composable
private fun IntensitySection(intensity: IntensityCheck, asRpe: Boolean) {
    SectionTitle("Intensität & Ausführung")
    val rated = intensity.byRir.values.sum()
    if (rated > 0) {
        ShareStrip(
            // One hue, the harder the brighter: this is an order, not four different things.
            intensity.byRir.entries.filter { it.value > 0 }.map { (rir, count) ->
                Segment(count, "$count× ${Format.intensity(rir, asRpe)}", IronColors.Blue.copy(alpha = 1f - rir * 0.24f))
            },
            Modifier.semantics(mergeDescendants = true) {},
        )
    }
    intensity.comment?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = IronColors.TextPrimary) }
    if (intensity.withoutRir > 0) Hint("${intensity.withoutRir} ${plural(intensity.withoutRir)} ohne Angabe")
    listOf(HoldKind.STRETCH to intensity.stretch, HoldKind.CONTRACTION to intensity.contraction).forEach { (kind, usage) ->
        if (usage != null) Hint(holdText(kind, usage), color = IronColors.TextSecondary)
    }
    if (intensity.withExecution > 0) {
        Hint("Eigener Griff, Stand oder Winkel: ${intensity.withExecution} ${plural(intensity.withExecution)}", color = IronColors.TextSecondary)
    }
}

private fun plural(count: Int) = if (count == 1) "Satz" else "Sätze"

private fun holdText(kind: HoldKind, usage: HoldUsage) =
    "${kind.label}: ${usage.sets} ${plural(usage.sets)} mit Pause, im Schnitt ${Format.oneDecimal(usage.averageSeconds)} s"
