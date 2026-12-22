package com.irongrid.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.domain.Format
import com.irongrid.app.ui.theme.FieldShape
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles

private val validNumber = Regex("""\d{0,4}([.,]\d{0,2})?""")
private val validInteger = Regex("""\d{0,3}""")

/**
 * Numeric input that accepts comma and point.
 *
 * While focused the text belongs to the user; [value] only overwrites it afterwards. This way a
 * delayed database round trip can never replace what is being typed.
 */
@Composable
fun NumberField(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    suffix: String? = null,
    integer: Boolean = false,
    height: Dp = 44.dp,
    textStyle: TextStyle = NumberStyles.Medium,
    imeAction: ImeAction = ImeAction.Done,
) {
    fun format(number: Double?) = number?.let(Format::kg).orEmpty()

    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val focusManager = LocalFocusManager.current
    var field by remember { mutableStateOf(TextFieldValue(format(value))) }

    LaunchedEffect(value, focused) {
        if (!focused && Format.parse(field.text) != value) field = TextFieldValue(format(value))
    }
    LaunchedEffect(focused) {
        if (focused) {
            // The tap places the cursor in the same frame, select everything afterwards.
            withFrameNanos { }
            field = field.copy(selection = TextRange(0, field.text.length))
        }
    }

    BasicTextField(
        value = field,
        onValueChange = { new ->
            if ((if (integer) validInteger else validNumber).matches(new.text)) {
                val changed = new.text != field.text
                field = new
                if (changed) onValueChange(Format.parse(new.text))
            }
        },
        modifier = modifier.semantics { contentDescription = label },
        singleLine = true,
        textStyle = textStyle.copy(color = IronColors.TextPrimary, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(IronColors.Green),
        interactionSource = interaction,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        decorationBox = { inner ->
            Row(
                Modifier
                    .height(height)
                    .clip(FieldShape)
                    .background(IronColors.Elevated)
                    .border(1.dp, if (focused) IronColors.Green else Color.Transparent, FieldShape)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (field.text.isEmpty()) {
                        Text(placeholder, style = textStyle, color = IronColors.TextMuted, maxLines = 1)
                    }
                    inner()
                }
                if (suffix != null) {
                    Text(suffix, style = MaterialTheme.typography.labelSmall, color = IronColors.TextMuted)
                }
            }
        },
    )
}

@Composable
fun LabeledNumberField(
    label: String,
    value: Double?,
    onValueChange: (Double?) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String? = "kg",
    placeholder: String = "0",
    integer: Boolean = false,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        NumberField(
            value,
            onValueChange,
            label,
            Modifier.fillMaxWidth(),
            placeholder = placeholder,
            suffix = suffix,
            integer = integer,
            height = 48.dp,
        )
    }
}

@Composable
fun LabeledTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        PlainTextField(value, onValueChange, label, Modifier.fillMaxWidth(), placeholder, singleLine)
    }
}

@Composable
fun PlainTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailing: @Composable () -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.semantics { contentDescription = label },
        singleLine = singleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = IronColors.TextPrimary),
        cursorBrush = SolidColor(IronColors.Green),
        interactionSource = interaction,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = if (singleLine) ImeAction.Done else ImeAction.Default,
        ),
        decorationBox = { inner ->
            Row(
                Modifier
                    .heightIn(min = if (singleLine) 48.dp else 88.dp)
                    .clip(FieldShape)
                    .background(IronColors.Elevated)
                    .border(1.dp, if (focused) IronColors.Green else Color.Transparent, FieldShape)
                    // A single line is centered in the minimum height, which also leaves room for a trailing icon button.
                    .padding(horizontal = 12.dp, vertical = if (singleLine) 0.dp else 10.dp),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (leadingIcon != null) {
                    Icon(leadingIcon, contentDescription = null, Modifier.size(20.dp), tint = IronColors.TextMuted)
                }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = IronColors.TextMuted, maxLines = if (singleLine) 1 else 3)
                    }
                    inner()
                }
                trailing()
            }
        },
    )
}

@Composable
fun StepButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    FilledIconButton(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = FieldShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = IronColors.Elevated,
            contentColor = IronColors.TextPrimary,
        ),
    ) { Icon(icon, contentDescription = description, Modifier.size(20.dp)) }
}

/** Value between two buttons, for settings and targets that change in small steps. */
@Composable
fun ValueStepper(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = IronColors.TextPrimary)
        StepButton(Icons.Rounded.Remove, "$label verringern", onMinus)
        Text(
            value,
            Modifier.width(76.dp),
            style = NumberStyles.Medium,
            textAlign = TextAlign.Center,
            color = IronColors.TextPrimary,
            maxLines = 1,
        )
        StepButton(Icons.Rounded.Add, "$label erhöhen", onPlus)
    }
}

/** 1-tap selection of 0, 1, 2 or 3+ reps in reserve. */
@Composable
fun IntensityPills(
    rir: Int?,
    asRpe: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    options: IntRange = 0..3,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { option ->
            val selected = rir == option || (option == 3 && options.last == 3 && rir != null && rir > 3)
            CompactPill(
                text = Format.intensity(option, asRpe),
                selected = selected,
                accent = intensityColor(option),
                onClick = { onSelect(option) },
            )
        }
    }
}

fun intensityColor(rir: Int): Color = when (rir) {
    0 -> IronColors.Red
    1 -> IronColors.Amber
    2 -> IronColors.Green
    else -> IronColors.Blue
}

@Composable
fun CompactPill(text: String, selected: Boolean, accent: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Pill(text, selected, onClick, modifier, accent, minHeight = 34, textStyle = MaterialTheme.typography.labelSmall)
}

/** Toggle chips for the plates that exist in the gym. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlateChips(all: List<Double>, available: List<Double>, onChange: (List<Double>) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        all.forEach { plate ->
            val on = plate in available
            Pill(
                Format.kg(plate),
                selected = on,
                onClick = { onChange(if (on) available - plate else (available + plate).sortedDescending()) },
                accent = plateColor(plate),
            )
        }
    }
}

/** Every tap moves a muscle on: not trained, primary, secondary. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuscleSelector(
    primary: List<MuscleGroup>,
    secondary: List<MuscleGroup>,
    onChange: (primary: List<MuscleGroup>, secondary: List<MuscleGroup>) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Hint("Tippen wechselt: primär (grün) → sekundär (blau) → aus")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MuscleGroup.entries.forEach { muscle ->
                val isPrimary = muscle in primary
                val isSecondary = muscle in secondary
                Pill(
                    text = when {
                        isPrimary -> "${muscle.label} · primär"
                        isSecondary -> "${muscle.label} · sekundär"
                        else -> muscle.label
                    },
                    selected = isPrimary || isSecondary,
                    accent = if (isSecondary) IronColors.Blue else IronColors.Green,
                    onClick = {
                        when {
                            isPrimary -> onChange(primary - muscle, secondary + muscle)
                            isSecondary -> onChange(primary, secondary - muscle)
                            else -> onChange(primary + muscle, secondary)
                        }
                    },
                )
            }
        }
    }
}
