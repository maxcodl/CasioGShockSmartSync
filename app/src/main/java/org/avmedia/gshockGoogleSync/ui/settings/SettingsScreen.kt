package org.avmedia.gshockGoogleSync.ui.settings

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.theme.GShockSmartSyncTheme
import org.avmedia.gshockGoogleSync.theme.ThemePrefs
import org.avmedia.gshockGoogleSync.theme.buttonShapes
import org.avmedia.gshockGoogleSync.ui.common.AccordionCard
import org.avmedia.gshockGoogleSync.ui.common.BottomInsetSpacer
import org.avmedia.gshockGoogleSync.ui.common.FilledTonalButton
import org.avmedia.gshockGoogleSync.ui.common.GroupDivider
import org.avmedia.gshockGoogleSync.ui.common.GroupedLinkRow
import org.avmedia.gshockGoogleSync.ui.common.IconButton
import org.avmedia.gshockGoogleSync.ui.common.InfoButton
import org.avmedia.gshockGoogleSync.ui.common.LocalBottomInset
import org.avmedia.gshockGoogleSync.ui.common.LocalWatchFeatureManager
import org.avmedia.gshockGoogleSync.ui.common.RowDivider
import org.avmedia.gshockGoogleSync.ui.common.ScreenTitle
import org.avmedia.gshockGoogleSync.ui.common.SectionHeader
import org.avmedia.gshockGoogleSync.ui.common.SettingsGroup
import org.avmedia.gshockGoogleSync.ui.common.SwitchRow
import org.avmedia.gshockGoogleSync.ui.common.Sym
import org.avmedia.gshockGoogleSync.ui.common.WatchFeature
import org.avmedia.gshockGoogleSync.ui.common.magnetic
import org.avmedia.gshockGoogleSync.ui.common.pressScale
import org.avmedia.gshockGoogleSync.ui.common.tw
import org.avmedia.gshockGoogleSync.ui.watchhealth.WatchHealthLinks
import org.avmedia.gshockGoogleSync.ui.watchhealth.hasTideWatch
import org.avmedia.gshockGoogleSync.ui.watchhealth.hasWatchNotificationSettings
import org.avmedia.gshockGoogleSync.ui.watchhealth.isH5600Watch
import org.avmedia.gshockapi.WatchInfo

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
    onOpenDeveloperLogs: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val devMode by org.avmedia.gshockGoogleSync.log.DeveloperMode.enabled.collectAsState()
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val settingsState by settingsViewModel.state.collectAsState()
    val modified by settingsViewModel.isModified.collectAsState()

    val watchFeatureManager = LocalWatchFeatureManager.current
    val healthFamily = isH5600Watch()
    val showNotifications = hasWatchNotificationSettings()
    val showTide = healthFamily || hasTideWatch()
    val showMoveControls = healthFamily || WatchInfo.isMoveFamily(WatchInfo.name)
    val hasWatchSettings = watchFeatureManager.isFeatureSupported("settings.watch_settings")
    val hasHandReset = watchFeatureManager.isFeatureSupported("actions.hand_reset")
    val hasTimeAdjustment = watchFeatureManager.isFeatureSupported("time_adjustment_card")

    val locale = settingsState.settingsMap[SettingsViewModel.Locale::class.java] as? SettingsViewModel.Locale
    val sound = settingsState.settingsMap[SettingsViewModel.OperationSound::class.java] as? SettingsViewModel.OperationSound
    val light = settingsState.settingsMap[SettingsViewModel.Light::class.java] as? SettingsViewModel.Light
    val power = settingsState.settingsMap[SettingsViewModel.PowerSavingMode::class.java] as? SettingsViewModel.PowerSavingMode
    val timeAdj = settingsState.settingsMap[SettingsViewModel.TimeAdjustment::class.java] as? SettingsViewModel.TimeAdjustment

    val displaySummary = locale?.let {
        val tf = if (it.timeFormat == SettingsViewModel.Locale.TimeFormat.TWELVE_HOURS) "12h" else "24h"
        val df = if (it.dateFormat == SettingsViewModel.Locale.DateFormat.MONTH_DAY) "MM/DD" else "DD/MM"
        "$tf • $df • ${it.dayOfWeekLanguage.nativeName}"
    }
    val soundSummary = buildList {
        if (sound?.sound == true) add("Sound")
        if (sound?.vibrate == true) add("Vibrate")
        if (light?.autoLight == true) add("Auto light")
    }.ifEmpty { listOf("Silent • Manual light") }.joinToString(" • ")
    val batterySummary = if (power?.powerSavingMode == true) "Power saving on" else "Power saving off"
    val timeSyncSummary = if (timeAdj?.timeAdjustment == true) "Auto sync • ${timeAdj.adjustmentTimeMinutes}m" else "Manual sync"

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (onBack == null) {
                ScreenTitle(stringResource(id = R.string.settings), Modifier)
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) { Icon(Sym.ArrowBack, "Back") }
                    Text(
                        stringResource(id = R.string.settings),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Box(Modifier.weight(1f)) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 84.dp),
                ) {
                    item(key = "watch_header", contentType = "header") {
                        SectionHeader(
                            icon = Sym.Watch,
                            title = "Watch",
                            subtitle = "Synced with your G-SHOCK",
                        )
                    }

                    if (healthFamily || showNotifications || showTide || showMoveControls) {
                        item(key = "watch_links", contentType = "links") {
                            WatchHealthLinks(
                                onOpenWatchFace = onOpenWatchFace,
                                onOpenWatchHealth = onOpenWatchHealth,
                                onOpenNotifications = onOpenNotifications,
                                onOpenWorkouts = onOpenWorkouts,
                                onOpenTide = onOpenTide,
                                showHealthFamily = healthFamily,
                                showNotifications = showNotifications,
                                showTide = showTide,
                                showMoveControls = showMoveControls,
                                onOpenMoveControls = onOpenMoveControls,
                            )
                        }
                    }

                    item(key = "display", contentType = "accordion") {
                        AccordionCard(Sym.Language, "Display", index = 0, subtitle = displaySummary) {
                            WatchFeature(id = "locale_card") {
                                Locale(settingsViewModel::onSettingUpdated, settingsState = settingsState)
                            }
                            WatchFeature(id = "font_card") {
                                RowDivider()
                                Font(settingsViewModel::onSettingUpdated, settingsState = settingsState)
                            }
                        }
                    }

                    item(key = "sound_light", contentType = "accordion") {
                        AccordionCard(Sym.VolumeUp, "Sound and light", index = 1, subtitle = soundSummary) {
                            WatchFeature(id = "operation_tone_card") {
                                OperationalTone(settingsViewModel::onSettingUpdated, settingsState = settingsState)
                            }
                            WatchFeature(id = "light_card") {
                                RowDivider()
                                Light(settingsViewModel::onSettingUpdated, settingsState = settingsState)
                            }
                        }
                    }

                    item(key = "battery", contentType = "accordion") {
                        AccordionCard(Sym.BatterySaver, "Battery", index = 2, subtitle = batterySummary) {
                            WatchFeature(id = "power_saving_card") {
                                PowerSavings(settingsViewModel::onSettingUpdated, settingsState = settingsState)
                            }
                        }
                    }

                    if (hasTimeAdjustment) {
                        item(key = "time_sync", contentType = "accordion") {
                            AccordionCard(Sym.Sync, "Time sync", index = 3, subtitle = timeSyncSummary) {
                                TimeAdjustment(settingsViewModel::onSettingUpdated, settingsState = settingsState)
                            }
                        }
                    }

                    item(key = "phone_notifications", contentType = "accordion") {
                        PhoneNotificationsCard()
                    }

                    if (hasWatchSettings || hasHandReset) {
                        item(key = "watch_actions", contentType = "actions") {
                            WatchQuickActions(
                                hasWatchSettings = hasWatchSettings,
                                hasHandReset = hasHandReset,
                                onAutoFill = settingsViewModel::setSmartDefaults,
                                onResetHands = settingsViewModel::resetHands,
                            )
                        }
                    }

                    item(key = "app_header", contentType = "header") {
                        SectionHeader(
                            icon = Sym.Palette,
                            title = "App & Appearance",
                            subtitle = "Only on this phone",
                        )
                    }

                    item(key = "appearance", contentType = "accordion") { AppearanceCard() }
                    item(key = "navbar", contentType = "accordion") { NavBarCard() }
                    if (ThemePrefs.floatingNav && ThemePrefs.liquidGlass) {
                        item(key = "glass", contentType = "accordion") { LiquidGlassCard() }
                    }
                    item(key = "corners", contentType = "accordion") { CornersCard() }

                    item(key = "more_header", contentType = "header") {
                        SectionHeader(icon = Sym.Info, title = "Extensions & Info")
                    }

                    item(key = "bottom_links", contentType = "links") {
                        SettingsBottomLinks(onOpenPlugins = onOpenPlugins, onOpenAbout = onOpenAbout)
                    }

                    item(key = "developer_mode", contentType = "links") {
                        SettingsGroup {
                            SwitchRow(
                                icon = Sym.Tune,
                                title = "Developer mode",
                                subtitle = "Show watch button presses, TX/RX & status",
                                checked = devMode,
                                onChange = { org.avmedia.gshockGoogleSync.log.DeveloperMode.setEnabled(context, it) },
                            )
                            if (devMode) {
                                GroupDivider()
                                GroupedLinkRow(
                                    icon = Sym.Sync,
                                    title = "Watch traffic & button logs",
                                    subtitle = "Live packets sent/received and delivery status",
                                    trailing = "Open",
                                    onClick = onOpenDeveloperLogs,
                                )
                            }
                        }
                    }

                    item(key = "bottom_spacer", contentType = "spacer") {
                        BottomInsetSpacer()
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = modified,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = 16.dp + LocalBottomInset.current),
                    enter = scaleIn(tw(350), initialScale = 0.6f) + fadeIn(tw(300)),
                    exit = scaleOut(tw(250), targetScale = 0.6f) + fadeOut(tw(200)),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        org.avmedia.gshockGoogleSync.ui.common.ExpandingButton(
                            icon = Sym.ArrowBack,
                            label = "Undo",
                            expanded = true,
                            onClick = settingsViewModel::undoChanges,
                            modifier = Modifier.magnetic(),
                        )
                        val sendSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ExtendedFloatingActionButton(
                            onClick = settingsViewModel::sendToWatch,
                            interactionSource = sendSource,
                            modifier = Modifier.magnetic().pressScale(sendSource),
                            icon = { Icon(Sym.Watch, null) },
                            text = {
                                Text(
                                    "Send to watch",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WatchQuickActions(
    hasWatchSettings: Boolean,
    hasHandReset: Boolean,
    onAutoFill: () -> Unit,
    onResetHands: () -> Unit,
) {
    SettingsGroup {
        if (hasHandReset) {
            GroupedLinkRow(
                icon = Sym.Tune,
                title = "Reset watch hands",
                subtitle = "Align analog hands to home position",
                trailing = "Run",
                onClick = onResetHands,
            )
            if (hasWatchSettings) GroupDivider()
        }
        if (hasWatchSettings) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfoButton(infoText = stringResource(id = R.string.auto_fill_help))
                FilledTonalButton(
                    onClick = onAutoFill,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shapes = buttonShapes(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                ) {
                    Icon(Sym.AutoFixHigh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Auto fill watch defaults",
                        maxLines = 1,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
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
    onOpenDeveloperLogs: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val devMode by org.avmedia.gshockGoogleSync.log.DeveloperMode.enabled.collectAsState()
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val settingsState by settingsViewModel.state.collectAsState()
    val healthFamily = isH5600Watch()
    val showNotifications = hasWatchNotificationSettings()
    val showTide = healthFamily || hasTideWatch()
    val showMoveControls = healthFamily || WatchInfo.isMoveFamily(WatchInfo.name)
    Column {
        if (healthFamily || showNotifications || showTide || showMoveControls) {
            WatchHealthLinks(
                onOpenWatchFace = onOpenWatchFace,
                onOpenWatchHealth = onOpenWatchHealth,
                onOpenNotifications = onOpenNotifications,
                onOpenWorkouts = onOpenWorkouts,
                onOpenTide = onOpenTide,
                showHealthFamily = healthFamily,
                showNotifications = showNotifications,
                showTide = showTide,
                showMoveControls = showMoveControls,
                onOpenMoveControls = onOpenMoveControls,
            )
        }
        AccordionCard(Sym.Language, "Display", index = 0) {
            WatchFeature(id = "locale_card") { Locale(settingsViewModel::onSettingUpdated, settingsState) }
            WatchFeature(id = "font_card") { RowDivider(); Font(settingsViewModel::onSettingUpdated, settingsState) }
        }
        AccordionCard(Sym.VolumeUp, "Sound and light", index = 1) {
            WatchFeature(id = "operation_tone_card") { OperationalTone(settingsViewModel::onSettingUpdated, settingsState) }
            WatchFeature(id = "light_card") { RowDivider(); Light(settingsViewModel::onSettingUpdated, settingsState) }
        }
        AccordionCard(Sym.BatterySaver, "Battery", index = 2) {
            WatchFeature(id = "power_saving_card") { PowerSavings(settingsViewModel::onSettingUpdated, settingsState) }
        }
        WatchFeature(id = "time_adjustment_card") {
            AccordionCard(Sym.Sync, "Time sync", index = 3) {
                TimeAdjustment(settingsViewModel::onSettingUpdated, settingsState)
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

@Preview(showBackground = true)
@Composable
fun PreviewSettingsScreen() {
    GShockSmartSyncTheme {
        SettingsScreen()
    }
}
