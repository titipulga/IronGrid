package com.irongrid.app.ui.screens.training

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.irongrid.app.appViewModel
import com.irongrid.app.data.db.SessionWithExercises
import com.irongrid.app.data.db.TemplateWithExercises
import com.irongrid.app.data.model.SetType
import com.irongrid.app.domain.Format
import com.irongrid.app.ui.components.ConfirmDialog
import com.irongrid.app.ui.components.EmptyState
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronTopBar
import com.irongrid.app.ui.components.MutedTags
import com.irongrid.app.ui.components.PrimaryButton
import com.irongrid.app.ui.components.ScreenPadding
import com.irongrid.app.ui.components.SecondaryButton
import com.irongrid.app.ui.components.SegmentedSwitcher
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import java.time.LocalDate
import java.time.YearMonth

private enum class TrainingPage(val label: String) { TEMPLATES("Vorlagen"), HISTORY("Verlauf") }

@Composable
fun TrainingScreen(
    onOpenWorkout: (Long) -> Unit,
    onEditTemplate: (Long) -> Unit,
    onOpenSession: (Long) -> Unit,
    viewModel: TrainingViewModel = appViewModel { TrainingViewModel(it) },
) {
    var page by rememberSaveable { mutableStateOf(TrainingPage.TEMPLATES) }
    Column {
        IronTopBar("Training")
        SegmentedSwitcher(
            TrainingPage.entries,
            page,
            { it.label },
            { page = it },
            Modifier.padding(horizontal = ScreenPadding, vertical = 4.dp),
        )
        when (page) {
            TrainingPage.TEMPLATES -> TemplatesPage(viewModel, onOpenWorkout, onEditTemplate)
            TrainingPage.HISTORY -> HistoryPage(viewModel, onOpenSession)
        }
    }
}

@Composable
private fun TemplatesPage(viewModel: TrainingViewModel, onOpenWorkout: (Long) -> Unit, onEditTemplate: (Long) -> Unit) {
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val active by viewModel.active.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<TemplateWithExercises?>(null) }
    val list = templates ?: return
    val running = active != null

    LazyColumn(
        contentPadding = PaddingValues(ScreenPadding, 8.dp, ScreenPadding, 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (list.isEmpty()) {
            item {
                EmptyState(
                    Icons.Rounded.FitnessCenter,
                    "Noch keine Vorlagen",
                    "Lege deinen Split an, zum Beispiel Oberkörper A oder Push. Danach startest du jedes Training mit einem Tipp.",
                )
            }
        }
        items(list, key = { it.template.id }) { template ->
            TemplateCard(
                template,
                canStart = !running,
                onStart = { viewModel.start(template.template.id, onOpenWorkout) },
                onEdit = { onEditTemplate(template.template.id) },
                onDuplicate = { viewModel.duplicate(template.template.id) },
                onDelete = { deleting = template },
                modifier = Modifier.animateItem(),
            )
        }
        item {
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (list.isEmpty()) {
                    PrimaryButton("Vorlage erstellen", { onEditTemplate(0) }, Modifier.fillMaxWidth(), Icons.Rounded.Add)
                } else {
                    SecondaryButton("Vorlage erstellen", { onEditTemplate(0) }, Modifier.fillMaxWidth(), Icons.Rounded.Add)
                }
                SecondaryButton(
                    "Leeres Training starten",
                    { viewModel.start(null, onOpenWorkout) },
                    Modifier.fillMaxWidth(),
                    Icons.Rounded.PlayArrow,
                    enabled = !running,
                )
                if (running) Hint("Beende zuerst das laufende Training, um ein neues zu starten.", Modifier.fillMaxWidth())
            }
        }
    }

    deleting?.let { template ->
        ConfirmDialog(
            "${template.template.name} löschen?",
            "Die Vorlage wird gelöscht. Deine geloggten Trainings bleiben erhalten.",
            "Löschen",
            onConfirm = { viewModel.delete(template.template.id) },
            onDismiss = { deleting = null },
            destructive = true,
        )
    }
}

@Composable
private fun TemplateCard(
    template: TemplateWithExercises,
    canStart: Boolean,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    val exercises = template.sortedExercises
    IronCard(modifier, onClick = onEdit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(template.template.name, style = MaterialTheme.typography.titleMedium, color = IronColors.TextPrimary)
                Hint(
                    "${exercises.size} ${if (exercises.size == 1) "Übung" else "Übungen"} · ${exercises.sumOf { it.item.targetSets }} Sätze",
                    color = IronColors.TextSecondary,
                )
            }
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Rounded.MoreVert, "Optionen für ${template.template.name}", tint = IronColors.TextSecondary)
                DropdownMenu(menu, onDismissRequest = { menu = false }, containerColor = IronColors.Elevated) {
                    listOf("Bearbeiten" to onEdit, "Duplizieren" to onDuplicate, "Löschen" to onDelete).forEach { (label, action) ->
                        DropdownMenuItem(
                            text = { Text(label, color = if (label == "Löschen") IronColors.Red else IronColors.TextPrimary) },
                            onClick = {
                                menu = false
                                action()
                            },
                        )
                    }
                }
            }
        }
        Text(
            exercises.joinToString(" · ") { it.exercise.name },
            Modifier.padding(top = 6.dp, bottom = 12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = IronColors.TextMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        PrimaryButton("Training starten", onStart, Modifier.fillMaxWidth(), Icons.Rounded.PlayArrow, enabled = canStart && exercises.isNotEmpty())
    }
}

