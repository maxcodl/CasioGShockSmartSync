package org.avmedia.gshockGoogleSync.ui.health

import AppText
import AppTextLarge
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.fitness.TrackerRunState
import org.avmedia.gshockGoogleSync.healthconnect.HealthConnectAvailability
import org.avmedia.gshockGoogleSync.healthconnect.HealthConnectLocalSync
import org.avmedia.gshockGoogleSync.ui.common.AppButton
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.AppSubScreen
import org.avmedia.gshockapi.model.WorkoutSports
import java.util.Locale

private val TRACKER_SPORTS = listOf(1, 4, 5, 8, 12, 11, 14)

/**
 * Full on-device Activity & Fitness Tracker screen:
 *  - Bidirectional local Health Connect sync & deduplicated Watch+Phone stats
 *  - Offline Readiness, ACWR Training Load, VO2max & HR Zone distribution
 *  - Live GPS + Step Sensor + Move Watch 0x48 Assisted Workout Recorder
 */
@Composable
fun FitnessTrackerScreen(
    onBack: () -> Unit,
    viewModel: FitnessTrackerViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsState()
    val live by viewModel.liveWorkout.collectAsState()

    val hcPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract(),
    ) {
        viewModel.refreshAll()
    }

    val sensorPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.startLiveWorkout()
    }

    val runtimeSensorPerms = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }.toTypedArray()

    AppSubScreen(title = "Activity & Fitness Tracker", onBack = onBack) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Live Offline Workout Tracker
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextLarge(text = "Live Offline Activity Tracker")
                    AppText(
                        text = "Phone GPS + step sensor + Move watch distance sync (100% on-device).",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (live.runState == TrackerRunState.IDLE) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            TRACKER_SPORTS.forEach { code ->
                                FilterChip(
                                    selected = ui.selectedSportCode == code,
                                    onClick = { viewModel.selectSport(code) },
                                    label = { Text(WorkoutSports.name(code)) },
                                )
                            }
                        }
                        AppButton(
                            text = "Start ${WorkoutSports.name(ui.selectedSportCode)}",
                            onClick = { sensorPermissionLauncher.launch(runtimeSensorPerms) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        val min = live.elapsedSeconds / 60
                        val sec = live.elapsedSeconds % 60
                        val distKm = live.distanceMeters / 1000.0
                        val paceStr = live.avgPaceSecPerKm?.let { p -> "%d:%02d /km".format(p / 60, p % 60) } ?: "--:--"
                        AppText(
                            text = "%s • %02d:%02d • %.2f km".format(Locale.US, WorkoutSports.name(live.sportCode), min, sec, distKm),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        AppText(
                            text = "Pace $paceStr • Steps ${live.steps} • ${live.caloriesKcal} kcal • Elev +${live.elevationGainMeters.toInt()}m • GPS ${if (live.hasGpsFix) "${live.gpsPointsCount} pts" else "waiting"}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (live.laps.isNotEmpty()) {
                            AppText("Laps: ${live.laps.size} recorded", fontSize = 12.sp, color = MaterialTheme.colorScheme.tertiary)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (live.runState == TrackerRunState.RUNNING) {
                                AppButton(text = "Pause", onClick = viewModel::pauseLiveWorkout, modifier = Modifier.weight(1f))
                            } else {
                                AppButton(text = "Resume", onClick = viewModel::resumeLiveWorkout, modifier = Modifier.weight(1f))
                            }
                            AppButton(text = "Lap", onClick = viewModel::lapLiveWorkout, modifier = Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppButton(text = "Save Workout", onClick = viewModel::stopAndSaveWorkout, modifier = Modifier.weight(1f))
                            AppButton(text = "Discard", onClick = viewModel::discardLiveWorkout, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // 2. Local Health Connect Bidirectional Bridge
            val hc = ui.healthConnect
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextLarge(text = "Phone Health Connect (Local Only)")
                    val readCount = hc.grantedPermissions.intersect(HealthConnectLocalSync.READ_PERMISSIONS).size
                    val writeCount = hc.grantedPermissions.intersect(HealthConnectLocalSync.WRITE_PERMISSIONS).size
                    AppText(
                        text = "Status: ${hc.availability} • Read perms $readCount/${HealthConnectLocalSync.READ_PERMISSIONS.size} • Write $writeCount/${HealthConnectLocalSync.WRITE_PERMISSIONS.size}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (ui.actionNote.isNotBlank()) {
                        AppText(ui.actionNote, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Only while some permission is still missing.
                        if (hc.availability == HealthConnectAvailability.AVAILABLE &&
                            !hc.grantedPermissions.containsAll(HealthConnectLocalSync.ALL_PERMISSIONS)
                        ) {
                            AppButton(
                                text = "Grant HC Access",
                                onClick = { hcPermissionLauncher.launch(HealthConnectLocalSync.ALL_PERMISSIONS) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        AppButton(
                            text = if (ui.loading) "Reading..." else "Sync From Phone",
                            onClick = viewModel::refreshAll,
                            enabled = !ui.loading,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AppButton(
                        text = if (ui.pushing) "Pushing..." else "Push Watch History to Health Connect",
                        onClick = viewModel::pushWatchHistoryToHealthConnect,
                        enabled = !ui.pushing && hc.availability == HealthConnectAvailability.AVAILABLE,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 3. Offline Readiness, Training Load & VO2max
            ui.dashboard?.let { dash ->
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppTextLarge(text = "Local Readiness & Training Load")
                        AppText(
                            text = "Readiness: ${dash.readiness.score}/100 (${dash.readiness.label}) • VO2max est: ${dash.estimatedVo2Max?.toString() ?: "—"}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        LinearProgressIndicator(
                            progress = { (dash.readiness.score / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        AppText(
                            text = dash.readiness.note,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        AppText(
                            text = "7d Load: ${dash.trainingLoad.acuteLoad7d} • 28d Avg: ${dash.trainingLoad.chronicLoad28d} • ACWR: ${dash.trainingLoad.acwrRatio} (${dash.trainingLoad.status})",
                            fontSize = 12.sp,
                        )
                        AppText(
                            text = "7d Fused: ${dash.weekly.steps} steps • ${"%.1f".format(Locale.US, dash.weekly.distanceMeters / 1000.0)} km • ${dash.weekly.activeCalories} kcal • ${dash.weekly.workouts} workouts",
                            fontSize = 13.sp,
                        )
                        AppText(
                            text = "30d Fused: ${dash.monthly.steps} steps • ${"%.1f".format(Locale.US, dash.monthly.distanceMeters / 1000.0)} km • Goal hit ${dash.monthly.goalHitDays}/${dash.monthly.days} days",
                            fontSize = 13.sp,
                        )
                        dash.latestZoneBreakdown?.let { z ->
                            val pct = z.percentList()
                            AppText(
                                text = "Latest HR Zones Z1–Z5: ${pct[0]}% / ${pct[1]}% / ${pct[2]}% / ${pct[3]}% / ${pct[4]}%",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }

            // 4. Fused Daily Watch + Phone Timeline
            if (hc.fusedDays.isNotEmpty()) {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AppTextLarge(text = "Fused Daily Activity (Watch + Phone)")
                        hc.fusedDays.take(7).forEach { day ->
                            val sleepTxt = day.sleepMinutes?.let { " • Sleep ${it / 60}h${it % 60}m" } ?: ""
                            val rhrTxt = day.restingHr?.let { " • RHR $it" } ?: ""
                            AppText(
                                text = "${day.date}: ${day.fusedSteps} steps (W:${day.watchSteps}/P:${day.phoneSteps}) • ${day.activeCalories} kcal$sleepTxt$rhrTxt",
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
