package com.irongrid.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.VolumePreset
import com.irongrid.app.domain.hypertrophy.VolumeZone
import com.irongrid.app.ui.theme.CardShape
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles

/** All volume presets with their optimal range. One tap applies a preset to every muscle group. */
@Composable
fun VolumePresetList(settings: AppSettings, onSelect: (VolumePreset) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        VolumePreset.entries.forEach { preset ->
            val selected = preset == settings.volumePreset
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(if (selected) IronColors.Green.copy(alpha = 0.12f) else IronColors.Elevated)
                    .border(1.dp, if (selected) IronColors.Green.copy(alpha = 0.7f) else Color.Transparent, CardShape)
                    .selectable(selected, role = Role.RadioButton) { onSelect(preset) }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(preset.label, style = MaterialTheme.typography.bodyMedium, color = if (selected) IronColors.Green else IronColors.TextPrimary)
                    Hint(preset.description, color = IronColors.TextSecondary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(VolumeZone.OPTIMAL.range(preset.landmarks), style = NumberStyles.Medium, color = IronColors.TextPrimary)
                    Hint("Sätze / Woche")
                }
            }
        }
        if (settings.landmarks.isNotEmpty()) {
            val count = settings.landmarks.size
            Hint(
                (if (count == 1) "1 Muskelgruppe ist" else "$count Muskelgruppen sind") +
                    " individuell angepasst. Ein Tipp auf ein Preset setzt alle Muskeln auf dessen Werte.",
            )
        }
    }
}
