package org.avmedia.gshockGoogleSync.ui.time

import org.avmedia.gshockGoogleSync.theme.card
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import AppText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.InfoButton

@Composable
fun WatchNameView(
    modifier: Modifier = Modifier,
    timeModel: TimeViewModel = hiltViewModel()
) {
    val state by timeModel.state.collectAsState()

    AppCard(
        modifier = modifier,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(40.dp.card()),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            WatchHero(state)
        }
    }
}

/**
 * The voice command controls as their own card: how it is explained, whether the answers are spoken in full (Verbose),
 * and the microphone. Shown only when the watch supports voice commands.
 */
@Composable
fun VoiceCommandCard(
    modifier: Modifier = Modifier,
    timeModel: TimeViewModel = hiltViewModel()
) {
    val state by timeModel.state.collectAsState()
    if (!state.isVoiceCommandSupported) return
    AppCard(
        modifier = modifier,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(40.dp.card()),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
            // Title, its help, and the microphone as the one obvious action.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Voice commands", style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        InfoButton(
                            infoText = stringResource(id = R.string.voice_command_info),
                            dialogTitle = stringResource(id = R.string.voice_command_info_title),
                            iconSize = 20.dp,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                    Text(
                        if (state.isListening) "Listening..." else "Tap the mic and speak",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    VoiceCommandTrigger(
                        isListening = state.isListening,
                        onClick = { timeModel.onAction(TimeAction.StartVoiceCommand) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            // The Verbose setting on its own line, with its meaning, so nothing crowds the title.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Verbose", style = MaterialTheme.typography.titleMedium)
                    Text("Speak the answers in full", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = state.isVoiceVerbose,
                    onCheckedChange = { timeModel.onAction(TimeAction.SetVoiceVerbose(it)) },
                )
            }
        }
    }
}

@Composable
fun WatchName(
    modifier: Modifier = Modifier,
    text: String
) {
    AppText(
        text = text.replace(Regex("(CASIO)"), "$1\n"),
        // text = "Watch Connected",
        fontSize = 48.sp,
        textAlign = TextAlign.Center, // Center-aligns each line
        modifier = modifier
            .fillMaxWidth()
            .wrapContentWidth(Alignment.CenterHorizontally)
    )
}

@Composable
fun VoiceCommandTrigger(
    modifier: Modifier = Modifier,
    isListening: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isListening) {
            CircularProgressIndicator(
                modifier = Modifier.size(32.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.error
            )
        }
        Icon(
            painter = painterResource(id = R.drawable.voice_assist),
            contentDescription = "Voice Command",
            modifier = Modifier.size(24.dp),
            tint = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        )
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewWatchName() {
    WatchNameView(Modifier)
}



/** The watch at a glance: its picture, name, connection, battery and temperature. */
@Composable
private fun WatchHero(state: TimeState, extra: @Composable () -> Unit = {}) {
    val watchFeatureManager = org.avmedia.gshockGoogleSync.ui.common.LocalWatchFeatureManager.current
    val name = state.watchName.ifBlank { "No watch" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 28.dp, end = 12.dp, top = 24.dp, bottom = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            )
            // The GBD-200's battery scale is unconfirmed (the watch sends a raw step 0..6): hidden until it is decoded.
            val steps = "GBD-200" in name
            if (!steps) Row(
                modifier = Modifier.padding(top = 20.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = if (steps) "${(state.batteryLevel * 6 + 50) / 100}" else "${state.batteryLevel}",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = if (state.batteryLevel in 1..19) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (steps) "of 6 battery steps" else "% battery",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!steps) androidx.compose.material3.LinearProgressIndicator(
                progress = { state.batteryLevel / 100f },
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth(0.85f).height(8.dp),
                color = if (state.batteryLevel in 1..19) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            if (watchFeatureManager.isFeatureSupported("time.temperature")) {
                Text(
                    text = "${state.temperature}\u00B0C on the wrist",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 14.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            extra()
        }
        val picture = org.avmedia.gshockGoogleSync.ui.others.watchImageResId(name)
        if (picture == org.avmedia.gshockGoogleSync.R.drawable.gbd_200) {
            org.avmedia.gshockGoogleSync.ui.others.GbdWatch(
                Modifier.height(190.dp).padding(top = 28.dp),
                connected = true,
                screen = org.avmedia.gshockGoogleSync.ui.others.rememberGbdCycle().value,
            )
        } else androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(picture),
            contentDescription = name,
            modifier = Modifier.height(190.dp).padding(top = 28.dp),
        )
    }
}
