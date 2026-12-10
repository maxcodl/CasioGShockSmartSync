package org.avmedia.gshockGoogleSync.ui.move

import AppSwitch
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
    var selectedMotor by remember { mutableIntStateOf(0) }

    AppSubScreen(title = "Move watch controls", onBack = onBack) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "header_card") {
                AppCard(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(ui.watchName.ifBlank { "G-SHOCK Move" }, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = ui.statusMessage.ifBlank { "Local Bluetooth controls for your watch" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TonalAppButton(
                            text = if (ui.working) "Reading watch..." else "Read Watch",
                            onClick = viewModel::refreshAll,
                            enabled = !ui.working,
                        )
                    }
                }
            }

            item(key = "ble_link") {
                SectionHeader(Sym.Sync, "Bluetooth link & auto-reconnect")
                SettingsGroup {
                    val conn = ui.bleConnection
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Scheduled auto-reconnect", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = conn?.let { "%02d:%02d • period ${it.connectingPeriod}".format(it.reconnectHour, it.reconnectMinute) }
                                    ?: "Read watch to inspect schedule",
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
                    GroupDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("High-performance BLE interval", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "Low-latency fast sync mode (300ms slot, latency 1 vs 4)",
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

            item(key = "ble_alerts") {
                SectionHeader(Sym.NotificationsActive, "Alert modes")
                SettingsGroup {
                    val alerts = ui.bleAlerts
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AlertLevelRow(alerts?.call?.let { "Call alert ($it)" } ?: "Call alert",alerts?.call, !ui.working && alerts != null, viewModel::setBleCallAlert)
                        AlertLevelRow(alerts?.mail?.let { "Mail alert ($it)" } ?: "Mail alert",alerts?.mail, !ui.working && alerts != null, viewModel::setBleMailAlert)
                        AlertLevelRow(alerts?.sns?.let { "SNS / App alert ($it)" } ?: "SNS / App alert",alerts?.sns, !ui.working && alerts != null, viewModel::setBleSnsAlert)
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
            }

            item(key = "hands_buzzer") {
                SectionHeader(Sym.Tune, "Hand alignment & buzzer")
                SettingsGroup {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            TonalAppButton(
                                text = "Reset Motor $selectedMotor",
                                onClick = { viewModel.adjustHandMotor(selectedMotor, commandId = 0, counter = 0) },
                                enabled = !ui.working,
                                modifier = Modifier.weight(1f),
                            )
                            TonalAppButton(
                                text = "Nudge +1",
                                onClick = { viewModel.adjustHandMotor(selectedMotor, commandId = 1, counter = 1) },
                                enabled = !ui.working,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TonalAppButton(
                                text = "Start Buzzer",
                                onClick = { viewModel.startSynchronousBuzzer(0) },
                                enabled = !ui.working,
                                modifier = Modifier.weight(1f),
                            )
                            TonalAppButton(
                                text = "Stop Buzzer",
                                onClick = { viewModel.stopSynchronousBuzzer(0) },
                                enabled = !ui.working,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        TonalAppButton(
                            text = "Send test 1.0 km run ping",
                            onClick = { viewModel.pushRunLocationPing(10) },
                            enabled = !ui.working,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item(key = "sensors_units") {
                SectionHeader(Sym.LightMode, "Sensors, Units & Light")
                SettingsGroup {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Text("Step reminder", style = MaterialTheme.typography.bodyLarge)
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
                            Text("Auto-light", style = MaterialTheme.typography.bodyLarge)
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
            }

            item(key = "register_inspector") {
                SectionHeader(Sym.Info, "Register Inspector (Local Hex)")
                SettingsGroup {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TonalAppButton(
                            text = "Scan registers",
                            onClick = viewModel::inspectMoveRegisters,
                            enabled = !ui.working,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (ui.inspectedRegisters.isEmpty()) {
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
        Text(label, style = MaterialTheme.typography.bodyMedium)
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
