package org.avmedia.gshockGoogleSync.ui.settings

import AppText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.avmedia.gshockGoogleSync.notifications.NotificationAccess
import org.avmedia.gshockGoogleSync.ui.common.AppButton
import org.avmedia.gshockGoogleSync.ui.common.AppCard

/**
 * On the watch list: Android's notification access is off while phone notifications are on (after a re-pair, often).
 * Checked again on every resume, so it goes away when the user comes back from Android's settings with access on.
 */
@Composable
fun NotificationAccessBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var warning by remember { mutableStateOf(NotificationAccess.warning(context)) }
    LifecycleResumeEffect(Unit) {
        warning = NotificationAccess.warning(context)
        onPauseOrDispose {}
    }
    val shown = warning ?: return
    NotificationAccessBannerContent(shown, { NotificationAccess.openSettings(context) }, modifier)
}

@Composable
fun NotificationAccessBannerContent(warning: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AppText(warning, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
            AppButton("Open notification access", onOpen, Modifier.fillMaxWidth())
        }
    }
}
