package org.avmedia.gshockGoogleSync.ui.time

import org.avmedia.gshockGoogleSync.ui.common.pressClickable
import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Icon
import org.avmedia.gshockGoogleSync.ui.common.IconButton
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.theme.GShockSmartSyncTheme
import org.avmedia.gshockGoogleSync.ui.common.ScreenTitle
import org.avmedia.gshockGoogleSync.ui.common.WatchFeature

@Composable
fun TimeScreen(
    onOpenWatchList: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
    timeViewModel: TimeViewModel = hiltViewModel(),
) {
    val state by timeViewModel.state.collectAsState()

    GShockSmartSyncTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp),
            ) {
                // Order: who and which watch, the two main actions, the world clock, then what is set on the watch.
                TimeTitleRow(onOpenWatchList, onOpenProfile)

                // The stored values are on screen; the watch's come in the background. Until the watch confirmed
                // them they stay marked (and dimmed): "updating" while it is asked, else their age.
                val mark = HomeSnapshotStore.mark(state, System.currentTimeMillis())
                val status = when {
                    mark == null -> null
                    state.updating -> stringResource(id = R.string.updating)
                    else -> mark.replaceFirstChar { it.uppercase() }
                }
                val dim = Modifier.alpha(if (state.fromStore) STORED_ALPHA else 1f)

                // The World clock's 12h/24h choice also sets how the last time sync is written.
                val context = androidx.compose.ui.platform.LocalContext.current
                val is24 = androidx.compose.runtime.saveable.rememberSaveable {
                    androidx.compose.runtime.mutableStateOf(android.text.format.DateFormat.is24HourFormat(context))
                }

                WatchNameView(
                    modifier = dim.fillMaxWidth(), status = status, onClick = onOpenProfile, is24 = is24.value,
                    onSyncTime = { timeViewModel.onAction(TimeAction.SendTimeToWatch) },
                )

                HomeHero(onNavigate = onNavigate)

                WorldClockView(Modifier.fillMaxWidth(), is24 = is24.value, onIs24 = { is24.value = it })

                WeatherCard(Modifier.fillMaxWidth())

                HomeSectionTitle("On the watch")
                LocalTimeView(Modifier.fillMaxWidth())

                WatchFeature(id = "time.timer") {
                    TimerView(modifier = dim.fillMaxWidth())
                }

                WatchInfoView(modifier = dim.fillMaxWidth())

                VoiceCommandCard(modifier = dim.fillMaxWidth())
                org.avmedia.gshockGoogleSync.ui.common.BottomInsetSpacer()

            }
        }
    }
}

/** How stored values not yet confirmed by the watch are drawn. */
private const val STORED_ALPHA = 0.55f

/** The title row of the Time tab: the watch list button top left ("Watches"), the title in the middle. */
@Composable
internal fun TimeTitleRow(onOpenWatchList: () -> Unit, onOpenProfile: () -> Unit = {}) {
    Box(modifier = Modifier.fillMaxWidth()) {
        val hour = java.time.LocalTime.now().hour
        val greeting = when (hour) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; in 17..21 -> "Good evening"; else -> "Good night" }
        // The name lives in ProfilePrefs, which is only read when Profile opens: read it here too.
        org.avmedia.gshockGoogleSync.ui.profile.ProfilePrefs.load(androidx.compose.ui.platform.LocalContext.current)
        val who = org.avmedia.gshockGoogleSync.ui.profile.ProfilePrefs.name.trim().substringBefore(' ')
        val today = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM"))
        // Same size and inset as the other tabs' titles (Health, Alarms...); the date on a second, quieter line.
        androidx.compose.foundation.layout.Column(Modifier.align(Alignment.CenterStart).padding(start = 18.dp, top = 20.dp, bottom = 12.dp, end = 110.dp)) {
            androidx.compose.material3.Text(
                // The name on its own line, so a long greeting never cuts it off.
                if (who.isBlank()) greeting else "$greeting,\n$who",
                style = MaterialTheme.typography.headlineMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            androidx.compose.material3.Text(today, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
        ) {
            androidx.compose.material3.FilledTonalIconButton(onClick = onOpenWatchList, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Sym.Watch,
                    contentDescription = stringResource(id = R.string.watches),
                    modifier = Modifier.size(22.dp),
                )
            }
            org.avmedia.gshockGoogleSync.ui.profile.ProfileAvatar(
                size = 48.dp,
                modifier = Modifier.pressClickable(onClick = onOpenProfile).semantics {
                    role = androidx.compose.ui.semantics.Role.Button
                    contentDescription = "Profile"
                },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewTimeScreen() {
    TimeScreen()
}
