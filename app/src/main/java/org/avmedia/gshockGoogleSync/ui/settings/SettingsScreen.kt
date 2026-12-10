package org.avmedia.gshockGoogleSync.ui.settings

import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.runtime.setValue
import org.avmedia.gshockGoogleSync.theme.ThemePrefs
import org.avmedia.gshockGoogleSync.theme.card
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import org.avmedia.gshockGoogleSync.ui.common.RowDivider
import org.avmedia.gshockGoogleSync.ui.common.SettingsSection
import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.theme.GShockSmartSyncTheme
import org.avmedia.gshockGoogleSync.ui.common.ButtonData
import org.avmedia.gshockGoogleSync.ui.common.ButtonsRow
import org.avmedia.gshockGoogleSync.ui.common.InfoButton
import org.avmedia.gshockGoogleSync.ui.common.LocalWatchFeatureManager
import org.avmedia.gshockGoogleSync.ui.common.ScreenTitle
import org.avmedia.gshockGoogleSync.ui.common.WatchFeature
import org.avmedia.gshockGoogleSync.ui.watchhealth.WatchHealthLinks
import org.avmedia.gshockGoogleSync.ui.watchhealth.hasTideWatch
import org.avmedia.gshockGoogleSync.ui.watchhealth.hasWatchNotificationSettings
import org.avmedia.gshockGoogleSync.ui.watchhealth.isH5600Watch
import org.avmedia.gshockGoogleSync.utils.Utils

@SuppressLint("MutableCollectionMutableState")
@Composable
fun SettingsScreen(
    onBack: (() -> Unit)? = null,
    onOpenPlugins: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenWatchFace: () -> Unit = {},
    onOpenWatchHealth: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenWorkouts: () -> Unit = {},
    onOpenTide: () -> Unit = {},
    onOpenMoveControls: () -> Unit = {},
) {
    GShockSmartSyncTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            val floating = org.avmedia.gshockGoogleSync.ui.common.LocalNavFloating.current
            Column(modifier = Modifier.fillMaxSize()) {
                if (onBack == null) {
                    ScreenTitle(stringResource(id = R.string.settings), Modifier)
                } else {
                    Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        org.avmedia.gshockGoogleSync.ui.common.IconButton(onClick = onBack) { Icon(Sym.ArrowBack, "Back") }
                        Text(stringResource(id = R.string.settings), style = MaterialTheme.typography.headlineLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                }
                val sendVm: SettingsViewModel = hiltViewModel()
                val modified by sendVm.isModified.collectAsState()
                Box(Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    GroupTitle("Watch", "Sent to your watch")
                    SettingsList(onOpenWatchFace, onOpenWatchHealth, onOpenNotifications, onOpenWorkouts, onOpenTide, onOpenMoveControls)
                    BottomRow(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
                    GroupTitle("App", "Only on this phone")
                    AppSettingsList()
                    // One Plugins row (its own screen lists them), then About.
                    SettingsBottomLinks(onOpenPlugins = onOpenPlugins, onOpenAbout = onOpenAbout)
                    org.avmedia.gshockGoogleSync.ui.common.BottomInsetSpacer()
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = modified,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 16.dp + org.avmedia.gshockGoogleSync.ui.common.LocalBottomInset.current),
                    enter = androidx.compose.animation.scaleIn(org.avmedia.gshockGoogleSync.ui.common.tw(350), initialScale = 0.6f) + androidx.compose.animation.fadeIn(org.avmedia.gshockGoogleSync.ui.common.tw(300)),
                    exit = androidx.compose.animation.scaleOut(org.avmedia.gshockGoogleSync.ui.common.tw(250), targetScale = 0.6f) + androidx.compose.animation.fadeOut(org.avmedia.gshockGoogleSync.ui.common.tw(200)),
                ) {
                    androidx.compose.material3.ExtendedFloatingActionButton(
                        onClick = sendVm::sendToWatch,
                        icon = { Icon(Sym.Watch, null) },
                        text = { Text("Send to watch", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
                    )
                }
                }
            }
        }
    }
}

