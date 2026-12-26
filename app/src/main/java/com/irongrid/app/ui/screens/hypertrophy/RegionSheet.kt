package com.irongrid.app.ui.screens.hypertrophy

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.irongrid.app.data.model.MuscleFamily
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SubMuscle
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.hypertrophy.FamilyVolume
import com.irongrid.app.domain.hypertrophy.GapFinder
import com.irongrid.app.domain.hypertrophy.RegionVolume
import com.irongrid.app.domain.hypertrophy.SubMuscleVolume
import com.irongrid.app.domain.hypertrophy.VolumeZone
import com.irongrid.app.ui.components.FieldLabel
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronSheet
import com.irongrid.app.ui.theme.FieldShape
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles

/** Everything about a region of the body. The tapped group or sub-muscle comes first. */
@Composable
fun RegionSheet(ui: VolumeUi, group: MuscleGroup?, muscle: SubMuscle?, onDismiss: () -> Unit) {
    val family = muscle?.let(MuscleFamily::of) ?: group?.let(MuscleFamily::of) ?: return
    val focus: RegionVolume = muscle?.let(ui.volume.subMuscles::getValue) ?: ui.volume.muscles.getValue(checkNotNull(group))
    val region = family.region
    val families = listOf(family) + (region.families - family)
    IronSheet(focus.label, onDismiss, subtitle = "Region ${region.label}".takeIf { region.label != focus.label }) {
        VolumeHeadline(focus)
        VolumeBar(focus)
        Text(focus.recommendation, style = MaterialTheme.typography.bodyMedium, color = IronColors.TextPrimary)
        families.forEach { entry ->
            key(entry) {
                HorizontalDivider(color = IronColors.Border)
                FamilySection(ui, ui.volume.families.getValue(entry), initiallyOpen = entry == family)
            }
        }
    }
}

@Composable
private fun FamilySection(ui: VolumeUi, volume: FamilyVolume, initiallyOpen: Boolean) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clip(FieldShape)
                .clickable(role = Role.Button, onClickLabel = if (open) "Zuklappen" else "Aufklappen") { open = !open },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                volume.family.label,
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = IronColors.TextPrimary,
            )
            Text(setsText(volume.sets), style = NumberStyles.Small, color = IronColors.TextSecondary)
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, Modifier.size(20.dp), tint = IronColors.TextMuted)
        }
        if (volume.muscles.size > 1 && volume.sets > 0) {
            val zones = volume.muscles.associate { it.muscle to it.zone }
            ShareStrip(
                volume.shares.map { (muscle, percent) -> Segment(percent, "$percent % ${muscle.shortLabel}", zoneAccent(zones.getValue(muscle))) },
                Modifier.semantics(mergeDescendants = true) { contentDescription = "Verteilung ${volume.family.label}" },
            )
        }
        if (!open) return@Column
        FieldLabel("Teilmuskeln & beitragende Übungen")
        volume.muscles.forEach { SubMuscleBlock(it) }
        val gaps = volume.muscles.filter { it.zone == VolumeZone.UNTRAINED || it.zone == VolumeZone.LOW }
        if (gaps.isNotEmpty()) {
            FieldLabel("Lücken-Finder", Modifier.padding(top = 4.dp))
            gaps.forEachIndexed { index, gap -> key(gap.muscle) { GapBlock(ui, gap, initiallyOpen = index == 0) } }
        }
    }
}

private fun setsText(sets: Double) = "${Format.sets(sets)} ${if (sets == 1.0) "Satz" else "Sätze"}"

@Composable
private fun SubMuscleBlock(volume: SubMuscleVolume) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(volume.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = IronColors.TextPrimary)
            Text(targetText(volume), style = NumberStyles.Small, color = zoneAccent(volume.zone))
        }
        VolumeBar(volume)
        if (volume.contributions.isEmpty()) {
            Hint("Keine Übung in diesem Zeitraum")
        } else {
            volume.contributions.forEach { part ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Hint(part.exerciseName, Modifier.weight(1f), IronColors.TextSecondary)
                    Text(
                        "${part.sets} × ${Format.kg(part.factor)} = ${Format.sets(part.effectiveSets)}",
                        style = NumberStyles.Small,
                        color = IronColors.TextSecondary,
                    )
                }
            }
        }
    }
}

/** Exercises for one neglected region, folded in except for the first one. */
@Composable
private fun GapBlock(ui: VolumeUi, gap: SubMuscleVolume, initiallyOpen: Boolean) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    val suggestions = remember(ui, gap.muscle) { GapFinder.suggestions(gap.muscle, ui.exercises.values, ui.sets) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 36.dp)
                .clip(FieldShape)
                .clickable(role = Role.Button, onClickLabel = if (open) "Zuklappen" else "Vorschläge anzeigen") { open = !open },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ZoneDot(gap.zone)
            Text(gap.muscle.listLabel, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = IronColors.TextPrimary)
            if (!open) Hint("${suggestions.size} Vorschläge")
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, Modifier.size(18.dp), tint = IronColors.TextMuted)
        }
        if (open) {
            Column(Modifier.padding(start = 17.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { SuggestionRow(it) }
            }
        }
    }
}
