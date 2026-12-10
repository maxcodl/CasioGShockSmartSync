package org.avmedia.gshockGoogleSync.ui.settings

import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import org.avmedia.gshockGoogleSync.ui.common.ChoiceRow
import org.avmedia.gshockGoogleSync.ui.common.RowDivider
import org.avmedia.gshockGoogleSync.ui.common.SettingRow
import org.avmedia.gshockGoogleSync.ui.common.SwitchRow
import org.avmedia.gshockGoogleSync.ui.common.ValueRow
import AppSwitch
import AppText
import AppTextLarge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.WatchFeature

@Composable
fun OperationalTone(
    onUpdate: (SettingsViewModel.OperationSound) -> Unit,
    settingsState: SettingsState? = null,
) {
    val state = settingsState ?: hiltViewModel<SettingsViewModel>().state.collectAsState().value
    val operationToneSetting =
        state.settingsMap[SettingsViewModel.OperationSound::class.java] as SettingsViewModel.OperationSound

    var sound by remember { mutableStateOf(operationToneSetting.sound) }
    var vibrate by remember { mutableStateOf(operationToneSetting.vibrate) }

    LaunchedEffect(state.revision) {
        sound = operationToneSetting.sound
        vibrate = operationToneSetting.vibrate
    }

    Column {
        WatchFeature(id = "operation_tone.sound") {
            SwitchRow(
                title = stringResource(id = R.string.operational_sound),
                icon = Sym.VolumeUp,
                checked = sound,
                onChange = { newValue ->
                    sound = newValue
                    onUpdate(operationToneSetting.copy(sound = newValue))
                }
            )
        }
        WatchFeature(id = "operation_tone.vibrate") {
            RowDivider()
            SwitchRow(
                title = "Vibrate",
                icon = Sym.Vibration,
                checked = vibrate,
                onChange = { newValue ->
                    vibrate = newValue
                    onUpdate(operationToneSetting.copy(vibrate = newValue))
                }
            )
        }
    }
}
