package org.avmedia.gshockGoogleSync.ui.health.history

import AppText
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import org.avmedia.gshockGoogleSync.history.RideDetector
import org.avmedia.gshockGoogleSync.history.StepFixRow
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.TextButton

/** The switch for ride detection, and the recent days where a ride added steps. */
@Composable
internal fun RideCard(ui: HistoryUi, events: HistoryEvents) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        events.onRideDetection(granted)
    }
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    AppText("Find rides", fontSize = 16.sp)
                    AppText(
                        "A bumpy ride can count as steps on the watch. The phone notes when you are in a vehicle, " +
                            "so you can remove those steps here. The watch keeps its own count.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(ui.rideDetectionOn, onCheckedChange = { on ->
                    if (on && !RideDetector.hasPermission(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        askPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    } else {
                        events.onRideDetection(on)
                    }
                })
            }
            if (ui.rideDays.isNotEmpty()) {
                AppText("Rides found. Tap a day to check its steps:", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ui.rideDays.forEach { d ->
                        AssistChip(onClick = { events.onSelect(d) }, label = { Text(d.format(DateTimeFormatter.ofPattern("EEE d MMM", locale))) })
                    }
                }
            }
        }
    }
}

/** In a day's detail: the hours with a ride or removed steps, each can be fixed or restored. */
@Composable
internal fun StepFixList(date: LocalDate, ui: HistoryUi, events: HistoryEvents) {
    var showAll by remember(date) { mutableStateOf(false) }
    var editing by remember(date) { mutableStateOf<HourFix?>(null) }
    val marked = ui.selectedHourFixes.filter { it.suggested > 0 || it.removed > 0 || it.rideMin > 0 }
    val shown = if (showAll) ui.selectedHourFixes else marked

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AppText("Remove false steps", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        shown.forEach { h -> HourFixRow(h) { editing = h } }
        if (ui.selectedDayRemoved > 0) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AppText("Whole day: ${ui.selectedDayRemoved} steps removed", fontSize = 14.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { events.onRemoveSteps(date, StepFixRow.DAY, 0) }) { Text("Restore") }
            }
        }
        Row {
            if (ui.selectedHourFixes.size > marked.size) {
                TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Show fewer hours" else "Show all hours") }
            }
            if (ui.selectedHourFixes.isEmpty()) {
                // No hours were read for this day: only the day total can be lowered.
                TextButton(onClick = { editing = HourFix(StepFixRow.DAY, "Whole day", ui.days.firstOrNull { it.date == date.toString() }?.steps?.plus(ui.selectedDayRemoved) ?: 0, ui.selectedDayRemoved, 0, 0) }) {
                    Text("Remove steps from this day")
                }
            }
        }
    }

    editing?.let { h ->
        RemoveStepsDialog(h, onDismiss = { editing = null }) { steps ->
            events.onRemoveSteps(date, h.hour, steps)
            editing = null
        }
    }
}

@Composable
private fun HourFixRow(h: HourFix, onClick: () -> Unit) {
    val note = when {
        h.removed > 0 -> "${h.removed} removed"
        h.suggested > 0 -> "Ride ${h.rideMin} min: remove ${h.suggested}?"
        h.rideMin > 0 -> "Ride ${h.rideMin} min, steps look real"
        else -> ""
    }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        AppText(h.label, fontSize = 14.sp, modifier = Modifier.weight(0.25f))
        AppText("${h.watchSteps - h.removed} steps", fontSize = 14.sp, modifier = Modifier.weight(0.35f))
        AppText(
            note, fontSize = 12.sp, modifier = Modifier.weight(0.4f),
            color = if (h.suggested > 0 && h.removed == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Asks how many steps to take out of one hour (or the day); starts at the ride's suggestion. */
@Composable
private fun RemoveStepsDialog(h: HourFix, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    val start = when {
        h.removed > 0 -> h.removed
        h.suggested > 0 -> h.suggested
        else -> h.watchSteps
    }
    var text by remember(h) { mutableStateOf(start.toString()) }
    val value = text.toIntOrNull()?.coerceIn(0, h.watchSteps)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (h.hour == StepFixRow.DAY) "Remove steps from this day" else "Remove steps, ${h.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("The watch counted ${h.watchSteps} steps.")
                if (h.rideMin > 0) Text("You were in a vehicle for ${h.rideMin} min of this hour. The suggestion keeps up to 110 steps for each minute outside it.")
                OutlinedTextField(
                    value = text,
                    onValueChange = { new -> text = new.filter { it.isDigit() }.take(6) },
                    label = { Text("Steps to remove") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                value?.let { Text("Left: ${h.watchSteps - it} steps", style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(value ?: 0) }, enabled = value != null) { Text("Remove") } },
        dismissButton = {
            Row {
                if (h.removed > 0) TextButton(onClick = { onSave(0) }) { Text("Restore") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
