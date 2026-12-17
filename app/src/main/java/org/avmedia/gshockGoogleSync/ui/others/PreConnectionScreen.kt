package org.avmedia.gshockGoogleSync.ui.others

import androidx.compose.material3.toShape
import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.PlayArrow
import android.widget.Toast
import androidx.compose.ui.unit.Dp
import AppText
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.IntentSender
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.avmedia.gshockGoogleSync.session.LinkState
import org.avmedia.gshockGoogleSync.session.SessionPhase
import org.avmedia.gshockGoogleSync.session.SessionState
import org.avmedia.gshockGoogleSync.session.WatchList
import org.avmedia.gshockGoogleSync.session.WatchSwitch
import androidx.compose.runtime.setValue
import org.avmedia.gshockGoogleSync.BuildConfig
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.pairing.CompanionDeviceHelper
import org.avmedia.gshockGoogleSync.theme.GShockSmartSyncTheme
import org.avmedia.gshockGoogleSync.ui.common.AppButton
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.AppSnackbar
import org.avmedia.gshockGoogleSync.ui.common.InfoButton
import org.avmedia.gshockGoogleSync.utils.LocalDataStorage
import org.avmedia.gshockGoogleSync.utils.Utils
import org.avmedia.gshockapi.ICDPDelegate
import timber.log.Timber

