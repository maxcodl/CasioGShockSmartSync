package org.avmedia.gshockGoogleSync.ui.settings

import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Notifications
import org.avmedia.gshockGoogleSync.ui.common.ChoiceRow
import org.avmedia.gshockGoogleSync.ui.common.RowDivider
import org.avmedia.gshockGoogleSync.ui.common.SettingRow
import org.avmedia.gshockGoogleSync.ui.common.SwitchRow
import org.avmedia.gshockGoogleSync.ui.common.ValueRow
import AppSwitch
import AppText
import AppTextLarge
import AppTextLink
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.InfoButton
import org.avmedia.gshockGoogleSync.ui.common.LocalWatchFeatureManager
import org.avmedia.gshockGoogleSync.ui.common.ValueSelectionDialog
import org.avmedia.gshockGoogleSync.ui.common.WatchFeature

@Composable
fun TimeAdjustment(
    onUpdate: (SettingsViewModel.TimeAdjustment) -> Unit,
    settingsState: SettingsState? = null,
) {
    val classType = SettingsViewModel.TimeAdjustment::class.java
    val state = settingsState ?: hiltViewModel<SettingsViewModel>().state.collectAsState().value
    val watchFeatureManager = LocalWatchFeatureManager.current
    val timeAdjustmentSetting =
        state.settingsMap[classType] as SettingsViewModel.TimeAdjustment

    var timeAdjustment by remember { mutableStateOf(timeAdjustmentSetting.timeAdjustment) }
    var notifyMe by remember { mutableStateOf(timeAdjustmentSetting.timeAdjustmentNotifications) }
    var adjustmentMinutes by remember { mutableStateOf(timeAdjustmentSetting.adjustmentTimeMinutes.toString()) }
    var fineAdjustment by remember { mutableIntStateOf(timeAdjustmentSetting.fineAdjustment) }

    LaunchedEffect(state.revision) {
        timeAdjustment = timeAdjustmentSetting.timeAdjustment
        notifyMe = timeAdjustmentSetting.timeAdjustmentNotifications
        adjustmentMinutes = timeAdjustmentSetting.adjustmentTimeMinutes.toString()
        fineAdjustment = timeAdjustmentSetting.fineAdjustment
    }

    Column {
        WatchFeature(id = "time_adjustment.always_connected") {
            FineAdjustmentRow(
                value = fineAdjustment,
                onValueChange = { newValue ->
                    fineAdjustment = newValue
                    onUpdate(timeAdjustmentSetting.copy(fineAdjustment = newValue))
                }
            )
        }

        if (!watchFeatureManager.isFeatureSupported("time_adjustment.always_connected")) {
            SwitchRow(
                title = stringResource(id = R.string.time_adjustment),
                icon = Sym.Sync,
                info = stringResource(id = R.string.time_adjustment_info),
                checked = timeAdjustment,
                onChange = { newValue ->
                    timeAdjustment = newValue
                    timeAdjustmentSetting.timeAdjustment = newValue
                    onUpdate(timeAdjustmentSetting.copy(timeAdjustment = newValue))
                }
            )
            // The rows below only matter while the adjustment is on: dimmed, not disabled, so they can still be set ahead.
            Column(Modifier.alpha(if (timeAdjustment) 1f else 0.5f)) {
            WatchFeature(id = "time_adjustment.minutes") {
                RowDivider()
                var showDialog by remember { mutableStateOf(false) }
                ValueRow(
                    title = stringResource(id = R.string.adjustment_time_minutes),
                    icon = Sym.Timer,
                    info = stringResource(id = R.string.adjustment_time_info),
                    value = "$adjustmentMinutes m",
                    onClick = { showDialog = true },
                )
                if (showDialog) {
                    ValueSelectionDialog(
                        initialValue = adjustmentMinutes.toInt(),
                        range = 0..59,
                        onDismiss = { showDialog = false },
                        onConfirm = { newValue ->
                            showDialog = false
                            onUpdate(timeAdjustmentSetting.copy(adjustmentTimeMinutes = newValue))
                        },
                        title = stringResource(R.string.when_to_run),
                        label = stringResource(R.string.minutes_between_0_and_59),
                        unit = "m"
                    )
                }
            }
            RowDivider()
            FineAdjustmentRow(
                value = fineAdjustment,
                onValueChange = { newValue ->
                    fineAdjustment = newValue
                    onUpdate(timeAdjustmentSetting.copy(fineAdjustment = newValue))
                }
            )
            RowDivider()
            SwitchRow(
                title = stringResource(id = R.string.notify_me),
                icon = Sym.Notifications,
                checked = notifyMe,
                onChange = { newValue ->
                    notifyMe = newValue
                    timeAdjustmentSetting.timeAdjustmentNotifications = newValue
                    onUpdate(timeAdjustmentSetting.copy(timeAdjustmentNotifications = newValue))
                }
            )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewTimeAdjustment() {
    TimeAdjustment(onUpdate = {})
}
