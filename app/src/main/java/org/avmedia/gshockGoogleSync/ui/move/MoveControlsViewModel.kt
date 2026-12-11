package org.avmedia.gshockGoogleSync.ui.move

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.avmedia.gshockGoogleSync.ui.watchhealth.WatchSettingsAccess
import org.avmedia.gshockGoogleSync.watchvalues.RawSettings
import org.avmedia.gshockapi.ble.GetSetMode
import org.avmedia.gshockapi.io.BasicHealthFieldsCodec
import org.avmedia.gshockapi.io.HandSetIO
import org.avmedia.gshockapi.io.HandSetIOFunctional
import org.avmedia.gshockapi.io.HeartRateSettingCodec
import org.avmedia.gshockapi.io.IO
import org.avmedia.gshockapi.io.LengthUnit
import org.avmedia.gshockapi.io.LightSettingsCodec
import org.avmedia.gshockapi.io.MoveSettingCodecs
import org.avmedia.gshockapi.io.PhysicalSettingsCodec
import org.avmedia.gshockapi.io.SettingWriteResult
import org.avmedia.gshockapi.WatchInfo
import javax.inject.Inject

data class MoveControlsUi(
    val working: Boolean = false,
    val statusMessage: String = "",
    val watchName: String = WatchInfo.name,
    val bleAlerts: MoveSettingCodecs.BleAlertFlags? = null,
    val bleConnection: MoveSettingCodecs.BleConnectionSettings? = null,
    val hrMode: Int? = null,
    val body: PhysicalSettingsCodec.Body? = null,
    val stepReminder: Boolean? = null,
    val lengthUnit: LengthUnit? = null,
    val autoLight: Boolean? = null,
    val lightDuration: String? = null,
    val buzzerType: Int? = null,
    val inspectedRegisters: Map<Int, String> = emptyMap(),
    /** True once the first read finished: from then on a control whose value is still unknown is not shown. */
    val loaded: Boolean = false,
    /** Whether the watch answered the buzzer (0x4C) and run-ping (0x48) codes; "FF 81" means it does not have them. */
    val hasBuzzer: Boolean = false,
    val hasRunPing: Boolean = false,
    /** Controls the watch took but did not keep (read back unchanged): removed from the screen. */
    val hidden: Set<String> = emptySet(),
)

/** A frame the watch really answered with, not its "FF 81 <code>" = not supported. */
private fun ByteArray?.answered(code: Int): Boolean = this != null && size > 1 && (this[0].toInt() and 0xFF) == code

/**
 * Watch control panel for Move / G-SQUAD and multi-sensor G-SHOCK models.
 * Handles BLE alerts & auto-reconnect (0x11), high-performance interval (0x11),
 * multi-motor hand calibration (0x1A), synchronous buzzer (0x4C), assisted run-mode ping (0x48),
 * HR & body limits (0x41/0x4F/0x43/0x51), and raw on-device register inspection.
 */
