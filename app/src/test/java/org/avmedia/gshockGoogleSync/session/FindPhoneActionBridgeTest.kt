package org.avmedia.gshockGoogleSync.session

import org.junit.Assert.assertEquals
import org.junit.Test

class FindPhoneActionBridgeTest {
    @Test
    fun findPhoneRingsWhenTriggerActionsIsOff() {
        var ranActions = 0
        var rang = 0
        SessionEventBridge.handleFindPhoneEvent(
            triggerActions = false,
            onRunActions = { ranActions++ },
            onRingPhone = { rang++ },
        )
        assertEquals(0, ranActions)
        assertEquals(1, rang)
    }

    @Test
    fun findPhoneRunsActionsWhenTriggerActionsIsOn() {
        var ranActions = 0
        var rang = 0
        SessionEventBridge.handleFindPhoneEvent(
            triggerActions = true,
            onRunActions = { ranActions++ },
            onRingPhone = { rang++ },
        )
        assertEquals(1, ranActions)
        assertEquals(0, rang)
    }
}
