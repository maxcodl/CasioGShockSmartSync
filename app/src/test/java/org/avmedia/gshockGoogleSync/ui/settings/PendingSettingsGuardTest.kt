package org.avmedia.gshockGoogleSync.ui.settings

import org.avmedia.gshockapi.model.Settings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingSettingsGuardTest {
    @Test fun staleReadbackDoesNotConfirmA24HourFourSecondWrite() {
        val desired = Settings().apply {
            timeFormat = "24h"
            lightDuration = "4s"
        }
        val stale = Settings().apply {
            timeFormat = "12h"
            lightDuration = "2s"
        }

        assertFalse(SettingsViewModel.pendingWriteMatches(stale, desired))
    }

    @Test fun readbackConfirmsOnlyAfterTheWatchKeepsBothChanges() {
        val desired = Settings().apply {
            timeFormat = "24h"
            lightDuration = "4s"
        }
        val confirmed = Settings().apply {
            timeFormat = "24h"
            lightDuration = "4s"
        }

        assertTrue(SettingsViewModel.pendingWriteMatches(confirmed, desired))
    }
}
