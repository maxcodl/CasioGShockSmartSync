package org.avmedia.gshockGoogleSync.notifications

import java.time.LocalTime
import org.avmedia.gshockGoogleSync.services.NotificationInfo
import org.avmedia.gshockapi.NotificationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NotificationFormatterTest {
    private fun info(title: String = "Alex", text: String = "See you at seven tonight", type: NotificationType = NotificationType.MESSAGE, app: String = "WhatsApp") =
        NotificationInfo("com.whatsapp", app, title, text, "", type, 0L)

    private val noon = LocalTime.of(12, 0)

    @Test
    fun calendarTimeRangeHasNoBoxes() {
        assertEquals("5 - 6 PM", NotificationFormatter.withoutEmoji("5 – 6 PM"))
        assertEquals("It's \"ok\"...", NotificationFormatter.withoutEmoji("It’s “ok”…"))
        assertEquals("Rs500 * 2x", NotificationFormatter.withoutEmoji("₹500 • 2×"))
    }

    @Test
    fun shortAppNames() {
        assertEquals("WA", ShortAppNames.of("com.whatsapp", "WhatsApp"))
        assertEquals("GM", ShortAppNames.of("x.y", "Google Maps"))
        assertEquals("Bank", ShortAppNames.of("x.y", "Banking!"))
        val s = NotificationStyle(layout = WatchLineLayout.APP_SENDER_PREVIEW, shortAppNames = true)
        assertEquals("[WA] Alex", NotificationFormatter.format(info(), s, true).app)
        // An app's own "Show as" wins over the short name.
        val own = s.copy(overrides = listOf(AppOverride("WhatsApp", tag = "W")))
        assertEquals("[W] Alex", NotificationFormatter.format(info(), own, true).app)
        assertTrue(NotificationStyleStore.decode(NotificationStyleStore.encode(s)).shortAppNames)
    }

    @Test
    fun layoutsFillTheTwoLines() {
        val s = NotificationStyle()
        NotificationFormatter.format(info(), s.copy(previewBytes = 20), isMove = true).let { assertEquals("Alex", it.app); assertEquals("See you at seven t..", it.title) }
        NotificationFormatter.format(info(), s.copy(layout = WatchLineLayout.APP_SENDER_PREVIEW), true).let { assertEquals("[WhatsApp] Alex", it.app) }
        NotificationFormatter.format(info(), s.copy(layout = WatchLineLayout.APP_TITLE), true).let { assertEquals("WhatsApp", it.app); assertEquals("Alex", it.title) }
        NotificationFormatter.format(info(), s, true).let { assertEquals("See you at seven tonight", it.title) }
        // When the preview already shows the whole message, the message slot is left empty so the opened view does not repeat it.
        NotificationFormatter.format(info(text = "Hi"), s, true).let { assertEquals("Hi", it.title); assertEquals("", it.text) }
        NotificationFormatter.format(info(), s.copy(previewBytes = 20), true).let { assertEquals("See you at seven tonight", it.text) }
        // The "[app] sender" layout already names the app, so the subtitle app-name slot is left empty.
        assertEquals("", NotificationFormatter.format(info(), s.copy(layout = WatchLineLayout.APP_SENDER_PREVIEW), true).shortText)
        assertEquals("WhatsApp", NotificationFormatter.format(info(), s.copy(previewBytes = 20), true).shortText)
    }

    @Test
    fun callsAndOtherWatchesKeepAppAndTitle() {
        NotificationFormatter.format(info(type = NotificationType.PHONE_CALL), NotificationStyle(), true).let { assertEquals("WhatsApp call", it.app); assertEquals("Alex", it.title) }
        val video = info(text = "Incoming video call", type = NotificationType.PHONE_CALL_URGENT)
        assertEquals("WhatsApp video call", NotificationFormatter.format(video, NotificationStyle(), true).app)
        val missed = info(text = "Missed voice call", type = NotificationType.PHONE_CALL)
        assertEquals("WhatsApp missed call", NotificationFormatter.format(missed, NotificationStyle(), true).app)
        assertEquals("Phone missed video call", NotificationFormatter.callLabel("Phone", "Missed video call"))
        // Short app names do not apply to calls.
        assertEquals("WhatsApp call", NotificationFormatter.format(missed.copy(text = "Incoming voice call"), NotificationStyle(shortAppNames = true), true).app)
        NotificationFormatter.format(info(), NotificationStyle(), false).let { assertEquals("WhatsApp", it.app); assertEquals("Alex", it.title) }
    }

    @Test
    fun textEngine() {
        val s = NotificationStyle()
        assertEquals("Hi :)", NotificationFormatter.clean("Hi 😀", s))
        assertEquals("Hi", NotificationFormatter.clean("Hi 😀", s.copy(emoji = EmojiMode.STRIP)))
        assertEquals("Cafe Strasse - \"ok\"", NotificationFormatter.clean("Café Straße – “ok”", s.copy(transliterate = true)))
        assertEquals("Café", NotificationFormatter.clean("Café", s))
        // Symbols the watch draws stay; emoji become them; ones it cannot draw go.
        assertEquals("I ♥ you ★ ♪ → ①", NotificationFormatter.clean("I ❤️ you ⭐ 🎵 👉 ①", s))
        assertEquals("Hi ♥ ♫", NotificationFormatter.clean("Hi ♥ ♫ ☀ ✓", s))
        assertEquals("Hello Bob", NotificationFormatter.clean("Hello Robert", s.copy(replaceRules = listOf(ReplaceRule("robert", "Bob")))))
    }

    @Test
    fun filters() {
        val s = NotificationStyle()
        assertNotNull(NotificationFormatter.skipReason(info(text = "Checking for new messages"), s, noon))
        assertNotNull(NotificationFormatter.skipReason(info(text = "3 new messages"), s, noon))
        assertNull(NotificationFormatter.skipReason(info(text = "I have new messages for you about the plan and more"), s, noon))
        assertNotNull(NotificationFormatter.skipReason(info(text = "buy now"), s.copy(blockWords = listOf("BUY")), noon))
        assertNotNull(NotificationFormatter.skipReason(info(), s.copy(allowWords = listOf("urgent")), noon))
        assertNull(NotificationFormatter.skipReason(info(text = "urgent: call me"), s.copy(allowWords = listOf("urgent")), noon))
    }

    @Test
    fun quietHoursWrapPastMidnightAndLetRingingCallsThrough() {
        val s = NotificationStyle(quietHours = true, quietStartMin = 22 * 60, quietEndMin = 7 * 60)
        assertNotNull(NotificationFormatter.skipReason(info(), s, LocalTime.of(23, 30)))
        assertNotNull(NotificationFormatter.skipReason(info(), s, LocalTime.of(6, 59)))
        assertNull(NotificationFormatter.skipReason(info(), s, LocalTime.of(7, 0)))
        assertNull(NotificationFormatter.skipReason(info(type = NotificationType.PHONE_CALL_URGENT), s, LocalTime.of(23, 30)))
        assertTrue(NotificationFormatter.inWindow(600, 540, 1020))
        assertFalse(NotificationFormatter.inWindow(600, 600, 600))
    }

    @Test
    fun codesGoOnTopOnlyWhenTheTextIsAboutACode() {
        assertEquals("Code 482913", NotificationFormatter.format(info(text = "Your verification code is 482913"), NotificationStyle(), true).app)
        assertEquals("Alex", NotificationFormatter.format(info(text = "Meet at 2024 Main St"), NotificationStyle(), true).app)
        assertEquals("Alex", NotificationFormatter.format(info(text = "Your code is 482913"), NotificationStyle(codeOnTop = false), true).app)
    }

    @Test
    fun perAppOverrideSetsIconAndName() {
        val s = NotificationStyle(overrides = listOf(AppOverride("whatsapp", WatchIcon.MAIL, "WA")))
        val n = NotificationFormatter.format(info(), s.copy(layout = WatchLineLayout.APP_TITLE), true)
        assertEquals("WA", n.app)
        assertEquals(NotificationType.EMAIL_SMS, n.type)
    }

    @Test
    fun styleSurvivesSavingAndBrokenValuesFallBack() {
        val s = NotificationStyle(
            layout = WatchLineLayout.APP_TITLE, previewBytes = 33, emoji = EmojiMode.STRIP, replaceRules = listOf(ReplaceRule("a", "b")),
            quietHours = true, allowWords = listOf("x"), overrides = listOf(AppOverride("Mail", WatchIcon.CALL, "M")), deleteOnDismiss = false,
        )
        assertEquals(s, NotificationStyleStore.decode(NotificationStyleStore.encode(s)))
        assertEquals(NotificationStyle(), NotificationStyleStore.decode("not json"))
        assertEquals(NotificationStyle.MAX_PREVIEW, NotificationStyleStore.decode("{\"previewBytes\":999,\"layout\":\"NOPE\"}").previewBytes)
    }
}
