package org.avmedia.gshockGoogleSync.ui.move

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.avmedia.gshockGoogleSync.ui.watchhealth.WatchSettingsAccess
import org.avmedia.gshockapi.io.HandSetIOFunctional
import org.avmedia.gshockapi.io.MoveSettingCodecs
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MoveControlsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun dispatchesBuzzerRunLocationAndHandMotorCommands() = runTest {
        val rawSent = mutableListOf<ByteArray>()
        val handCmds = mutableListOf<List<HandSetIOFunctional.HandSetCommand>>()
        val vm = MoveControlsViewModel(
            access = WatchSettingsAccess(),
            sendRawCmd = { rawSent += it },
            handWriter = { cmds ->
                handCmds += cmds
                true
            },
            ioDispatcher = dispatcher,
        )

        vm.startSynchronousBuzzer(2)
        vm.stopSynchronousBuzzer(2)
        vm.pushRunLocationPing(15)
        vm.adjustHandMotor(motor = 1, commandId = 2, counter = 40)
        advanceUntilIdle()

        assertArrayEquals(MoveSettingCodecs.encodeSynchronousBuzzerStart(2), rawSent[0])
        assertArrayEquals(MoveSettingCodecs.encodeSynchronousBuzzerStop(2), rawSent[1])
        assertArrayEquals(MoveSettingCodecs.encodeRunModeLocation(command = 1, value = 15), rawSent[2])
        assertEquals(1, handCmds.size)
        assertEquals(HandSetIOFunctional.HandSetCommand(2, 1, 40), handCmds[0][0])
        assertTrue(vm.ui.value.statusMessage.contains("confirmed"))
    }

    @Test
    fun ringWatchRingsThenStopsByItself() = runTest {
        val rawSent = mutableListOf<ByteArray>()
        val vm = MoveControlsViewModel(WatchSettingsAccess(), { rawSent += it }, { true }, dispatcher)

        vm.ringWatch()
        vm.ringWatch() // ignored while ringing
        assertTrue(vm.ui.value.ringing)
        advanceUntilIdle()

        assertEquals(2, rawSent.size)
        assertArrayEquals(byteArrayOf(0x01, 0x02), rawSent[0])
        assertArrayEquals(byteArrayOf(0x01, 0x00), rawSent[1])
        assertFalse(vm.ui.value.ringing)
    }

    @Test
    fun timerNameOutsideOneToFiveIsNeverSent() = runTest {
        val rawSent = mutableListOf<ByteArray>()
        val vm = MoveControlsViewModel(WatchSettingsAccess(), { rawSent += it }, { true }, dispatcher)

        vm.setTimerName(0, "A")
        vm.setTimerName(6, "A")
        advanceUntilIdle()

        assertTrue(rawSent.isEmpty())
        assertFalse(vm.ui.value.working)
    }
}
