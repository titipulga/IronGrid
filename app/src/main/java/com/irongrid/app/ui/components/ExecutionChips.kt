package com.irongrid.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.Execution
import com.irongrid.app.data.model.ExecutionOption
import com.irongrid.app.data.model.HoldKind
import com.irongrid.app.data.model.SubMuscle
import com.irongrid.app.domain.hypertrophy.ExecutionChoice
import com.irongrid.app.domain.hypertrophy.ExecutionEngine
import com.irongrid.app.ui.theme.FieldShape
import com.irongrid.app.ui.theme.IronColors

/** Name of the collapsed row while nothing is set, null if there is nothing to edit at all. */
fun executionTitle(settings: AppSettings, choices: List<ExecutionChoice>): String? {
    val execution = settings.showExecution && choices.isNotEmpty()
    return when {
        execution && settings.showHolds -> "Ausführung & Pausen"
        execution -> "Ausführung"
        settings.showHolds -> "Pausen"
        else -> null
    }
}

/** Grip, stance and pauses in short, limited to what the settings show. */
fun executionTags(exercise: ExerciseEntity, execution: Execution, settings: AppSettings): List<String> =
    (if (settings.showExecution) ExecutionEngine.tags(exercise, execution.config) else emptyList()) +
        if (settings.showHolds) execution.holdTags else emptyList()

/** One quiet line that shows the current execution and opens the chips. */
@Composable
fun ExecutionRow(title: String, tags: List<String>, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .clip(FieldShape)
            .clickable(role = Role.Button, onClickLabel = if (expanded) "Zuklappen" else "Bearbeiten", onClick = onToggle)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            tags.ifEmpty { listOf(title) }.joinToString(" · "),
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.bodySmall,
            color = if (tags.isEmpty()) IronColors.TextMuted else IronColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            Modifier.size(18.dp),
            tint = IronColors.TextMuted,
        )
    }
}

/**
 * Chips for grip, stance, angle and pauses. With [showUsual] the usual execution is marked while
 * nothing is chosen, otherwise an open choice simply has no mark.
 */
@Composable
fun ExecutionChips(
    choices: List<ExecutionChoice>,
    execution: Execution,
    showHolds: Boolean,
    onOption: (ExecutionOption) -> Unit,
    onHold: (HoldKind, Int?) -> Unit,
    modifier: Modifier = Modifier,
    showUsual: Boolean = true,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { choice ->
            val chosen = execution.config?.get(choice.category)
            ChipRow(choice.category.label) {
                choice.options.forEach { option ->
                    val usual = showUsual && chosen == null && option == choice.usual
                    SmallPill(
                        choice.label(option),
                        "${choice.category.label}: ${choice.label(option)}",
                        selected = option == chosen || usual,
                        muted = usual,
                    ) { onOption(option) }
                }
            }
        }
        if (showHolds) {
            HoldKind.entries.forEach { kind ->
                val current = execution.hold(kind) ?: 0.takeIf { showUsual }
                ChipRow(kind.label) {
                    (0..kind.maxSeconds).forEach { seconds ->
                        val selected = current != null && current.coerceIn(0, kind.maxSeconds) == seconds
                        SmallPill(kind.seconds(seconds), "${kind.label}: ${kind.seconds(seconds)}", selected, muted = selected && seconds == 0) {
                            // Without a mark for "usual" a second tap leaves the choice open again.
                            onHold(kind, if (selected && !showUsual) null else seconds)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallPill(text: String, description: String, selected: Boolean, muted: Boolean, onClick: () -> Unit) {
    Pill(
        text,
        selected,
        onClick,
        Modifier.semantics { contentDescription = description },
        accent = if (muted) IronColors.TextSecondary else IronColors.Green,
        horizontalPadding = 11,
    )
}

/** The label moves above the chips when large text leaves no room beside them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(label: String, chips: @Composable () -> Unit) {
    val flow = @Composable { modifier: Modifier ->
        FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) { chips() }
    }
    if (LocalDensity.current.fontScale > 1.2f) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FieldLabel(label)
            flow(Modifier.fillMaxWidth())
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FieldLabel(label, Modifier.width(78.dp).padding(end = 4.dp))
            flow(Modifier.weight(1f))
        }
    }
}

/** One line about where the work moves, for example "Fokus-Shift: +Mittlerer Trapez · +Hintere Schulter". */
@Composable
fun FocusShift(muscles: List<SubMuscle>, modifier: Modifier = Modifier) {
    Text(
        if (muscles.isEmpty()) "Fokus-Shift: keiner, übliche Verteilung"
        else "Fokus-Shift: " + muscles.joinToString(" · ") { "+${it.listLabel}" },
        modifier,
        style = MaterialTheme.typography.bodySmall,
        color = if (muscles.isEmpty()) IronColors.TextMuted else IronColors.Green,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
