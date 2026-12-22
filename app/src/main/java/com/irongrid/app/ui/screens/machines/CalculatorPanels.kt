package com.irongrid.app.ui.screens.machines

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.IntensityDisplay
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.calculator.Loading
import com.irongrid.app.domain.calculator.OneRepMaxCalculator
import com.irongrid.app.domain.calculator.PlateCalculator
import com.irongrid.app.domain.calculator.PlateLoad
import com.irongrid.app.domain.calculator.WarmupCalculator
import com.irongrid.app.domain.calculator.WarmupSet
import com.irongrid.app.ui.components.FieldLabel
import com.irongrid.app.ui.components.Hint
import com.irongrid.app.ui.components.IronCard
import com.irongrid.app.ui.components.IronSheet
import com.irongrid.app.ui.components.LabeledNumberField
import com.irongrid.app.ui.components.Pill
import com.irongrid.app.ui.components.PlainTextField
import com.irongrid.app.ui.components.PlateChips
import com.irongrid.app.ui.components.PlateGraphic
import com.irongrid.app.ui.components.PrimaryButton
import com.irongrid.app.ui.components.SecondaryButton
import com.irongrid.app.ui.components.SectionTitle
import com.irongrid.app.ui.components.SegmentedSwitcher
import com.irongrid.app.ui.components.plateColor
import com.irongrid.app.ui.theme.FieldShape
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles

enum class PlateMode(val label: String) {
    TARGET("Zielgewicht → Scheiben"),
    REVERSE("Scheiben → Gesamt"),
    STACK("Steck + Extra"),
}

private const val BARBELL = "barbell"
private const val EZ_BAR = "ez"
private const val MULTIPRESS = "multipress"
private const val MACHINE = "machine"

private val STACK_ADD_ONS = listOf(1.25, 2.5, 5.0, 10.0, 15.0, 20.0)

