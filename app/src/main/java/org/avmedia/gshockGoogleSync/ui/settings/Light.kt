package org.avmedia.gshockGoogleSync.ui.settings

import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.LightMode
import org.avmedia.gshockGoogleSync.ui.common.ChoiceRow
import org.avmedia.gshockGoogleSync.ui.common.RowDivider
import org.avmedia.gshockGoogleSync.ui.common.SettingRow
import org.avmedia.gshockGoogleSync.ui.common.SwitchRow
import org.avmedia.gshockGoogleSync.ui.common.ValueRow
import AppSwitch
import AppText
import AppTextLarge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.RadioButton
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
import org.avmedia.gshockGoogleSync.ui.common.LocalWatchFeatureManager
import org.avmedia.gshockGoogleSync.ui.common.WatchFeature
import org.avmedia.gshockGoogleSync.utils.Utils

@Composable
fun Light(
    onUpdate: (SettingsViewModel.Light) -> Unit,
    settingsState: SettingsState? = null,
) {
    val state = settingsState ?: hiltViewModel<SettingsViewModel>().state.collectAsState().value
    val watchFeatureManager = LocalWatchFeatureManager.current

    val lightSetting =
        state.settingsMap[SettingsViewModel.Light::class.java] as SettingsViewModel.Light

    var autoLight by remember { mutableStateOf(lightSetting.autoLight) }
    var lightDuration by remember { mutableStateOf(lightSetting.duration) }

    LaunchedEffect(state.revision) {
        autoLight = lightSetting.autoLight
        lightDuration = lightSetting.duration
    }

    Column {
        WatchFeature(id = "light.auto_light") {
            SwitchRow(
                title = stringResource(id = R.string.auto_light),
                icon = Sym.LightMode,
                checked = autoLight,
                onChange = {
                    autoLight = it
                    onUpdate(lightSetting.copy(autoLight = it))
                }
            )
        }
        WatchFeature(id = "light.duration") {
            RowDivider()
            ChoiceRow(
                title = Utils.shortenString(stringResource(id = R.string.illumination_period), 20),
                icon = Sym.Timer,
                options = listOf(
                    watchFeatureManager.getString("light.short_duration") as String,
                    watchFeatureManager.getString("light.long_duration") as String,
                ),
                selected = if (lightDuration == SettingsViewModel.Light.LightDuration.TWO_SECONDS) 0 else 1,
                onSelect = { i ->
                    lightDuration = if (i == 0) SettingsViewModel.Light.LightDuration.TWO_SECONDS
                    else SettingsViewModel.Light.LightDuration.FOUR_SECONDS
                    onUpdate(lightSetting.copy(duration = lightDuration))
                }
            )
        }
    }
}
