package org.avmedia.gshockGoogleSync.notifications

import android.content.Context
import org.avmedia.gshockapi.NotificationType
import org.json.JSONArray
import org.json.JSONObject

/** What the first two lines of a two-line watch (GBD-200 ...) show. */
enum class WatchLineLayout(val label: String) {
    SENDER_PREVIEW("Sender + message"),
    APP_SENDER_PREVIEW("[App] Sender + message"),
    APP_TITLE("App + title"),
}

enum class EmojiMode(val label: String) { SMILEYS("Smileys"), STRIP("Remove") }

/** The watch icon a notification is shown with; [type] null keeps the automatic choice. */
enum class WatchIcon(val label: String, val type: NotificationType?) {
    AUTO("Auto", null),
    MAIL("Mail", NotificationType.EMAIL_SMS),
    CALL("Call", NotificationType.PHONE_CALL),
    CALENDAR("Calendar", NotificationType.CALENDAR),
    MESSAGE("Chat", NotificationType.MESSAGE),
    OTHER("Other", NotificationType.GENERIC),
}

/** Per app: a forced watch icon and/or a short tag shown instead of the app name. [app] = app name or package name. */
data class AppOverride(val app: String, val icon: WatchIcon = WatchIcon.AUTO, val tag: String = "")

/** One find-and-replace rule, applied to the title and the message before they go to the watch. */
data class ReplaceRule(val find: String, val replace: String)

/** Everything the person can change about how phone notifications look on the watch and which ones are sent. */
data class NotificationStyle(
    val layout: WatchLineLayout = WatchLineLayout.SENDER_PREVIEW,
    val previewBytes: Int = 120,
    val emoji: EmojiMode = EmojiMode.SMILEYS,
    val transliterate: Boolean = false,
    val replaceRules: List<ReplaceRule> = emptyList(),
    val skipPhrases: List<String> = DEFAULT_SKIP,
    val quietHours: Boolean = false,
    val quietStartMin: Int = 22 * 60,
    val quietEndMin: Int = 7 * 60,
    val allowWords: List<String> = emptyList(),
    val blockWords: List<String> = emptyList(),
    val codeOnTop: Boolean = true,
    val overrides: List<AppOverride> = emptyList(),
    val deleteOnDismiss: Boolean = true,
    /** Show a short app name ([ShortAppNames]) instead of the full one, unless the app has its own "Show as". */
    val shortAppNames: Boolean = false,
) {
    companion object {
        const val MIN_PREVIEW = 16
        const val MAX_PREVIEW = 200

        /** Summary lines that only say something happened; the real messages come on their own. */
        val DEFAULT_SKIP = listOf("Checking for new messages", "new messages", "messages from", "Syncing")
    }
}

/** Saved in its own preferences file as one JSON value; read once and kept in memory, so the listener never waits. */
object NotificationStyleStore {
    private const val FILE = "notification_style"
    private const val KEY = "style"

    @Volatile private var cached: NotificationStyle? = null

