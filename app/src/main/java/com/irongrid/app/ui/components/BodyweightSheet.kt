package com.irongrid.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.irongrid.app.domain.Format
import com.irongrid.app.ui.theme.IronColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Quick entry of the bodyweight, used from the dashboard and the settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyweightSheet(current: Double?, onSave: (LocalDate, Double) -> Unit, onDismiss: () -> Unit) {
    var weight by remember { mutableStateOf(current) }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var pickDate by remember { mutableStateOf(false) }
    val valid = weight?.let { it in 25.0..350.0 } == true

    IronSheet("Körpergewicht loggen", onDismiss, subtitle = "Ein Eintrag pro Tag, am besten morgens nüchtern.") {
        LabeledNumberField("Gewicht", weight, { weight = it }, Modifier.fillMaxWidth(), placeholder = "z. B. 82,5")
        SecondaryButton(
            if (date == LocalDate.now()) "Heute, ${Format.numericDate(date)}" else Format.numericDate(date),
            onClick = { pickDate = true },
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.CalendarMonth,
        )
        PrimaryButton(
            "Speichern",
            onClick = {
                weight?.let { onSave(date, it) }
                onDismiss()
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = valid,
        )
    }

    if (pickDate) {
        // The picker works with UTC midnights.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    utcTimeMillis <= LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            colors = DatePickerDefaults.colors(containerColor = IronColors.Card),
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Abbrechen", color = IronColors.TextSecondary) } },
        ) { DatePicker(state, colors = DatePickerDefaults.colors(containerColor = IronColors.Card)) }
    }
}
