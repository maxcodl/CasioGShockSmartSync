package org.avmedia.gshockGoogleSync.ui.profile

import androidx.compose.material3.toShape
import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import org.avmedia.gshockGoogleSync.ui.common.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import org.avmedia.gshockGoogleSync.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import org.avmedia.gshockGoogleSync.session.DemoMode
import org.avmedia.gshockGoogleSync.session.SessionManager
import org.avmedia.gshockGoogleSync.session.SessionPhase
import org.avmedia.gshockGoogleSync.theme.GShockSmartSyncTheme
import org.avmedia.gshockGoogleSync.ui.common.SettingRow
import org.avmedia.gshockGoogleSync.theme.card
import org.avmedia.gshockGoogleSync.ui.common.SettingsSection
import org.avmedia.gshockGoogleSync.ui.common.RowDivider
import org.avmedia.gshockGoogleSync.ui.time.TimeAction
import org.avmedia.gshockGoogleSync.ui.time.TimeViewModel
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(sessionManager: SessionManager) : ViewModel() {
    val session = sessionManager.sessionState
}

/** The owner's picture, or a person icon. Used on the Time screen and the Profile screen. */
@Composable
fun ProfileAvatar(size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, shape: androidx.compose.ui.graphics.Shape = CircleShape) {
    val context = LocalContext.current
    val version = ProfilePrefs.avatarVersion
    val bitmap = remember(version) { ProfilePrefs.avatar(context) }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(
                Sym.Person, null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(size * 0.58f),
            )
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileScreen(
    onOpenSettings: () -> Unit,
    profileViewModel: ProfileViewModel = hiltViewModel(),
    timeViewModel: TimeViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    ProfilePrefs.load(context)
    val session by profileViewModel.session.collectAsState()
    val time by timeViewModel.state.collectAsState()
    LaunchedEffect(Unit) { timeViewModel.onAction(TimeAction.RefreshState) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) ProfilePrefs.saveAvatar(context, uri)
    }
    var editName by remember { mutableStateOf(false) }

    val demo = DemoMode.isDemo(session.watch.address)
    val connected = session.phase is SessionPhase.Ready
    val watchName = time.watchName.ifBlank { session.watch.name }.ifBlank { "No watch" }

    GShockSmartSyncTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp + org.avmedia.gshockGoogleSync.ui.common.LocalBottomInset.current)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Profile", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp).weight(1f))
                    androidx.compose.material3.FilledTonalIconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.padding(end = 16.dp).size(48.dp),
                    ) { Icon(Sym.Settings, "Settings") }
                }

                val c = MaterialTheme.colorScheme
                val status = when { demo -> "Demo mode"; connected -> "Connected"; else -> "Not connected" }

                // Identity card: the picture on the left, name, watch and a status pill beside it.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp.card()))
                        .background(c.surfaceContainer)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        ProfileAvatar(
                            size = 88.dp,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp.card()),
                            modifier = Modifier.clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        )
                        Box(
                            modifier = Modifier.align(Alignment.BottomEnd).size(30.dp).clip(CircleShape).background(c.inverseSurface)
                                .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Sym.CameraAlt, "Change picture", tint = c.inverseOnSurface, modifier = Modifier.size(16.dp)) }
                    }
                    Column(Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.clip(MaterialTheme.shapes.small).clickable { editName = true },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                ProfilePrefs.name.ifBlank { "Add your name" },
                                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1,
                                color = if (ProfilePrefs.name.isBlank()) c.onSurfaceVariant else c.onSurface,
                            )
                            Icon(Sym.Edit, "Edit name", tint = c.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        }
                        Text(watchName, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1)
                        Row(
                            modifier = Modifier.padding(top = 10.dp).clip(CircleShape).background(c.surfaceContainerHigh).padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(if (connected || demo) androidx.compose.ui.graphics.Color(0xFF34C759) else c.onSurfaceVariant))
                            Text(status.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, color = c.onSurface)
                        }
                    }
                }

                // Bento: a tall light battery card (it fills like a tank) beside two small cards.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val features = org.avmedia.gshockGoogleSync.ui.common.LocalWatchFeatureManager.current
                    BatteryTank(time.batteryLevel, Modifier.weight(1f).fillMaxHeight(), steps = "GBD-200" in time.watchName)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Only watches with a thermometer: the GBD-200 has none, its reply holds no real temperature.
                        if (features.isFeatureSupported("time.temperature")) {
                            StatTile(Sym.Thermostat, "${time.temperature}\u00B0C", "Wrist temp", Modifier.fillMaxWidth().weight(1f))
                        }
                        StatTile(Sym.Bluetooth, if (demo) "Demo" else if (connected) "Live" else "Off", "Watch", Modifier.fillMaxWidth().weight(1f))
                    }
                }

                org.avmedia.gshockGoogleSync.ui.common.AccordionCard(Sym.Watch, "My watch", initiallyOpen = true) {
                    SettingRow(title = "Model", leading = { Icon(Sym.Watch, null, tint = MaterialTheme.colorScheme.primary) }) {
                        Text(watchName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    }
                    RowDivider()
                    SettingRow(title = "Status", leading = { Icon(Sym.Bluetooth, null, tint = MaterialTheme.colorScheme.primary) }) {
                        Text(
                            when {
                                demo -> "Demo mode"
                                connected -> "Connected"
                                else -> "Not connected"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (connected || demo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    RowDivider()
                    SettingRow(title = "Battery", leading = { Icon(Sym.BatteryFull, null, tint = MaterialTheme.colorScheme.primary) }) {
                        Column(horizontalAlignment = Alignment.End) {
                            // GBD-200: the scale is unconfirmed, show the raw step 0..6 instead of a percentage.
                            Text(if ("GBD-200" in time.watchName) "${(time.batteryLevel * 6 + 50) / 100} of 6" else "${time.batteryLevel}%", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            LinearProgressIndicator(
                                progress = { time.batteryLevel / 100f },
                                modifier = Modifier.padding(top = 6.dp).size(width = 96.dp, height = 6.dp),
                                color = if (time.batteryLevel < 20) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    if (org.avmedia.gshockGoogleSync.ui.common.LocalWatchFeatureManager.current.isFeatureSupported("time.temperature")) {
                        RowDivider()
                        SettingRow(title = "Temperature", leading = { Icon(Sym.Thermostat, null, tint = MaterialTheme.colorScheme.primary) }) {
                            Text("${time.temperature}\u00B0C", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (time.homeTime.isNotBlank()) {
                        RowDivider()
                        SettingRow(title = "Home time", leading = { Icon(Sym.Schedule, null, tint = MaterialTheme.colorScheme.primary) }) {
                            Text(time.homeTime, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (session.watch.address.isNotBlank() && !demo) {
                        RowDivider()
                        SettingRow(title = "Address") {
                            Text(session.watch.address, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                if (ProfilePrefs.avatarVersion >= 0 && ProfilePrefs.avatar(context) != null) {
                    TextButton(
                        onClick = { ProfilePrefs.removeAvatar(context) },
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp),
                    ) { Text("Remove picture") }
                }
            }
        }

        if (editName) {
            var text by remember { mutableStateOf(ProfilePrefs.name) }
            AlertDialog(
                onDismissRequest = { editName = false },
                title = { Text("Your name") },
                text = { OutlinedTextField(value = text, onValueChange = { text = it.take(30) }, singleLine = true, label = { Text("Name") }) },
                confirmButton = { TextButton(onClick = { ProfilePrefs.setName(context, text); editName = false }) { Text("Save") } },
                dismissButton = { TextButton(onClick = { editName = false }) { Text("Cancel") } },
            )
        }
    }
}

@Composable
private fun StatTile(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp.card()))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            org.avmedia.gshockGoogleSync.ui.common.AnimatedNumber(value, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
        }
    }
}

/** A light card whose fill rises with the battery level, like liquid in a tank. */
@Composable
private fun BatteryTank(level: Int, modifier: Modifier = Modifier, steps: Boolean = false) {
    val fill by androidx.compose.animation.core.animateFloatAsState(
        level.coerceIn(0, 100) / 100f,
        androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 120f), label = "tank",
    )
    val c = MaterialTheme.colorScheme
    Box(
        modifier
            .height(170.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp.card()))
            .background(c.inverseSurface),
    ) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(fill).background(c.inverseOnSurface.copy(alpha = 0.12f)))
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text("BATTERY", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, color = c.inverseOnSurface.copy(alpha = 0.6f))
            Column {
                // GBD-200: the watch sends a step 0..6 and its percentage scale is unconfirmed, so show the step.
                org.avmedia.gshockGoogleSync.ui.common.AnimatedNumber(if (steps) "${(level * 6 + 50) / 100} of 6" else "$level%", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = c.inverseOnSurface)
                Text(if (steps) "Battery step" else if (level < 20) "Low" else "Healthy", style = MaterialTheme.typography.bodySmall, color = c.inverseOnSurface.copy(alpha = 0.65f))
            }
        }
    }
}
