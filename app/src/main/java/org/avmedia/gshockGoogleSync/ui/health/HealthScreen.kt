package org.avmedia.gshockGoogleSync.ui.health

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import org.avmedia.gshockapi.WatchInfo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.compose.ui.unit.dp
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.theme.GShockSmartSyncTheme
import org.avmedia.gshockGoogleSync.ui.common.ButtonData
import org.avmedia.gshockGoogleSync.ui.common.ButtonsRow
import org.avmedia.gshockGoogleSync.ui.common.ScreenTitle

@Composable
fun HealthScreen(
    onOpenActivityTracker: () -> Unit = {},
) {
    var showProfileDialog by remember { mutableStateOf(false) }
    val healthViewModel: HealthViewModel = hiltViewModel()
    val state by healthViewModel.state.collectAsState()
    // DW-H5600: until its LifeLog arrives, show only the loading message
    val waitingForLifeLog = WatchInfo.model == WatchInfo.WatchModel.DW_H5600 &&
            state.stepCounterData.h5600 == null && state.lifeLogLoading

    // Every open shows the stored day at once and starts one read by itself (none within a minute of the last).
    LaunchedEffect(Unit) {
        healthViewModel.onAction(HealthAction.ScreenOpened)
    }

    // The screen polls while it is on screen (the ABL-100's steps change all day) and stops when it is left.
    DisposableEffect(Unit) {
        healthViewModel.onScreenShown()
        onDispose { healthViewModel.onScreenHidden() }
    }

    GShockSmartSyncTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                ScreenTitle(
                    stringResource(id = R.string.health),
                    Modifier
                )
                // Under the title, not at the bottom where the floating nav bar covered it.
                if (state.updating) {
                    Text(
                        text = stringResource(id = R.string.updating),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 24.dp, bottom = 4.dp)
                    )
                }

                if (waitingForLifeLog) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 3.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(id = R.string.loading_lifelog_short),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Steps card — shows Today, Hourly, and Daily panels all at once
                        // The DW-H5600 keeps its gauge and hourly bars; the other watches get the expressive hero.
                        if (WatchInfo.model == WatchInfo.WatchModel.DW_H5600) {
                            StepCounterView(
                                modifier = Modifier.fillMaxWidth(),
                                healthViewModel = healthViewModel
                            )
                        } else {
                            // The last 7 days from the history store; today from the live count, which is newer.
                            val storedDays = if (WatchInfo.hasStepCounter) {
                                val history: org.avmedia.gshockGoogleSync.ui.health.history.HistoryViewModel = hiltViewModel()
                                history.ui.collectAsState().value.days
                            } else null
                            val week = if (storedDays != null) {
                                val days = org.avmedia.gshockGoogleSync.history.HistorySeries.days(storedDays, java.time.LocalDate.now(), 7) { it.steps }
                                val live = state.stepCounterData.currentDaySteps?.toFloat()
                                days.dropLast(1) + listOfNotNull(maxOf(days.last() ?: 0f, live ?: 0f).takeIf { days.last() != null || live != null }).ifEmpty { listOf(null) }
                            } else emptyList()
                            StepsHero(state, Modifier.fillMaxWidth(), week)
                            if (storedDays != null) StepsInsights(
                                days = storedDays,
                                live = state.stepCounterData.currentDaySteps,
                                goal = state.stepGoal,
                                onGoal = { showProfileDialog = true },
                                onSync = { healthViewModel.onAction(HealthAction.ScreenOpened) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        // DW-H5600 LifeLog details (nothing is shown for other watches)
                        DwH5600LifeLogCard(
                            modifier = Modifier.fillMaxWidth(),
                            healthViewModel = healthViewModel
                        )

                        // Offline Activity Tracker + local Health Connect + Readiness & Load dashboard
                        org.avmedia.gshockGoogleSync.ui.common.LinkCard(
                            org.avmedia.gshockGoogleSync.ui.common.Sym.Timer, "Fitness tracker",
                            "Workouts, readiness and VO2max", index = 4, onClick = onOpenActivityTracker,
                        )
                        // Step goal, height and weight (was a button pinned under the nav bar, where it was hidden).
                        if (WatchInfo.model != WatchInfo.WatchModel.DW_H5600) {
                            org.avmedia.gshockGoogleSync.ui.common.LinkCard(
                                org.avmedia.gshockGoogleSync.ui.common.Sym.Tune, stringResource(id = R.string.profile),
                                "Step goal, height and weight", index = 5, onClick = { showProfileDialog = true },
                            )
                        }

                        // Week and month charts, calendar and export of what the watch and local tracker stored
                        if (WatchInfo.model == WatchInfo.WatchModel.DW_H5600 || WatchInfo.hasStepCounter) {
                            org.avmedia.gshockGoogleSync.ui.health.history.HistorySection(Modifier.fillMaxWidth())
                            org.avmedia.gshockGoogleSync.ui.health.history.WorkoutsSection(Modifier.fillMaxWidth())
                        }

                        if (WatchInfo.protocol is org.avmedia.gshockapi.protocols.MoveProtocol) {
                            MoveActivityLogsCard(
                                logs = state.moveActivityLogs,
                                loading = state.moveLogsLoading,
                                onSync = { healthViewModel.onAction(HealthAction.SyncMoveActivityLogs) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        org.avmedia.gshockGoogleSync.ui.common.BottomInsetSpacer()
                    }
                }

            }
        }
    }

    // Exercise profile dialog — shown when user taps the Profile button
    if (showProfileDialog && WatchInfo.model != WatchInfo.WatchModel.DW_H5600) {
        ProfileDialog(
            onDismiss = { showProfileDialog = false }
        )
    }
}

@Composable
private fun MoveActivityLogsCard(
    logs: List<org.avmedia.gshockapi.io.MoveActivityLogCodec.ActivityRecord>,
    loading: Boolean,
    onSync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    org.avmedia.gshockGoogleSync.ui.common.AppCard(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Activity logs", style = MaterialTheme.typography.titleMedium)
                androidx.compose.material3.FilledTonalButton(onClick = onSync, enabled = !loading) {
                    Text(if (loading) "Reading..." else "Read logs")
                }
            }
            val error = if (loading) null else org.avmedia.gshockapi.io.MoveActivityLogIO.lastError
            if (error != null) {
                Text(
                    "Stopped: $error.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (logs.isEmpty()) {
                Text(
                    if (loading) "Reading the logs from the watch..." else "No new logs read yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val format = java.time.format.DateTimeFormatter.ofPattern("d MMM, HH:mm")
                logs.forEach { rec ->
                    // The watch stores the start in UTC; shown in the phone's time zone.
                    val timeLabel =
                        rec.startUtc
                            ?.atZone(java.time.ZoneOffset.UTC)
                            ?.withZoneSameInstant(java.time.ZoneId.systemDefault())
                            ?.format(format)
                            ?: "Log ${rec.slot + 1}"
                    val lapTag = if (rec.lapBytes.isNotEmpty()) ", laps ${rec.lapBytes.size} B" else ""
                    Text(
                        "$timeLabel: data ${rec.activityBytes.size} B$lapTag",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    "Read only. The logs stay new on the watch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewHealthScreen() {
    HealthScreen()
}