@HiltViewModel
class MoveControlsViewModel private constructor(
    private val access: WatchSettingsAccess,
    private val sendRawCmd: (ByteArray) -> Unit,
    private val handWriter: suspend (List<HandSetIOFunctional.HandSetCommand>) -> Boolean,
    private val ioDispatcher: CoroutineDispatcher,
    private val autoRefresh: Boolean,
) : ViewModel() {

    @Inject
    constructor(access: WatchSettingsAccess) : this(
        access = access,
        sendRawCmd = { IO.writeCmd(GetSetMode.SET, it) },
        handWriter = { HandSetIO.write(it) },
        ioDispatcher = Dispatchers.IO,
        autoRefresh = true,
    )

    internal constructor(
        access: WatchSettingsAccess,
        sendRawCmd: (ByteArray) -> Unit,
        handWriter: suspend (List<HandSetIOFunctional.HandSetCommand>) -> Boolean,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(access, sendRawCmd, handWriter, ioDispatcher, autoRefresh = false)

    private val _ui = MutableStateFlow(MoveControlsUi())
    val ui: StateFlow<MoveControlsUi> = _ui.asStateFlow()

    init {
        if (autoRefresh) refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch(ioDispatcher) {
            _ui.update { it.copy(working = true, watchName = WatchInfo.name, statusMessage = "") }
            val bleFrame = access.read(MoveSettingCodecs.BLE_CODE)
            val hrFrame = access.read(HeartRateSettingCodec.CODE)
            val physFrame = access.read(PhysicalSettingsCodec.CODE)
            val basicFrame = access.read(BasicHealthFieldsCodec.CODE)
            val lightFrame = access.read(LightSettingsCodec.CODE)
            val buzzerFrame = access.read(MoveSettingCodecs.SYNCHRONOUS_BUZZER_CODE)
            val runFrame = access.read(MoveSettingCodecs.RUN_LOCATION_CODE)

            _ui.update {
                it.copy(
                    working = false,
                    loaded = true,
                    hasBuzzer = buzzerFrame.answered(MoveSettingCodecs.SYNCHRONOUS_BUZZER_CODE),
                    hasRunPing = runFrame.answered(MoveSettingCodecs.RUN_LOCATION_CODE),
                    watchName = WatchInfo.name,
                    bleAlerts = bleFrame?.let(MoveSettingCodecs::parseBleAlertFlags),
                    bleConnection = bleFrame?.let(MoveSettingCodecs::parseBleConnectionSettings),
                    hrMode = hrFrame?.let(HeartRateSettingCodec::parse)?.mode,
                    body = physFrame?.let(PhysicalSettingsCodec::parseBody),
                    stepReminder = basicFrame?.let(BasicHealthFieldsCodec::parse)?.stepReminder,
                    lengthUnit = basicFrame?.let(BasicHealthFieldsCodec::parse)?.unit,
                    autoLight = lightFrame?.let(LightSettingsCodec::autoLight),
                    lightDuration = lightFrame?.let(LightSettingsCodec::duration),
                    buzzerType = buzzerFrame?.let(MoveSettingCodecs::parseSynchronousBuzzerType),
                    statusMessage = if (bleFrame == null && hrFrame == null && physFrame == null) {
                        "Connect your watch to read live registers."
                    } else {
                        "Loaded live watch configuration."
                    },
                )
            }
        }
    }

    fun setBleAutoReconnect(enabled: Boolean) {
        updateBle(MoveSettingCodecs.BLE_RECONNECT_BYTES, KEY_RECONNECT) {
            MoveSettingCodecs.withBleAutoReconnectEnabled(it, enabled)
        }
    }

    fun setBleReconnectTime(hour: Int, minute: Int) {
        updateBle(MoveSettingCodecs.BLE_RECONNECT_BYTES, KEY_RECONNECT) {
            MoveSettingCodecs.withBleAutoReconnectTime(it, hour, minute)
        }
    }

    fun setBleHighPerformance(enabled: Boolean) {
        updateBle(MoveSettingCodecs.BLE_PERF_BYTES, KEY_FAST_SYNC) {
            MoveSettingCodecs.withBleHighPerformanceMode(it, enabled)
        }
    }

    fun setBleCallAlert(level: Int) {
        updateBle(MoveSettingCodecs.BLE_FLAG_BYTE_1, KEY_ALERTS) {
            MoveSettingCodecs.withBleCallAlert(it, level)
        }
    }

    fun setBleMailAlert(level: Int) {
        updateBle(MoveSettingCodecs.BLE_FLAG_BYTE_1, KEY_ALERTS) {
            MoveSettingCodecs.withBleMailAlert(it, level)
        }
    }

    fun setBleSnsAlert(level: Int) {
        updateBle(MoveSettingCodecs.BLE_FLAG_BYTE_3, KEY_ALERTS) {
            MoveSettingCodecs.withBleSnsAlert(it, level)
        }
    }

    fun setBleVibration(strength: Int) {
        updateBle(MoveSettingCodecs.BLE_FLAG_BYTE_4, KEY_ALERTS) {
            MoveSettingCodecs.withBleAlertVibration(it, strength)
        }
    }

    fun setHrMode(mode: Int) {
        updateCode(HeartRateSettingCodec.CODE, HeartRateSettingCodec.MODE_BYTES, KEY_HR) {
            HeartRateSettingCodec.withMode(it, mode)
        }
    }

    fun setStepReminder(enabled: Boolean) {
        updateCode(BasicHealthFieldsCodec.CODE, BasicHealthFieldsCodec.FLAGS_BYTES, KEY_STEP_REMINDER) {
            BasicHealthFieldsCodec.withStepReminder(it, enabled)
        }
    }

    fun setLengthUnit(unit: LengthUnit) {
        updateCode(BasicHealthFieldsCodec.CODE, BasicHealthFieldsCodec.FLAGS_BYTES, KEY_UNIT) {
            BasicHealthFieldsCodec.withUnit(it, unit)
        }
    }

    fun setAutoLight(enabled: Boolean) {
        updateCode(LightSettingsCodec.CODE, LightSettingsCodec.AUTO_LIGHT_BYTES, KEY_AUTO_LIGHT) {
            LightSettingsCodec.withAutoLight(it, enabled)
        }
    }

    fun startSynchronousBuzzer(type: Int = 0) {
        val frame = MoveSettingCodecs.encodeSynchronousBuzzerStart(type)
        sendRawCmd(frame)
        _ui.update { it.copy(statusMessage = "Sent 0x4C buzzer start (type=$type).") }
    }

    fun stopSynchronousBuzzer(type: Int = 0) {
        val frame = MoveSettingCodecs.encodeSynchronousBuzzerStop(type)
        sendRawCmd(frame)
        _ui.update { it.copy(statusMessage = "Sent 0x4C buzzer stop (type=$type).") }
    }

    fun pushRunLocationPing(tenthsKm: Int) {
        val frame = MoveSettingCodecs.encodeRunModeLocation(command = 1, value = tenthsKm.coerceIn(0, 65000))
        sendRawCmd(frame)
        _ui.update { it.copy(statusMessage = "Sent 0x48 run distance telemetry (${tenthsKm / 10.0} km).") }
    }

    fun adjustHandMotor(motor: Int, commandId: Int, counter: Int) {
        viewModelScope.launch(ioDispatcher) {
            _ui.update { it.copy(working = true) }
            val cmd = HandSetIOFunctional.HandSetCommand(
                commandId = commandId.coerceIn(0, 15),
                motor = motor.coerceIn(0, 3),
                counter = counter.coerceIn(0, 0xFFFFFF),
            )
            val ok = runCatching { handWriter(listOf(cmd)) }.getOrDefault(false)
            _ui.update {
                it.copy(
                    working = false,
                    statusMessage = if (ok) {
                        "Hand motor $motor command ($commandId, steps=$counter) confirmed."
                    } else {
                        "Sent 0x1A hand command directly or watch did not confirm."
                    },
                )
            }
        }
    }

    fun sendHandAdjustFallback(motor: Int, commandId: Int, counter: Int) {
        val frame = HandSetIOFunctional.encodeCommands(
            listOf(HandSetIOFunctional.HandSetCommand(commandId, motor, counter)),
        )
        sendRawCmd(frame)
        _ui.update { it.copy(statusMessage = "Dispatched raw 0x1A hand frame (motor=$motor).") }
    }

    fun inspectMoveRegisters() {
        // Every readable code of the command table that needs no option byte (those with options are refused and only add waits).
        val moveCodes = org.avmedia.gshockapi.casio.CommandTable.specs
            .filter { s -> s.read?.let { it.options.first == 0 || it.fixedOption != null } == true }
            .map { it.code }
        viewModelScope.launch(ioDispatcher) {
            _ui.update { it.copy(working = true, statusMessage = "Reading Move register map...") }
            val out = LinkedHashMap<Int, String>()
            moveCodes.forEach { code ->
                val frame = access.read(code)
                if (frame != null) {
                    out[code] = frame.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
                }
            }
            _ui.update {
                it.copy(
                    working = false,
                    inspectedRegisters = out,
                    statusMessage = "Read ${out.size} of ${moveCodes.size} registers.",
                )
            }
        }
    }

    fun cachedRawHex(): Map<String, String> = RawSettings.shared.values()

    private fun updateBle(touched: Set<Int>, key: String, transform: (ByteArray) -> ByteArray?) {
        updateCode(MoveSettingCodecs.BLE_CODE, touched, key, transform)
    }

    /**
     * Writes one change and reads it back. When the watch answers but did not keep the change (the GBD-200 ignores the
     * Move alert bits, for example), [key]'s control is removed from the screen instead of looking like it works.
     */
    private fun updateCode(
        code: Int,
        touched: Set<Int>,
        key: String,
        transform: (ByteArray) -> ByteArray?,
    ) {
        viewModelScope.launch(ioDispatcher) {
            _ui.update { it.copy(working = true) }
            val result = access.update(code, touched, change = transform)
            val ignored = result is SettingWriteResult.Failed && !result.message.contains("Try again")
            val msg = when (result) {
                SettingWriteResult.Done -> "Saved on the watch."
                SettingWriteResult.Written -> "Sent. The watch did not confirm it."
                SettingWriteResult.Unchanged -> "Already set."
                is SettingWriteResult.Failed -> if (ignored) "Your watch does not support this, so it was removed." else result.message
            }
            if (ignored) _ui.update { it.copy(hidden = it.hidden + key) }
            refreshAfterWrite(msg)
        }
    }

    companion object {
        const val KEY_RECONNECT = "reconnect"
        const val KEY_FAST_SYNC = "fast_sync"
        const val KEY_ALERTS = "alerts"
        const val KEY_HR = "hr"
        const val KEY_STEP_REMINDER = "step_reminder"
        const val KEY_UNIT = "unit"
        const val KEY_AUTO_LIGHT = "auto_light"
    }

    private suspend fun refreshAfterWrite(msg: String) {
        val bleFrame = access.read(MoveSettingCodecs.BLE_CODE)
        val hrFrame = access.read(HeartRateSettingCodec.CODE)
        val basicFrame = access.read(BasicHealthFieldsCodec.CODE)
        val lightFrame = access.read(LightSettingsCodec.CODE)
        _ui.update {
            it.copy(
                working = false,
                bleAlerts = bleFrame?.let(MoveSettingCodecs::parseBleAlertFlags) ?: it.bleAlerts,
                bleConnection = bleFrame?.let(MoveSettingCodecs::parseBleConnectionSettings) ?: it.bleConnection,
                hrMode = hrFrame?.let(HeartRateSettingCodec::parse)?.mode ?: it.hrMode,
                stepReminder = basicFrame?.let(BasicHealthFieldsCodec::parse)?.stepReminder ?: it.stepReminder,
                lengthUnit = basicFrame?.let(BasicHealthFieldsCodec::parse)?.unit ?: it.lengthUnit,
                autoLight = lightFrame?.let(LightSettingsCodec::autoLight) ?: it.autoLight,
                statusMessage = msg,
            )
        }
    }
}
