package com.irongrid.app.ui.screens.settings

import android.app.Application
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.irongrid.app.BuildConfig
import com.irongrid.app.appViewModel
import com.irongrid.app.data.db.BodyweightEntity
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.IntensityDisplay
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.Sex
import com.irongrid.app.data.model.VolumeLandmarks
import com.irongrid.app.data.model.VolumePreset
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.hypertrophy.VolumeZone
import com.irongrid.app.ui.components.BodyweightSheet
import com.irongrid.app.ui.components.ChartPoint
import com.irongrid.app.ui.components.ConfirmDialog
import com.irongrid.app.ui.components.FieldLabel
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronSheet
import com.irongrid.app.ui.components.IronTopBar
import com.irongrid.app.ui.components.LineChart
import com.irongrid.app.ui.components.NO_FILE_APP
import com.irongrid.app.ui.components.PlateChips
import com.irongrid.app.ui.components.ScreenPadding
import com.irongrid.app.ui.components.SecondaryButton
import com.irongrid.app.ui.components.SectionTitle
import com.irongrid.app.ui.components.SegmentedSwitcher
import com.irongrid.app.ui.components.SwitchRow
import com.irongrid.app.ui.components.ValueStepper
import com.irongrid.app.ui.components.VolumePresetList
import com.irongrid.app.ui.components.launchOrExplain
import com.irongrid.app.ui.screens.training.stepIncrement
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import java.time.LocalDate

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel = appViewModel { SettingsViewModel(it, application) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bodyweights by viewModel.bodyweights.collectAsStateWithLifecycle()
    val hidden by viewModel.hidden.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var logWeight by rememberSaveable { mutableStateOf(false) }
    var editMuscle by rememberSaveable { mutableStateOf<MuscleGroup?>(null) }
    var restoreFrom by rememberSaveable { mutableStateOf<Uri?>(null) }

    val createJson = rememberLauncherForActivityResult(CreateDocument("application/json")) { it?.let(viewModel::exportJson) }
    val createCsv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { it?.let(viewModel::exportCsv) }
    val openJson = rememberLauncherForActivityResult(OpenDocument()) { restoreFrom = it }

    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    Box(Modifier.fillMaxSize()) {
        Column {
            IronTopBar("Einstellungen")
            val current = settings ?: return@Column
            LazyColumn(
                contentPadding = PaddingValues(ScreenPadding, 4.dp, ScreenPadding, 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { ProfileCard(current, bodyweights, viewModel, onLog = { logWeight = true }) }
                item { HypertrophyCard(current, viewModel, onEdit = { editMuscle = it }) }
                item { TrainingCard(current, viewModel) }
                item {
                    val date = LocalDate.now()
                    BackupCard(
                        onExport = { createJson.launchOrExplain(context, "IronGrid-Backup-$date.json", NO_FILE_APP) },
                        // Many file managers do not know the JSON type.
                        onImport = {
                            openJson.launchOrExplain(context, arrayOf("application/json", "application/octet-stream", "text/plain"), NO_FILE_APP)
                        },
                        onCsv = { createCsv.launchOrExplain(context, "IronGrid-Workouts-$date.csv", NO_FILE_APP) },
                    )
                }
                if (hidden.isNotEmpty()) item { HiddenCard(hidden, viewModel::restoreExercise) }
                item { Hint("IronGrid ${BuildConfig.VERSION_NAME} · Alle Daten bleiben auf deinem Gerät.") }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    if (logWeight) BodyweightSheet(bodyweights.lastOrNull()?.weightKg, viewModel::logBodyweight) { logWeight = false }
    editMuscle?.let { muscle ->
        settings?.let { LandmarkSheet(muscle, it.landmarksFor(muscle), it.volumePreset, { value -> viewModel.setLandmarks(muscle, value) }) { editMuscle = null } }
    }
    restoreFrom?.let { uri ->
        ConfirmDialog(
            "Backup wiederherstellen?",
            "Alle aktuellen Trainings, Vorlagen, Geräte, Körpergewichte und Einstellungen werden durch das Backup ersetzt.",
            "Wiederherstellen",
            onConfirm = { viewModel.importJson(uri) },
            onDismiss = { restoreFrom = null },
            destructive = true,
        )
    }
}

@Composable
private fun ProfileCard(settings: AppSettings, entries: List<BodyweightEntity>, viewModel: SettingsViewModel, onLog: () -> Unit) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    IronCard {
        SectionTitle("Körpergewicht & Profil")
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                entries.lastOrNull()?.let { "${Format.kg(it.weightKg)} kg" } ?: "–",
                Modifier.weight(1f),
                style = NumberStyles.Hero,
                color = IronColors.TextPrimary,
            )
            SecondaryButton("Gewicht loggen", onLog, icon = Icons.Rounded.Add)
        }
        if (entries.size > 1) {
            LineChart(
                entries.takeLast(90).map { ChartPoint(LocalDate.ofEpochDay(it.epochDay), it.weightKg) },
                { "${Format.kg(it)} kg" },
                Modifier.padding(top = 12.dp),
                color = IronColors.Blue,
                height = 140.dp,
            )
        }
        val visible = if (showAll) entries.asReversed() else entries.asReversed().take(3)
        Column(Modifier.padding(top = 8.dp)) {
            visible.forEach { entry ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val date = Format.numericDate(LocalDate.ofEpochDay(entry.epochDay))
                    Text(date, Modifier.weight(1f), style = NumberStyles.Small, color = IronColors.TextSecondary)
                    Text("${Format.kg(entry.weightKg)} kg", style = NumberStyles.Small, color = IronColors.TextPrimary)
                    IconButton(onClick = { viewModel.deleteBodyweight(entry.epochDay) }) {
                        Icon(Icons.Rounded.Close, "Eintrag vom $date löschen", tint = IronColors.TextMuted)
                    }
                }
            }
        }
        if (entries.size > 3) {
            SecondaryButton(if (showAll) "Weniger anzeigen" else "Alle ${entries.size} Einträge", { showAll = !showAll }, Modifier.fillMaxWidth())
        }
        FieldLabel("Biologisches Geschlecht (optional)", Modifier.padding(top = 14.dp, bottom = 6.dp))
        SegmentedSwitcher(Sex.entries, settings.sex, { it.label }, { sex -> viewModel.update { it.copy(sex = sex) } })
        Hint(
            "Kalibriert die Kraftlevel. Ohne Angabe gilt der Mittelwert beider Referenzen.",
            Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun HypertrophyCard(settings: AppSettings, viewModel: SettingsViewModel, onEdit: (MuscleGroup) -> Unit) {
    IronCard {
        SectionTitle("Hypertrophie-Einstellungen")
        FieldLabel("Volumen-Preset", Modifier.padding(top = 10.dp, bottom = 6.dp))
        VolumePresetList(settings, viewModel::applyPreset)
        FieldLabel("Sekundäre Muskeln zählen als", Modifier.padding(top = 14.dp, bottom = 6.dp))
        SegmentedSwitcher(
            listOf(0.0, 0.5, 1.0),
            settings.secondarySetWeight,
            { "%.1f Sätze".format(java.util.Locale.GERMANY, it) },
            { value -> viewModel.update { it.copy(secondarySetWeight = value) } },
        )
        FieldLabel("Optimale Sätze pro Woche", Modifier.padding(top = 14.dp, bottom = 2.dp))
        MuscleGroup.entries.forEach { muscle ->
            val landmarks = settings.landmarksFor(muscle)
            val custom = muscle in settings.landmarks
            Row(
                Modifier.fillMaxWidth().clickable(onClickLabel = "Anpassen") { onEdit(muscle) }.padding(vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(muscle.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = IronColors.TextPrimary)
                Text(
                    VolumeZone.OPTIMAL.range(landmarks),
                    style = NumberStyles.Medium,
                    color = if (custom) IronColors.Green else IronColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun LandmarkSheet(
    muscle: MuscleGroup,
    landmarks: VolumeLandmarks,
    preset: VolumePreset,
    onChange: (VolumeLandmarks?) -> Unit,
    onDismiss: () -> Unit,
) {
    IronSheet(muscle.label, onDismiss, subtitle = "Sätze pro Woche. Erhöhe die Werte, wenn du diesen Muskel spezialisierst.") {
        fun steps(value: Double) = Format.sets(value)
        ValueStepper(
            "Ausbaufähig ab (MEV)",
            steps(landmarks.mev),
            { onChange(landmarks.copy(mev = landmarks.mev - 1)) },
            { onChange(landmarks.copy(mev = minOf(landmarks.mev + 1, landmarks.optimalMin))) },
        )
        ValueStepper(
            "Optimal ab",
            steps(landmarks.optimalMin),
            { onChange(landmarks.copy(optimalMin = maxOf(1.0, landmarks.optimalMin - 1))) },
            { onChange(landmarks.copy(optimalMin = minOf(landmarks.optimalMin + 1, landmarks.optimalMax))) },
        )
        ValueStepper(
            "Optimal bis (MRV)",
            steps(landmarks.optimalMax),
            { onChange(landmarks.copy(optimalMax = maxOf(landmarks.optimalMax - 1, landmarks.optimalMin))) },
            { onChange(landmarks.copy(optimalMax = landmarks.optimalMax + 1)) },
        )
        SecondaryButton(
            "Auf Preset zurücksetzen (${VolumeZone.OPTIMAL.range(preset.landmarks)})",
            { onChange(null) },
            Modifier.fillMaxWidth(),
            enabled = landmarks != preset.landmarks,
        )
    }
}

@Composable
private fun TrainingCard(settings: AppSettings, viewModel: SettingsViewModel) {
    IronCard {
        SectionTitle("Training")
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ValueStepper(
                "Satzpause",
                Format.clock(settings.restTimerSeconds.toLong()),
                { viewModel.update { it.copy(restTimerSeconds = (it.restTimerSeconds - 15).coerceAtLeast(15)) } },
                { viewModel.update { it.copy(restTimerSeconds = (it.restTimerSeconds + 15).coerceAtMost(900)) } },
            )
            SwitchRow(
                "Pausentimer automatisch starten",
                settings.autoStartTimer,
                { on -> viewModel.update { it.copy(autoStartTimer = on) } },
                "Startet, sobald du einen Arbeitssatz abhakst",
            )
            SwitchRow(
                "Ausführung (Griff / Fußstellung) im Training anzeigen",
                settings.showExecution,
                { on -> viewModel.update { it.copy(showExecution = on) } },
                "Verschiebt die Gewichtung der Teilmuskeln",
            )
            SwitchRow(
                "Dehnung & Kontraktion (Pausen) anzeigen",
                settings.showHolds,
                { on -> viewModel.update { it.copy(showHolds = on) } },
            )
            HorizontalDivider(color = IronColors.Border)
            FieldLabel("Intensität anzeigen als")
            SegmentedSwitcher(
                IntensityDisplay.entries,
                settings.intensityDisplay,
                { it.label },
                { display -> viewModel.update { it.copy(intensityDisplay = display) } },
            )
            ValueStepper(
                "Standard-Steigerung",
                "${Format.kg(settings.defaultIncrementKg)} kg",
                { viewModel.update { it.copy(defaultIncrementKg = stepIncrement(it.defaultIncrementKg, up = false)) } },
                { viewModel.update { it.copy(defaultIncrementKg = stepIncrement(it.defaultIncrementKg, up = true)) } },
            )
            FieldLabel("Verfügbare Scheiben im Gym (kg)")
            PlateChips(AppSettings.ALL_PLATES_KG, settings.availablePlatesKg, { plates -> viewModel.update { it.copy(availablePlatesKg = plates) } })
        }
    }
}

@Composable
private fun BackupCard(onExport: () -> Unit, onImport: () -> Unit, onCsv: () -> Unit) {
    IronCard {
        SectionTitle("Daten & Backup")
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("JSON-Backup exportieren", onExport, Modifier.fillMaxWidth(), Icons.Rounded.Upload)
            SecondaryButton("Backup wiederherstellen", onImport, Modifier.fillMaxWidth(), Icons.Rounded.Download)
            SecondaryButton("Workouts als CSV exportieren", onCsv, Modifier.fillMaxWidth(), Icons.Rounded.TableChart)
            Hint("Das Backup enthält Trainings, Vorlagen, Geräte-Setups mit Fotos, Körpergewicht und Einstellungen.")
        }
    }
}

@Composable
private fun HiddenCard(hidden: List<ExerciseEntity>, onRestore: (Long) -> Unit) {
    IronCard {
        SectionTitle("Gelöschte Geräte")
        hidden.forEach { exercise ->
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(exercise.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = IronColors.TextSecondary)
                SecondaryButton("Zurückholen", { onRestore(exercise.id) })
            }
        }
    }
}
