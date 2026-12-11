package org.avmedia.gshockGoogleSync.log

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.avmedia.gshockGoogleSync.utils.LocalDataStorage
import org.avmedia.gshockapi.log.WatchTrafficLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DeveloperLogFilter(val label: String) {
    ALL("All"),
    BUTTONS("Buttons"),
    TX("Sent (TX)"),
    RX("Recv (RX)"),
    FAILED("Failed"),
    LINK("Link"),
}

data class DeveloperTrafficSummary(
    val total: Int,
    val buttons: Int,
    val txOk: Int,
    val txFail: Int,
    val rxOk: Int,
    val rxFail: Int,
)

/**
 * Developer mode toggle and pure helpers for the live Watch Traffic & Button Monitor.
 */
object DeveloperMode {
    private const val PREF_KEY = "DeveloperModeEnabled"

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun load(context: Context) {
        val stored = LocalDataStorage.get(context, PREF_KEY, "false") == "true"
        _enabled.value = stored
        WatchTrafficLog.developerLoggingEnabled = stored
    }

    fun setEnabled(context: Context, on: Boolean) {
        _enabled.value = on
        WatchTrafficLog.developerLoggingEnabled = on
        LocalDataStorage.put(context, PREF_KEY, on.toString())
    }

    fun filterEntries(
        entries: List<WatchTrafficLog.Entry>,
        filter: DeveloperLogFilter,
    ): List<WatchTrafficLog.Entry> =
        entries.asReversed().filter { entry ->
            when (filter) {
                DeveloperLogFilter.ALL -> true
                DeveloperLogFilter.BUTTONS -> entry.direction == WatchTrafficLog.Direction.BUTTON
                DeveloperLogFilter.TX -> entry.direction == WatchTrafficLog.Direction.TX
                DeveloperLogFilter.RX -> entry.direction == WatchTrafficLog.Direction.RX
                DeveloperLogFilter.FAILED -> entry.success == false
                DeveloperLogFilter.LINK -> entry.direction == WatchTrafficLog.Direction.LINK
            }
        }

    fun summarizeEntries(entries: List<WatchTrafficLog.Entry>): DeveloperTrafficSummary {
        var buttons = 0
        var txOk = 0
        var txFail = 0
        var rxOk = 0
        var rxFail = 0
        for (e in entries) {
            when (e.direction) {
                WatchTrafficLog.Direction.BUTTON -> buttons++
                WatchTrafficLog.Direction.TX -> if (e.success == false) txFail++ else if (e.success == true) txOk++
                WatchTrafficLog.Direction.RX -> if (e.success == false) rxFail++ else if (e.success == true) rxOk++
                WatchTrafficLog.Direction.LINK -> Unit
            }
        }
        return DeveloperTrafficSummary(
            total = entries.size,
            buttons = buttons,
            txOk = txOk,
            txFail = txFail,
            rxOk = rxOk,
            rxFail = rxFail,
        )
    }

    fun formatTimestamp(ms: Long): String =
        SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(ms))

    fun formatEntryLine(entry: WatchTrafficLog.Entry): String {
        val status = when (entry.success) {
            true -> "OK"
            false -> "FAIL"
            null -> "INFO"
        }
        val hexPart = if (entry.hex.isNotEmpty()) "\n  HEX: ${entry.hex}" else ""
        return "${formatTimestamp(entry.timestampMs)} [${entry.direction.name} $status] ${entry.label} — ${entry.detail}$hexPart"
    }
}
