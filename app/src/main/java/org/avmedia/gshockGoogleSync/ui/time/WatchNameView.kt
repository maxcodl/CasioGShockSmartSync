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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.InfoButton

/**
 * The watch at a glance on the Time tab: picture, name, a status chip and battery. Tap for the full watch card on
 * Profile. [status] replaces "Connected" while stored values wait for the watch ("Updating...", "5 min ago").
 */
@Composable
fun WatchNameView(
    modifier: Modifier = Modifier,
    status: String? = null,
    onClick: () -> Unit = {},
    is24: Boolean = true,
    onSyncTime: (() -> Unit)? = null,
    timeModel: TimeViewModel = hiltViewModel()
) {
    val state by timeModel.state.collectAsState()
    val c = MaterialTheme.colorScheme
    val features = org.avmedia.gshockGoogleSync.ui.common.LocalWatchFeatureManager.current
    val name = state.watchName.ifBlank { "No watch" }
    val steps = "GBD-200" in name
    val low = state.batteryLevel in 1..19

    AppCard(modifier = modifier, shape = HomeCardShape(), containerColor = c.surfaceContainerHigh) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).semantics {
                role = Role.Button
                contentDescription = "Open watch profile for $name"
            }.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Your watch", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                // Status chip, same look as on Profile.
                Row(
                    Modifier.padding(top = 10.dp).clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if (status == null) c.primary.copy(alpha = 0.15f) else c.surfaceContainerHighest)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (status == null) c.primary else c.onSurfaceVariant))
                    Text(status ?: "Connected", style = MaterialTheme.typography.labelLarge, color = if (status == null) c.primary else c.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp))
                }
                // Battery (the GBD-200 sends steps 0..6) and wrist temperature on one quiet line.
                val battery = when {
                    state.batteryLevel <= 0 -> null
                    steps -> "Battery ~${state.batteryLevel}%"
                    else -> "Battery ${state.batteryLevel}%"
                }
                val temp = if (features.isFeatureSupported("time.temperature")) "${state.temperature}°C" else null
                val line = listOfNotNull(battery, temp).joinToString("  ·  ")
                if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium, color = if (low) c.error else c.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
                val context = androidx.compose.ui.platform.LocalContext.current
                val lastSync = org.avmedia.gshockGoogleSync.utils.LocalDataStorage.getLastTimeSync(context)
                lastSyncLabel(lastSync, System.currentTimeMillis(), is24 = is24)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                }
                // The watch takes the time by itself while connected; this sends it now.
                if (onSyncTime != null) {
                    androidx.compose.material3.FilledTonalButton(
                        onClick = onSyncTime,
                        modifier = Modifier.padding(top = 12.dp).height(40.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    ) {
                        Icon(org.avmedia.gshockGoogleSync.ui.common.Sym.Sync, null, modifier = Modifier.size(18.dp))
                        Text("Sync now", modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            val picture = org.avmedia.gshockGoogleSync.ui.others.watchImageResId(name)
            if (picture == R.drawable.gbd_200) {
                org.avmedia.gshockGoogleSync.ui.others.GbdWatch(
                    Modifier.height(132.dp),
                    connected = true,
                    screen = org.avmedia.gshockGoogleSync.ui.others.rememberGbdCycle().value,
                )
            } else androidx.compose.foundation.Image(painterResource(picture), name, modifier = Modifier.height(132.dp))
        }
    }
}

/** "Last time sync: Today 11:45" ("Today 11:45 AM" in 12h, a date for older syncs); null when the time was never sent. */
internal fun lastSyncLabel(
    syncMs: Long,
    nowMs: Long,
    zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    is24: Boolean = true,
): String? {
    if (syncMs <= 0L) return null
    val sync = java.time.Instant.ofEpochMilli(syncMs).atZone(zone)
    val today = java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    val pattern = if (is24) "HH:mm" else "h:mm a"
    val time = sync.toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern(pattern, java.util.Locale.ENGLISH))
    val day = when (sync.toLocalDate()) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> sync.toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))
    }
    return "Last time sync: $day $time"
}

/** One corner size for every card on the Time tab (follows the Corners setting). */
@Composable
internal fun HomeCardShape() = androidx.compose.foundation.shape.RoundedCornerShape(28.dp.card())

/** A section title on the Time tab, styled like "History" on Health. */
@Composable
internal fun HomeSectionTitle(text: String, modifier: Modifier = Modifier, inset: androidx.compose.ui.unit.Dp = 12.dp, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = inset, end = 6.dp, top = 24.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.weight(1f))
        trailing()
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
        shape = HomeCardShape(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
            // Title, its help, and the microphone as the one obvious action.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        org.avmedia.gshockGoogleSync.ui.common.CardHeader(icon = androidx.compose.ui.graphics.vector.ImageVector.vectorResource(R.drawable.voice_assist),title = "Voice commands")
                        InfoButton(
                            infoText = stringResource(id = R.string.voice_command_info),
                            dialogTitle = stringResource(id = R.string.voice_command_info_title),
                            iconSize = 20.dp,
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



