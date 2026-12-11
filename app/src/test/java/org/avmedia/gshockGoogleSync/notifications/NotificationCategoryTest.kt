package org.avmedia.gshockGoogleSync.notifications

import org.avmedia.gshockGoogleSync.services.NotificationMonitorService
import org.avmedia.gshockapi.NotificationType
import org.junit.Assert.assertEquals
import org.junit.Test

/** The category byte the watch gets: 1 incoming call, 2 missed call, 4 chat, 5 schedule, 6 e-mail, 0 other. */
class NotificationCategoryTest {
    private fun type(pkg: String, category: String?) = NotificationMonitorService.classify(pkg, category)

    @Test
    fun emojiBecomeTextSmileysOrAreDropped() {
        assertEquals("Hi :) (y)", NotificationMonitorService.watchSafe("Hi 😀👍🏽 🦄"))
        assertEquals("love you <3", NotificationMonitorService.watchSafe("love you ❤️"))
    }

    @Test
    fun aRingingCallIsAnIncomingCall() {
        assertEquals(NotificationType.PHONE_CALL_URGENT, type("com.google.android.dialer", "call"))
        assertEquals(NotificationType.PHONE_CALL_URGENT, type("com.whatsapp", "call"))
        assertEquals(1, type("com.android.dialer", "call").value)
    }

    @Test
    fun otherDialerNoticesAreMissedCalls() {
        assertEquals(NotificationType.PHONE_CALL, type("com.google.android.dialer", "missed_call"))
        assertEquals(NotificationType.PHONE_CALL, type("com.samsung.android.dialer", null))
        assertEquals(2, type("com.android.dialer", null).value)
    }

    @Test
    fun mailIsCategorySixNotVoicemail() {
        assertEquals(6, type("com.google.android.gm", "email").value)
        assertEquals(6, type("com.microsoft.office.outlook", null).value)
        assertEquals(6, type("some.mail.app", "email").value)
    }

    @Test
    fun chatsScheduleAndTheRest() {
        assertEquals(4, type("com.whatsapp", "msg").value)
        assertEquals(4, type("some.chat", "msg").value)
        assertEquals(5, type("com.google.android.calendar", null).value)
        assertEquals(5, type("some.app", "event").value)
        assertEquals(5, type("some.app", "reminder").value)
        assertEquals(0, type("com.instagram.android", "social").value)
        assertEquals(0, type("some.app", null).value)
    }
}