// Constants for Bluetooth and Timeout logic
private const val BOND_STATE_NONE = BluetoothDevice.BOND_NONE
private const val BOND_STATE_BONDING = BluetoothDevice.BOND_BONDING
private const val BOND_STATE_BONDED = BluetoothDevice.BOND_BONDED
private const val PAIRING_TIMEOUT_MS = 60000L
private const val GUIDELINE_LIST_TOP = 0.78f

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@SuppressLint("MissingPermission")
@Composable
fun PreConnectionScreen(
    ptrConnectionViewModel: PreConnectionViewModel = viewModel(),
    /** Set when the list is opened from the connected screens: the choice (a tap on the connected watch goes back to it). */
    watchSwitch: WatchSwitch? = null,
    sessionState: SessionState = SessionState(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val watchName by ptrConnectionViewModel.watchName.collectAsState()
    val triggerPairing by ptrConnectionViewModel.triggerPairing.collectAsState()
    val pairedDevices by ptrConnectionViewModel.pairedDevices.collectAsState()
    val showPreparing by ptrConnectionViewModel.showPreparing.collectAsState()
    val pluginsVm: org.avmedia.gshockGoogleSync.plugins.PluginsViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel()

    val timeoutJob = remember { mutableStateOf<Job?>(null) }
    var showScan by remember { mutableStateOf(false) }

    val handleSuccessfulPairing = { device: BluetoothDevice ->
        timeoutJob.value?.cancel()
        val deviceLog: Map<String, String> = CompanionDeviceHelper.createDeviceLog(device)
        Timber.i("Pairing success detected: $deviceLog")

        val name = device.name ?: ""
        ptrConnectionViewModel.setDevice(device.address, name)
        // From the connected screens: the new watch is the chosen one (the old one was let go for the pairing).
        watchSwitch?.choose(device.address)
    }

    // BroadcastReceiver for ROMs like IodeOS where CDM intent returns null data
    DisposableEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) {
                    if (BluetoothDevice.ACTION_BOND_STATE_CHANGED == intent.action) {
                        val device: BluetoothDevice? =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                intent.getParcelableExtra(
                                    BluetoothDevice.EXTRA_DEVICE,
                                    BluetoothDevice::class.java
                                )
                            } else {
                                @Suppress("DEPRECATION")
                                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                            }

                        val bondState =
                            intent.getIntExtra(
                                BluetoothDevice.EXTRA_BOND_STATE,
                                BOND_STATE_NONE
                            )
                        val prevBondState =
                            intent.getIntExtra(
                                BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE,
                                BOND_STATE_NONE
                            )

                        if (device != null) {
                            when (bondState) {
                                BOND_STATE_BONDED -> handleSuccessfulPairing(device)
                                BOND_STATE_NONE ->
                                    if (prevBondState == BOND_STATE_BONDING) {
                                        timeoutJob.value?.cancel()
                                        WatchList.pairingEnded()
                                    }
                            }
                        }
                    }
                }
            }

        val filter = IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }

        onDispose {
            context.unregisterReceiver(receiver)
            timeoutJob.value?.cancel()
        }
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // 1. Extract the device using your helper
            val device = CompanionDeviceHelper.extractDevice(result.data)

            if (device != null) {
                // CDM has already created the association. Persist it now rather
                // than waiting for Android's bond broadcast, which is not
                // consistently delivered on older Android/OEM builds.
                handleSuccessfulPairing(device)

                // 2. Check if we need to bond
                if (device.bondState != BluetoothDevice.BOND_BONDED) {
                    Timber.i("Starting OS pairing (createBond) for ${device.address}")

                    // 3. Trigger the actual system pairing dialog
                    val bondStarted = device.createBond()
                    Timber.i("OS pairing request for ${device.address} accepted=$bondStarted")

                    // Start a timeout job to catch if the user cancels the dialog
                    timeoutJob.value?.cancel()
                    timeoutJob.value = scope.launch {
                        delay(PAIRING_TIMEOUT_MS)
                        Timber.w("Pairing timed out")
                        WatchList.pairingEnded()
                        // Handle UI timeout state here if needed
                    }
                }
            }
        } else {
            Timber.i("CDM Association cancelled by user")
            WatchList.pairingEnded()
        }
    }


    PreparingPairingDialog(visible = showPreparing, ptrConnectionViewModel = ptrConnectionViewModel)

    if (showScan) {
        WatchScanDialog(
            onPick = { address ->
                Timber.i("Watch picked from scan list: $address")
                showScan = false
                ptrConnectionViewModel.associateWithUi(
                    context,
                    object : ICDPDelegate {
                        override fun onChooserReady(chooserLauncher: IntentSender) {
                            launcher.launch(IntentSenderRequest.Builder(chooserLauncher).build())
                        }

                        override fun onError(error: String) {
                            Timber.i(error)
                            WatchList.pairingEnded()
                        }
                    }
                )
            },
            onDismiss = {
                showScan = false
                WatchList.pairingEnded()
            }
        )
    }

    LaunchedEffect(triggerPairing) {
        if (triggerPairing) {
            ptrConnectionViewModel.associate(
                context,
                object : ICDPDelegate {
                    override fun onChooserReady(chooserLauncher: IntentSender) {
                        launcher.launch(IntentSenderRequest.Builder(chooserLauncher).build())
                        ptrConnectionViewModel.onPairingTriggered()
                    }

                    override fun onError(error: String) {
                        AppSnackbar("Auto-pairing error: $error")
                        ptrConnectionViewModel.onPairingTriggered()
                    }
                }
            )
        }
    }

    GShockSmartSyncTheme {
        // Pure black behind the watch picture, so its black case blends in instead of looking pasted on.
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()) {
                AppCard(containerColor = Color.Transparent, modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (pairedDevices.isNotEmpty()) {
                            val pairedName = (pairedDevices.firstOrNull { it.isLastUsed } ?: pairedDevices.first()).name
                            val watchIsReady = watchSwitch != null && sessionState.phase is SessionPhase.Ready
                            if (watchIsReady && sessionState.link == LinkState.UP) {
                                ConnectedPanel(
                                    name = pairedName,
                                    imageResId = watchImageResId(watchName),
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            } else if (sessionState.isSetupComplete) {
                                ConnectingPanel(
                                    name = pairedName,
                                    imageResId = watchImageResId(watchName),
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            } else {
                                WaitingPanel(
                                    name = pairedName,
                                    imageResId = watchImageResId(watchName),
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            }
                        } else {
                        androidx.compose.material3.MaterialTheme.colorScheme.let { cs ->
                            org.avmedia.gshockGoogleSync.ui.common.SpinningShape(
                                @OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class) androidx.compose.material3.MaterialShapes.Cookie12Sided.toShape(),
                                380.dp, cs.primaryContainer.copy(alpha = 0.22f), 60,
                                Modifier.align(Alignment.Center),
                            )
                        }
                        WatchScreen(
                            modifier = Modifier.fillMaxSize(),
                            imageResId = watchImageResId(watchName),
                            isAlwaysConnected = org.avmedia.gshockapi.WatchInfo.isAlwaysConnected(watchName),
                            // The pairing steps are only for a watch that is not saved yet.
                            instructionResId = connectInstructionResId(watchName)
                        )
                        }


                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 16.dp)
                                    .fillMaxWidth(0.5f)
                                    .heightIn(max = 200.dp)
                        ) {
                            PairedDeviceList(
                                devices = pairedDevices,
                                onChoose = watchSwitch?.let { switch -> { device -> switch.choose(device.address) } },
                                onDisassociate = { device ->
                                    ptrConnectionViewModel.disassociate(context, device.address)
                                },
                                onAllowConnection = { device, allow ->
                                    ptrConnectionViewModel.toggleAllowConnection(device.address, allow)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Phone notifications cannot arrive while Android's notification access is off.
                        org.avmedia.gshockGoogleSync.ui.settings.NotificationAccessBanner(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 80.dp, start = 16.dp, end = 16.dp)
                        )

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = 24.dp, end = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                        ) {
                            androidx.compose.material3.Surface(
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                InfoButton(
                                    infoText =
                                        stringResource(R.string.connection_screen_info) +
                                                "<p>" + org.avmedia.gshockapi.io.TideStations.ATTRIBUTION + "</p>" +
                                                "<p>" + "v" +
                                                BuildConfig.VERSION_NAME +
                                                "</p>"
                                )
                                }
                            }
                        PairButton(
                            modifier = Modifier,
                            isFlashing = pairedDevices.isEmpty(),
                            onClick = {
                                watchSwitch?.startPairing()
                                showScan = true
                            }
                        )
                        }
                    }
                }
            }
        }
    }
}

