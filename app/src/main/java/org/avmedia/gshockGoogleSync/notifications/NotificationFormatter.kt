package org.avmedia.gshockGoogleSync.notifications

import java.text.Normalizer
import java.time.LocalTime
import org.avmedia.gshockGoogleSync.services.NotificationInfo
import org.avmedia.gshockapi.AppNotification
import org.avmedia.gshockapi.NotificationType

/** Turns a phone notification into what the watch shows, following the person's [NotificationStyle]. Pure: no Android. */
object NotificationFormatter {

    /** Why [info] is not sent, or null to send it. A ringing call always goes through. */
    fun skipReason(info: NotificationInfo, style: NotificationStyle, now: LocalTime): String? {
        if (info.type == NotificationType.PHONE_CALL_URGENT) return null
        if (style.quietHours && inWindow(now.hour * 60 + now.minute, style.quietStartMin, style.quietEndMin)) return "quiet hours"
        val all = listOf(info.appName, info.title, info.text).joinToString("\n")
        style.blockWords.firstOrNull { all.contains(it, ignoreCase = true) }?.let { return "blocked word \"$it\"" }
        if (style.allowWords.isNotEmpty() && style.allowWords.none { all.contains(it, ignoreCase = true) }) return "no allowed word"
        val lines = listOf(info.title, info.text).map { it.trim() }
        style.skipPhrases.firstOrNull { p -> lines.any { isSummary(it, p) } }?.let { return "summary \"$it\"" }
        return null
    }

    /** True when [minute] of the day falls in [start, end); a window past midnight (22:00-07:00) wraps. */
    internal fun inWindow(minute: Int, start: Int, end: Int): Boolean =
        if (start == end) false else if (start < end) minute in start until end else minute >= start || minute < end

    /** A line that is only a summary: the phrase itself, the phrase at the start, or "3 new messages" style. */
    internal fun isSummary(line: String, phrase: String): Boolean {
        if (phrase.isBlank() || line.isBlank()) return false
        if (line.startsWith(phrase, ignoreCase = true)) return true
        return line.length <= 60 && Regex("^\\d+\\+?\\s+.*" + Regex.escape(phrase), RegexOption.IGNORE_CASE).containsMatchIn(line)
    }

    private val CODE_WORDS = Regex("code|otp|verif|passcode|password|one[- ]time|pin\\b|security|login|sign[- ]in", RegexOption.IGNORE_CASE)
    private val CODE = Regex("(?<![\\d-])\\d{4,8}(?![\\d-])")

    /** A 4 to 8 digit verification code, only when the text speaks of a code (so years and amounts are left alone). */
    internal fun verificationCode(text: String): String? =
        if (CODE_WORDS.containsMatchIn(text)) CODE.find(text)?.value else null

    /** [s] ready for the watch font: replace rules, then emoji, then accents to plain letters. */
    fun clean(s: String, style: NotificationStyle): String {
        val replaced = style.replaceRules.fold(s) { acc, r -> acc.replace(r.find, r.replace, ignoreCase = true) }
        val emoji = if (style.emoji == EmojiMode.SMILEYS) emojiToText(replaced) else replaced
        val plain = if (style.transliterate) toAscii(emoji) else emoji
        return withoutEmoji(plain)
    }

