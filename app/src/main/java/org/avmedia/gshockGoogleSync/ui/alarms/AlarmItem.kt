package org.avmedia.gshockGoogleSync.ui.alarms

import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import AppSwitch
import AppText
import AppTextExtraLarge
import android.content.Context
import android.icu.text.SimpleDateFormat
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dagger.hilt.android.EntryPointAccessors
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.di.ApplicationContextEntryPoint
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.AppTimePicker
import org.avmedia.gshockGoogleSync.ui.common.pressClickable
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmItem(
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.material3.MaterialTheme.shapes.medium,
    hours: Int = 12,
    minutes: Int = 0,
    name : String? = null,
    isAlarmEnabled: Boolean = true,
    onToggleAlarm: (Boolean) -> Unit,
    onTimeChanged: (Int, Int) -> Unit,
    /** Whatever carries this modifier drags the row (11: drag and drop). */
    dragHandle: Modifier? = null,
) {
    // The row shows what it is given, so it stays right when rows are sorted, dragged or undone.
    val isEnabled = isAlarmEnabled
    var showTimePickerDialog by remember { mutableStateOf(false) }
    val alarmHours = hours
    val alarmMinutes = minutes

    val localContext = LocalContext.current.applicationContext
    val appContext = remember {
        EntryPointAccessors.fromApplication(
            localContext,
            ApplicationContextEntryPoint::class.java
        ).getApplicationContext()
    }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        padding = 0.dp,
        containerColor = org.avmedia.gshockGoogleSync.ui.common.animatedColor(
            if (isEnabled) MaterialTheme.colorScheme.inverseSurface
            else MaterialTheme.colorScheme.surfaceContainerHigh
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 18.dp, top = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .pressClickable { showTimePickerDialog = true },
            ) {
                val full = formatTime(alarmHours, alarmMinutes, appContext)
                val parts = full.split(" ")
                val timeColor = org.avmedia.gshockGoogleSync.ui.common.animatedColor(
                    if (isEnabled) MaterialTheme.colorScheme.inverseOnSurface
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                // 03 Number counter: the digits roll to the new time.
                Row(verticalAlignment = Alignment.Bottom) {
                    org.avmedia.gshockGoogleSync.ui.common.AnimatedNumber(
                        parts[0], fontSize = 52.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Light, color = timeColor,
                    )
                    if (parts.size > 1) androidx.compose.material3.Text(
                        " " + parts[1], fontSize = 20.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
                        maxLines = 1, color = timeColor,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                val alarmName = if (name.isNullOrBlank()) stringResource(id = R.string.daily) else name
                androidx.compose.material3.Text(
                    text = alarmName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = timeColor.copy(alpha = 0.65f),
                )
            }
            // The card is light when the alarm is on, so the switch goes dark on it.
            val cs = MaterialTheme.colorScheme
            AppSwitch(
                checked = isEnabled,
                onCheckedChange = { checked -> onToggleAlarm(checked) },
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedTrackColor = cs.inverseOnSurface,
                    checkedThumbColor = cs.inverseSurface,
                    checkedIconColor = cs.inverseOnSurface,
                ),
            )
            if (dragHandle != null) {
                androidx.compose.material3.Icon(
                    org.avmedia.gshockGoogleSync.ui.common.Sym.DragHandle,
                    contentDescription = "Drag to reorder",
                    tint = (if (isEnabled) MaterialTheme.colorScheme.inverseOnSurface else MaterialTheme.colorScheme.onSurface).copy(alpha = 0.55f),
                    modifier = Modifier.padding(start = 12.dp).then(dragHandle),
                )
            }
        }
    }

    if (showTimePickerDialog) {
        Dialog(onDismissRequest = { showTimePickerDialog = false }) {
            Box(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp)
            ) {
                AppTimePicker(
                    onConfirm = { state ->
                        onTimeChanged(state.hour, state.minute)
                        showTimePickerDialog = false
                    },
                    onDismiss = { showTimePickerDialog = false },
                    initialHour = alarmHours,
                    initialMinute = alarmMinutes,
                )
            }
        }
    }
}

fun formatTime(hours: Int, minutes: Int, appContext: Context): String {

    fun from0to12(formattedTime: String): String {
        return if (formattedTime.startsWith("0")) {
            "12${formattedTime.substring(1)}"
        } else {
            formattedTime
        }
    }

    val sdf = SimpleDateFormat("H:mm", Locale.getDefault())
    val dateObj: Date = sdf.parse("${hours}:${minutes}")

    val is24HourFormat = DateFormat.is24HourFormat(appContext)
    val timeFormat = if (is24HourFormat) {
        "H:mm"
    } else {
        "K:mm aa"
    }

    val time = SimpleDateFormat(timeFormat, Locale.getDefault()).format(dateObj)
    return if (timeFormat.contains("aa")) from0to12(time) else time
}
