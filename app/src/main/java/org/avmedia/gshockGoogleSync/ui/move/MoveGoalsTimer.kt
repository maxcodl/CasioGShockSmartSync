package org.avmedia.gshockGoogleSync.ui.move

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.Locale
import org.avmedia.gshockGoogleSync.ui.common.GroupDivider
import org.avmedia.gshockGoogleSync.ui.common.SectionHeader
import org.avmedia.gshockGoogleSync.ui.common.SettingsGroup
import org.avmedia.gshockGoogleSync.ui.common.Sym
import org.avmedia.gshockGoogleSync.ui.common.ValueRow
import org.avmedia.gshockapi.io.MoveSettingCodecs

private fun km(m: Int) = String.format(Locale.US, "%.1f km", m / 1000f)

/** Goals besides the daily steps (GBD-200): daily calories and distance, monthly distance and time. */
@Composable
internal fun GoalsSection(goals: MoveSettingCodecs.Goals, working: Boolean, onSave: (MoveSettingCodecs.Goals) -> Unit) {
    var editing by remember { mutableStateOf<String?>(null) }
    SectionHeader(Sym.Tune, "Goals", subtitle = "Shown on the watch. The daily step goal is on the Profile screen.")
    SettingsGroup {
        ValueRow(title = "Daily calories", value = "${goals.dailyKcal} kcal", onClick = { if (!working) editing = "kcal" })
        GroupDivider()
        ValueRow(title = "Daily distance", value = km(goals.dailyDistanceM), onClick = { if (!working) editing = "day" })
        GroupDivider()
        ValueRow(title = "Monthly distance", value = km(goals.monthlyDistanceM), onClick = { if (!working) editing = "month" })
        GroupDivider()
        ValueRow(title = "Monthly time", value = "${goals.monthlyMinutes / 60} h ${goals.monthlyMinutes % 60} min", onClick = { if (!working) editing = "time" })
        Text(
            "The watch does not report daily calories and daily distance back, so they show what was last sent.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp),
        )
    }
    when (editing) {
        "kcal" -> NumberDialog("Daily calories", goals.dailyKcal, "kcal", 1..60000, { editing = null }) { onSave(goals.copy(dailyKcal = it)); editing = null }
        // Daily distance is kept in steps of 5 m, monthly distance in steps of 100 m: entered in tenths of a km.
        "day" -> NumberDialog("Daily distance, tenths of a km", goals.dailyDistanceM / 100, "x 0.1 km", 0..3000, { editing = null }) {
            onSave(goals.copy(dailyDistanceM = it * 100)); editing = null
        }
        "month" -> NumberDialog("Monthly distance, km", goals.monthlyDistanceM / 1000, "km", 0..6000, { editing = null }) {
            onSave(goals.copy(monthlyDistanceM = it * 1000)); editing = null
        }
        "time" -> NumberDialog("Monthly time, hours", goals.monthlyMinutes / 60, "h", 0..999, { editing = null }) {
            onSave(goals.copy(monthlyMinutes = it * 60)); editing = null
        }
    }
}

/** The interval timer: how often it repeats and the length of each of the 5 steps (named by the timer names above). */
@Composable
internal fun IntervalTimerSection(
    timer: MoveSettingCodecs.IntervalTimer,
    names: Map<Int, String>,
    working: Boolean,
    onSave: (MoveSettingCodecs.IntervalTimer) -> Unit,
) {
    var editingRepeat by remember { mutableStateOf(false) }
    var editingStep by remember { mutableStateOf<Int?>(null) }
    SectionHeader(Sym.Timer, "Interval timer", subtitle = "Step lengths and repeats")
    SettingsGroup {
        ValueRow(title = "Repeat", value = "${timer.repeat} times", onClick = { if (!working) editingRepeat = true })
        timer.stepSeconds.forEachIndexed { i, s ->
            GroupDivider()
            val name = names[i + 1]?.ifBlank { null } ?: "Step ${i + 1}"
            ValueRow(title = name, value = if (s == 0) "Skipped" else "%d:%02d".format(s / 60, s % 60), onClick = { if (!working) editingStep = i })
        }
    }
    if (editingRepeat) {
        NumberDialog("Repeat", timer.repeat, "times", MoveSettingCodecs.INTERVAL_REPEAT, { editingRepeat = false }) {
            onSave(timer.copy(repeat = it)); editingRepeat = false
        }
    }
    editingStep?.let { i ->
        DurationDialog(names[i + 1]?.ifBlank { null } ?: "Step ${i + 1}", timer.stepSeconds[i], { editingStep = null }) { sec ->
            onSave(timer.copy(stepSeconds = timer.stepSeconds.toMutableList().also { it[i] = sec })); editingStep = null
        }
    }
}

@Composable
private fun NumberDialog(title: String, initial: Int, unit: String, range: IntRange, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var text by remember { mutableStateOf(initial.toString()) }
    val value = text.toIntOrNull()?.takeIf { it in range }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { new -> text = new.filter { it.isDigit() }.take(5) }, singleLine = true,
                suffix = { Text(unit) },
                supportingText = { Text("${range.first} to ${range.last}") },
                isError = value == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = { TextButton(onClick = { value?.let(onSave) }, enabled = value != null) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Minutes and seconds, up to 60:00; 0:00 skips the step. */
@Composable
private fun DurationDialog(title: String, initialSec: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var min by remember { mutableStateOf((initialSec / 60).toString()) }
    var sec by remember { mutableStateOf((initialSec % 60).toString()) }
    val m = min.toIntOrNull()
    val s = sec.toIntOrNull()
    val total = if (m != null && s != null && s in 0..59) m * 60 + s else null
    val ok = total != null && total in 0..MoveSettingCodecs.INTERVAL_STEP_MAX_SEC
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = min, onValueChange = { n -> min = n.filter { it.isDigit() }.take(2) }, singleLine = true,
                        label = { Text("Minutes") }, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    OutlinedTextField(
                        value = sec, onValueChange = { n -> sec = n.filter { it.isDigit() }.take(2) }, singleLine = true,
                        label = { Text("Seconds") }, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                Text("Up to 60:00. 0:00 skips this step.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { total?.let(onSave) }, enabled = ok) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
