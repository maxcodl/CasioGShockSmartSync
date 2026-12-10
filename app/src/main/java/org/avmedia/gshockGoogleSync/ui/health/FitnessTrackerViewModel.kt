package org.avmedia.gshockGoogleSync.ui.health

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.avmedia.gshockGoogleSync.fitness.ActiveWorkoutSnapshot
import org.avmedia.gshockGoogleSync.fitness.FitnessDashboardSummary
import org.avmedia.gshockGoogleSync.fitness.LocalActivityTracker
import org.avmedia.gshockGoogleSync.fitness.LocalFitnessAnalytics
import org.avmedia.gshockGoogleSync.healthconnect.HealthConnectAvailability
import org.avmedia.gshockGoogleSync.healthconnect.HealthConnectLocalSync
import org.avmedia.gshockGoogleSync.healthconnect.HealthConnectSnapshot
import org.avmedia.gshockGoogleSync.history.HistoryDb
import org.avmedia.gshockapi.ble.GetSetMode
import org.avmedia.gshockapi.io.IO
import javax.inject.Inject

data class FitnessTrackerUi(
    val loading: Boolean = false,
    val pushing: Boolean = false,
    val selectedSportCode: Int = 1,
    val healthConnect: HealthConnectSnapshot = HealthConnectSnapshot(HealthConnectAvailability.UNAVAILABLE),
    val dashboard: FitnessDashboardSummary? = null,
    val actionNote: String = "",
)

/**
 * Coordinates 100% local watch + phone Health Connect fusion, readiness/training load analytics,
 * and the offline GPS + step-sensor live activity tracker.
 */
@HiltViewModel
class FitnessTrackerViewModel @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
) : ViewModel() {

    private val _ui = MutableStateFlow(FitnessTrackerUi())
    val ui: StateFlow<FitnessTrackerUi> = _ui.asStateFlow()

    val tracker = LocalActivityTracker(
        context = appContext,
        scope = viewModelScope,
        sendRawCommand = { frame -> IO.writeCmd(GetSetMode.SET, frame) },
    )
    val liveWorkout: StateFlow<ActiveWorkoutSnapshot> = tracker.state

    init {
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(loading = true) }
            val hc = HealthConnectLocalSync.readAndFuseLocal(appContext, lookbackDays = 30)
            val dao = HistoryDb.get(appContext).dao()
            val workouts = runCatching { dao.allWorkouts() }.getOrDefault(emptyList())
            val latestSamples = workouts.firstOrNull()?.let { w ->
                runCatching { dao.samplesOf(w.startMs, w.sport) }.getOrDefault(emptyList())
            } ?: emptyList()

            val summary = LocalFitnessAnalytics.buildDashboard(
                fusedDays = hc.fusedDays,
                workouts = workouts,
                latestSamples = latestSamples,
            )
            _ui.update {
                it.copy(
                    loading = false,
                    healthConnect = hc,
                    dashboard = summary,
                    actionNote = hc.statusNote,
                )
            }
        }
    }

    fun pushWatchHistoryToHealthConnect() {
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(pushing = true) }
            val result = HealthConnectLocalSync.pushLocalHistoryToHealthConnect(appContext)
            val msg = result.fold(
                onSuccess = { count ->
                    if (count > 0) "Synced $count records locally to Health Connect."
                    else "Grant write permissions or download watch data first."
                },
                onFailure = { err -> "Local sync failed: ${err.message ?: err.javaClass.simpleName}" },
            )
            _ui.update { it.copy(pushing = false, actionNote = msg) }
            refreshAll()
        }
    }

    fun selectSport(code: Int) {
        _ui.update { it.copy(selectedSportCode = code) }
    }

    fun startLiveWorkout() {
        tracker.start(_ui.value.selectedSportCode)
        _ui.update { it.copy(actionNote = "Offline workout recording started.") }
    }

    fun pauseLiveWorkout() = tracker.pause()

    fun resumeLiveWorkout() = tracker.resume()

    fun lapLiveWorkout() = tracker.markLap()

    fun stopAndSaveWorkout() {
        val saved = tracker.stopAndSave()
        if (saved != null) {
            _ui.update { it.copy(actionNote = "Workout saved locally to Room DB (${saved.sportName}).") }
            viewModelScope.launch(Dispatchers.IO) {
                kotlinx.coroutines.delay(350)
                HealthConnectLocalSync.pushLocalHistoryToHealthConnect(appContext)
                refreshAll()
            }
        } else {
            _ui.update { it.copy(actionNote = "Workout too short to save (< 3s / 5m).") }
        }
    }

    fun discardLiveWorkout() = tracker.discard()

    override fun onCleared() {
        super.onCleared()
        if (liveWorkout.value.runState != org.avmedia.gshockGoogleSync.fitness.TrackerRunState.IDLE) {
            tracker.discard()
        }
    }
}
