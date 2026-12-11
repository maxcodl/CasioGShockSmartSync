package org.avmedia.gshockGoogleSync.log

import org.avmedia.gshockapi.log.WatchTrafficLog
import org.junit.Assert.assertEquals
import org.junit.Test

class DeveloperModeTest {
    private val sample = listOf(
        WatchTrafficLog.Entry(1, 1000L, WatchTrafficLog.Direction.LINK, null, "BLE Connected", "", true, "OK"),
        WatchTrafficLog.Entry(2, 2000L, WatchTrafficLog.Direction.TX, 0x10, "0x10 kind", "10", true, "Sent OK"),
        WatchTrafficLog.Entry(3, 3000L, WatchTrafficLog.Direction.BUTTON, 0x10, "Button FIND_PHONE", "10 00 ... 02", true, "byte[8]=2"),
        WatchTrafficLog.Entry(4, 4000L, WatchTrafficLog.Direction.TX, 0x09, "0x09 time", "09 01", false, "Send FAILED"),
        WatchTrafficLog.Entry(5, 5000L, WatchTrafficLog.Direction.RX, 0x28, "0x28 condition", "28 06", true, "Handled OK"),
        WatchTrafficLog.Entry(6, 6000L, WatchTrafficLog.Direction.RX, 0xFF, "0xFF error", "FF 81", false, "Refused"),
    )

    @Test
    fun filtersNewestFirstByCategoryAndFailure() {
        assertEquals(listOf(6L, 5L, 4L, 3L, 2L, 1L), DeveloperMode.filterEntries(sample, DeveloperLogFilter.ALL).map { it.id })
        assertEquals(listOf(3L), DeveloperMode.filterEntries(sample, DeveloperLogFilter.BUTTONS).map { it.id })
        assertEquals(listOf(4L, 2L), DeveloperMode.filterEntries(sample, DeveloperLogFilter.TX).map { it.id })
        assertEquals(listOf(6L, 5L), DeveloperMode.filterEntries(sample, DeveloperLogFilter.RX).map { it.id })
        assertEquals(listOf(6L, 4L), DeveloperMode.filterEntries(sample, DeveloperLogFilter.FAILED).map { it.id })
        assertEquals(listOf(1L), DeveloperMode.filterEntries(sample, DeveloperLogFilter.LINK).map { it.id })
    }

    @Test
    fun summarizesSentRecvAndButtonCounts() {
        val summary = DeveloperMode.summarizeEntries(sample)
        assertEquals(6, summary.total)
        assertEquals(1, summary.buttons)
        assertEquals(1, summary.txOk)
        assertEquals(1, summary.txFail)
        assertEquals(1, summary.rxOk)
        assertEquals(1, summary.rxFail)
    }
}
