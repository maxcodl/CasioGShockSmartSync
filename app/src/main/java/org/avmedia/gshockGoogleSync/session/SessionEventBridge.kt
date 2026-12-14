package org.avmedia.gshockGoogleSync.session

import android.bluetooth.BluetoothDevice
import org.avmedia.gshockapi.EventAction
import org.avmedia.gshockapi.ProgressEvents
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single process-scoped bridge that registers ONCE at app launch to observe low-level [ProgressEvents]
 * and translate connection events into high-level [SessionManager] actions.
 */
@Singleton
class SessionEventBridge @Inject constructor(
    private val sessionManager: SessionManager,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    private val repository: org.avmedia.gshockGoogleSync.di.GShockRepository,
) {
    private var subscription: AutoCloseable? = null
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)

    /**
     * GBD-200: the watch sends only today and the hours not yet synced, and drops them once sent; its week and month
     * screens cannot be read. So every connection reads and stores the steps, as the Casio app does, opened or not.
     */
    private fun recordStepsInBackground() {
        if (org.avmedia.gshockapi.WatchInfo.model != org.avmedia.gshockapi.WatchInfo.WatchModel.GBD_200) return
        scope.launch {
            kotlinx.coroutines.delay(8_000) // let the connection setup finish first
            runCatching { repository.getStepCount() }
                .onSuccess { read ->
                    if (org.avmedia.gshockGoogleSync.ui.health.hasNoStepData(read)) return@onSuccess
                    org.avmedia.gshockGoogleSync.ui.health.StepSession.store(read)
                    org.avmedia.gshockGoogleSync.history.HistoryStore.record(context, read)
                    Timber.i("Background step read stored: ${read.currentDaySteps} steps")
                }
                .onFailure { Timber.w(it, "Background step read failed") }
        }
    }

    fun setupEventBridge() {
        if (subscription != null) return
        Timber.i("Setting up SessionEventBridge")
        val eventActions = arrayOf(
            EventAction("ConnectionStarted") {
                sessionManager.onConnecting()
            },
            EventAction("DeviceName") {
                (ProgressEvents.getPayload("DeviceName") as? String)
                    ?.takeIf { it.isNotBlank() }
                    ?.let(sessionManager::onDeviceName)
            },
            EventAction("DeviceAddress") {
                (ProgressEvents.getPayload("DeviceAddress") as? String)
                    ?.takeIf { it.isNotBlank() }
                    ?.let(sessionManager::onDeviceAddress)
            },
            EventAction("ConnectionSetupComplete") {
                val device = ProgressEvents.getPayload("ConnectionSetupComplete") as? BluetoothDevice
                sessionManager.onSetupComplete(device)
            },
            EventAction("WatchInitializationCompleted") {
                sessionManager.onConnected()
                recordStepsInBackground()
            },
            EventAction("Disconnect") {
                val device = ProgressEvents.getPayload("Disconnect") as? BluetoothDevice
                sessionManager.onDisconnected(device, "Watch Disconnected")
            },
            EventAction("ConnectionFailed") {
                sessionManager.onDisconnected(reason = "Connection Failed")
            },
            EventAction("ApiError") {
                val errorMsg = ProgressEvents.getPayload("ApiError")?.toString() ?: "API Error"
                sessionManager.onApiError(errorMsg)
            },
            // The watch's own "Phone finder": either ring the phone, or run the Actions tab when enabled.
            EventAction("FindPhone") {
                handleFindPhoneEvent(
                    triggerActions = org.avmedia.gshockGoogleSync.utils.LocalDataStorage.getFindPhoneTriggersActions(context),
                    onRunActions = { sessionManager.onRunActionsRequested() },
                    onRingPhone = { org.avmedia.gshockGoogleSync.ui.actions.PhoneFinder.ring(context, sessionManager.activeSession) },
                )
            },
            EventAction("FindPhoneStop") {
                org.avmedia.gshockGoogleSync.ui.actions.PhoneFinder.stop(context)
            },
            EventAction("RunActions") {
                sessionManager.onRunActionsRequested()
            },
            EventAction("Error") {
                // A blank reason means "use the default message"; the UI layer owns that text.
                val errorMsg = ProgressEvents.getPayload("Error") as? String ?: ""
                sessionManager.onError(errorMsg)
            }
        )

        subscription = ProgressEvents.subscribe(eventActions)
    }

    companion object {
        /** Routes watch Find Phone (0x0A 02) to Actions when configured, otherwise rings this phone. */
        internal fun handleFindPhoneEvent(
            triggerActions: Boolean,
            onRunActions: () -> Unit,
            onRingPhone: () -> Unit,
        ) {
            if (triggerActions) {
                Timber.i("Watch Find Phone -> running Actions")
                onRunActions()
            } else {
                onRingPhone()
            }
        }
    }
}