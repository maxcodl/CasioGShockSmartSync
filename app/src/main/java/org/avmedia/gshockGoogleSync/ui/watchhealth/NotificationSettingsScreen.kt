package org.avmedia.gshockGoogleSync.ui.watchhealth

import AppSwitch
import AppText
import AppTextLarge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.ButtonData
import org.avmedia.gshockGoogleSync.ui.common.ButtonsRow
import org.avmedia.gshockGoogleSync.ui.common.AppSubScreen
import org.avmedia.gshockapi.io.NotificationSoundCodec

private enum class Picker { Pattern, Language, OffAtNight }

/** Sound and vibration mode, per-event switches and the sound pattern (0x42); language and off at night (0x3D). */
@Composable
fun NotificationSettingsScreen(
    onBack: () -> Unit,
    viewModel: NotificationSettingsViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsState()
    NotificationSettingsContent(ui, onBack, viewModel)
}

@Composable
internal fun NotificationSettingsContent(
    ui: NotificationSettingsUi,
    onBack: () -> Unit,
    viewModel: NotificationSettingsViewModel,
) {
    var picker by remember { mutableStateOf<Picker?>(null) }
    val can = !ui.working
    val s = ui.sounds
    AppSubScreen(title = "Notification settings", onBack = onBack) {
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).fillMaxWidth()) {
            // Laid out like Settings: a short intro, then section headers over grouped cards.
            Text(
                NOTIFICATION_SOUNDS_INTRO,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
            val status = if (ui.working) "Talking to the watch..." else ui.message
            if (status != null) Text(
                status,
                style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
            org.avmedia.gshockGoogleSync.ui.common.SettingsSection(org.avmedia.gshockGoogleSync.ui.common.Sym.VolumeUp, "Sound and vibration") {
                ModeRow("Sound", s?.soundMode, can && s != null, viewModel::setSoundMode)
                ModeRow("Vibration", s?.vibrationMode, can && s != null, viewModel::setVibrationMode)
                // The GBX-H5600 sends no pattern byte: the row is hidden then (a read that failed still shows "-").
                if (s == null || s.pattern != null) {
                    ValueRow("Sound pattern", s?.pattern?.let { NotificationSoundCodec.PATTERNS[it] } ?: "-", can && s != null) { picker = Picker.Pattern }
                }
            }
            val soundCustom = s?.soundMode == NotificationSoundCodec.CUSTOM
            val vibrationCustom = s?.vibrationMode == NotificationSoundCodec.CUSTOM
            // Per-event switches only in Custom: in Off or On they do nothing and only looked like "all off".
            if (s != null && (soundCustom || vibrationCustom)) org.avmedia.gshockGoogleSync.ui.common.SettingsSection(org.avmedia.gshockGoogleSync.ui.common.Sym.Tune, "Per event") {
                NotificationSoundCodec.EVENTS.forEachIndexed { event, name ->
                    EventRow(
                        name = name,
                        sound = if (soundCustom) s.soundOn(event) else null,
                        vibration = if (vibrationCustom) s.vibrationOn(event) else null,
                        enabled = can,
                        onSound = { viewModel.setSoundEvent(event, it) },
                        onVibration = { viewModel.setVibrationEvent(event, it) },
                    )
                }
            }
            val m = ui.manager
            if (m != null) org.avmedia.gshockGoogleSync.ui.common.SettingsSection(org.avmedia.gshockGoogleSync.ui.common.Sym.Language, "On the watch") {
                ValueRow("Notification language", NOTIFICATION_LANGUAGES.getOrElse(m.language) { "Mode ${m.language}" }, can) { picker = Picker.Language }
                ValueRow("Off at night", NOTIFICATION_NIGHT_MODES.getOrElse(m.offAtNight) { "Mode ${m.offAtNight}" }, can) { picker = Picker.OffAtNight }
                m.popUpSize?.let { popUp ->
                    ValueRow("Pop-up size", if (popUp == 1) "Large" else "Normal", enabled = false) {}
                }
            }
            org.avmedia.gshockGoogleSync.ui.common.TonalAppButton(
                "Read again", viewModel::refresh,
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp), enabled = can,
            )
            org.avmedia.gshockGoogleSync.ui.common.BottomInsetSpacer()
        }
    }
    val close = { picker = null }
    when (picker) {
        Picker.Pattern -> s?.pattern?.let { current -> ChoiceDialog("Sound pattern", NotificationSoundCodec.PATTERNS, current, { close(); viewModel.setPattern(it) }, close) } ?: Unit
        Picker.Language -> ui.manager?.let { m -> ChoiceDialog("Notification language", NOTIFICATION_LANGUAGES, m.language, { close(); viewModel.setLanguage(it) }, close) } ?: Unit
        Picker.OffAtNight -> ui.manager?.let { m -> ChoiceDialog("Off at night", NOTIFICATION_NIGHT_MODES, m.offAtNight, { close(); viewModel.setOffAtNight(it) }, close) } ?: Unit
        null -> Unit
    }
}

private val NOTIFICATION_LANGUAGES = listOf("Language 0", "Language 1", "Language 2", "Language 3")
private val NOTIFICATION_NIGHT_MODES = listOf("Mode 0", "Mode 1", "Mode 2", "Mode 3")

internal const val NOTIFICATION_SOUNDS_INTRO =
    "How the watch beeps and vibrates for calls, notifications, alerts, timers, the step reminder and the goal."

/** The three modes in the order a person reads them; the values are the watch's (0 off, 2 on, 1 custom). */
internal val MODE_CHOICES = listOf(0 to "Off", 2 to "On", NotificationSoundCodec.CUSTOM to "Custom")

@Composable
private fun ModeRow(title: String, mode: Int?, enabled: Boolean, onChoose: (Int) -> Unit) {
    org.avmedia.gshockGoogleSync.ui.common.ChoiceRow(
        title, MODE_CHOICES.map { it.second }, MODE_CHOICES.indexOfFirst { it.first == mode }, enabled,
    ) { onChoose(MODE_CHOICES[it].first) }
}

/** One event; a null switch is not shown (its mode is not Custom). */
@Composable
private fun EventRow(
    name: String,
    sound: Boolean?,
    vibration: Boolean?,
    enabled: Boolean,
    onSound: (Boolean) -> Unit,
    onVibration: (Boolean) -> Unit,
) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            AppTextLarge(text = name)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (sound != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    AppText(text = "Sound", modifier = Modifier.padding(end = 8.dp))
                    AppSwitch(checked = sound, onCheckedChange = onSound, enabled = enabled)
                }
                if (vibration != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    AppText(text = "Vibration", modifier = Modifier.padding(end = 8.dp))
                    AppSwitch(checked = vibration, onCheckedChange = onVibration, enabled = enabled)
                }
            }
        }
    }
}
