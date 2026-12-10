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
)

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

            _ui.update {
                it.copy(
                    working = false,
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
        updateBle(MoveSettingCodecs.BLE_RECONNECT_BYTES) {
            MoveSettingCodecs.withBleAutoReconnectEnabled(it, enabled)
        }
    }

    fun setBleReconnectTime(hour: Int, minute: Int) {
        updateBle(MoveSettingCodecs.BLE_RECONNECT_BYTES) {
            MoveSettingCodecs.withBleAutoReconnectTime(it, hour, minute)
        }
    }

    fun setBleHighPerformance(enabled: Boolean) {
        updateBle(MoveSettingCodecs.BLE_PERF_BYTES) {
            MoveSettingCodecs.withBleHighPerformanceMode(it, enabled)
        }
    }

    fun setBleCallAlert(level: Int) {
        updateBle(MoveSettingCodecs.BLE_FLAG_BYTE_1) {
            MoveSettingCodecs.withBleCallAlert(it, level)
        }
    }

    fun setBleMailAlert(level: Int) {
        updateBle(MoveSettingCodecs.BLE_FLAG_BYTE_1) {
            MoveSettingCodecs.withBleMailAlert(it, level)
        }
    }

    fun setBleSnsAlert(level: Int) {
        updateBle(MoveSettingCodecs.BLE_FLAG_BYTE_3) {
            MoveSettingCodecs.withBleSnsAlert(it, level)
        }
    }

    fun setBleVibration(strength: Int) {
        updateBle(MoveSettingCodecs.BLE_FLAG_BYTE_4) {
            MoveSettingCodecs.withBleAlertVibration(it, strength)
        }
    }

    fun setHrMode(mode: Int) {
        updateCode(HeartRateSettingCodec.CODE, HeartRateSettingCodec.MODE_BYTES) {
            HeartRateSettingCodec.withMode(it, mode)
        }
    }

    fun setStepReminder(enabled: Boolean) {
        updateCode(BasicHealthFieldsCodec.CODE, BasicHealthFieldsCodec.FLAGS_BYTES) {
            BasicHealthFieldsCodec.withStepReminder(it, enabled)
        }
    }

    fun setLengthUnit(unit: LengthUnit) {
        updateCode(BasicHealthFieldsCodec.CODE, BasicHealthFieldsCodec.FLAGS_BYTES) {
            BasicHealthFieldsCodec.withUnit(it, unit)
        }
    }

    fun setAutoLight(enabled: Boolean) {
        updateCode(LightSettingsCodec.CODE, LightSettingsCodec.AUTO_LIGHT_BYTES) {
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
        val moveCodes = listOf(0x11, 0x1A, 0x20, 0x2E, 0x35, 0x37, 0x38, 0x3D, 0x3E, 0x40, 0x48, 0x4A, 0x4C, 0x52, 0x54, 0x55, 0x58, 0x59, 0x80, 0x82, 0x83, 0x84)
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

    private fun updateBle(touched: Set<Int>, transform: (ByteArray) -> ByteArray?) {
        updateCode(MoveSettingCodecs.BLE_CODE, touched, transform)
    }

    private fun updateCode(
        code: Int,
        touched: Set<Int>,
        transform: (ByteArray) -> ByteArray?,
    ) {
        viewModelScope.launch(ioDispatcher) {
            _ui.update { it.copy(working = true) }
            val result = access.update(code, touched, change = transform)
            val msg = when (result) {
                SettingWriteResult.Done -> "Saved 0x%02X to watch.".format(code)
                SettingWriteResult.Written -> "Sent 0x%02X to watch (read-back skipped).".format(code)
                SettingWriteResult.Unchanged -> "Already matches watch (0x%02X).".format(code)
                is SettingWriteResult.Failed -> result.message
            }
            refreshAfterWrite(msg)
        }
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
