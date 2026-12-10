package org.avmedia.gshockGoogleSync.ui.move

import AppSwitch
import AppText
import AppTextLarge
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.ui.common.AppButton
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.AppSubScreen
import org.avmedia.gshockapi.io.LengthUnit

@Composable
fun MoveControlsScreen(
    onBack: () -> Unit,
    viewModel: MoveControlsViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsState()
    var selectedMotor by remember { mutableIntStateOf(0) }

    AppSubScreen(title = "Move watch controls", onBack = onBack) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            AppTextLarge(text = ui.watchName.ifBlank { "G-SHOCK Move" })
                            AppText(
                                text = ui.statusMessage.ifBlank { "Zero-cloud local BLE controls (0x11, 0x1A, 0x41, 0x43, 0x48, 0x4C, 0x51)" },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AppButton(
                            text = if (ui.working) "Busy..." else "Read Watch",
                            onClick = viewModel::refreshAll,
                            enabled = !ui.working,
                        )
                    }
                }
            }

            // 1. BLE Link & Reconnect Controls (0x11)
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextLarge(text = "BLE Link & Auto-Reconnect (0x11)")
                    val conn = ui.bleConnection
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            AppText("Scheduled auto-reconnect")
                            AppText(
                                text = conn?.let { "%02d:%02d • period ${it.connectingPeriod}".format(it.reconnectHour, it.reconnectMinute) }
                                    ?: "Read watch to inspect schedule",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AppSwitch(
                            checked = conn?.autoReconnectEnabled ?: false,
                            enabled = !ui.working && conn != null,
                            onCheckedChange = viewModel::setBleAutoReconnect,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            AppText("High-performance BLE interval")
                            AppText(
                                text = "Low-latency fast sync mode (300ms slot, latency 1 vs 4)",
                                fontSize = 12.sp,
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

            // 2. BLE Alert Flags (0x11)
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextLarge(text = "BLE Alert Modes (0x11)")
                    val alerts = ui.bleAlerts
                    AlertLevelRow(
                        label = "Call alert (${alerts?.call ?: "-"})",
                        selected = alerts?.call,
                        enabled = !ui.working && alerts != null,
                        onPick = viewModel::setBleCallAlert,
                    )
                    AlertLevelRow(
                        label = "Mail alert (${alerts?.mail ?: "-"})",
                        selected = alerts?.mail,
                        enabled = !ui.working && alerts != null,
                        onPick = viewModel::setBleMailAlert,
                    )
                    AlertLevelRow(
                        label = "SNS / App alert (${alerts?.sns ?: "-"})",
                        selected = alerts?.sns,
                        enabled = !ui.working && alerts != null,
                        onPick = viewModel::setBleSnsAlert,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(0, 1, 2, 3, 5, 8, 12, 15).forEach { v ->
                            FilterChip(
                                selected = alerts?.vibration == v,
                                enabled = !ui.working && alerts != null,
                                onClick = { viewModel.setBleVibration(v) },
                                label = { Text("Vib $v") },
                            )
                        }
                    }
                }
            }

            // 3. Hand Alignment / Calibration (0x1A) & Buzzer (0x4C)
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextLarge(text = "Hand Alignment (0x1A) & Buzzer (0x4C)")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        (0..3).forEach { m ->
                            FilterChip(
                                selected = selectedMotor == m,
                                onClick = { selectedMotor = m },
                                label = { Text("Motor $m") },
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppButton(
                            text = "Reset Motor $selectedMotor",
                            onClick = { viewModel.adjustHandMotor(selectedMotor, commandId = 0, counter = 0) },
                            enabled = !ui.working,
                            modifier = Modifier.weight(1f),
                        )
                        AppButton(
                            text = "Nudge +1",
                            onClick = { viewModel.adjustHandMotor(selectedMotor, commandId = 1, counter = 1) },
                            enabled = !ui.working,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppButton(
                            text = "Start Buzzer",
                            onClick = { viewModel.startSynchronousBuzzer(0) },
                            enabled = !ui.working,
                            modifier = Modifier.weight(1f),
                        )
                        AppButton(
                            text = "Stop Buzzer",
                            onClick = { viewModel.stopSynchronousBuzzer(0) },
                            enabled = !ui.working,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AppButton(
                        text = "Send Test 1.0 km Run Ping (0x48)",
                        onClick = { viewModel.pushRunLocationPing(10) },
                        enabled = !ui.working,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 4. Health Sensor, Step Reminder, Units & Auto-Light
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextLarge(text = "Sensors, Units & Light")
                    val hrModes = listOf(0 to "HR Off", 1 to "Activities", 2 to "Always")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        hrModes.forEach { (code, label) ->
                            FilterChip(
                                selected = ui.hrMode == code,
                                enabled = !ui.working && ui.hrMode != null,
                                onClick = { viewModel.setHrMode(code) },
                                label = { Text(label) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText("Step reminder")
                        AppSwitch(
                            checked = ui.stepReminder ?: false,
                            enabled = !ui.working && ui.stepReminder != null,
                            onCheckedChange = viewModel::setStepReminder,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText("Auto-light")
                        AppSwitch(
                            checked = ui.autoLight ?: false,
                            enabled = !ui.working && ui.autoLight != null,
                            onCheckedChange = viewModel::setAutoLight,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = ui.lengthUnit == LengthUnit.KM,
                            enabled = !ui.working && ui.lengthUnit != null,
                            onClick = { viewModel.setLengthUnit(LengthUnit.KM) },
                            label = { Text("Metric (km)") },
                        )
                        FilterChip(
                            selected = ui.lengthUnit == LengthUnit.MILES,
                            enabled = !ui.working && ui.lengthUnit != null,
                            onClick = { viewModel.setLengthUnit(LengthUnit.MILES) },
                            label = { Text("Imperial (miles)") },
                        )
                    }
                }
            }

            // 5. Local Register Inspector (Move / G-SQUAD Opcodes)
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppTextLarge(text = "Register Inspector (Local Hex)")
                        AppButton(
                            text = "Scan Registers",
                            onClick = viewModel::inspectMoveRegisters,
                            enabled = !ui.working,
                        )
                    }
                    if (ui.inspectedRegisters.isEmpty()) {
                        AppText(
                            text = "Tap Scan Registers while connected to inspect 0x11..0x84 registers directly from the watch.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        ui.inspectedRegisters.forEach { (code, hex) ->
                            AppText(
                                text = "0x%02X: %s".format(code, hex),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertLevelRow(
    label: String,
    selected: Int?,
    enabled: Boolean,
    onPick: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AppText(label, fontSize = 13.sp)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(0 to "Off", 1 to "Tone", 2 to "Vib", 3 to "Both").forEach { (lvl, name) ->
                FilterChip(
                    selected = selected == lvl,
                    enabled = enabled,
                    onClick = { onPick(lvl) },
                    label = { Text(name) },
                )
            }
        }
    }
}