@Composable
private fun GroupTitle(title: String, subtitle: String) {
    Column(Modifier.padding(start = 28.dp, end = 24.dp, top = 16.dp, bottom = 4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SettingsList(
    onOpenWatchFace: () -> Unit = {},
    onOpenWatchHealth: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenWorkouts: () -> Unit = {},
    onOpenTide: () -> Unit = {},
    onOpenMoveControls: () -> Unit = {},
) {
    val settingsViewModel: SettingsViewModel = hiltViewModel()

    Column {
        // Watch face, Tide, Watch health, Notification and Activity settings open from the top of Settings when supported.
        val healthFamily = isH5600Watch()
        val showNotifications = hasWatchNotificationSettings()
        val showTide = healthFamily || hasTideWatch()
        val showMoveControls = healthFamily || org.avmedia.gshockapi.WatchInfo.isMoveFamily(org.avmedia.gshockapi.WatchInfo.name)
        if (healthFamily || showNotifications || showTide) {
            WatchHealthLinks(
                onOpenWatchFace = onOpenWatchFace,
                onOpenWatchHealth = onOpenWatchHealth,
                onOpenNotifications = onOpenNotifications,
                onOpenWorkouts = onOpenWorkouts,
                onOpenTide = onOpenTide,
                showHealthFamily = healthFamily,
                showNotifications = showNotifications,
                showTide = showTide,
            )
        }
        if (showMoveControls) {
            org.avmedia.gshockGoogleSync.ui.common.AppCard(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
                org.avmedia.gshockGoogleSync.ui.watchhealth.ValueRow(
                    title = "Move watch controls",
                    value = "Open",
                    onClick = onOpenMoveControls,
                )
            }
        }
        org.avmedia.gshockGoogleSync.ui.common.AccordionCard(Sym.Language, "Display", index = 0) {
            WatchFeature(id = "locale_card") { Locale(settingsViewModel::onSettingUpdated) }
            WatchFeature(id = "font_card") { RowDivider(); Font(settingsViewModel::onSettingUpdated) }
        }
        org.avmedia.gshockGoogleSync.ui.common.AccordionCard(Sym.VolumeUp, "Sound and light", index = 1) {
            WatchFeature(id = "operation_tone_card") { OperationalTone(settingsViewModel::onSettingUpdated) }
            WatchFeature(id = "light_card") { RowDivider(); Light(settingsViewModel::onSettingUpdated) }
        }
        org.avmedia.gshockGoogleSync.ui.common.AccordionCard(Sym.BatterySaver, "Battery", index = 2) {
            WatchFeature(id = "power_saving_card") { PowerSavings(settingsViewModel::onSettingUpdated) }
        }
        WatchFeature(id = "time_adjustment_card") {
            org.avmedia.gshockGoogleSync.ui.common.AccordionCard(Sym.Sync, "Time sync", index = 3) {
                TimeAdjustment(settingsViewModel::onSettingUpdated)
            }
        }
        WatchFeature(id = "actions.hand_reset") {
            org.avmedia.gshockGoogleSync.ui.common.AppCard(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
                org.avmedia.gshockGoogleSync.ui.watchhealth.ValueRow(
                    title = "Reset watch hands",
                    value = "Run",
                    onClick = settingsViewModel::resetHands,
                )
            }
        }
        PhoneNotificationsCard()
    }
}

/** App-only settings (nothing here is sent to the watch). */
@Composable
fun AppSettingsList() {
    Column {
        AppearanceCard()
        NavBarCard()
        if (ThemePrefs.floatingNav && ThemePrefs.liquidGlass) LiquidGlassCard()
        CornersCard()
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BottomRow(modifier: Modifier, settingsViewModel: SettingsViewModel = hiltViewModel()) {
    val isModified by settingsViewModel.isModified.collectAsState()
    // AUTO fills in basic watch settings (language, formats, light...), so it is only offered
    // on watches that have them.
    val hasWatchSettings = LocalWatchFeatureManager.current.isFeatureSupported("settings.watch_settings")
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Box(
                modifier = Modifier.padding(start = 4.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (hasWatchSettings) {
                    InfoButton(infoText = stringResource(id = R.string.auto_fill_help))
                }
            }

            Row(
                modifier = Modifier.weight(1f).padding(start = 4.dp, end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (hasWatchSettings) {
                    org.avmedia.gshockGoogleSync.ui.common.FilledTonalButton(
                        onClick = settingsViewModel::setSmartDefaults,
                        modifier = Modifier.weight(1f).height(56.dp),
                        shapes = org.avmedia.gshockGoogleSync.theme.buttonShapes(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                    ) {
                        Icon(Sym.AutoFixHigh, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Auto fill", maxLines = 1, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewSettingsScreen() {
    SettingsScreen()
}
