package org.avmedia.gshockGoogleSync.ui.profile

import androidx.compose.material3.toShape
import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.res.painterResource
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
                val online = connected || demo
                val hasPicture = ProfilePrefs.avatarVersion >= 0 && ProfilePrefs.avatar(context) != null
                val pickPicture = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

                // You: picture, name, and the photo actions in one card.
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(36.dp.card()))
                        .background(c.surfaceContainerHigh)
                        .padding(20.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(
                            size = 96.dp,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp.card()),
                            modifier = Modifier.clickable { pickPicture() },
                        )
                        Column(Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.clip(MaterialTheme.shapes.small).clickable { editName = true },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    ProfilePrefs.name.ifBlank { "Add your name" },
                                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, maxLines = 1,
                                    color = if (ProfilePrefs.name.isBlank()) c.onSurfaceVariant else c.onSurface,
                                )
                                Icon(Sym.Edit, "Edit name", tint = c.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                            Row(
                                modifier = Modifier.padding(top = 10.dp).clip(CircleShape)
                                    .background(if (online) c.primaryContainer else c.surfaceContainerHighest)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(if (online) androidx.compose.ui.graphics.Color(0xFF34C759) else c.onSurfaceVariant))
                                Text(
                                    status, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                                    color = if (online) c.onPrimaryContainer else c.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.FilledTonalButton(onClick = { pickPicture() }) {
                            Icon(Sym.CameraAlt, null, modifier = Modifier.size(18.dp))
                            Text(if (hasPicture) "Change photo" else "Add photo", modifier = Modifier.padding(start = 8.dp))
                        }
                        if (hasPicture) {
                            TextButton(onClick = { ProfilePrefs.removeAvatar(context) }) { Text("Remove") }
                        }
                    }
                }

                // The watch: its picture, battery as steps (or a bar) and the connection details.
                val features = org.avmedia.gshockGoogleSync.ui.common.LocalWatchFeatureManager.current
                val steps = "GBD-200" in time.watchName
                val low = time.batteryLevel in 1..19
                val batteryColor = if (low) c.error else c.primary
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(36.dp.card()))
                        .background(c.surfaceContainerHigh),
                ) {
                    Row(Modifier.padding(start = 24.dp, end = 12.dp, top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Your watch", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                            Text(watchName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                            // Vertical battery (filled from the bottom) beside a bold percentage.
                            // The GBD-200 only sends a step 0..6, so its % is an estimate (step x 100 / 6) and it gets 6 blocks.
                            val blocks = if (steps) 6 else 5
                            val filled = (time.batteryLevel * blocks + 50) / 100
                            val shape = { r: Int -> androidx.compose.foundation.shape.RoundedCornerShape(r.dp) }
                            Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.width(16.dp).height(5.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)).background(c.onSurfaceVariant))
                                    Column(
                                        Modifier.width(44.dp).height(82.dp).border(2.5.dp, c.onSurfaceVariant, shape(10)).padding(5.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        repeat(blocks) { i ->
                                            val on = blocks - 1 - i < filled
                                            Box(Modifier.fillMaxWidth().weight(1f).clip(shape(3)).background(if (on) batteryColor else c.surfaceContainerHighest))
                                        }
                                    }
                                }
                                Column(Modifier.padding(start = 16.dp)) {
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        org.avmedia.gshockGoogleSync.ui.common.AnimatedNumber(
                                            "${time.batteryLevel}",
                                            fontSize = 48.sp, fontWeight = FontWeight.Black, color = batteryColor,
                                        )
                                        Text(
                                            "%", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = batteryColor,
                                            modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                                        )
                                    }
                                    Text(
                                        when {
                                            time.batteryLevel >= 67 -> "Battery good"
                                            time.batteryLevel >= 34 -> "Battery okay"
                                            time.batteryLevel > 0 -> "Battery low"
                                            else -> "Battery unknown"
                                        },
                                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                                    )
                                    if (steps) Text(
                                        "About: $filled of 6 steps",
                                        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }
                        }
                        val picture = org.avmedia.gshockGoogleSync.ui.others.watchImageResId(watchName)
                        if (picture == org.avmedia.gshockGoogleSync.R.drawable.gbd_200) {
                            org.avmedia.gshockGoogleSync.ui.others.GbdWatch(
                                Modifier.height(150.dp),
                                connected = online,
                                screen = org.avmedia.gshockGoogleSync.ui.others.rememberGbdCycle().value,
                            )
                        } else Image(painterResource(picture), watchName, modifier = Modifier.height(150.dp))
                    }
                    Column(Modifier.padding(top = 8.dp, bottom = 8.dp)) {
                        SettingRow(title = "Connection", leading = { Icon(Sym.Bluetooth, null, tint = c.primary) }) {
                            Text(status, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = if (online) c.primary else c.onSurfaceVariant)
                        }
                        if (features.isFeatureSupported("time.temperature")) {
                            RowDivider()
                            SettingRow(title = "Temperature", leading = { Icon(Sym.Thermostat, null, tint = c.primary) }) {
                                Text("${time.temperature}°C", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (time.homeTime.isNotBlank()) {
                            RowDivider()
                            SettingRow(title = "Home time", leading = { Icon(Sym.Schedule, null, tint = c.primary) }) {
                                Text(org.avmedia.gshockGoogleSync.ui.time.cityCase(time.homeTime), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (session.watch.address.isNotBlank() && !demo) {
                            RowDivider()
                            SettingRow(title = "Address", leading = { Icon(Sym.Watch, null, tint = c.primary) }) {
                                Text(session.watch.address, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                            }
                        }
                    }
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

