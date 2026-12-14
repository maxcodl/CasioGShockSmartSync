package org.avmedia.gshockGoogleSync.ui.settings

import org.avmedia.gshockGoogleSync.ui.common.pressClickable
import org.avmedia.gshockGoogleSync.ui.common.Sym

import AppText
import AppTextLarge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import org.avmedia.gshockGoogleSync.log.DeveloperMode
import org.avmedia.gshockGoogleSync.update.GithubUpdater
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import org.avmedia.gshockGoogleSync.ui.common.SwitchRow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.BuildConfig
import org.avmedia.gshockGoogleSync.plugins.PluginsViewModel
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.HorizontalSeparator
import org.avmedia.gshockGoogleSync.ui.common.AppSubScreen
import org.avmedia.gshockGoogleSync.ui.watchhealth.ValueRow
import org.avmedia.gshockapi.io.TideStations
import org.avmedia.smartsync.plugin.api.PluginApi

/** One row of Settings that opens a screen: icon, title, a short summary on the right. */
@Composable
fun SettingsLinkRow(icon: ImageVector, title: String, summary: String, onClick: () -> Unit) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            HorizontalSeparator(width = 8.dp)
            AppTextLarge(text = title, modifier = Modifier.weight(1f))
            AppText(text = "$summary  >", fontSize = 14.sp)
        }
    }
}

/** The bottom of Settings: the Plugins row ([pluginSummary], "2 on"), then About, last. */
@Composable
fun SettingsBottomRows(pluginSummary: String?, onOpenPlugins: () -> Unit, onOpenAbout: () -> Unit) {
    org.avmedia.gshockGoogleSync.ui.common.SettingsGroup {
        if (pluginSummary != null) {
            org.avmedia.gshockGoogleSync.ui.common.GroupedLinkRow(
                icon = org.avmedia.gshockGoogleSync.plugins.FALLBACK_ICON,
                title = "Plugins",
                subtitle = "Extensions and data sync",
                trailing = pluginSummary,
                onClick = onOpenPlugins,
            )
            org.avmedia.gshockGoogleSync.ui.common.GroupDivider()
        }
        org.avmedia.gshockGoogleSync.ui.common.GroupedLinkRow(
            icon = Sym.Info,
            title = "About",
            subtitle = "Version ${BuildConfig.VERSION_NAME}, licences and logs",
            onClick = onOpenAbout,
        )
    }
}

/** [SettingsBottomRows] with the plugins' count from the hub. */
@Composable
fun SettingsBottomLinks(onOpenPlugins: () -> Unit, onOpenAbout: () -> Unit, vm: PluginsViewModel = hiltViewModel()) {
    val states by vm.states.collectAsState()
    val count = vm.ids().size
    SettingsBottomRows(if (count == 0) null else org.avmedia.gshockGoogleSync.plugins.onSummary(states, count), onOpenPlugins, onOpenAbout)
}

/** The licences and credits About shows. */
internal val CREDITS: List<Pair<String, String>> = listOf(
    "Smart Sync" to "MIT License 2.0 (the LICENSE file of the app's repository).",
    "G-Shock library (GShockAPI)" to "MIT License.",
    "Home Assistant icon" to "Material Design Icons (Pictogrammers), Apache License 2.0.",
    "Tide data" to TideStations.ATTRIBUTION,
    "Health screen ideas" to "Inspired by Stride by Nikhil Kain (github.com/NikhilKain/stride, GPL-3.0): " +
        "steps to go, rolling digits, yesterday and 7-day average, personal best, weekly goal, quick actions and awards. " +
        "Our own code; no Stride code was copied.",
)

/** Settings > About: the versions, the licences and credits, and the App log (its screen has Share). */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenAppLog: () -> Unit,
    onOpenDeveloperLogs: () -> Unit = {},
) {
    val context = LocalContext.current
    val devMode by DeveloperMode.enabled.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var updateStatus by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("Check") }
    val busy = updateStatus == "Checking..." || updateStatus.startsWith("Downloading")
    AboutContent(
        updateStatus = if (BuildConfig.FLAVOR == "github") updateStatus else null,
        onCheckUpdate = {
            if (!busy) scope.launch {
                updateStatus = "Checking..."
                val release = GithubUpdater.latest()
                updateStatus = when {
                    release == null -> "Could not check"
                    !GithubUpdater.isNewer(release.version, BuildConfig.VERSION_NAME) -> "Up to date"
                    else -> {
                        updateStatus = "Downloading ${release.version}..."
                        runCatching { GithubUpdater.download(context, release.apkUrl) }.fold(
                            onSuccess = { file ->
                                if (GithubUpdater.install(context, file)) "Installing ${release.version}"
                                else "Allow installs, then tap again"
                            },
                            onFailure = { "Download failed" },
                        )
                    }
                }
            }
        },
        appVersion = BuildConfig.VERSION_NAME,
        libraryVersion = BuildConfig.LIBRARY_VERSION,
        pluginApiVersion = PluginApi.VERSION,
        onOpenAppLog = onOpenAppLog,
        onBack = onBack,
        developerMode = devMode,
        onDeveloperModeChange = { DeveloperMode.setEnabled(context, it) },
        onOpenDeveloperLogs = onOpenDeveloperLogs,
    )
}

@Composable
internal fun AboutContent(
    appVersion: String,
    libraryVersion: String,
    pluginApiVersion: String,
    onOpenAppLog: () -> Unit,
    onBack: () -> Unit = {},
    developerMode: Boolean = false,
    onDeveloperModeChange: (Boolean) -> Unit = {},
    onOpenDeveloperLogs: () -> Unit = {},
    updateStatus: String? = null,
    onCheckUpdate: () -> Unit = {},
) {
    AppSubScreen(title = "About", onBack = onBack) {
        Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            ValueRow(title = "App version", value = appVersion)
            if (updateStatus != null) ValueRow(title = "Check for updates", value = updateStatus, onClick = onCheckUpdate)
            ValueRow(title = "Library version", value = libraryVersion)
            ValueRow(title = "Plugin interface", value = pluginApiVersion)
            ValueRow(title = "App log", value = ">", onClick = onOpenAppLog)
            SwitchRow(
                title = "Developer mode",
                subtitle = "Log button presses, TX/RX & delivery status",
                checked = developerMode,
                onChange = onDeveloperModeChange,
            )
            if (developerMode) {
                ValueRow(title = "Watch traffic & button logs", value = ">", onClick = onOpenDeveloperLogs)
            }
            Text(
                "Licences and credits", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
            )
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    CREDITS.forEach { (title, text) ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            AppText(text = title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AppText(text = text, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
