package org.avmedia.gshockGoogleSync.ui.settings

import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Translate
import org.avmedia.gshockGoogleSync.ui.common.ChoiceRow
import org.avmedia.gshockGoogleSync.ui.common.RowDivider
import org.avmedia.gshockGoogleSync.ui.common.SettingRow
import org.avmedia.gshockGoogleSync.ui.common.SwitchRow
import org.avmedia.gshockGoogleSync.ui.common.ValueRow
import AppText
import AppTextLarge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.WatchFeature

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Locale(
    onUpdate: (SettingsViewModel.Locale) -> Unit,
    settingsState: SettingsState? = null,
) {
    val state = settingsState ?: hiltViewModel<SettingsViewModel>().state.collectAsState().value
    val localeSetting =
        state.settingsMap[SettingsViewModel.Locale::class.java] as SettingsViewModel.Locale

    var timeFormat by remember { mutableStateOf(localeSetting.timeFormat) }
    var dateFormat by remember { mutableStateOf(localeSetting.dateFormat) }

    LaunchedEffect(state.revision) {
        timeFormat = localeSetting.timeFormat
        dateFormat = localeSetting.dateFormat
    }

    Column {
        WatchFeature(id = "locale.time_format") {
            ChoiceRow(
                title = stringResource(id = R.string.time_format),
                icon = Sym.Schedule,
                options = listOf(stringResource(id = R.string._12h), stringResource(id = R.string._24h)),
                selected = if (timeFormat == SettingsViewModel.Locale.TimeFormat.TWELVE_HOURS) 0 else 1,
                onSelect = { i ->
                    timeFormat = if (i == 0) SettingsViewModel.Locale.TimeFormat.TWELVE_HOURS
                    else SettingsViewModel.Locale.TimeFormat.TWENTY_FOUR_HOURS
                    localeSetting.timeFormat = timeFormat
                    onUpdate(localeSetting.copy(timeFormat = timeFormat))
                }
            )
            RowDivider()
        }
        WatchFeature(id = "locale.date_format") {
            ChoiceRow(
                title = stringResource(id = R.string.date_format),
                icon = Sym.CalendarMonth,
                options = listOf(stringResource(id = R.string.mm_dd), stringResource(id = R.string.dd_mm)),
                selected = if (dateFormat == SettingsViewModel.Locale.DateFormat.MONTH_DAY) 0 else 1,
                onSelect = { i ->
                    dateFormat = if (i == 0) SettingsViewModel.Locale.DateFormat.MONTH_DAY
                    else SettingsViewModel.Locale.DateFormat.DAY_MONTH
                    localeSetting.dateFormat = dateFormat
                    onUpdate(localeSetting.copy(dateFormat = dateFormat))
                }
            )
            RowDivider()
        }
        WatchFeature(id = "locale.week_language") {
            SettingRow(title = stringResource(id = R.string.language), leading = org.avmedia.gshockGoogleSync.ui.common.rowIcon(Sym.Translate)) {
                LanguageDropdownMenu(
                    modifier = Modifier.width(168.dp),
                    onUpdate = onUpdate,
                    localeSetting = localeSetting,
                    settingsRevision = state.revision,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageDropdownMenu(
    onUpdate: (SettingsViewModel.Locale) -> Unit,
    localeSetting: SettingsViewModel.Locale,
    modifier: Modifier,
    settingsRevision: Int = 0,
) {
    val languages = remember { SettingsViewModel.Locale.DayOfWeekLanguage.entries.toList() }
    var selectedLanguage by remember { mutableStateOf(localeSetting.dayOfWeekLanguage) }
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(settingsRevision, localeSetting.dayOfWeekLanguage) {
        selectedLanguage = localeSetting.dayOfWeekLanguage
    }

    // ExposedDropdownMenuBox wraps around the TextField and DropdownMenu
    ExposedDropdownMenuBox(
        modifier = modifier,
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedLanguage.nativeName,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(
                    ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                    true
                ),
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            languages.forEach { language ->
                DropdownMenuItem(
                    text = {
                        androidx.compose.material3.Text(
                            language.nativeName,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    onClick = {
                        selectedLanguage = language
                        expanded = false
                        onUpdate(localeSetting.copy(dayOfWeekLanguage = language))
                    }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewLocale() {
    Locale(onUpdate = {})
}

