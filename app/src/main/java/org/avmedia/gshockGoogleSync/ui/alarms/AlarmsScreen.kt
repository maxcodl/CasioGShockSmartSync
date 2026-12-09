package org.avmedia.gshockGoogleSync.ui.alarms

import org.avmedia.gshockGoogleSync.theme.card
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.ui.common.ButtonData
import org.avmedia.gshockGoogleSync.ui.common.ButtonsRow
import org.avmedia.gshockGoogleSync.ui.common.ItemView
import org.avmedia.gshockGoogleSync.ui.common.ScreenTitle

fun segmentShape(index: Int, count: Int): androidx.compose.ui.graphics.Shape {
    val big = 28.dp.card()
    val small = 6.dp.card()
    return androidx.compose.foundation.shape.RoundedCornerShape(
        topStart = if (index == 0) big else small,
        topEnd = if (index == 0) big else small,
        bottomStart = if (index == count - 1) big else small,
        bottomEnd = if (index == count - 1) big else small,
    )
}

@Composable
fun AlarmList(alarmViewModel: AlarmViewModel = hiltViewModel()) {
    val alarms by alarmViewModel.alarms.collectAsState()

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
        alarms.forEachIndexed { index, alarm ->
            key(index) {
                ItemView {
                    AlarmItem(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(40.dp.card()),
                        hours = alarm.hour,
                        minutes = alarm.minute,
                        isAlarmEnabled = alarm.enabled,
                        name = alarm.name,
                        onToggleAlarm = { isEnabled ->
                            alarmViewModel.toggleAlarm(index, isEnabled)
                        },
                        onTimeChanged = { hours, minutes ->
                            alarmViewModel.onTimeChanged(index, hours, minutes)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AlarmsScreen(alarmViewModel: AlarmViewModel = hiltViewModel()) {
    val snackbarHostState = remember { SnackbarHostState() }
    val isModified by alarmViewModel.isModified.collectAsState()

    // Show each one-time error message from the ViewModel (the send failed).
    LaunchedEffect(alarmViewModel) {
        alarmViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Same layout as the Time and Events screens: no Scaffold inner padding, so the title lines up with them.
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTitle(
                text = stringResource(id = R.string.watch_alarms),
                modifier = Modifier
            )

            val floating = org.avmedia.gshockGoogleSync.ui.common.LocalNavFloating.current
            val buttons =
                listOf(
                    ButtonData(
                        text = stringResource(id = R.string.send_alarms_to_phone),
                        onClick = { alarmViewModel.sendAlarmsToPhone() }
                    ),
                    ButtonData(
                        text = stringResource(id = R.string.send_alarms_to_watch),
                        onClick = { alarmViewModel.sendAlarmsToWatch() },
                        enabled = isModified
                    )
                )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp),
            ) {
                // The H5600 family's smart alarm, as its own card above the normal alarms.
                if (smartAlarmShownFor(org.avmedia.gshockapi.WatchInfo.name)) SmartAlarmSection()
                AlarmList()
                AlarmChimeSwitch(
                    onUpdate = { isChecked -> alarmViewModel.toggleHourlyChime(isChecked) }
                )
                if (floating) {
                    ButtonsRow(buttons = buttons, modifier = Modifier.fillMaxWidth())
                    org.avmedia.gshockGoogleSync.ui.common.BottomInsetSpacer()
                }
            }
            if (!floating) {
            ButtonsRow(
                buttons = buttons,
                modifier = Modifier.fillMaxWidth()
            )
            }

            SnackbarHost(hostState = snackbarHostState)
        }
    }
}