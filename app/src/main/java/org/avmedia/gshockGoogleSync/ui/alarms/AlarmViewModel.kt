package org.avmedia.gshockGoogleSync.ui.alarms

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.avmedia.gshockGoogleSync.ActionContainer
import org.avmedia.gshockGoogleSync.AlarmsWritten
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.di.GShockRepository
import org.avmedia.gshockGoogleSync.scratchpad.AlarmNameStorage
import org.avmedia.gshockGoogleSync.session.ChangeTracker
import org.avmedia.gshockGoogleSync.session.ComponentId
import org.avmedia.gshockGoogleSync.session.SessionManager
import org.avmedia.gshockGoogleSync.ui.common.IWatchFeatureManager
import org.avmedia.gshockapi.EventAction
import org.avmedia.gshockapi.ProgressEvents
import org.avmedia.gshockapi.model.Alarm
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

/**
 * ViewModel for managing the Alarms screen.
 *
 * This ViewModel handles:
 * - Loading alarms from the watch via [GShockRepository].
 * - Loading and saving alarm names using [AlarmNameStorage].
 * - Maintaining the state of the alarms list.
 * - Sending updated alarms back to the watch (via [ActionContainer.SetAlarmAction]).
 * - Emitting one-time messages ([events]) for the screen to show as feedback.
 * - Syncing enabled alarms to the phone's native alarm app.
 */
