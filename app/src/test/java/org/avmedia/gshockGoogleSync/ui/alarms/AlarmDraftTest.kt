package org.avmedia.gshockGoogleSync.ui.alarms

import org.avmedia.gshockapi.model.Alarm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlarmDraftTest {
    @Test fun draftRoundTripsIncludingEditedTimeEnabledAndName() {
        val alarms = listOf(
            Alarm(6, 30, enabled = true, name = "Wake up"),
            Alarm(7, 45, enabled = false, name = null),
        )

        assertEquals(alarms, AlarmDraft.decode(AlarmDraft.encode(alarms), 2))
    }

    @Test fun draftWithWrongAlarmCountOrInvalidTimeIsRejected() {
        assertNull(AlarmDraft.decode(AlarmDraft.encode(listOf(Alarm(6, 30, true))), 2))
        assertNull(AlarmDraft.decode("[{\"hour\":25,\"minute\":0,\"enabled\":true}]", 1))
    }
}
