package org.avmedia.gshockGoogleSync.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import org.avmedia.gshockGoogleSync.theme.GShockSmartSyncTheme
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.ui.others.ConnectedPanel
import org.avmedia.gshockGoogleSync.ui.others.ConnectingPanel
import org.avmedia.gshockGoogleSync.ui.others.WaitingPanel
import org.avmedia.gshockGoogleSync.ui.others.PairedDeviceList
import org.avmedia.gshockGoogleSync.ui.others.PAIRED_DEVICES_TAG
import org.avmedia.gshockGoogleSync.ui.others.PreConnectionViewModel.DeviceItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** The watch list of the pre-connection screen: names, the red arrow on the last connected watch, the switch of an always-connected watch. */
class PreConnectionScreenshotTest : ScreenshotTest() {
    private val ga = DeviceItem("GA-B2100", "AA:BB:CC:DD:EE:01", isLastUsed = true)
    private val gw = DeviceItem("GW-B5600", "AA:BB:CC:DD:EE:02")
    private fun dw(allow: Boolean) = DeviceItem("DW-H5600", "AA:BB:CC:DD:EE:03", isLastUsed = false, isAlwaysConnected = true, allowConnection = allow)

    // The list is half the screen wide.
    @Composable
    private fun List(allow: Boolean) =
        PairedDeviceList(listOf(ga, gw, dw(allow)), onDisassociate = {}, onAllowConnection = { _, _ -> }, modifier = Modifier.width(206.dp).height(180.dp))

    @Test fun switchOnLight() = snap("watch_list_simple_switch_on", false) { List(true) }
    @Test fun switchOnDark() = snap("watch_list_simple_switch_on", true) { List(true) }
    @Test fun switchOffLight() = snap("watch_list_simple_switch_off", false) { List(false) }
    @Test fun switchOffDark() = snap("watch_list_simple_switch_off", true) { List(false) }
    // The Time tab's world clock in 12-hour mode.
    @Test fun worldClockDark() = snap("world_clock", true) {
        org.avmedia.gshockGoogleSync.ui.time.WorldClockView(is24 = false)
    }
    // The pairing guide at 8 s, the PAIRING step: the watch shows its G-SHOCK splash.
    @Test fun gbdGuidePairingSplash() = snap("gbd_guide_pairing_splash", false) {
        org.avmedia.gshockGoogleSync.ui.others.GbdWatch(
            androidx.compose.ui.Modifier.height(300.dp), org.avmedia.gshockGoogleSync.ui.others.WatchScript.GUIDE,
            androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(8f) },
        )
    }

    @Test
    fun connectedPanelNamesTheWatchAsConnected() {
        composeRule.setContent {
            GShockSmartSyncTheme {
                Box {
                    ConnectedPanel("GBD-200", R.drawable.gbd_200)
                }
            }
        }

        composeRule.onNodeWithText("Connected to GBD-200").assertExists()
        composeRule.onNodeWithText("Tap the connected watch or use Back to return.").assertExists()
    }

    @Test
    fun waitingPanelDoesNotSayConnectingBeforeWatchIsFound() {
        composeRule.setContent {
            GShockSmartSyncTheme {
                Box { WaitingPanel("GBD-200", R.drawable.gbd_200) }
            }
        }

        composeRule.onNodeWithText("Waiting for GBD-200").assertExists()
        composeRule.onAllNodesWithText("Connecting to GBD-200").assertCountEquals(0)
    }

    @Test
    fun connectingPanelIsUsedAfterWatchIsFound() {
        composeRule.setContent {
            GShockSmartSyncTheme {
                Box { ConnectingPanel("GBD-200", R.drawable.gbd_200) }
            }
        }

        composeRule.onNodeWithText("Connecting to GBD-200").assertExists()
        composeRule.onAllNodesWithText("Waiting for GBD-200").assertCountEquals(0)
    }

    @Test
    fun choosingAWatchCardCallsTheConnectedWatchChoice() {
        var chosenAddress: String? = null
        composeRule.setContent {
            GShockSmartSyncTheme {
                PairedDeviceList(
                    listOf(ga),
                    onChoose = { chosenAddress = it.address },
                    onDisassociate = {},
                    onAllowConnection = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithText("GA-B2100").performClick()
        assertEquals(ga.address, chosenAddress)
    }

    @Test
    fun cardKeepsItsHeightWhileTheListScrolls() {
        val devices = (1..10).map { DeviceItem("Watch $it", "AA:BB:CC:DD:EE:%02X".format(it)) }

        composeRule.setContent {
            GShockSmartSyncTheme {
                Box {
                    PairedDeviceList(devices, onDisassociate = {}, onAllowConnection = { _, _ -> }, modifier = Modifier.width(206.dp).height(180.dp))
                }
            }
        }

        val card = composeRule.onNodeWithTag(PAIRED_DEVICES_TAG)
        val initialHeight = card.fetchSemanticsNode().boundsInRoot.height
        composeRule.onNodeWithText("Watch 10").performScrollTo()
        assertEquals(initialHeight, card.fetchSemanticsNode().boundsInRoot.height, 0.5f)
    }
}
