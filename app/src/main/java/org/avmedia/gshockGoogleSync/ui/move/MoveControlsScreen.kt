package org.avmedia.gshockGoogleSync.ui.move

import AppSwitch
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import org.avmedia.gshockGoogleSync.ui.common.ValueRow
import org.avmedia.gshockapi.io.MoveSettingCodecs
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.AppSubScreen
import org.avmedia.gshockGoogleSync.ui.common.ChoiceRow
import org.avmedia.gshockGoogleSync.ui.common.GroupDivider
import org.avmedia.gshockGoogleSync.ui.common.SectionHeader
import org.avmedia.gshockGoogleSync.ui.common.SettingsGroup
import org.avmedia.gshockGoogleSync.ui.common.Sym
import org.avmedia.gshockGoogleSync.ui.common.TonalAppButton
import org.avmedia.gshockapi.io.LengthUnit

@Composable
fun MoveControlsScreen(
    onBack: () -> Unit,
    viewModel: MoveControlsViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsState()
    var renaming by remember { mutableStateOf<Int?>(null) }
    var pickingSlot by remember { mutableStateOf<Int?>(null) }

    renaming?.let { index ->
        TimerNameDialog(
            initial = ui.timerNames[index].orEmpty(),
            onDismiss = { renaming = null },
            onSave = { viewModel.setTimerName(index, it); renaming = null },
        )
    }
    pickingSlot?.let { slot ->
        RunFieldDialog(
            place = slot + 1,
            current = ui.runFace?.getOrNull(slot),
            onDismiss = { pickingSlot = null },
            onPick = { viewModel.setRunFaceSlot(slot, it); pickingSlot = null },
        )
    }

    AppSubScreen(title = "More watch controls", onBack = onBack) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            // Same layout as Settings: grouped cards under section headers.
            item(key = "header_card") {
                SettingsGroup {
                    org.avmedia.gshockGoogleSync.ui.common.GroupedLinkRow(
                        icon = Sym.Watch,
                        title = ui.watchName.ifBlank { "G-SHOCK Move" },
                        subtitle = ui.statusMessage.ifBlank { if (ui.working) "Reading the watch..." else "Tap Read to load its settings" },
                        trailing = if (ui.working) "..." else "Read",
                        onClick = { if (!ui.working) viewModel.refreshAll() },
                    )
                }
            }

            item(key = "find_watch") {
                SectionHeader(Sym.NotificationsActive, "Find watch")
                SettingsGroup {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TonalAppButton(
                            text = if (ui.ringing) "Stop ringing" else "Ring watch",
                            onClick = { if (ui.ringing) viewModel.stopRing() else viewModel.ringWatch() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Makes the watch beep for a few seconds.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (show(ui, MoveControlsViewModel.KEY_ANIMATION, ui.alertAnimation)) item(key = "alerts") {
                SectionHeader(Sym.Notifications, "Alerts")
                SettingsGroup {
                    SwitchLine("Alert animation", ui.alertAnimation, !ui.working, viewModel::setAlertAnimation)
                }
            }

            if (MoveControlsViewModel.KEY_TIMERS !in ui.hidden && ui.timerNames.isNotEmpty()) item(key = "timers") {
                SectionHeader(Sym.Timer, "Workout timers", subtitle = "Names shown on the watch")
                SettingsGroup {
                    ui.timerNames.entries.forEachIndexed { n, (index, name) ->
                        if (n > 0) GroupDivider()
                        ValueRow(title = "Timer $index", value = name.ifBlank { "-" }, onClick = { renaming = index })
                    }
                }
            }

            val interval = ui.intervalTimer
            if (interval != null && MoveControlsViewModel.KEY_INTERVAL !in ui.hidden) item(key = "interval") {
                IntervalTimerSection(interval, ui.timerNames, ui.working, viewModel::setIntervalTimer)
            }

            val goals = ui.goals
            if (goals != null && MoveControlsViewModel.KEY_GOALS !in ui.hidden) item(key = "goals") {
                GoalsSection(goals, ui.working, viewModel::setGoals)
            }

            val face = ui.runFace
            if (face != null && MoveControlsViewModel.KEY_RUN_FACE !in ui.hidden) item(key = "run_face") {
                SectionHeader(Sym.Tune, "Run screen", subtitle = "Data field in each of the 9 places")
                SettingsGroup {
                    face.forEachIndexed { slot, value ->
                        if (slot > 0) GroupDivider()
                        ValueRow(title = "Place ${slot + 1}", value = MoveSettingCodecs.runFaceFieldName(value), onClick = { if (!ui.working) pickingSlot = slot })
                    }
                    Text(
                        text = "Places 1-3 are the first run page, 4-6 the second, 7-9 the third. Names with a ? are not confirmed yet: after picking one, check the watch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            val showReconnect = show(ui, MoveControlsViewModel.KEY_RECONNECT, ui.bleConnection)
            val showFast = show(ui, MoveControlsViewModel.KEY_FAST_SYNC, ui.bleConnection)
            if (showReconnect || showFast) item(key = "ble_link") {
                SectionHeader(Sym.Sync, "Bluetooth link")
                SettingsGroup {
                    val conn = ui.bleConnection
                    if (showReconnect) Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Auto-reconnect", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = conn?.let { "%02d:%02d • period ${it.connectingPeriod}".format(it.reconnectHour, it.reconnectMinute) }
                                    ?: "Read the watch first",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AppSwitch(
                            checked = conn?.autoReconnectEnabled ?: false,
                            enabled = !ui.working && conn != null,
                            onCheckedChange = viewModel::setBleAutoReconnect,
                        )
                    }
                    if (showReconnect && showFast) GroupDivider()
                    if (showFast) Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Fast sync", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Quicker link, uses more battery",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AppSwitch(
                            checked = conn?.highPerformanceMode ?: false,
                            enabled = !ui.working && conn != null,
                            onCheckedChange = viewModel::setBleHighPerformance,
                        )
                    }
                }
            }

            // GBD-200 only (the owner's one watch): alert modes are ignored by it (read back unchanged), the buzzer and
            // run ping answer "FF 81" (not supported), and it has no hands. Those sections are left out.
            // GBD-200 only (the owner's one watch): it ignores the Move alert modes (read back unchanged), answers
            // "FF 81" (not supported) to the buzzer and run ping, and has no hands, so those sections are gone.
            // A control the watch does not keep after a write is also removed (ui.hidden).
            item(key = "sensors_units") {
                SectionHeader(Sym.LightMode, "Light")
                SettingsGroup {
                    // No heart-rate row: the GBD-200 has no sensor (0x41 only stores the byte).
                    if (show(ui, MoveControlsViewModel.KEY_STEP_REMINDER, ui.stepReminder)) {
                        SwitchLine("Step reminder", ui.stepReminder, !ui.working, viewModel::setStepReminder)
                        GroupDivider()
                    }
                    if (show(ui, MoveControlsViewModel.KEY_AUTO_LIGHT, ui.autoLight)) {
                        SwitchLine("Auto-light", ui.autoLight, !ui.working, viewModel::setAutoLight)
                        GroupDivider()
                    }
                    val units = listOf(LengthUnit.KM, LengthUnit.MILES)
                    if (show(ui, MoveControlsViewModel.KEY_UNIT, ui.lengthUnit)) ChoiceRow(
                        "Distance", listOf("km", "miles"), units.indexOf(ui.lengthUnit),
                        enabled = !ui.working && ui.lengthUnit != null,
                    ) { viewModel.setLengthUnit(units[it]) }
                }
            }

            ui.version?.let { v ->
                item(key = "watch_info") {
                    SectionHeader(Sym.Info, "Watch info", subtitle = "Firmware numbers")
                    SettingsGroup {
                        v.labelled().forEachIndexed { n, (label, watchName, hex) ->
                            if (n > 0) GroupDivider()
                            InfoLine(label, "$watchName $hex")
                        }
                    }
                }
            }

            item(key = "register_inspector") {
                SectionHeader(Sym.Info, "Advanced", subtitle = "Raw watch registers")
                SettingsGroup {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TonalAppButton(
                            text = if (ui.working && ui.statusMessage.startsWith("Reading Move")) "Scanning registers…" else "Scan registers",
                            onClick = viewModel::inspectMoveRegisters,
                            enabled = !ui.working,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (ui.working && ui.statusMessage.startsWith("Reading Move")) {
                            Text(
                                text = "Reading registers; this can take about a minute.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else if (ui.inspectedRegisters.isEmpty()) {
                            Text(
                                text = "Tap Scan registers while connected to inspect 0x11..0x84 registers directly from the watch.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            ui.inspectedRegisters.forEach { (code, hex) ->
                                Text(
                                    text = "0x%02X: %s".format(code, hex),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                    }
                }
            }
            item(key = "bottom") { org.avmedia.gshockGoogleSync.ui.common.BottomInsetSpacer() }
        }
    }
}

/** Show a control unless the watch rejected it, or the first read finished without a value for it. */
private fun show(ui: MoveControlsUi, key: String, value: Any?): Boolean =
    key !in ui.hidden && (!ui.loaded || value != null)

@Composable
private fun InfoLine(title: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun TimerNameDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val clean = MoveSettingCodecs.cleanTimerName(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Timer name") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = MoveSettingCodecs.cleanTimerName(it) },
                singleLine = true,
                supportingText = { Text("${clean.length} / ${MoveSettingCodecs.TIMER_NAME_MAX_LEN}. Letters, numbers and / + - _ ! ? &. A space becomes _.") },
            )
        },
        confirmButton = { TextButton(onClick = { onSave(clean) }, enabled = clean.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RunFieldDialog(place: Int, current: Int?, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Place $place") },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MoveSettingCodecs.RUN_FACE_VALUES.forEach { v ->
                    FilterChip(selected = v == current, onClick = { onPick(v) }, label = { Text(MoveSettingCodecs.runFaceFieldName(v)) })
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun SwitchLine(title: String, checked: Boolean?, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        AppSwitch(checked = checked ?: false, enabled = enabled && checked != null, onCheckedChange = onChange)
    }
}

