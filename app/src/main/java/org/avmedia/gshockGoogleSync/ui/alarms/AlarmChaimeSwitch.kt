package org.avmedia.gshockGoogleSync.ui.alarms

import org.avmedia.gshockGoogleSync.ui.common.Sym

import org.avmedia.gshockGoogleSync.theme.card
import AppSwitch
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import org.avmedia.gshockGoogleSync.ui.common.AppSwitchWithText

import androidx.compose.runtime.collectAsState

@Composable
fun AlarmChimeSwitch(
    modifier: Modifier = Modifier,
    onUpdate: (Boolean) -> Unit,
    alarmViewModel: AlarmViewModel = hiltViewModel(),
) {
    val alarms by alarmViewModel.alarms.collectAsState()
    var isChecked by remember { mutableStateOf(alarms.getOrNull(0)?.hasHourlyChime ?: false) }

    LaunchedEffect(alarms) {
        isChecked = alarms.getOrNull(0)?.hasHourlyChime ?: false
    }

    org.avmedia.gshockGoogleSync.ui.common.AppCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(40.dp.card())) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 28.dp, end = 24.dp, top = 18.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Icon(
                Sym.NotificationsActive,
                contentDescription = null,
                tint = androidx.compose.material3.MaterialTheme.colorScheme.primary,
            )
            androidx.compose.material3.Text(
                text = stringResource(id = R.string.signal_chime),
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            )
            AppSwitch(
                checked = isChecked,
                onCheckedChange = { checked ->
                    if (alarms.isNotEmpty()) {
                        isChecked = checked
                        alarmViewModel.toggleHourlyChime(checked)
                        onUpdate(checked)
                    }
                },
                modifier = modifier,
            )
        }
    }
}
