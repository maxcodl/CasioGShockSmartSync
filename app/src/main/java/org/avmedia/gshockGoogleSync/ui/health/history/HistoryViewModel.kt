package org.avmedia.gshockGoogleSync.ui.health.history

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import org.avmedia.gshockGoogleSync.healthconnect.HealthConnectLocalSync
import org.avmedia.gshockGoogleSync.history.DayRow
import org.avmedia.gshockGoogleSync.history.HistoryDb
import org.avmedia.gshockGoogleSync.history.NightRow
import org.avmedia.gshockGoogleSync.history.RideDetector
import org.avmedia.gshockGoogleSync.history.RideRow
import org.avmedia.gshockGoogleSync.history.StepFixRow
import org.avmedia.gshockGoogleSync.history.StepFixes

@HiltViewModel
class HistoryViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : ViewModel() {
    private val dao = HistoryDb.get(context).dao()
    private val _ui = MutableStateFlow(HistoryUi())
    val ui: StateFlow<HistoryUi> = _ui

    init {
        _ui.update { it.copy(rideDetectionOn = RideDetector.isOn(context) && RideDetector.hasPermission(context)) }
        viewModelScope.launch(Dispatchers.IO) {
            // Days are shown with the removed steps taken off; the watch's own count stays stored.
            combine(dao.watchDays(), dao.watchNights(), dao.watchFixes(), dao.watchRides()) { d, n, f, r -> Stored(d, n, f, r) }.collect { s ->
                val today = LocalDate.now()
                _ui.update { it.copy(days = StepFixes.applyDays(s.days, s.fixes), nights = s.nights, today = today, rideDays = rideDays(s, today)) }
                _ui.value.selected?.let { loadDetail(it) }
            }
        }
    }

    private class Stored(val days: List<DayRow>, val nights: List<NightRow>, val fixes: List<StepFixRow>, val rides: List<RideRow>)

    val events = HistoryEvents(
        onRange = { r -> _ui.update { it.copy(range = r) } },
        onMonth = { delta -> _ui.update { it.copy(month = it.month.plusMonths(delta.toLong()), selected = null) } },
        onSelect = ::select,
        onExportCsv = { export(json = false) },
        onExportJson = { export(json = true) },
        onRemoveSteps = ::removeSteps,
        onRideDetection = { on ->
            RideDetector.setOn(context, on)
            _ui.update { it.copy(rideDetectionOn = on && RideDetector.hasPermission(context)) }
        },
    )

    private fun select(date: LocalDate?) {
        _ui.update { it.copy(selected = date, selectedHours = emptyList(), selectedHourFixes = emptyList(), selectedDayRemoved = 0) }
        if (date == null) return
        viewModelScope.launch(Dispatchers.IO) { loadDetail(date) }
    }

    /** The hours of [date], with the removed steps taken off, and per hour what a ride suggests. Blocking (IO). */
    private fun loadDetail(date: LocalDate) {
        val key = date.toString()
        val raw = dao.hoursOf(key)
        val fixes = dao.fixesOf(key)
        val zone = ZoneId.systemDefault()
        val from = date.atStartOfDay(zone).toInstant().toEpochMilli() - 3_600_000L
        val rides = dao.ridesBetween(from, from + 26 * 3_600_000L)
        val now = System.currentTimeMillis()
        val hourFixes = raw.filter { (it.steps ?: 0) > 0 }.map { h ->
            val start = StepFixes.hourStart(date, h.hour, zone)
            val rideMin = StepFixes.rideMinutes(date, h.hour, rides, zone, now)
            HourFix(
                hour = h.hour,
                label = "%d:%02d".format(start.hour, start.minute),
                watchSteps = h.steps ?: 0,
                removed = fixes.firstOrNull { it.hour == h.hour }?.removed ?: 0,
                rideMin = rideMin,
                suggested = StepFixes.suggest(h.steps ?: 0, rideMin),
            )
        }
        _ui.update {
            if (it.selected != date) it
            else it.copy(
                selectedHours = StepFixes.applyHours(raw, fixes),
                selectedHourFixes = hourFixes,
                selectedDayRemoved = fixes.firstOrNull { f -> f.hour == StepFixRow.DAY }?.removed ?: 0,
            )
        }
    }

    /** Days of the last week with a ride hour that has a suggestion and was not yet touched. Blocking (IO). */
    private fun rideDays(s: Stored, today: LocalDate): List<LocalDate> {
        if (s.rides.isEmpty()) return emptyList()
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        return (0L until 7L).map { today.minusDays(it) }.filter { d ->
            val key = d.toString()
            dao.hoursOf(key).any { h ->
                s.fixes.none { it.date == key && it.hour == h.hour } &&
                    StepFixes.suggest(h.steps ?: 0, StepFixes.rideMinutes(d, h.hour, s.rides, zone, now)) > 0
            }
        }
    }

    /** Stores the fix (0 = restore the watch's count), then refreshes Health Connect in the background. */
    private fun removeSteps(date: LocalDate, hour: Int, steps: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            if (steps > 0) dao.putFix(StepFixRow(date.toString(), hour, steps)) else dao.clearFix(date.toString(), hour)
            loadDetail(date)
            runCatching { HealthConnectLocalSync.pushLocalHistoryToHealthConnect(context) }
        }
    }

    private fun export(json: Boolean) {
        viewModelScope.launch {
            val shared = withContext(Dispatchers.IO) { runCatching { HistoryShare.share(context, json) }.getOrDefault(false) }
            _ui.update { it.copy(exportNote = if (shared) "" else "Nothing to export yet.") }
        }
    }
}