/**
 * Plate calculator with its three modes. Used standalone and inside a workout, where [machine] and
 * [targetKg] are taken from the exercise.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlateCalculatorPanel(
    settings: AppSettings,
    machines: List<ExerciseEntity>,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    machine: ExerciseEntity? = null,
    targetKg: Double? = null,
) {
    var mode by rememberSaveable {
        mutableStateOf(if (machine?.equipmentType?.hasStack == true) PlateMode.STACK else PlateMode.TARGET)
    }
    var preset by rememberSaveable { mutableStateOf(if (machine != null) MACHINE else BARBELL) }
    var machineId by rememberSaveable { mutableStateOf(machine?.id) }
    var baseKg by rememberSaveable { mutableDoubleStateOf(machine?.baseWeightKg ?: 20.0) }
    var sides by rememberSaveable { mutableIntStateOf(machine?.loadingSides ?: 2) }
    var target by rememberSaveable { mutableStateOf(targetKg) }
    var stack by rememberSaveable { mutableStateOf(targetKg) }
    var pickMachine by rememberSaveable { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(emptyList<Double>()) }
    var extras by remember { mutableStateOf(emptyList<Double>()) }
    val selectedMachine = machines.firstOrNull { it.id == machineId } ?: machine?.takeIf { it.id == machineId }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SegmentedSwitcher(PlateMode.entries, mode, { it.label }, { mode = it })

        if (mode != PlateMode.STACK) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                fun choose(key: String, base: Double) {
                    preset = key
                    baseKg = base
                    sides = 2
                    machineId = null
                }
                Pill("Langhantel 20 kg", preset == BARBELL, { choose(BARBELL, 20.0) })
                Pill("SZ-Stange 10 kg", preset == EZ_BAR, { choose(EZ_BAR, 10.0) })
                Pill("Multipresse", preset == MULTIPRESS, { choose(MULTIPRESS, settings.multipressWeightKg) })
                Pill(
                    if (preset == MACHINE && selectedMachine != null) selectedMachine.name else "Gerät wählen …",
                    preset == MACHINE,
                    { pickMachine = true },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (mode == PlateMode.TARGET) {
                    LabeledNumberField("Zielgewicht", target, { target = it }, Modifier.weight(1f))
                }
                LabeledNumberField(
                    "Leergewicht",
                    baseKg,
                    { value ->
                        baseKg = value ?: 0.0
                        // The bar weight of a multipress differs between gyms, so it is remembered.
                        if (preset == MULTIPRESS) onSettingsChange { it.copy(multipressWeightKg = baseKg) }
                    },
                    Modifier.weight(1f),
                )
            }
            if (preset == MACHINE && selectedMachine?.equipmentType == EquipmentType.PLATE_LOADED && baseKg == 0.0) {
                Hint(
                    "Für dieses Gerät ist noch kein Leergewicht hinterlegt. Trage es im Geräte-Setup ein, sonst fehlt es im Gesamtgewicht.",
                    color = IronColors.Amber,
                )
            }
            SegmentedSwitcher(
                listOf(2, 1),
                sides,
                { if (it == 2) "Beide Seiten" else "Einzelner Dorn" },
                { sides = it },
            )
        }

        when (mode) {
            PlateMode.TARGET -> {
                val goal = target
                if (goal != null && goal > 0) {
                    PlateResult(PlateCalculator.load(goal, baseKg, sides, settings.availablePlatesKg))
                } else {
                    Hint("Zielgewicht eingeben, um die Beladung zu berechnen.")
                }
            }

            PlateMode.REVERSE -> {
                FieldLabel(if (sides == 2) "Tippe die Scheiben einer Seite an" else "Tippe die geladenen Scheiben an")
                AddPlateRow(settings.availablePlatesKg) { loaded = (loaded + it).sortedDescending() }
                IronCard {
                    ResultHeader("Gesamtgewicht", PlateCalculator.total(baseKg, loaded, sides))
                    PlateGraphic(loaded, Modifier.padding(top = 10.dp))
                    PlateSummary(loaded, sides)
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("Letzte entfernen", { loaded = loaded.dropLast(1) }, Modifier.weight(1f), enabled = loaded.isNotEmpty())
                        SecondaryButton("Leeren", { loaded = emptyList() }, Modifier.weight(1f), enabled = loaded.isNotEmpty())
                    }
                }
            }

            PlateMode.STACK -> {
                LabeledNumberField("Steckgewicht", stack, { stack = it }, Modifier.fillMaxWidth())
                FieldLabel("Zusatzgewicht antippen")
                AddPlateRow(STACK_ADD_ONS, prefix = "+") { extras = extras + it }
                val base = stack ?: 0.0
                IronCard {
                    ResultHeader("Gesamtgewicht", base + extras.sum())
                    Hint(
                        "Stack ${Format.kg(base)} kg" + extras.joinToString("") { " + ${Format.kg(it)}" },
                        Modifier.padding(top = 4.dp),
                        color = IronColors.TextSecondary,
                    )
                    val max = selectedMachine?.maxStackKg
                    if (max != null && base > max) {
                        Hint("Der Stack dieses Geräts endet bei ${Format.kg(max)} kg.", Modifier.padding(top = 4.dp), color = IronColors.Amber)
                    }
                    SecondaryButton(
                        "Zusatzgewicht entfernen",
                        { extras = emptyList() },
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                        enabled = extras.isNotEmpty(),
                    )
                }
            }
        }

        if (mode != PlateMode.STACK) {
            FieldLabel("Verfügbare Scheiben (kg)")
            PlateChips(AppSettings.ALL_PLATES_KG, settings.availablePlatesKg, { plates ->
                onSettingsChange { it.copy(availablePlatesKg = plates) }
            })
        }
    }

    if (pickMachine) {
        MachinePickerSheet(
            machines.filter { it.equipmentType == EquipmentType.PLATE_LOADED || it.equipmentType == EquipmentType.PIN_LOADED },
            onPick = {
                preset = MACHINE
                machineId = it.id
                baseKg = it.baseWeightKg
                sides = it.loadingSides
                if (it.equipmentType == EquipmentType.PIN_LOADED) mode = PlateMode.STACK
                pickMachine = false
            },
            onDismiss = { pickMachine = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddPlateRow(plates: List<Double>, prefix: String = "", onAdd: (Double) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        plates.forEach { plate ->
            Text(
                prefix + Format.kg(plate),
                Modifier
                    .clip(FieldShape)
                    .background(IronColors.Elevated)
                    .clickable(onClickLabel = "Hinzufügen") { onAdd(plate) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                style = NumberStyles.Medium,
                color = plateColor(plate),
            )
        }
    }
}

@Composable
private fun ResultHeader(label: String, kg: Double) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = IronColors.TextSecondary)
        Text("${Format.kg(kg)} kg", style = NumberStyles.Large, color = IronColors.TextPrimary)
    }
}

@Composable
private fun PlateSummary(perSide: List<Double>, sides: Int) {
    val text = if (perSide.isEmpty()) "Keine Scheiben"
    else perSide.groupingBy { it }.eachCount().entries.joinToString("  +  ") { (kg, count) -> "$count × ${Format.kg(kg)}" }
    Text(
        text + if (sides == 2 && perSide.isNotEmpty()) " pro Seite" else "",
        Modifier.fillMaxWidth().padding(top = 8.dp),
        style = NumberStyles.Medium,
        color = IronColors.TextPrimary,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun PlateResult(load: PlateLoad) {
    IronCard {
        ResultHeader("Erreichbar", load.achievedKg)
        if (load.targetKg < load.baseKg) {
            Hint("Das Zielgewicht liegt unter dem Leergewicht.", Modifier.padding(top = 4.dp), color = IronColors.Amber)
        } else if (!load.isExact) {
            Hint(
                "Nicht exakt möglich: ${Format.signedKg(load.differenceKg)} kg zum Zielgewicht",
                Modifier.padding(top = 4.dp),
                color = IronColors.Amber,
            )
        } else {
            Hint("Exakt erreichbar", Modifier.padding(top = 4.dp), color = IronColors.Green)
        }
        PlateGraphic(load.perSide, Modifier.padding(top = 10.dp))
        PlateSummary(load.perSide, load.sides)
    }
}

@Composable
private fun MachinePickerSheet(machines: List<ExerciseEntity>, onPick: (ExerciseEntity) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    IronSheet("Gerät wählen", onDismiss) {
        PlainTextField(query, { query = it }, "Gerät suchen", Modifier.fillMaxWidth(), placeholder = "Gerät suchen")
        machines.filter { it.name.contains(query.trim(), ignoreCase = true) }.forEach { machine ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(FieldShape)
                    .clickable { onPick(machine) }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(machine.name, style = MaterialTheme.typography.bodyMedium, color = IronColors.TextPrimary)
                    Hint(machine.equipmentType.label)
                }
                Text("${Format.kg(machine.baseWeightKg)} kg", style = NumberStyles.Small, color = IronColors.TextSecondary)
            }
        }
    }
}

@Composable
fun OneRepMaxPanel(settings: AppSettings, bodyweightKg: Double?) {
    var weight by rememberSaveable { mutableStateOf<Double?>(null) }
    var reps by rememberSaveable { mutableStateOf<Int?>(null) }
    var rir by rememberSaveable { mutableIntStateOf(0) }
    var asRpe by rememberSaveable(settings.intensityDisplay) {
        mutableStateOf(settings.intensityDisplay == IntensityDisplay.RPE)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledNumberField("Gewicht", weight, { weight = it }, Modifier.weight(1f))
            LabeledNumberField(
                "Wiederholungen",
                reps?.toDouble(),
                { reps = it?.toInt() },
                Modifier.weight(1f),
                suffix = null,
                integer = true,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FieldLabel("Intensität", Modifier.weight(1f))
            Pill("RIR", !asRpe, { asRpe = false }, minHeight = 32)
            Pill("RPE", asRpe, { asRpe = true }, Modifier.padding(start = 6.dp), minHeight = 32)
        }
        SegmentedSwitcher(
            (0..4).toList(),
            rir,
            { option ->
                when {
                    asRpe -> "${10 - option}"
                    option == 0 -> "Versagen"
                    else -> "$option"
                }
            },
            { rir = it },
        )

        val e1rm = OneRepMaxCalculator.e1rm(weight ?: 0.0, reps ?: 0, rir)
        IronCard {
            Row {
                Column(Modifier.weight(1f)) {
                    Hint("Geschätztes 1RM", color = IronColors.TextSecondary)
                    Text(if (e1rm > 0) "${Format.oneDecimal(e1rm)} kg" else "–", style = NumberStyles.Hero, color = IronColors.TextPrimary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Hint("Relative Kraft", color = IronColors.TextSecondary)
                    Text(
                        if (e1rm > 0 && bodyweightKg != null) "${Format.ratio(e1rm / bodyweightKg)} BW" else "–",
                        style = NumberStyles.Large,
                        color = IronColors.Blue,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            if (bodyweightKg == null) Hint("Für die relative Kraft unter Einstellungen dein Körpergewicht loggen.")
        }
        if (e1rm > 0) TargetWeightTable(e1rm, asRpe)
    }
}

@Composable
private fun TargetWeightTable(e1rm: Double, asRpe: Boolean) {
    IronCard {
        SectionTitle("Zielgewicht-Tabelle")
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp)) {
            TableCell("Wdh", 0.6f, header = true)
            (0..2).forEach { TableCell(Format.intensity(it, asRpe), 1f, header = true) }
        }
        HorizontalDivider(color = IronColors.Border)
        (1..15).forEach { reps ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                TableCell(reps.toString(), 0.6f, header = true)
                (0..2).forEach { rir -> TableCell(Format.oneDecimal(OneRepMaxCalculator.weightFor(e1rm, reps, rir)), 1f) }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TableCell(text: String, weight: Float, header: Boolean = false) {
    Text(
        text,
        Modifier.weight(weight),
        style = NumberStyles.Small,
        color = if (header) IronColors.TextSecondary else IronColors.TextPrimary,
        textAlign = TextAlign.Center,
    )
}

private val STEP_OPTIONS = listOf(1.0, 2.0, 2.5, 5.0, 10.0)

/** [onApply] is only available inside a workout and hands over weight and reps of every step. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WarmupPanel(
    settings: AppSettings,
    exercise: ExerciseEntity? = null,
    workingKg: Double? = null,
    onApply: ((List<WarmupSet>) -> Unit)? = null,
) {
    var working by rememberSaveable { mutableStateOf(workingKg) }
    var baseKg by rememberSaveable { mutableStateOf<Double?>(exercise?.baseWeightKg ?: 20.0) }
    var usePlates by rememberSaveable { mutableStateOf(exercise?.equipmentType?.usesPlates ?: true) }
    var sides by rememberSaveable { mutableIntStateOf(exercise?.loadingSides ?: 2) }
    var step by rememberSaveable {
        mutableDoubleStateOf(if (exercise?.equipmentType == EquipmentType.DUMBBELL) 2.0 else 5.0)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SegmentedSwitcher(listOf(true, false), usePlates, { if (it) "Scheiben" else "Steckgewicht / Kurzhantel" }, { usePlates = it })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledNumberField("Arbeitssatz-Gewicht", working, { working = it }, Modifier.weight(1f))
            if (usePlates) LabeledNumberField("Leergewicht", baseKg, { baseKg = it }, Modifier.weight(1f))
        }
        if (usePlates) {
            SegmentedSwitcher(listOf(2, 1), sides, { if (it == 2) "Beide Seiten" else "Einzelner Dorn" }, { sides = it })
        } else {
            FieldLabel("Gewichtsschritt (kg)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                STEP_OPTIONS.forEach { option -> Pill(Format.kg(option), step == option, { step = option }) }
            }
        }

        val goal = working ?: 0.0
        val warmups = WarmupCalculator.generate(
            goal,
            if (usePlates) baseKg ?: 0.0 else 0.0,
            if (usePlates) Loading.Plates(sides, settings.availablePlatesKg) else Loading.Steps(step),
        )
        when {
            goal <= 0 -> Hint("Gewicht des Arbeitssatzes eingeben, um die Aufwärmsätze zu berechnen.")
            warmups.isEmpty() -> Hint("Bei diesem Gewicht ist keine Rampe nötig. Ein lockerer Satz reicht.")
            else -> IronCard {
                warmups.forEachIndexed { index, set ->
                    if (index > 0) HorizontalDivider(Modifier.padding(vertical = 10.dp), color = IronColors.Border)
                    WarmupRow(index + 1, set)
                }
                HorizontalDivider(Modifier.padding(vertical = 10.dp), color = IronColors.Border)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Arbeitssatz", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = IronColors.Green)
                    Text("${Format.kg(goal)} kg", style = NumberStyles.Medium, color = IronColors.Green)
                }
            }
        }
        if (onApply != null) {
            PrimaryButton(
                "Aufwärmsätze einfügen",
                { onApply(warmups) },
                Modifier.fillMaxWidth(),
                icon = Icons.Rounded.FitnessCenter,
                enabled = warmups.isNotEmpty(),
            )
        }
    }
}

@Composable
private fun WarmupRow(number: Int, set: WarmupSet) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("W$number", Modifier.width(34.dp), style = NumberStyles.Small, color = IronColors.Blue)
        Column(Modifier.weight(1f)) {
            Text("${Format.kg(set.weightKg)} kg × ${set.reps}", style = NumberStyles.Medium, color = IronColors.TextPrimary)
            val plates = set.plates
            Hint(
                when {
                    plates == null -> "Stack / Hantel auf ${Format.kg(set.weightKg)} kg"
                    plates.perSide.isEmpty() -> "Nur Leergewicht"
                    else -> plates.perSide.joinToString(" + ") { Format.kg(it) } + if (plates.sides == 2) " pro Seite" else ""
                },
                color = IronColors.TextSecondary,
            )
        }
        Text("${set.percent} %", style = NumberStyles.Small, color = IronColors.TextMuted)
    }
}
