package org.avmedia.gshockGoogleSync.ui.watchhealth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.avmedia.gshockapi.io.NotificationManagerCodec
import org.avmedia.gshockapi.io.NotificationSoundCodec

data class NotificationSettingsUi(
    val working: Boolean = false,
    val message: String? = null,
    val sounds: NotificationSoundCodec.Setting? = null,
    val manager: NotificationManagerCodec.Setting? = null,
    /** 0x3D index 6: notifications off on the watch (bit 0) and off during an activity (bit 1). */
    val limits: NotificationManagerCodec.Limits? = null,
)

/**
 * The Notification settings screen. Reads 0x42 (sounds/vibration) and 0x3D (language, off switches, pop-up size);
 * every write is read, changed in its decoded fields only, written and read back by [WatchSettingsAccess].
 */
@HiltViewModel
class NotificationSettingsViewModel @Inject constructor(private val access: WatchSettingsAccess) : ViewModel() {
    private val _ui = MutableStateFlow(NotificationSettingsUi())
    val ui: StateFlow<NotificationSettingsUi> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _ui.update { it.copy(working = true) }
            readAll()
            _ui.update { it.copy(working = false) }
        }
    }

    private suspend fun readAll() {
        val sounds = access.read(NotificationSoundCodec.CODE)?.let { NotificationSoundCodec.parse(it) }
        val managerFrame = access.read(NotificationManagerCodec.CODE)
        val manager = managerFrame?.let { NotificationManagerCodec.parse(it) }
        val limits = managerFrame?.let { NotificationManagerCodec.limits(it) }
        _ui.update {
            val failedMessage =
                if (sounds == null && manager == null) {
                    access.explain(NotificationSoundCodec.CODE, NotificationManagerCodec.CODE)
                        ?: "The watch did not answer. Connect the watch and try again."
                } else {
                    it.message
                }
            it.copy(
                sounds = sounds,
                manager = manager,
                limits = limits,
                message = failedMessage,
            )
        }
    }

    fun setSoundMode(mode: Int) = sound("Sound mode", NotificationSoundCodec.MODE_BYTES) { NotificationSoundCodec.withSoundMode(it, mode) }

    fun setVibrationMode(mode: Int) = sound("Vibration mode", NotificationSoundCodec.MODE_BYTES) { NotificationSoundCodec.withVibrationMode(it, mode) }

    fun setSoundEvent(event: Int, on: Boolean) =
        sound(NotificationSoundCodec.EVENTS[event] + " sound", NotificationSoundCodec.SOUND_MASK_BYTES) { NotificationSoundCodec.withSoundEvent(it, event, on) }

    fun setVibrationEvent(event: Int, on: Boolean) =
        sound(NotificationSoundCodec.EVENTS[event] + " vibration", NotificationSoundCodec.VIBRATION_MASK_BYTES) { NotificationSoundCodec.withVibrationEvent(it, event, on) }

    fun setPattern(pattern: Int) = sound("Sound pattern", NotificationSoundCodec.PATTERN_BYTES) { NotificationSoundCodec.withPattern(it, pattern) }

    fun setLanguage(language: Int) =
        managerSetting("Notification language", NotificationManagerCodec.LANGUAGE_BYTES) { NotificationManagerCodec.withLanguage(it, language) }

    private fun sound(what: String, touched: Set<Int>, change: (ByteArray) -> ByteArray?) {
        if (_ui.value.working) return
        viewModelScope.launch {
            _ui.update { it.copy(working = true, message = null) }
            val result = access.update(NotificationSoundCodec.CODE, touched, change)
            readAll()
            _ui.update { it.copy(working = false, message = result.text(what)) }
        }
    }

    private fun managerSetting(what: String, touched: Set<Int>, change: (ByteArray) -> ByteArray?) {
        if (_ui.value.working) return
        viewModelScope.launch {
            _ui.update { it.copy(working = true, message = null) }
            val result = access.update(
                NotificationManagerCodec.CODE,
                touched,
                change,
                expectedBack = NotificationManagerCodec::expectedBack,
            )
            readAll()
            _ui.update { it.copy(working = false, message = result.text(what)) }
        }
    }
}
