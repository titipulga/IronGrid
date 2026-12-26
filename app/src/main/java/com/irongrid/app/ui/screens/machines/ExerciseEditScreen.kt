package com.irongrid.app.ui.screens.machines

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.irongrid.app.appViewModel
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.seed.MovementDefaults
import com.irongrid.app.data.seed.MuscleProfiles
import com.irongrid.app.domain.Format
import com.irongrid.app.ui.components.ConfirmDialog
import com.irongrid.app.ui.components.FieldLabel
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronTopBar
import com.irongrid.app.ui.components.LabeledNumberField
import com.irongrid.app.ui.components.LabeledTextField
import com.irongrid.app.ui.components.MuscleSelector
import com.irongrid.app.ui.components.NO_CAMERA_APP
import com.irongrid.app.ui.components.NO_FILE_APP
import com.irongrid.app.ui.components.Pill
import com.irongrid.app.ui.components.PrimaryButton
import com.irongrid.app.ui.components.ScreenPadding
import com.irongrid.app.ui.components.SecondaryButton
import com.irongrid.app.ui.components.SectionTitle
import com.irongrid.app.ui.components.SegmentedSwitcher
import com.irongrid.app.ui.components.SwitchRow
import com.irongrid.app.ui.components.ValueStepper
import com.irongrid.app.ui.components.launchOrExplain
import com.irongrid.app.ui.theme.CardShape
import com.irongrid.app.ui.theme.IronColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ExerciseEditScreen(exerciseId: Long, onBack: () -> Unit, onOpenChart: (Long) -> Unit) {
    val viewModel = appViewModel(key = "edit-$exerciseId") { ExerciseEditViewModel(it, exerciseId) }
    val draft = viewModel.draft
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val leave = { if (viewModel.hasChanges) confirmDiscard = true else onBack() }
    BackHandler(enabled = viewModel.hasChanges) { confirmDiscard = true }

    Column(Modifier.imePadding()) {
        IronTopBar(if (viewModel.isNew) "Neues Gerät" else "Geräte-Setup", onBack = leave) {
            if (!viewModel.isNew) {
                IconButton(onClick = { onOpenChart(exerciseId) }) { Icon(Icons.AutoMirrored.Rounded.ShowChart, "Verlauf anzeigen") }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Löschen") }
            }
        }
        if (draft == null) return@Column
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IdentityCard(draft, viewModel::update)
            IronCard {
                SectionTitle("Mein Setup", Modifier.padding(bottom = 10.dp))
                SetupFields(draft, viewModel::update)
            }
            PhotoCard(viewModel, draft.photoFileName)
            IronCard {
                SectionTitle("Beanspruchte Muskeln", Modifier.padding(bottom = 8.dp))
                MuscleSelector(
                    draft.primaryMuscles,
                    draft.secondaryMuscles,
                    { primary, secondary -> viewModel.update { MuscleProfiles.withGroups(it, primary, secondary) } },
                )
            }
            SubMuscleCard(draft, viewModel::update)
            StrengthReferenceCard(draft, viewModel::updateStrength)
        }
        PrimaryButton(
            "Speichern",
            { viewModel.save(onBack) },
            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 10.dp),
            enabled = viewModel.canSave && viewModel.hasChanges,
        )
        if (!viewModel.canSave) {
            Hint(
                "Name und mindestens ein Muskel sind nötig.",
                Modifier.padding(horizontal = ScreenPadding).padding(bottom = 10.dp),
            )
        }
    }

    if (confirmDelete && draft != null) {
        ConfirmDialog(
            "${draft.name} löschen?",
            "Das Gerät verschwindet aus Katalog und Vorlagen. Bereits geloggte Trainings bleiben vollständig erhalten.",
            "Löschen",
            onConfirm = { viewModel.delete(onBack) },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
    if (confirmDiscard) {
        ConfirmDialog(
            "Änderungen verwerfen?",
            "Deine Änderungen an diesem Gerät sind noch nicht gespeichert.",
            "Verwerfen",
            onConfirm = onBack,
            onDismiss = { confirmDiscard = false },
            destructive = true,
        )
    }
}

internal typealias Update = ((ExerciseEntity) -> ExerciseEntity) -> Unit

@Composable
private fun IdentityCard(draft: ExerciseEntity, update: Update) {
    IronCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LabeledTextField("Name", draft.name, { v -> update { it.copy(name = v) } }, placeholder = "z. B. Beinpresse horizontal")
            LabeledTextField("Marke / Typ", draft.brand, { v -> update { it.copy(brand = v) } }, placeholder = "z. B. gym80")
            FieldLabel("Geräteart")
            EquipmentSelector(draft.equipmentType) { type -> update { it.copy(equipmentType = type) } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EquipmentSelector(selected: EquipmentType, onSelect: (EquipmentType) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        EquipmentType.entries.forEach { type -> Pill(type.label, selected == type, { onSelect(type) }) }
    }
}

/** The personal machine settings. Also shown as a sheet during a workout. */
@Composable
fun SetupFields(draft: ExerciseEntity, update: Update) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledTextField("Sitzhöhe", draft.seatHeight, { v -> update { it.copy(seatHeight = v) } }, Modifier.weight(1f), "z. B. 4")
            LabeledTextField("Pin / Loch", draft.pinPosition, { v -> update { it.copy(pinPosition = v) } }, Modifier.weight(1f), "z. B. 2")
        }
        LabeledTextField("Rückenpolster / Fußplatte", draft.padPosition, { v -> update { it.copy(padPosition = v) } }, placeholder = "z. B. 3, Füße hoch")
        LabeledTextField("Griff / Attachment", draft.grip, { v -> update { it.copy(grip = v) } }, placeholder = "z. B. neutral, eng")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledNumberField(
                "Leergewicht",
                draft.baseWeightKg.takeIf { it > 0 },
                { v -> update { it.copy(baseWeightKg = v ?: 0.0) } },
                Modifier.weight(1f),
            )
            if (draft.equipmentType.hasStack) {
                LabeledNumberField(
                    "Max Stack",
                    draft.maxStackKg,
                    { v -> update { it.copy(maxStackKg = v) } },
                    Modifier.weight(1f),
                    placeholder = "optional",
                )
            }
        }
        if (draft.equipmentType == EquipmentType.PLATE_LOADED) {
            SegmentedSwitcher(
                listOf(2, 1),
                draft.loadingSides,
                { if (it == 2) "Beidseitig beladen" else "Einzelner Dorn" },
                { v -> update { it.copy(loadingSides = v) } },
            )
        }
        LabeledTextField(
            "Technik-Notiz",
            draft.techniqueNote,
            { v -> update { it.copy(techniqueNote = v) } },
            placeholder = "z. B. unten 1 s halten",
            singleLine = false,
        )
    }
}