@Composable
private fun HistoryPage(viewModel: TrainingViewModel, onOpenSession: (Long) -> Unit) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    val showHolds by viewModel.showHolds.collectAsStateWithLifecycle()
    val list = history ?: return
    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    var day by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val byDate = remember(list) { list.groupBy { Format.toDate(it.session.startedAt) } }
    val visible = day?.let { byDate[it].orEmpty() }
        ?: list.filter { YearMonth.from(Format.toDate(it.session.startedAt)) == month }

    LazyColumn(
        contentPadding = PaddingValues(ScreenPadding, 8.dp, ScreenPadding, 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            MonthCalendar(
                month,
                trained = byDate.keys,
                selected = day,
                onMonth = {
                    month = it
                    day = null
                },
                onDay = { day = if (day == it) null else it },
            )
        }
        if (visible.isEmpty()) {
            item {
                EmptyState(
                    Icons.Rounded.CalendarMonth,
                    if (list.isEmpty()) "Noch keine Trainings" else "Keine Trainings in diesem Zeitraum",
                    if (list.isEmpty()) "Sobald du ein Training abschließt, findest du es hier." else "Wähle einen anderen Monat oder Tag.",
                )
            }
        }
        items(visible, key = { it.session.id }) { SessionCard(it, showHolds) { onOpenSession(it.session.id) } }
    }
}

@Composable
private fun MonthCalendar(
    month: YearMonth,
    trained: Set<LocalDate>,
    selected: LocalDate?,
    onMonth: (YearMonth) -> Unit,
    onDay: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    val first = month.atDay(1)
    val leading = first.dayOfWeek.value - 1
    val cells = List<LocalDate?>(leading) { null } + (1..month.lengthOfMonth()).map(month::atDay)
    IronCard(padding = PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMonth(month.minusMonths(1)) }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Vorheriger Monat", tint = IronColors.TextSecondary)
            }
            Text(
                Format.month(first),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = IronColors.TextPrimary,
                textAlign = TextAlign.Center,
            )
            IconButton(onClick = { onMonth(month.plusMonths(1)) }, enabled = month < YearMonth.from(today)) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    "Nächster Monat",
                    tint = if (month < YearMonth.from(today)) IronColors.TextSecondary else IronColors.Border,
                )
            }
        }
        Row(Modifier.padding(bottom = 4.dp)) {
            listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So").forEach {
                Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = IronColors.TextMuted, textAlign = TextAlign.Center)
            }
        }
        cells.chunked(7).forEach { week ->
            Row {
                (0..6).forEach { index ->
                    val date = week.getOrNull(index)
                    Box(Modifier.weight(1f).aspectRatio(1.15f), contentAlignment = Alignment.Center) {
                        if (date != null) DayCell(date, date in trained, date == selected, date == today) { onDay(date) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, trained: Boolean, selected: Boolean, today: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(
                when {
                    selected -> IronColors.Green
                    trained -> IronColors.GreenPill
                    else -> Color.Transparent
                },
            )
            .then(if (today) Modifier.border(1.dp, IronColors.TextMuted, CircleShape) else Modifier)
            .then(
                if (trained) Modifier.clickable(onClick = onClick)
                    .semantics { contentDescription = "${Format.fullDate(date)}, trainiert" }
                else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            date.dayOfMonth.toString(),
            style = NumberStyles.Small,
            color = when {
                selected -> IronColors.Background
                trained -> IronColors.Green
                else -> IronColors.TextSecondary
            },
        )
    }
}

@Composable
private fun SessionCard(workout: SessionWithExercises, showHolds: Boolean, onClick: () -> Unit) {
    val sets = workout.completedSets.filter { it.type != SetType.WARMUP }
    IronCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                workout.session.name,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = IronColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(Format.fullDate(Format.toDate(workout.session.startedAt)), style = NumberStyles.Small, color = IronColors.TextSecondary)
        }
        Hint(
            listOf(
                Format.duration((workout.session.finishedAt ?: workout.session.startedAt) - workout.session.startedAt),
                "${sets.size} Sätze",
                "${Format.volume(sets.sumOf { it.totalKg * (it.reps ?: 0) })} kg Volumen",
            ).joinToString(" · "),
            Modifier.padding(top = 2.dp),
            color = IronColors.TextSecondary,
        )
        Text(
            workout.sortedExercises.joinToString(" · ") { it.exercise.name },
            Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.bodySmall,
            color = IronColors.TextMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (showHolds) MutedTags(holdSummary(workout), Modifier.padding(top = 6.dp))
    }
}

/** The pauses that were used in a workout, for example "2 s Dehnung". */
private fun holdSummary(workout: SessionWithExercises): List<String> =
    workout.sortedExercises.flatMap { entry ->
        entry.sortedSets.filter { it.completed && it.type != SetType.WARMUP }.flatMap { it.ownExecution.orElse(entry.item.execution).holdTags }
    }.distinct()
