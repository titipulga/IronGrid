package com.irongrid.app.ui.screens.machines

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.MuscleFamily
import com.irongrid.app.data.seed.MuscleProfiles
import com.irongrid.app.domain.Format
import com.irongrid.app.ui.components.FieldLabel
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronSheet
import com.irongrid.app.ui.components.Pill
import com.irongrid.app.ui.components.SecondaryButton
import com.irongrid.app.ui.components.SectionTitle
import com.irongrid.app.ui.components.Tag
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import com.irongrid.app.ui.theme.PillShape

/** What one tap on a region changes: off, primary, secondary, a little, off. */
internal fun nextWeight(weight: Double): Double = when {
    weight <= 0 -> MuscleProfiles.PRIMARY
    MuscleProfiles.isPrimary(weight) -> MuscleProfiles.SECONDARY
    weight >= 0.4 -> 0.25
    else -> 0.0
}

private fun weightColor(weight: Double): Color = if (MuscleProfiles.isPrimary(weight)) IronColors.Green else IronColors.Blue

/** How a set is spread over the sub-regions, with a sheet to change it. */
@Composable
internal fun SubMuscleCard(draft: ExerciseEntity, update: Update) {
    val weights = MuscleProfiles.weights(draft)
    val isOwn = draft.subMuscleWeights.isNotEmpty()
    var editing by rememberSaveable { mutableStateOf(false) }
    IronCard {
        SectionTitle("Teilmuskeln") { Tag(if (isOwn) "Eigene Gewichtung" else "Automatisch", if (isOwn) IronColors.Green else IronColors.TextSecondary) }
        Hint("So viel zählt ein Satz für jede Region", Modifier.padding(top = 2.dp))
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            if (weights.isEmpty()) Hint("Wähle oben zuerst einen Muskel.", color = IronColors.TextSecondary)
            weights.entries.sortedByDescending { it.value }.forEach { (muscle, weight) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(muscle.label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = IronColors.TextPrimary)
                        Text(Format.kg(weight), style = NumberStyles.Small, color = IronColors.TextSecondary)
                    }
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(PillShape).background(IronColors.Border)) {
                        Box(Modifier.fillMaxWidth(weight.toFloat()).height(4.dp).clip(PillShape).background(weightColor(weight)))
                    }
                }
            }
            SecondaryButton("Teilmuskeln anpassen", { editing = true }, Modifier.fillMaxWidth())
        }
    }
    if (editing) SubMuscleSheet(draft, update, isOwn) { editing = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubMuscleSheet(draft: ExerciseEntity, update: Update, isOwn: Boolean, onDismiss: () -> Unit) {
    val weights = MuscleProfiles.weights(draft)
    IronSheet("Teilmuskeln", onDismiss, subtitle = draft.name.ifBlank { null }) {
        Hint("Tippen wechselt: 1 (primär) → 0,5 (sekundär) → 0,25 (gering) → aus. Die Muskelgruppen passen sich an.")
        MuscleFamily.entries.forEach { family ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                FieldLabel(family.label)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    family.muscles.forEach { muscle ->
                        val weight = weights[muscle] ?: 0.0
                        Pill(
                            if (weight > 0) "${muscle.listLabel} · ${Format.kg(weight)}" else muscle.listLabel,
                            weight > 0,
                            { update { MuscleProfiles.withSubMuscle(it, muscle, nextWeight(weight)) } },
                            accent = weightColor(weight),
                        )
                    }
                }
            }
        }
        if (isOwn) {
            SecondaryButton("Auf Standard zurücksetzen", { update { MuscleProfiles.reset(it) } }, Modifier.fillMaxWidth(), contentColor = IronColors.TextSecondary)
        }
    }
}
