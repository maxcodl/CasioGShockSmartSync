package org.avmedia.gshockGoogleSync.ui.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class LastSyncLabelTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun ms(d: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 12, d, h, m, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun showsTodayYesterdayOrDate() {
        val now = ms(17, 12, 0)
        assertNull(lastSyncLabel(0L, now, zone))
        assertEquals("Last time sync: Today 11:45", lastSyncLabel(ms(17, 11, 45), now, zone))
        assertEquals("Last time sync: Yesterday 09:05", lastSyncLabel(ms(16, 9, 5), now, zone))
        assertEquals("Last time sync: 3 Dec 18:30", lastSyncLabel(ms(3, 18, 30), now, zone))
    }

    @Test
    fun followsTheTwelveHourChoice() {
        val now = ms(17, 20, 0)
        assertEquals("Last time sync: Today 6:30 PM", lastSyncLabel(ms(17, 18, 30), now, zone, is24 = false))
        assertEquals("Last time sync: Today 18:30", lastSyncLabel(ms(17, 18, 30), now, zone, is24 = true))
    }
}
