package org.avmedia.gshockGoogleSync.ui.time

import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Timer
import AppTextExtraLarge
import AppTextLarge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.ui.common.AppButton
import org.avmedia.gshockGoogleSync.ui.common.AppCard

@Composable
fun TimerView(
    modifier: Modifier = Modifier,
    timeModel: TimeViewModel = hiltViewModel()
) {
    val state by timeModel.state.collectAsState()
    val isTimerModified by timeModel.isTimerModified.collectAsState()
    var showTimerDialog by remember { mutableStateOf(false) }

    fun makeLongString(inSeconds: Int): String {
        val hours = inSeconds / 3600
        val minutesAndSeconds = inSeconds % 3600
        val minutes = minutesAndSeconds / 60
        val seconds = minutesAndSeconds % 60

        return "${"%02d".format(hours)}:${"%02d".format(minutes)}:${"%02d".format(seconds)}"
    }

    val handleDismiss: () -> Unit = {
        showTimerDialog = false
    }

    val handleConfirm: (hours: Int, minutes: Int, seconds: Int) -> Unit =
        { hours, minutes, seconds ->
            timeModel.onAction(TimeAction.SetTimer(hours, minutes, seconds))
            showTimerDialog = false
        }

    AppCard(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        shape = HomeCardShape(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            org.avmedia.gshockGoogleSync.ui.common.CardHeader(
                icon = Sym.Timer,
                title = stringResource(R.string.timer)
            )
            Column(Modifier.fillMaxWidth().clickable { showTimerDialog = true }) {
                TimerTimeView(timeText = makeLongString(state.timer))
                androidx.compose.material3.Text(
                    "Tap the time to change it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SendTimerButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    timeModel.onAction(TimeAction.UpdateTimer(state.timer))
                },
                enabled = isTimerModified
            )
        }
    }

    if (showTimerDialog) {
        Dialog(onDismissRequest = handleDismiss) {
            Box(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.background)
                    .padding(0.dp)
            ) {
                val (hours, minutes, seconds) = convertSecondsToTime(state.timer)
                TimerPicker(
                    hours = hours,
                    minutes = minutes,
                    seconds = seconds,
                    onDismiss = { handleDismiss() },
                    onSubmit = { hr, min, sec -> handleConfirm(hr, min, sec) }
                )
            }
        }
    }
}

@Composable
fun TimerTimeView(modifier: Modifier = Modifier, timeText: String) {
    org.avmedia.gshockGoogleSync.ui.common.AnimatedNumber(
        text = timeText, fontSize = 40.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Light,
        modifier = modifier,
    )
}

@Composable
fun SendTimerButton(
    modifier: Modifier = Modifier, onClick: () -> Unit, enabled: Boolean = true,
) {
    AppButton(
        text = stringResource(
            R.string.send_to_watch
        ),
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        tonal = true,
    )
}

fun convertSecondsToTime(totalSeconds: Int): Triple<Int, Int, Int> {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return Triple(hours, minutes, seconds)
}

@Preview(showBackground = true)
@Composable
fun PreviewTimerView() {
    TimerView(Modifier)
}