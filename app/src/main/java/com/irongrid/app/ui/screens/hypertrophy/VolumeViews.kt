package com.irongrid.app.ui.screens.hypertrophy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.hypertrophy.RegionVolume
import com.irongrid.app.domain.hypertrophy.Suggestion
import com.irongrid.app.domain.hypertrophy.VolumeZone
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.Tag
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import com.irongrid.app.ui.theme.PillShape

/** Untrained regions are nearly black on the figure, text and dots need something visible. */
internal fun zoneAccent(zone: VolumeZone): Color =
    if (zone == VolumeZone.UNTRAINED) IronColors.TextSecondary else IronColors.zone(zone)

@Composable
internal fun ZoneDot(zone: VolumeZone) {
    val color = if (zone == VolumeZone.UNTRAINED) IronColors.MuscleOutline else IronColors.zone(zone)
    Box(Modifier.size(9.dp).clip(CircleShape).background(color))
}

/** Fills up towards the lower end of the optimal range, full means optimal or more. */
@Composable
internal fun VolumeBar(volume: RegionVolume) {
    val share = (volume.sets / volume.landmarks.optimalMin).coerceIn(0.0, 1.0).toFloat()
    Box(Modifier.fillMaxWidth().height(4.dp).clip(PillShape).background(IronColors.Border)) {
        if (share > 0) Box(Modifier.fillMaxWidth(share).height(4.dp).clip(PillShape).background(IronColors.zone(volume.zone)))
    }
}

internal data class Segment(val value: Int, val label: String, val color: Color)

/** One bar split into parts, every part named below it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShareStrip(segments: List<Segment>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().height(10.dp).clip(PillShape), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            segments.filter { it.value > 0 }.forEach { Box(Modifier.weight(it.value.toFloat()).height(10.dp).background(it.color)) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            segments.forEach { segment ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(segment.color))
                    Text(
                        segment.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (segment.value > 0) IronColors.TextPrimary else IronColors.TextMuted,
                    )
                }
            }
        }
    }
}

/** "4,5 / 10–20" */
internal fun targetText(volume: RegionVolume): String = "${Format.sets(volume.sets)} / ${VolumeZone.OPTIMAL.range(volume.landmarks)}"

@Composable
internal fun SuggestionRow(suggestion: Suggestion) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                suggestion.title,
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.bodyMedium,
                color = IronColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (suggestion.isTweak) Tag("Variante", IronColors.Green)
        }
        Hint(suggestion.note, color = IronColors.TextSecondary)
    }
}

/** Dot with a text that may wrap. */
@Composable
internal fun Bullet(text: String, color: Color = IronColors.Amber) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.padding(top = 7.dp).size(6.dp).clip(CircleShape).background(color))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = IronColors.TextPrimary)
    }
}

/** Big value on the left, target and verdict beside it. */
@Composable
internal fun VolumeHeadline(volume: RegionVolume) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(Format.sets(volume.sets), style = NumberStyles.Hero, color = IronColors.TextPrimary)
        Text(
            "/ ${VolumeZone.OPTIMAL.range(volume.landmarks)} Sätze",
            Modifier.padding(bottom = 6.dp).weight(1f),
            style = NumberStyles.Medium,
            color = IronColors.TextSecondary,
        )
        Tag(volume.zone.label, zoneAccent(volume.zone), Modifier.padding(bottom = 8.dp))
    }
}
