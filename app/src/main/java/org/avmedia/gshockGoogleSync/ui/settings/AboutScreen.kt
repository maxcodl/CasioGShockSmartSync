package org.avmedia.gshockGoogleSync.ui.settings

import org.avmedia.gshockGoogleSync.ui.common.pressClickable
import org.avmedia.gshockGoogleSync.ui.common.Sym

import AppText
import AppTextLarge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.material3.toShape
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
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
        ) {
            AboutHero(appVersion)
            if (updateStatus != null) UpdateCard(updateStatus, onCheckUpdate)

            AboutHeader("App info")
            org.avmedia.gshockGoogleSync.ui.common.SettingsGroup {
                InfoRow(Sym.Info, "App version", appVersion)
                org.avmedia.gshockGoogleSync.ui.common.GroupDivider()
                InfoRow(Sym.Watch, "Library version", libraryVersion)
                org.avmedia.gshockGoogleSync.ui.common.GroupDivider()
                InfoRow(Sym.Extension, "Plugin interface", pluginApiVersion)
            }

            AboutHeader("Logs")
            org.avmedia.gshockGoogleSync.ui.common.SettingsGroup {
                org.avmedia.gshockGoogleSync.ui.common.GroupedLinkRow(
                    icon = Sym.TextFields, title = "App log", subtitle = "What the app did, ready to share", onClick = onOpenAppLog,
                )
                org.avmedia.gshockGoogleSync.ui.common.GroupDivider()
                SwitchRow(
                    title = "Developer mode",
                    subtitle = "Log button presses, TX/RX & delivery status",
                    checked = developerMode,
                    onChange = onDeveloperModeChange,
                )
                androidx.compose.animation.AnimatedVisibility(developerMode) {
                    Column {
                        org.avmedia.gshockGoogleSync.ui.common.GroupDivider()
                        org.avmedia.gshockGoogleSync.ui.common.GroupedLinkRow(
                            icon = Sym.Bluetooth, title = "Watch traffic & button logs", onClick = onOpenDeveloperLogs,
                        )
                    }
                }
            }

            AboutHeader("Licences and credits")
            org.avmedia.gshockGoogleSync.ui.common.SettingsGroup {
                CREDITS.forEachIndexed { i, (title, text) ->
                    if (i > 0) org.avmedia.gshockGoogleSync.ui.common.GroupDivider()
                    CreditRow(title, text)
                }
            }
            org.avmedia.gshockGoogleSync.ui.common.BottomInsetSpacer()
        }
    }
}

/** The app's icon in a slowly turning expressive shape, its name and a version pill. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AboutHero(version: String) {
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    val name = androidx.compose.runtime.remember { context.applicationInfo.loadLabel(context.packageManager).toString() }
    val spin = androidx.compose.animation.core.rememberInfiniteTransition(label = "hero")
    val angle by spin.animateFloat(
        0f, 360f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(24_000, easing = androidx.compose.animation.core.LinearEasing)),
        label = "angle",
    )
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
    ) {
        androidx.compose.foundation.layout.Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.layout.Box(
                Modifier.size(132.dp)
                    .rotate(angle)
                    .clip(androidx.compose.material3.MaterialShapes.Cookie12Sided.toShape())
                    .background(c.primaryContainer),
            )
            androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(org.avmedia.gshockGoogleSync.R.drawable.ic_launcher_fg_img),
                contentDescription = null,
                modifier = Modifier.size(132.dp),
            )
        }
        Text(name, style = MaterialTheme.typography.headlineSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        Text(
            "Version $version",
            style = MaterialTheme.typography.labelLarge,
            color = c.onSecondaryContainer,
            modifier = Modifier
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                .background(c.secondaryContainer)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        )
        Text("Open source · made for G-SHOCK fans", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    }
}

/** The update check as a card: what it is doing, a wavy line while busy, and one button. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UpdateCard(status: String, onCheck: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val busy = status == "Checking..." || status.startsWith("Downloading") || status.startsWith("Installing")
    val note = when {
        status == "Check" -> "Get the newest version from GitHub"
        else -> status
    }
    androidx.compose.material3.Surface(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        color = c.primaryContainer,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                org.avmedia.gshockGoogleSync.ui.common.CookieBadge(Sym.Sync, size = 44.dp, container = c.primary, content = c.onPrimary)
                androidx.compose.foundation.layout.Spacer(Modifier.size(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Check for updates", style = MaterialTheme.typography.titleMedium, color = c.onPrimaryContainer)
                    androidx.compose.animation.AnimatedContent(note, label = "status") {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = c.onPrimaryContainer.copy(alpha = 0.8f))
                    }
                }
            }
            if (busy) androidx.compose.material3.LinearWavyProgressIndicator(Modifier.fillMaxWidth(), color = c.primary)
            androidx.compose.material3.Button(onClick = onCheck, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(if (status == "Up to date") "Check again" else if (status.startsWith("Allow")) "Try again" else "Check now")
            }
        }
    }
}

@Composable
private fun AboutHeader(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 28.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        org.avmedia.gshockGoogleSync.ui.common.CookieBadge(icon, size = 40.dp)
        androidx.compose.foundation.layout.Spacer(Modifier.size(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A credit: its title, and its text cut to two lines until tapped. */
@Composable
private fun CreditRow(title: String, text: String) {
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 20.dp, vertical = 12.dp)
            .animateContentSize(),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(
            text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (open) Int.MAX_VALUE else 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

