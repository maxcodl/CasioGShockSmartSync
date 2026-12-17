package org.avmedia.gshockGoogleSync.pairing

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingConnectTest {
    @Test fun anAdmittedDisconnectedWatchGetsAStandingConnect() {
        assertTrue(shouldArmPendingConnect(admitted = true, alwaysConnected = false, connected = false))
    }

    @Test fun aConnectedWatchGetsNone() {
        assertFalse(shouldArmPendingConnect(admitted = true, alwaysConnected = false, connected = true))
    }

    @Test fun aWatchTheListDoesNotAdmitGetsNone() {
        assertFalse(shouldArmPendingConnect(admitted = false, alwaysConnected = false, connected = false))
    }

    @Test fun anAlwaysConnectedModelKeepsItsOwnRules() {
        assertFalse(shouldArmPendingConnect(admitted = true, alwaysConnected = true, connected = false))
    }
}