// --- Composable Components ---

/** Shown in the watch list while the selected watch is already connected. */
@Composable
internal fun ConnectedPanel(name: String, imageResId: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
    ) {
        if (imageResId == org.avmedia.gshockGoogleSync.R.drawable.gbd_200) {
            GbdWatch(Modifier.height(300.dp), WatchScript.IDLE, rememberWatchClock(WatchScript.IDLE))
        } else androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(imageResId),
            contentDescription = null,
            modifier = Modifier.height(300.dp),
        )
        Text(
            "Connected to $name",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        )
        Text(
            "Tap the connected watch or use Back to return.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

/** Shown while no saved watch has appeared yet. */
@Composable
internal fun WaitingPanel(name: String, imageResId: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
    ) {
        if (imageResId == org.avmedia.gshockGoogleSync.R.drawable.gbd_200) {
            GbdWatch(Modifier.height(300.dp), WatchScript.IDLE, rememberWatchClock(WatchScript.IDLE), connecting = ConnectingLook.POSITIVE)
        } else androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(imageResId),
            contentDescription = null,
            modifier = Modifier.height(300.dp),
        )
        Text(
            "Waiting for $name",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        )
        Text(
            if (imageResId == org.avmedia.gshockGoogleSync.R.drawable.gbd_200)
                "Keep the watch near the phone. If it is lying still, pick it up or move it to wake it."
            else "Keep the watch near the phone and wake it if needed.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

/** Shown after the watch has been found and BLE setup is in progress. */
@Composable
internal fun ConnectingPanel(name: String, imageResId: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
    ) {
        if (imageResId == org.avmedia.gshockGoogleSync.R.drawable.gbd_200) {
            // No button-hold hint: holding a button does not start Bluetooth on the GBD-200.
            GbdWatch(Modifier.height(300.dp), WatchScript.IDLE, rememberWatchClock(WatchScript.IDLE), connecting = ConnectingLook.NEGATIVE)
        } else androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(imageResId),
            contentDescription = null,
            modifier = Modifier.height(300.dp),
        )
        Text(
            "Connecting to $name",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        )
        Text(
            if (imageResId == org.avmedia.gshockGoogleSync.R.drawable.gbd_200)
                "The watch was found. Setting up the Bluetooth connection."
            else "The watch was found. Setting up the Bluetooth connection.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
fun PairButton(modifier: Modifier = Modifier, onClick: () -> Unit, isFlashing: Boolean = false) {
    val transition = rememberInfiniteTransition("flashing")
    val alpha by
    transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec =
            infiniteRepeatable(
                tween(1000, easing = LinearEasing),
                RepeatMode.Reverse
            ),
        label = "alpha"
    )

    androidx.compose.material3.ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier.alpha(if (isFlashing) alpha else 1f),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        icon = { Icon(Sym.Add, null) },
        text = { Text(stringResource(R.string.add_watch)) },
    )
}

/** The connection instruction shown over the watch picture, for watches that need their own. */
fun connectInstructionResId(watchName: String): Int? = when {
    "OCW-S400" in watchName -> R.string.ocw_s400_connect_instruction
    "OCW-S7000" in watchName -> R.string.ocw_s7000_connect_instruction
    "GBD-200" in watchName -> R.string.gbd_200_connect_instruction
    else -> null
}

@Composable
fun WatchScreen(
    imageResId: Int,
    isAlwaysConnected: Boolean,
    modifier: Modifier = Modifier,
    instructionResId: Int? = null
) {
    Box(modifier = modifier) {
        if (instructionResId != null) {
            WatchImageWithOverlayAlwaysConnected(Modifier, imageResId, instructionResId)
        } else if (isAlwaysConnected) {
            WatchImageWithOverlayAlwaysConnected(Modifier, imageResId)
        } else {
            WatchImageWithOverlay(Modifier, imageResId, 0.55f)
        }
    }
}

@Composable
fun PreparingPairingDialog(visible: Boolean, ptrConnectionViewModel: PreConnectionViewModel) {
    if (!visible) return
    AlertDialog(
        onDismissRequest = { ptrConnectionViewModel.hidePreparing() },
        title = { AppText(stringResource(R.string.looking_for_a_device)) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(16.dp))
                AppText(stringResource(R.string.press_and_hold_connection_button_to_continue))
            }
        },
        confirmButton = {},
        dismissButton = {
            AppButton(
                onClick = { ptrConnectionViewModel.hidePreparing() },
                text = stringResource(android.R.string.cancel)
            )
        }
    )
}