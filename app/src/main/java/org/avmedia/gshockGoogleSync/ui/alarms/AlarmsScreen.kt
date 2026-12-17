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
import kotlinx.coroutines.launch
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

private data class AlarmRow(val id: Int, val alarm: org.avmedia.gshockapi.model.Alarm)

/** The alarms as rows that can be dragged into a new order (10 + 11); [onReordered] fires when a drag ends. */
@Composable
fun AlarmList(alarmViewModel: AlarmViewModel = hiltViewModel(), onReordered: () -> Unit = {}) {
    val alarms by alarmViewModel.alarms.collectAsState()
    val ids by alarmViewModel.alarmIds.collectAsState()
    val rows = remember(alarms, ids) { alarms.zip(ids) { alarm, id -> AlarmRow(id, alarm) } }

    org.avmedia.gshockGoogleSync.ui.common.ReorderableColumn(
        items = rows,
        itemKey = { it.id },
        onMove = alarmViewModel::moveAlarm,
        onDragEnd = onReordered,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
    ) { row, index, handle, _ ->
        ItemView {
            AlarmItem(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(40.dp.card()),
                hours = row.alarm.hour,
                minutes = row.alarm.minute,
                isAlarmEnabled = row.alarm.enabled,
                name = row.alarm.name,
                onToggleAlarm = { isEnabled ->
                    alarmViewModel.toggleAlarm(index, isEnabled)
                },
                onTimeChanged = { hours, minutes ->
                    alarmViewModel.onTimeChanged(index, hours, minutes)
                },
                dragHandle = handle,
            )
        }
    }
}

/** Sort by time (the button opens to show its name while the alarms are out of order) and Undo (13). */
@Composable
private fun AlarmTools(alarmViewModel: AlarmViewModel, onSort: () -> Unit, onUndo: () -> Unit) {
    val alarms by alarmViewModel.alarms.collectAsState()
    val canUndo by alarmViewModel.canUndo.collectAsState()
    val sorted = alarms.zipWithNext().all { (a, b) -> a.hour * 60 + a.minute <= b.hour * 60 + b.minute }
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        org.avmedia.gshockGoogleSync.ui.common.ExpandingButton(
            icon = org.avmedia.gshockGoogleSync.ui.common.Sym.Schedule,
            label = "Sort by time",
            expanded = !sorted,
            onClick = onSort,
        )
        androidx.compose.animation.AnimatedVisibility(
            visible = canUndo,
            enter = androidx.compose.animation.expandHorizontally() + androidx.compose.animation.scaleIn() + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.shrinkHorizontally() + androidx.compose.animation.scaleOut() + androidx.compose.animation.fadeOut(),
        ) {
            org.avmedia.gshockGoogleSync.ui.common.ExpandingButton(
                icon = org.avmedia.gshockGoogleSync.ui.common.Sym.ArrowBack,
                label = "Undo",
                expanded = true,
                onClick = onUndo,
            )
        }
    }
}

@Composable
fun AlarmsScreen(alarmViewModel: AlarmViewModel = hiltViewModel()) {
    val snackbarHostState = remember { SnackbarHostState() }
    val isModified by alarmViewModel.isModified.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // 13 Animated undo: after a drag or a sort, the snackbar offers Undo and the rows glide back.
    val offerUndo: () -> Unit = offer@{
        if (!alarmViewModel.canUndo.value) return@offer
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar("Alarms reordered", actionLabel = "Undo", duration = androidx.compose.material3.SnackbarDuration.Short)
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) alarmViewModel.undoReorder()
        }
    }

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
            // GBD-200: 4 alarms; 0x15 (alarm 1) + 0x16 (alarms 2..4 + an unused slot kept as read).
            val buttons =
                listOfNotNull(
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
                AlarmArc(Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
                // The tools only show when there is something to do: sort when out of order, undo after a change.
                val allAlarms by alarmViewModel.alarms.collectAsState()
                val outOfOrder = !allAlarms.zipWithNext().all { (a, b) -> a.hour * 60 + a.minute <= b.hour * 60 + b.minute }
                val undoable by alarmViewModel.canUndo.collectAsState()
                if (outOfOrder || undoable) AlarmTools(
                    alarmViewModel,
                    onSort = { alarmViewModel.sortAlarmsByTime(); offerUndo() },
                    onUndo = { alarmViewModel.undoReorder() },
                )
                val loading by alarmViewModel.loading.collectAsState()
                if (loading) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        contentAlignment = androidx.compose.ui.Alignment.Center,
                    ) {
                        androidx.compose.material3.CircularProgressIndicator()
                    }
                } else AlarmList(onReordered = offerUndo)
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

            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.padding(bottom = if (floating) 92.dp else 0.dp))
        }
    }
}