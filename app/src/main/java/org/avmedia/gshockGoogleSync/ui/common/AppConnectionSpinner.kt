package org.avmedia.gshockGoogleSync.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Wait before the "press a watch button" hint appears. The watch wakes its radio only every 20-30 s. */
private const val HINT_AFTER_MS = 5_000L

/**
 * Shows the connection progress when [visible], with what is happening: waiting for the watch's radio
 * (then a hint), or syncing once the link is up ([linkUp]).
 */
@Composable
fun AppConnectionSpinner(visible: Boolean, modifier: Modifier = Modifier, linkUp: Boolean = false) {
    if (!visible) return
    var showHint by remember { mutableStateOf(false) }
    LaunchedEffect(linkUp) {
        showHint = false
        if (!linkUp) {
            delay(HINT_AFTER_MS)
            showHint = true
        }
    }
    AppCard(
        modifier = modifier,
        padding = 8.dp,
        containerColor = Color.Transparent,
        elevation = 0.dp
    ) {
        Column(
            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CircularProgressIndicator()
            Text(
                text = if (linkUp) "Connecting to the watch..." else "Waiting for the watch...",
                style = MaterialTheme.typography.bodyMedium,
            )
            // The connecting screen already tells the user to hold the watch button; a second hint would repeat it.
            if (showHint) {
                Text(
                    text = "The watch wakes up every 20-30 seconds.",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
