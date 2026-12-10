package org.avmedia.gshockGoogleSync.ui.settings

import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.material.icons.rounded.TextFields
import org.avmedia.gshockGoogleSync.ui.common.ChoiceRow
import org.avmedia.gshockGoogleSync.ui.common.RowDivider
import org.avmedia.gshockGoogleSync.ui.common.SettingRow
import org.avmedia.gshockGoogleSync.ui.common.SwitchRow
import org.avmedia.gshockGoogleSync.ui.common.ValueRow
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

@Composable
fun Font(
    onUpdate: (SettingsViewModel.Font) -> Unit,
    settingsState: SettingsState? = null,
) {
    val state = settingsState ?: hiltViewModel<SettingsViewModel>().state.collectAsState().value
    if (state.settingsMap[SettingsViewModel.Font::class.java] == null) {
        return
    }

    val fontSetting =
            state.settingsMap[SettingsViewModel.Font::class.java] as SettingsViewModel.Font

    var fontType by remember { mutableStateOf(fontSetting.font) }

    LaunchedEffect(state.revision) { fontType = fontSetting.font }

    ChoiceRow(
        title = stringResource(id = R.string.font),
        icon = Sym.TextFields,
        options = listOf("Standard", "Classic"),
        selected = if (fontType == SettingsViewModel.Font.FontType.STANDARD) 0 else 1,
        onSelect = { i ->
            fontType = if (i == 0) SettingsViewModel.Font.FontType.STANDARD else SettingsViewModel.Font.FontType.CLASSIC
            onUpdate(fontSetting.copy(font = fontType))
        }
    )
}
