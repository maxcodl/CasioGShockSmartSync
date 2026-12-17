package org.avmedia.gshockGoogleSync.ui.settings

import AppText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import org.avmedia.gshockGoogleSync.notifications.AppEntry
import org.avmedia.gshockGoogleSync.notifications.AppIcons
import org.avmedia.gshockGoogleSync.notifications.InstalledApps
import org.avmedia.gshockGoogleSync.ui.common.AppButton
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.watch.AppStores
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.produceState
import androidx.compose.ui.semantics.Role
import org.avmedia.gshockGoogleSync.notifications.InstalledAppsCache
import org.avmedia.gshockGoogleSync.notifications.NotificationAccess
import org.avmedia.gshockGoogleSync.notifications.PhoneNotificationMode
import org.avmedia.gshockGoogleSync.watch.CurrentWatch
import org.avmedia.gshockapi.WatchInfo

/**
 * "Phone notifications on the watch" for the connected watch: All apps (upstream's behaviour, the default), Only selected
 * apps, or Off. Each watch has its own choice and app list. A watch that cannot show notifications has no such setting.
 */
@Composable
fun PhoneNotificationsCard(onCustomize: () -> Unit = {}) {
    val context = LocalContext.current
    val watch = remember { CurrentWatch.key() }
    val liveSupported = remember(watch) {
        CurrentWatch.key() == watch && WatchInfo.hasAppNotifications
    }
    val supported = remember(watch, liveSupported) {
        liveSupported || org.avmedia.gshockGoogleSync.plugins.WatchCapabilities.notificationsSupported(context, watch) != false
    }
    if (watch.isBlank() || !supported) return
    val settings = remember { AppStores.phoneNotifications(context) }
    var mode by remember(watch) { mutableStateOf(settings.mode(watch)) }
    var allowed by remember(watch) { mutableStateOf(settings.allowed(watch)) }
    var picking by remember { mutableStateOf(false) }
    // Checked again on every resume: coming back from Android's settings with access on removes the warning.
    var resumes by remember { mutableStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose {}
    }
    val warning = remember(mode, resumes) { NotificationAccess.warning(context, watch) }

    PhoneNotificationsContent(
        mode, allowed.size, { mode = it; settings.setMode(watch, it) }, { picking = true },
        warning = warning, onOpenAccess = { NotificationAccess.openSettings(context) },
        onCustomize = onCustomize,
    )
    if (picking) {
        // The app list is read off the main thread, once per app session: the picker opens at once with a spinner.
        val apps by produceState<List<AppEntry>?>(initialValue = null) { value = InstalledAppsCache.get(context) }
        Dialog(onDismissRequest = { picking = false }) {
            Surface(Modifier.fillMaxSize().padding(vertical = 24.dp), shape = MaterialTheme.shapes.large) {
                AppPickerContent(apps, allowed, { pkg, on -> settings.setAllowed(watch, pkg, on); allowed = settings.allowed(watch) }, { picking = false }, iconLoader = { AppIcons.load(context, it) })
            }
        }
    }
}

@Composable
fun PhoneNotificationsContent(
    mode: PhoneNotificationMode,
    appCount: Int,
    onMode: (PhoneNotificationMode) -> Unit,
    onChoose: () -> Unit,
    warning: String? = null,
    onOpenAccess: () -> Unit = {},
    onCustomize: () -> Unit = {},
) {
    org.avmedia.gshockGoogleSync.ui.common.AccordionCard(
        org.avmedia.gshockGoogleSync.ui.common.Sym.Vibration, "Phone notifications", subtitle = mode.label,
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PhoneNotificationMode.entries.forEach { m ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (m == mode) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                        .selectable(selected = m == mode, onClick = { onMode(m) }, role = Role.RadioButton)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = m == mode, onClick = null)
                    Text(
                        text = m.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (m == mode) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
            Text(
                text = when (mode) {
                    PhoneNotificationMode.ALL -> "Every phone notification except ongoing ones (media, navigation) is sent while the watch is connected."
                    PhoneNotificationMode.SELECTED -> "Only the apps you choose are sent. Ongoing, silent and group summary notifications never are."
                    PhoneNotificationMode.OFF -> "No phone notification is sent to the watch."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (mode == PhoneNotificationMode.SELECTED) {
                org.avmedia.gshockGoogleSync.ui.common.TonalAppButton(
                    text = if (appCount == 0) "Choose apps" else "Choose apps ($appCount chosen)",
                    onClick = onChoose,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (appCount == 0) {
                    Text(
                        "No app is chosen, so nothing is sent yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            warning?.let {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                        org.avmedia.gshockGoogleSync.ui.common.TonalAppButton(
                            text = "Open notification access",
                            onClick = onOpenAccess,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            if (mode != PhoneNotificationMode.OFF) {
                org.avmedia.gshockGoogleSync.ui.common.TonalAppButton(
                    text = "Notification style (layout, emoji, quiet hours...)",
                    onClick = onCustomize,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                "Home Assistant messages are separate.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The installed apps with a checkbox each and a search field; a spinner while [apps] is still loading (null). */
@Composable
fun AppPickerContent(apps: List<AppEntry>?, selected: Set<String>, onToggle: (String, Boolean) -> Unit, onDone: () -> Unit, initialQuery: String = "", iconLoader: (suspend (String) -> ImageBitmap?)? = null) {
    var query by remember { mutableStateOf(initialQuery) }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Apps that may send notifications", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium,
            label = { Text("Search apps") },
            modifier = Modifier.fillMaxWidth(),
        )
        if (apps == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator()
                    Text("Loading apps...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else LazyColumn(Modifier.weight(1f)) {
            items(InstalledApps.filter(apps, query), key = { it.packageName }) { app ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(app.packageName in selected, { onToggle(app.packageName, it) })
                    AppIcon(app.packageName, iconLoader)
                    Column(Modifier.padding(start = 10.dp)) {
                        Text(app.label, style = MaterialTheme.typography.bodyLarge)
                        Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        AppButton("Done", onDone, Modifier.fillMaxWidth())
    }
}

/** The icon of one app: a grey placeholder of the same size until it is loaded, and when there is none. */
@Composable
private fun AppIcon(packageName: String, loader: (suspend (String) -> ImageBitmap?)?) {
    var icon by remember(packageName) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(packageName) { icon = loader?.invoke(packageName) }
    val shape = RoundedCornerShape(8.dp)
    val shown = icon
    if (shown != null) {
        Image(shown, null, Modifier.size(32.dp).clip(shape))
    } else {
        Box(Modifier.size(32.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant))
    }
}
