package com.irongrid.app.ui.screens.training

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.seed.MovementDefaults
import com.irongrid.app.data.seed.MuscleProfiles
import com.irongrid.app.ui.components.FieldLabel
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronTopBar
import com.irongrid.app.ui.components.LabeledTextField
import com.irongrid.app.ui.components.MuscleSelector
import com.irongrid.app.ui.components.PrimaryButton
import com.irongrid.app.ui.components.ScreenPadding
import com.irongrid.app.ui.components.SecondaryButton
import com.irongrid.app.ui.screens.machines.CatalogFilters
import com.irongrid.app.ui.screens.machines.CatalogQuery
import com.irongrid.app.ui.screens.machines.EquipmentSelector
import com.irongrid.app.ui.screens.machines.StrengthFields
import com.irongrid.app.ui.theme.IronColors
import kotlinx.coroutines.launch

/** Full-screen multi selection from the catalog, including creating a new exercise. */
@Composable
fun ExercisePicker(
    exercises: List<ExerciseEntity>,
    onCreate: suspend (ExerciseEntity) -> Long,
    onPicked: (List<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf(CatalogQuery()) }
    var selected by remember { mutableStateOf(emptyList<Long>()) }
    var creating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Dialog(onDismissRequest = { if (creating) creating = false else onDismiss() }, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(IronColors.Background).navigationBarsPadding().imePadding()) {
            if (creating) {
                CreateExerciseForm(query.text, onBack = { creating = false }) { exercise ->
                    scope.launch {
                        selected = selected + onCreate(exercise)
                        query = CatalogQuery(text = exercise.name)
                        creating = false
                    }
                }
                return@Column
            }
            IronTopBar("Übungen wählen", onBack = onDismiss)
            CatalogFilters(query, { query = it })
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(ScreenPadding, 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(exercises.filter(query::matches), key = { it.id }) { exercise ->
                    PickerRow(exercise, exercise.id in selected) {
                        selected = if (exercise.id in selected) selected - exercise.id else selected + exercise.id
                    }
                }
                item {
                    SecondaryButton(
                        "Eigene Übung anlegen",
                        { creating = true },
                        Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.Add,
                        contentColor = IronColors.Blue,
                    )
                }
            }
            PrimaryButton(
                when (selected.size) {
                    0 -> "Übung auswählen"
                    1 -> "1 Übung hinzufügen"
                    else -> "${selected.size} Übungen hinzufügen"
                },
                { onPicked(selected) },
                Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 10.dp),
                enabled = selected.isNotEmpty(),
            )
        }
    }
}

@Composable
private fun PickerRow(exercise: ExerciseEntity, selected: Boolean, onClick: () -> Unit) {
    IronCard(
        onClick = onClick,
        borderColor = if (selected) IronColors.Green else IronColors.Border,
        padding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(exercise.name, style = MaterialTheme.typography.titleSmall, color = IronColors.TextPrimary)
                Hint(
                    listOf(exercise.equipmentType.label, MuscleProfiles.primaryLabel(exercise))
                        .filter { it.isNotEmpty() }.joinToString(" · "),
                    color = IronColors.TextSecondary,
                )
            }
            if (selected) Icon(Icons.Rounded.CheckCircle, "Ausgewählt", tint = IronColors.Green)
        }
    }
}

@Composable
private fun CreateExerciseForm(initialName: String, onBack: () -> Unit, onSave: (ExerciseEntity) -> Unit) {
    var input by remember { mutableStateOf(ExerciseEntity(name = initialName, equipmentType = EquipmentType.PIN_LOADED)) }
    var patternChosen by remember { mutableStateOf(false) }
    // The pattern follows the name until the user picks one.
    val draft = if (patternChosen) input else MovementDefaults.suggest(input)
    Column {
        IronTopBar("Eigene Übung", onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LabeledTextField("Name", draft.name, { input = draft.copy(name = it) }, placeholder = "z. B. Beinpresse horizontal")
            FieldLabel("Geräteart")
            EquipmentSelector(draft.equipmentType) { input = draft.copy(equipmentType = it) }
            FieldLabel("Beanspruchte Muskeln")
            MuscleSelector(
                draft.primaryMuscles,
                draft.secondaryMuscles,
                { primary, secondary -> input = draft.copy(primaryMuscles = primary, secondaryMuscles = secondary) },
            )
            FieldLabel("Bewegungsmuster")
            StrengthFields(draft) { transform ->
                val changed = transform(draft)
                if (changed.movementPattern != draft.movementPattern) patternChosen = true
                input = changed
            }
            Hint("Sitzhöhe, Leergewicht und Foto kannst du später unter Geräte ergänzen.")
        }
        PrimaryButton(
            "Anlegen und auswählen",
            {
                onSave(
                    draft.copy(
                        name = draft.name.trim(),
                        baseWeightKg = if (draft.equipmentType == EquipmentType.BARBELL) 20.0 else 0.0,
                    ),
                )
            },
            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 10.dp),
            enabled = draft.name.isNotBlank() && MuscleProfiles.weights(draft).isNotEmpty(),
        )
    }
}
