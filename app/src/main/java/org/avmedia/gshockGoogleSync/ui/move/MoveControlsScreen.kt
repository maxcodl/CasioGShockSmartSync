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

            item(key = "register_inspector") {
                SectionHeader(Sym.Info, "Advanced", subtitle = "Raw watch registers")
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
            item(key = "bottom") { org.avmedia.gshockGoogleSync.ui.common.BottomInsetSpacer() }
        }
    }
}

/** Show a control unless the watch rejected it, or the first read finished without a value for it. */
private fun show(ui: MoveControlsUi, key: String, value: Any?): Boolean =
    key !in ui.hidden && (!ui.loaded || value != null)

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