    fun format(raw: NotificationInfo, style: NotificationStyle, isMove: Boolean): AppNotification {
        val override = style.overrides.firstOrNull { it.app.equals(raw.packageName, true) || it.app.equals(raw.appName, true) }
        val app = override?.tag?.takeIf { it.isNotBlank() }
            ?: if (style.shortAppNames) ShortAppNames.of(raw.packageName, raw.appName) else raw.appName
        // A ringing call keeps its icon: the watch rings only for that one.
        val type = if (raw.type == NotificationType.PHONE_CALL_URGENT) raw.type else override?.icon?.type ?: raw.type
        val title = clean(raw.title, style)
        val text = clean(raw.text, style)
        val code = if (style.codeOnTop) verificationCode(raw.title + "\n" + raw.text) else null
        val isCall = type == NotificationType.PHONE_CALL || type == NotificationType.PHONE_CALL_URGENT
        // Two-line watches: the chosen layout for anything with a message; calls keep app + caller.
        val twoLine = isMove && !isCall && text.isNotBlank()
        val sender = title.ifBlank { app }
        val preview = truncateUtf8(text.replace('\n', ' '), style.previewBytes)
        val (first, second) = when {
            // Calls use the app's full name (no short name): "WhatsApp video call".
            isCall -> callLabel(raw.appName, raw.text) to title.ifBlank { raw.appName }
            !twoLine -> app to title
            style.layout == WatchLineLayout.SENDER_PREVIEW -> sender to preview
            style.layout == WatchLineLayout.APP_SENDER_PREVIEW -> truncateUtf8("[$app] $sender", 32) to preview
            else -> app to title
        }
        // The opened view stacks app, title, subtitle and message. Avoid repeating a line there:
        // - when the app line already shows the app name ([app] sender), drop the subtitle app-name slot;
        // - when the preview (title) already shows the whole message, drop the message slot.
        val appInLine = style.layout == WatchLineLayout.APP_SENDER_PREVIEW
        val previewShowsAll = twoLine && text.toByteArray(Charsets.UTF_8).size <= style.previewBytes
        return AppNotification(
            title = second,
            text = if (previewShowsAll) "" else text,
            // Two-line watches: the app name goes in the subtitle slot so it is not lost, unless the app line already has it.
            shortText = if (twoLine) (if (appInLine) "" else truncateUtf8(app, 32)) else clean(raw.shortText, style),
            app = code?.let { "Code $it" } ?: first,
            type = type,
            timestamp = org.avmedia.gshockapi.NotificationIds.timestamp(
                java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(raw.timestamp), java.time.ZoneId.systemDefault())
            ),
        )
    }

    /**
     * The app line of a call: the app and the kind of call, read from the phone's text ("Incoming video call",
     * "Missed voice call"), e.g. "WhatsApp video call" or "Phone missed call".
     */
    internal fun callLabel(app: String, text: String): String {
        val missed = text.contains("missed", ignoreCase = true)
        val video = text.contains("video", ignoreCase = true)
        val kind = (if (missed) "missed " else "") + (if (video) "video call" else "call")
        return truncateUtf8("$app $kind", 32)
    }

    private val ASCII_MAP = mapOf(
        'ß' to "ss", 'æ' to "ae", 'Æ' to "AE", 'œ' to "oe", 'Œ' to "OE", 'ø' to "o", 'Ø' to "O", 'ł' to "l", 'Ł' to "L",
        'đ' to "d", 'Đ' to "D", 'þ' to "th", 'Þ' to "Th", 'ı' to "i", '‘' to "'", '’' to "'", '‚' to "'", '“' to "\"",
        '”' to "\"", '„' to "\"", '–' to "-", '—' to "-", '…' to "...", '•' to "*", '€' to "EUR", '£' to "GBP", '₹' to "Rs",
        ' ' to " ", '«' to "\"", '»' to "\"", '×' to "x",
    )

    /** Accented Latin letters to plain ones and typographic marks to ASCII; other scripts are left as they are. */
    internal fun toAscii(s: String): String {
        val mapped = buildString { s.forEach { c -> append(ASCII_MAP[c] ?: c) } }
        return Normalizer.normalize(mapped, Normalizer.Form.NFD).replace(Regex("(?<=\\p{IsLatin})\\p{Mn}+"), "")
            .let { Normalizer.normalize(it, Normalizer.Form.NFC) }
    }

    /** [s] cut to at most [maxBytes] UTF-8 bytes (never in the middle of a character), ending in ".." when cut. */
    fun truncateUtf8(s: String, maxBytes: Int): String {
        if (s.toByteArray(Charsets.UTF_8).size <= maxBytes) return s
        val room = maxBytes - 2
        val out = StringBuilder()
        var used = 0
        for (cp in s.codePoints().toArray()) {
            val ch = String(Character.toChars(cp))
            val n = ch.toByteArray(Charsets.UTF_8).size
            if (used + n > room) break
            out.append(ch); used += n
        }
        return out.toString() + ".."
    }

    /**
     * Symbol blocks the GBD-200 font draws (tested on the watch): arrows, circled numbers, box lines, shapes,
     * ♀♂, cards and music, CJK marks and squared units. ☀ ☎ ✉ ✓ ☺ and emoji draw as a box.
     */
    private fun watchHasSymbol(cp: Int): Boolean =
        cp in 0x2190..0x21FF || cp in 0x2460..0x24FF || cp in 0x2500..0x257F || cp in 0x25A0..0x25FF ||
            cp == 0x2605 || cp == 0x2606 || cp == 0x2640 || cp == 0x2642 || cp in 0x2660..0x266F || cp in 0x3000..0x303F || cp in 0x3200..0x33FF

    /** [s] without emoji, symbols and invisible joiners the watch font has no glyph for (it draws a black block). */
    fun withoutEmoji(s: String): String {
        val sb = StringBuilder()
        for (cp in s.codePoints().toArray()) {
            // Typographic spaces, dashes, quotes and "…" (e.g. Calendar's "5 – 6 PM") draw as boxes: use plain ones.
            when (cp) {
                0x00A0, in 0x2000..0x200A, 0x202F, 0x205F -> { sb.append(' '); continue }
                in 0x2010..0x2015, 0x2212 -> { sb.append('-'); continue }
                0x2018, 0x2019, 0x201A, 0x2032 -> { sb.append('\''); continue }
                0x201C, 0x201D, 0x201E, 0x2033 -> { sb.append('"'); continue }
                0x2026 -> { sb.append("..."); continue }
                0x2022, 0x2023, 0x2043, 0x2219 -> { sb.append('*'); continue }
                0x20B9 -> { sb.append("Rs"); continue }
                0x20AC -> { sb.append("EUR"); continue }
                0x2264 -> { sb.append("<="); continue }
                0x2265 -> { sb.append(">="); continue }
                0x2260 -> { sb.append("!="); continue }
                0x00D7 -> { sb.append('x'); continue }
            }
            val type = Character.getType(cp)
            val drop = cp >= 0x1F000 || (cp >= 0x100 && !watchHasSymbol(cp) && (
                type == Character.OTHER_SYMBOL.toInt() || type == Character.FORMAT.toInt() ||
                    type == Character.NON_SPACING_MARK.toInt() || type == Character.SURROGATE.toInt()))
            if (!drop) sb.appendCodePoint(cp)
        }
        return sb.toString().replace(Regex("[ \\t]{2,}"), " ").trim()
    }

    /** Common emoji as watch symbols or plain-text smileys the watch font can draw. Anything not listed is dropped by [withoutEmoji]. */
    private val SMILEYS: List<Pair<String, String>> = listOf(
        // Watch symbols first (tested on the watch: ♥ ★ ♪ ♫ and arrows draw correctly).
        "❤" to "♥", "💕" to "♥♥", "💖" to "♥", "💗" to "♥", "💓" to "♥", "💞" to "♥♥", "💘" to "♥", "💝" to "♥",
        "💙" to "♥", "💚" to "♥", "💛" to "♥", "💜" to "♥", "🖤" to "♥", "🤍" to "♥", "🧡" to "♥", "🤎" to "♥",
        "😍" to "♥", "🥰" to "♥", "😻" to "♥",
        "⭐" to "★", "🌟" to "★", "✨" to "☆", "💫" to "☆",
        "🎵" to "♪", "🎶" to "♫", "🎼" to "♫",
        "👉" to "→", "👈" to "←", "👆" to "↑", "👇" to "↓", "➡" to "→", "⬅" to "←", "⬆" to "↑", "⬇" to "↓",
        "🔴" to "●", "⚫" to "●", "⚪" to "○", "🔶" to "◆", "🔷" to "◆", "🔺" to "▲", "🔻" to "▼",
        "😀" to ":)", "😃" to ":)", "😄" to ":)", "😁" to ":D", "😊" to ":)", "🙂" to ":)", "☺" to ":)", "😆" to "XD",
        "😂" to "XD", "🤣" to "XD", "😅" to ":)", "😉" to ";)", "😢" to ":'(", "😭" to ":'(", "☹" to ":(", "🙁" to ":(",
        "😞" to ":(", "😔" to ":(", "😟" to ":(", "😮" to ":O", "😲" to ":O", "😯" to ":O", "😱" to ":O", "😛" to ":P",
        "😜" to ";P", "😝" to "XP", "😋" to ":P", "😘" to ":*", "😗" to ":*", "💔" to "</3", "😎" to "B)", "😐" to ":|", "😑" to ":|", "😕" to ":/", "🤔" to ":/", "😡" to ">:(",
        "😠" to ">:(", "😇" to "O:)", "😈" to ">:)", "👍" to "(y)", "👎" to "(n)", "👌" to "OK", "🙏" to "(pray)",
        "👏" to "(clap)", "🎉" to "(party)", "🔥" to "(fire)", "✅" to "(ok)", "✔" to "(ok)", "❌" to "(x)", "😴" to "zzz",
    )

    fun emojiToText(s: String): String =
        SMILEYS.fold(s) { acc, (emoji, text) -> if (emoji in acc) acc.replace(emoji, " $text ") else acc }
}