@Composable
private fun PhotoCard(viewModel: ExerciseEditViewModel, photo: String?) {
    val context = LocalContext.current
    // Survives process death while the camera app is in front.
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(TakePicture()) { taken ->
        if (taken) cameraUri?.let(viewModel::importPhoto)
    }
    val gallery = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let(viewModel::importPhoto) }

    IronCard {
        SectionTitle("Foto") {
            if (photo != null) {
                IconButton(onClick = viewModel::removePhoto) { Icon(Icons.Rounded.Delete, "Foto entfernen", tint = IronColors.TextSecondary) }
            }
        }
        if (photo != null) MachinePhoto(viewModel.photoFile(photo), Modifier.padding(top = 8.dp))
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(
                "Kamera",
                {
                    val uri = viewModel.createCameraUri()
                    cameraUri = uri
                    camera.launchOrExplain(context, uri, NO_CAMERA_APP)
                },
                Modifier.weight(1f),
                icon = Icons.Rounded.CameraAlt,
            )
            SecondaryButton(
                "Galerie",
                { gallery.launchOrExplain(context, PickVisualMediaRequest(PickVisualMedia.ImageOnly), NO_FILE_APP) },
                Modifier.weight(1f),
                icon = Icons.Rounded.PhotoLibrary,
            )
        }
        if (viewModel.photoError) Hint("Das Bild konnte nicht gelesen werden.", Modifier.padding(top = 6.dp), color = IronColors.Red)
    }
}

@Composable
fun MachinePhoto(file: File, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }
    }
    bitmap?.let {
        Image(it, "Foto des Geräts", modifier.fillMaxWidth().heightIn(max = 280.dp).clip(CardShape), contentScale = ContentScale.Crop)
    }
}

/** Movement pattern and what counts as load: everything that decides about e1RM and relative strength. */
@Composable
private fun StrengthReferenceCard(draft: ExerciseEntity, update: Update) {
    IronCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Bewegungsmuster")
            StrengthFields(draft, update)
            if (draft.movementPattern.isMajor) {
                // Steps of 0.05
                fun step(steps: Int) = update {
                    it.copy(strengthFactor = ((it.strengthFactor * 20).roundToInt() + steps).coerceIn(2, 80) / 20.0)
                }
                ValueStepper(
                    "Lastfaktor",
                    Format.kg(draft.strengthFactor),
                    onMinus = { step(-1) },
                    onPlus = { step(1) },
                )
                Hint("1 = wie die Langhantel-Grundübung. Größer, wenn du an diesem Gerät mehr bewegst (Beinpresse ≈ 2), kleiner bei Gewicht pro Kurzhantel (≈ 0,4).")
            }
        }
    }
}

/** Shared by the setup screen and the form for own exercises. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StrengthFields(draft: ExerciseEntity, update: Update) {
    Hint("Unter diesem Muster erscheint die Übung in deiner relativen Kraft.")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MovementPattern.choices.forEach { pattern ->
            Pill(pattern.label, draft.movementPattern == pattern, { update { MovementDefaults.withPattern(it, pattern) } })
        }
    }
    val share = (draft.copy(usesBodyweightLoad = true).bodyweightShare * 100).roundToInt()
    SwitchRow(
        "Körpergewicht zählt als Last",
        draft.usesBodyweightLoad,
        { on -> update { it.copy(usesBodyweightLoad = on) } },
        if (share < 100) "Rechnet $share % deines Körpergewichts ins e1RM ein" else "Nur für Klimmzüge, Dips oder Liegestütze",
    )
}
