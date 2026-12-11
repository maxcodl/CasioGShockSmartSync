package org.avmedia.gshockGoogleSync

import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.avmedia.gshockGoogleSync.plugins.Capabilities
import org.avmedia.gshockGoogleSync.session.SessionManager
import org.avmedia.gshockGoogleSync.ui.common.WatchFeatureManager
import org.avmedia.gshockGoogleSync.ui.watchhealth.NotificationSettingsViewModel
import org.avmedia.gshockGoogleSync.ui.watchhealth.WatchSettingsAccess
import org.avmedia.gshockGoogleSync.ui.watchhealth.hasTideWatch
import org.avmedia.gshockGoogleSync.ui.watchhealth.hasWatchNotificationSettings
import org.avmedia.gshockGoogleSync.watchvalues.SettingCheck
import org.avmedia.gshockGoogleSync.watchvalues.WatchSettingRegistry
import org.avmedia.gshockapi.WatchInfo
import org.avmedia.gshockapi.io.NotificationManagerCodec
import org.avmedia.gshockapi.io.NotificationSoundCodec
import org.avmedia.smartsync.plugin.api.Capability
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MoveSupportTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        WatchInfo.reset()
        Dispatchers.resetMain()
    }

    @Test
    fun featureManagerExposesMoveStepsNotificationsTideAndHandReset() {
        val fm = WatchFeatureManager(mockk<SessionManager>(relaxed = true))

        WatchInfo.setNameAndModel("CASIO GBX-100")
        assertTrue(fm.isFeatureSupported("time.step_counter"))
        assertTrue(fm.isFeatureSupported("operation_tone.vibrate"))
        assertTrue(fm.isFeatureSupported("watch.tide"))
        assertTrue(fm.isFeatureSupported("actions.hand_reset"))
        assertTrue(hasTideWatch())
        assertTrue(hasWatchNotificationSettings())

        WatchInfo.setNameAndModel("CASIO GBD-200")
        assertTrue(fm.isFeatureSupported("time.step_counter"))
        assertFalse(fm.isFeatureSupported("actions.hand_reset")) // all digital, no hands
        assertFalse(hasTideWatch())
        assertTrue(hasWatchNotificationSettings())

        WatchInfo.setNameAndModel("CASIO OCW-S400")
        assertFalse(hasTideWatch())
        assertFalse(hasWatchNotificationSettings())
        assertFalse(fm.isFeatureSupported("actions.hand_reset"))
    }

    @Test
    fun capabilitiesIncludeStepsAndNotificationsForMoveWatches() {
        WatchInfo.setNameAndModel("CASIO GBD-100")
        val caps = Capabilities.connected(notifications = true)
        assertTrue(Capability.STEPS in caps)
        assertTrue(Capability.NOTIFICATIONS in caps)
    }

    @Test
    fun notificationSettingsViewModelReadsBoth0x42And0x3D() {
        val soundFrame = byteArrayOf(0x42, 0x0A, 0x05, 0x01, 0x02, 0x40, 0x02)
        val managerFrame = byteArrayOf(
            0x3D, 0x30, 0x01, 0x02, 0x01, 0x00, 0x03,
            0x02, 0x2F, 0x28, 0x00, 0x28, 0x00, 0x28, 0x00, 0xFA.toByte(), 0x00, 0x01,
        )
        val access = mockk<WatchSettingsAccess>(relaxed = true)
        coEvery { access.read(NotificationSoundCodec.CODE) } returns soundFrame
        coEvery { access.read(NotificationManagerCodec.CODE) } returns managerFrame

        val vm = NotificationSettingsViewModel(access)
        val ui = vm.ui.value
        assertNotNull(ui.sounds)
        assertNotNull(ui.manager)
        assertEquals(1, ui.manager?.language)
        assertEquals(1, ui.manager?.offAtNight)
        assertEquals(1, ui.manager?.popUpSize)
        // Index 6 = 0x02: not off on the watch, off during an activity.
        assertEquals(false, ui.limits?.watchOff)
        assertEquals(true, ui.limits?.offDuringActivity)
    }

    @Test
    fun watchSettingRegistryValidatesMoveBleAlertSettings() {
        val setting = WatchSettingRegistry.find("ble_alert_call")!!
        val check = WatchSettingRegistry.check(setting, 2, "CASIO GBD-200")
        assertTrue(check is SettingCheck.Ok)
        val frame = ByteArray(11) { if (it == 0) 0x11 else 0 }
        val updated = setting.change(frame, 2)!!
        assertEquals(0x80.toByte(), updated[1])
    }
}
