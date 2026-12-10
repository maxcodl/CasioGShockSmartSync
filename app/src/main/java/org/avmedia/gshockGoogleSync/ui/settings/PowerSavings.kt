package org.avmedia.gshockGoogleSync.ui.settings

import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.R

@Composable
fun PowerSavings(
    onUpdate: (SettingsViewModel.PowerSavingMode) -> Unit,
    settingsState: SettingsState? = null,
) {
    val state = settingsState ?: hiltViewModel<SettingsViewModel>().state.collectAsState().value
    val powerSavingModeSetting =
        state.settingsMap[SettingsViewModel.PowerSavingMode::class.java] as SettingsViewModel.PowerSavingMode

    var powerSavingMode by remember { mutableStateOf(powerSavingModeSetting.powerSavingMode) }

    LaunchedEffect(state.revision) {
        powerSavingMode = powerSavingModeSetting.powerSavingMode
    }

    val title = stringResource(id = R.string.power_saving_mode)

    BasicSettings(
        title = title,
        isSwitchOn = powerSavingMode,
        featureId = "settings.power_saving",
        icon = Sym.BatterySaver,
        onSwitchToggle = { newValue ->
            powerSavingMode = newValue
            onUpdate(powerSavingModeSetting.copy(powerSavingMode = newValue))
        }
    )
}