    fun load(context: Context): NotificationStyle =
        cached ?: decode(context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)).also { cached = it }

    fun save(context: Context, style: NotificationStyle) {
        cached = style
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, encode(style)).apply()
    }

    internal fun encode(s: NotificationStyle): String = JSONObject()
        .put("layout", s.layout.name)
        .put("previewBytes", s.previewBytes)
        .put("emoji", s.emoji.name)
        .put("transliterate", s.transliterate)
        .put("replace", JSONArray(s.replaceRules.map { JSONObject().put("f", it.find).put("r", it.replace) }))
        .put("skip", JSONArray(s.skipPhrases))
        .put("quiet", s.quietHours)
        .put("quietStart", s.quietStartMin)
        .put("quietEnd", s.quietEndMin)
        .put("allow", JSONArray(s.allowWords))
        .put("block", JSONArray(s.blockWords))
        .put("codeOnTop", s.codeOnTop)
        .put("overrides", JSONArray(s.overrides.map { JSONObject().put("app", it.app).put("icon", it.icon.name).put("tag", it.tag) }))
        .put("deleteOnDismiss", s.deleteOnDismiss)
        .put("shortAppNames", s.shortAppNames)
        .toString()

    /** Unknown or broken values fall back to the defaults one by one, so an old save never loses the rest. */
    internal fun decode(json: String?): NotificationStyle {
        val d = NotificationStyle()
        val o = runCatching { JSONObject(json ?: return d) }.getOrNull() ?: return d
        fun strings(key: String, def: List<String>) =
            o.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } } ?: def
        return NotificationStyle(
            layout = runCatching { WatchLineLayout.valueOf(o.getString("layout")) }.getOrDefault(d.layout),
            previewBytes = o.optInt("previewBytes", d.previewBytes).coerceIn(NotificationStyle.MIN_PREVIEW, NotificationStyle.MAX_PREVIEW),
            emoji = runCatching { EmojiMode.valueOf(o.getString("emoji")) }.getOrDefault(d.emoji),
            transliterate = o.optBoolean("transliterate", d.transliterate),
            replaceRules = o.optJSONArray("replace")?.let { a ->
                (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { ReplaceRule(it.optString("f"), it.optString("r")) } }
                    .filter { it.find.isNotEmpty() }
            } ?: d.replaceRules,
            skipPhrases = strings("skip", d.skipPhrases),
            quietHours = o.optBoolean("quiet", d.quietHours),
            quietStartMin = o.optInt("quietStart", d.quietStartMin).coerceIn(0, 24 * 60 - 1),
            quietEndMin = o.optInt("quietEnd", d.quietEndMin).coerceIn(0, 24 * 60 - 1),
            allowWords = strings("allow", d.allowWords),
            blockWords = strings("block", d.blockWords),
            codeOnTop = o.optBoolean("codeOnTop", d.codeOnTop),
            overrides = o.optJSONArray("overrides")?.let { a ->
                (0 until a.length()).mapNotNull { i ->
                    a.optJSONObject(i)?.let {
                        AppOverride(it.optString("app"), runCatching { WatchIcon.valueOf(it.optString("icon")) }.getOrDefault(WatchIcon.AUTO), it.optString("tag"))
                    }
                }.filter { it.app.isNotBlank() }
            } ?: d.overrides,
            deleteOnDismiss = o.optBoolean("deleteOnDismiss", d.deleteOnDismiss),
            shortAppNames = o.optBoolean("shortAppNames", d.shortAppNames),
        )
    }
}

/** Short app names for the watch's narrow line: known apps by package, the rest made from the app name. */
object ShortAppNames {
    private val KNOWN = mapOf(
        "com.whatsapp" to "WA", "com.whatsapp.w4b" to "WAB", "com.instagram.android" to "IG",
        "org.telegram.messenger" to "TG", "org.thunderdog.challegram" to "TG", "com.facebook.orca" to "FBM",
        "com.facebook.katana" to "FB", "org.thoughtcrime.securesms" to "SIG", "com.discord" to "DC",
        "com.Slack" to "SLK", "com.twitter.android" to "X", "com.snapchat.android" to "SC",
        "com.linkedin.android" to "IN", "com.google.android.youtube" to "YT", "com.microsoft.teams" to "MST",
        "com.google.android.gm" to "GM", "com.microsoft.office.outlook" to "OL",
        "com.google.android.apps.messaging" to "SMS", "com.samsung.android.messaging" to "SMS",
        "com.google.android.calendar" to "CAL", "com.google.android.dialer" to "TEL",
        "com.reddit.frontpage" to "RD", "com.spotify.music" to "SPT", "com.amazon.mShop.android.shopping" to "AMZ",
        "com.google.android.apps.maps" to "MAP", "com.zhiliaoapp.musically" to "TT", "com.viber.voip" to "VB",
        "jp.naver.line.android" to "LINE", "com.skype.raider" to "SKP", "us.zoom.videomeetings" to "ZM",
    )

    /** The known short name of [packageName], else the initials of a multi-word [appName], else its first 4 letters. */
    fun of(packageName: String, appName: String): String {
        KNOWN[packageName]?.let { return it }
        val words = appName.split(' ', '-', '_').filter { w -> w.any { it.isLetterOrDigit() } }
        return if (words.size > 1) words.take(4).joinToString("") { it.first().uppercase() }
        else appName.filter { it.isLetterOrDigit() }.take(4).ifEmpty { appName }
    }
}