@HiltViewModel
class AlarmViewModel @Inject constructor(
    private val api: GShockRepository,
    private val alarmNameStorage: AlarmNameStorage,
    private val watchFeatureManager: IWatchFeatureManager,
    private val actionContainer: ActionContainer,
    private val sessionManager: SessionManager,
    @param:ApplicationContext private val appContext: Context,
) : ViewModel() {

    private val _alarms = MutableStateFlow<List<Alarm>>(emptyList())
    val alarms: StateFlow<List<Alarm>> = _alarms.asStateFlow()
    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    // A stable identity per row, so the screen can glide a row to its new place when the order changes.
    private val _ids = MutableStateFlow<List<Int>>(emptyList())
    val alarmIds: StateFlow<List<Int>> = _ids.asStateFlow()

    // The order before the last move or sort, for Undo. Null when there is nothing to undo.
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private var undoSnapshot: Pair<List<Alarm>, List<Int>>? = null

    private fun setAlarms(list: List<Alarm>) {
        _loading.value = false
        _alarms.value = list
        _ids.value = list.indices.toList()
        undoSnapshot = null
        _canUndo.value = false
    }

    /** Puts [order] (indexes into the current rows) in place. Each slot keeps its hourly-chime flag. */
    private fun reorder(order: List<Int>) {
        val alarms = _alarms.value
        val ids = _ids.value
        if (order.size != alarms.size || order == alarms.indices.toList()) return
        undoSnapshot = alarms to ids
        _canUndo.value = true
        _ids.value = order.map { ids[it] }
        _alarms.value = order.mapIndexed { slot, from -> alarms[from].copy(hasHourlyChime = alarms[slot].hasHourlyChime) }
        changes.update(_alarms.value)
        persistDraft(_alarms.value)
    }

    /** Drags the alarm at [from] to row [to]. */
    fun moveAlarm(from: Int, to: Int) {
        val order = _alarms.value.indices.toMutableList()
        if (from !in order.indices || to !in order.indices) return
        order.add(to, order.removeAt(from))
        // A drag is many small moves: Undo goes back to before the whole drag, so keep the first snapshot.
        val keep = undoSnapshot
        reorder(order)
        if (keep != null) undoSnapshot = keep
    }

    /** Sorts the alarms by time of day, earliest first. */
    fun sortAlarmsByTime() {
        reorder(_alarms.value.indices.sortedWith(compareBy({ _alarms.value[it].hour }, { _alarms.value[it].minute })))
    }

    /** Puts the alarms back in the order they had before the last move or sort. */
    fun undoReorder() {
        val (alarms, ids) = undoSnapshot ?: return
        undoSnapshot = null
        _canUndo.value = false
        _alarms.value = alarms
        _ids.value = ids
        changes.update(alarms)
        persistDraft(alarms)
    }

    // Compares the alarms with the ones last read from, or sent to, the watch.
    private val changes = ChangeTracker<List<Alarm>>(ComponentId.ALARMS, sessionManager)

    /** True while the alarms differ from what is on the watch. */
    val isModified: StateFlow<Boolean> = sessionManager.isPendingSaveFlow(ComponentId.ALARMS)
        .stateIn(viewModelScope, SharingStarted.Eagerly, sessionManager.isPendingSave(ComponentId.ALARMS))

    // One-time error messages for the screen to show as a snackbar. A SharedFlow fires once
    // per failure, unlike a StateFlow, which would replay the last message on recomposition.
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var eventSubscription: AutoCloseable? = null

    init {
        loadAlarms()
        setupEventSubscription()
    }

    private fun setupEventSubscription() {
        eventSubscription = ProgressEvents.subscribe(
            arrayOf(
                EventAction("AlarmsUpdated") {
                    val payload = ProgressEvents.getPayload("AlarmsUpdated") as? AlarmsWritten
                    if (payload != null) {
                        setAlarms(payload.alarms)
                        changes.setBaseline(payload.alarms.toList(), payload.alarms)
                        clearDraft()
                    } else {
                        loadAlarms()
                    }
                }
            )
        )
    }

    override fun onCleared() {
        eventSubscription?.close()
    }

    private fun loadAlarms() = viewModelScope.launch {
        fetchAndApplyAlarms()
    }

    private suspend fun fetchAndApplyAlarms() {
        if (org.avmedia.gshockGoogleSync.session.DemoMode.isDemo(sessionManager.sessionState.value.watch.address)) {
            val demo = listOf(
                Alarm(6, 30, enabled = true, hasHourlyChime = true, name = "Wake up"),
                Alarm(7, 15, enabled = false, hasHourlyChime = true, name = "Gym"),
                Alarm(12, 30, enabled = true, hasHourlyChime = true, name = "Lunch"),
                Alarm(18, 45, enabled = true, hasHourlyChime = true, name = "Evening walk"),
                Alarm(22, 30, enabled = false, hasHourlyChime = true, name = "Sleep"),
            )
            setAlarms(demo)
            changes.setBaseline(demo.toList(), demo)
            return
        }
        runCatching {
            alarmNameStorage.load()

            val alarmsFromWatch = api.getAlarms()
                .take(watchFeatureManager.getAlarmCount())
                .mapIndexed { index, alarm ->
                    // Use AlarmNameStorage to get the name
                    val name = alarmNameStorage.get(index)
                    alarm.copy(name = name)
                }

            val newAlarms = if (watchFeatureManager.isFeatureSupported("alarms.chime")) {
                val settings = api.getSettings()
                alarmsFromWatch.mapIndexed { index, alarm ->
                    if (index == 0) alarm.copy(hasHourlyChime = settings.hourlyChime)
                    else alarm
                }
            } else {
                alarmsFromWatch
            }

            setAlarms(newAlarms)
            changes.setBaseline(newAlarms.toList(), newAlarms)
            restoreDraft(newAlarms)
            ProgressEvents.onNext("Alarms Loaded")
        }.onFailure {
            _loading.value = false
            sessionManager.onError()
        }
    }

    private fun draftKey(): String? = sessionManager.sessionState.value.watch.address
        .takeIf { it.isNotBlank() }
        ?.let { "AlarmDraft:${it.uppercase(Locale.ROOT)}" }

    private fun restoreDraft(watchAlarms: List<Alarm>) {
        val key = draftKey() ?: return
        val saved = AlarmDraft.load(appContext, key) ?: return
        val draft = AlarmDraft.decode(saved, watchAlarms.size)
        if (draft == null || draft == watchAlarms) {
            AlarmDraft.clear(appContext, key)
            return
        }
        _alarms.value = draft
        changes.update(draft)
    }

    private fun persistDraft(alarms: List<Alarm>) {
        val baseline = changes.baseline() ?: return
        val key = draftKey() ?: return
        if (alarms == baseline) AlarmDraft.clear(appContext, key)
        else AlarmDraft.save(appContext, key, alarms)
    }

    private fun clearDraft() {
        draftKey()?.let { AlarmDraft.clear(appContext, it) }
    }

    private fun updateAlarm(index: Int, transform: (Alarm) -> Alarm) {
        // A later edit makes Undo of an earlier reorder ambiguous, so it is dropped.
        undoSnapshot = null
        _canUndo.value = false
        _alarms.update { currentAlarms ->
            currentAlarms.mapIndexed { i, alarm ->
                if (i == index) transform(alarm) else alarm
            }
        }
        changes.update(_alarms.value)
        persistDraft(_alarms.value)
    }

    /**
     * Toggles the enabled state of an alarm at the specified index.
     *
     * @param index The index of the alarm in the list.
     * @param isEnabled The new enabled state.
     */
    fun toggleAlarm(index: Int, isEnabled: Boolean) =
        updateAlarm(index) { it.copy(enabled = isEnabled) }

    /**
     * Updates the time for a specific alarm.
     *
     * Note: When the time is changed, the alarm name is set to null to indicate
     * that it has been manually edited and may need its name cleared or updated.
     *
     * @param index The index of the alarm.
     * @param hours The new hour (0-23).
     * @param minutes The new minute (0-59).
     */
    fun onTimeChanged(index: Int, hours: Int, minutes: Int) {
        // When the time is changed, the UI state is updated, setting the name to null
        // to signify it has been manually edited.
        updateAlarm(index) { it.copy(hour = hours, minute = minutes, name = null) }
    }

    /**
     * Toggles the hourly chime setting (Hourly Signal) for the watch.
     * This is typically associated with the first alarm slot on some models.
     *
     * @param enabled The new state of the hourly chime.
     */
    fun toggleHourlyChime(enabled: Boolean) =
        updateAlarm(0) { it.copy(hasHourlyChime = enabled) }

    /**
     * Sends the current state of all alarms to the watch via
     * [ActionContainer.SetAlarmAction.runWithAlarms], under RunEnvironment.DIRECT_INVOCATION.
     *
     * This process involves:
     * 1. Normalizing any manually-edited (null-named) alarms to an empty name.
     * 2. Handing the exact list to SetAlarmAction, which persists names to
     *    AlarmNameStorage, writes alarms and the hourly chime setting when supported,
     *    reads back confirmed state, and emits "AlarmsUpdated".
     * 3. Emitting an error message on [events] if the send failed. Success is silent: the Send
     *    button simply becomes disabled again.
     */
    fun sendAlarmsToWatch() {
        // Disable the Send button right away; it is re-enabled below only if the send fails.
        val previousBaseline = changes.baseline()
        changes.setBaseline(_alarms.value, _alarms.value)
        viewModelScope.launch {
            // Before sending, process the alarms to handle null names.
            val alarmsToSend = _alarms.value.map { alarm ->
                if (alarm.name == null) alarm.copy(name = "") else alarm
            }

            val setAlarmAction = actionContainer.getAction(ActionContainer.SetAlarmAction::class.java)
            if (!setAlarmAction.shouldRun(ActionContainer.RunEnvironment.DIRECT_INVOCATION)) {
                changes.setBaseline(previousBaseline, _alarms.value)
                _events.emit(appContext.getString(R.string.alarm_send_failed))
                return@launch
            }

            val saved = setAlarmAction.runWithAlarms(
                appContext,
                alarmsToSend,
                updateHourlyChime = watchFeatureManager.isFeatureSupported("alarms.chime"),
            )

            if (!saved) {
                changes.setBaseline(previousBaseline, _alarms.value)
                _events.emit(appContext.getString(R.string.alarm_send_failed))
            }
        }
    }

    /**
     * Sends the enabled alarms from the app to the phone's native Alarm Clock application.
     *
     * This creates an alarm intent for each enabled alarm in the list and starts it.
     * It includes a delay between intents to ensure they are processed correctly.
     */
    fun sendAlarmsToPhone() {
        val days = arrayListOf(
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
        )

        viewModelScope.launch {
            _alarms.value
                .withIndex()
                .filter { it.value.enabled }
                .forEach { (_, alarm) ->
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_MESSAGE, alarm.name)
                        putExtra(AlarmClock.EXTRA_HOUR, alarm.hour)
                        putExtra(AlarmClock.EXTRA_MINUTES, alarm.minute)
                        putExtra(AlarmClock.EXTRA_ALARM_SEARCH_MODE, AlarmClock.ALARM_SEARCH_MODE_TIME)
                        putExtra(AlarmClock.EXTRA_DAYS, days)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }

                    api.preventReconnection()
                    appContext.startActivity(intent)
                    delay(kotlin.time.Duration.parse("1s")) // Wait 1 second before processing the next one
                }
        }
    }
}