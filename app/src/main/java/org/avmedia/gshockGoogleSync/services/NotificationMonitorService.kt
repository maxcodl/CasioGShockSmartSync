package org.avmedia.gshockGoogleSync.services

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dagger.hilt.android.AndroidEntryPoint
import org.avmedia.gshockGoogleSync.notifications.PhoneNotificationPolicy
import org.avmedia.gshockGoogleSync.notifications.PostedNotification
import org.avmedia.gshockGoogleSync.session.SessionManager
import org.avmedia.gshockGoogleSync.watch.AppStores
import org.avmedia.gshockapi.AppNotification
import org.avmedia.gshockapi.NotificationType
import org.avmedia.gshockapi.ProgressEvents
import timber.log.Timber
import javax.inject.Inject

data class NotificationInfo(
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val shortText: String,
    val type: NotificationType,
    val timestamp: Long
)

@AndroidEntryPoint
class NotificationMonitorService : NotificationListenerService() {

    @Inject
    lateinit var sessionManager: SessionManager

    override fun onListenerConnected() {
        super.onListenerConnected()
        isBound = true
        Timber.i("Notification listener service connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        isBound = false
        Timber.i("Notification listener service disconnected")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        // Forward notifications only while a watch session is Ready. Read from the Session at the
        // moment of use, so a recreated service instance cannot miss a connection event.
        if (!sessionManager.isReady) return
        // Ongoing or foreground-service statuses (media players, navigation, downloads, service notices) and silent channels
        // are not actionable alerts and would buzz the watch unexpectedly; incoming calls are kept.
        val n = sbn.notification
        if (sbn.packageName == packageName) return
        if (n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0 &&
            n.category != Notification.CATEGORY_CALL
        ) return
        val importance = importanceOf(sbn)
        if (importance in 0 until NotificationManager.IMPORTANCE_DEFAULT) return
        // The connected watch's own choice: all apps (upstream's behaviour), only the chosen ones, or off. One App log
        // line per notification (app, sent or skipped and why); a watch without notifications gets nothing.
        val posted = PostedNotification(sbn.packageName, sbn.notification.flags, importance)
        if (!forwarder(applicationContext).decide(posted, getAppName(sbn.packageName), packageName)) return

        // A group's summary only repeats its messages, which are posted on their own.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        processNotification(sbn)
            .onSuccess { notificationInfo ->
                // The same title, text and time as the last send for this key is a progress or read-state update.
                val signature = listOf(notificationInfo.title, notificationInfo.text, n.`when`).hashCode()
                if (lastSent.size > 200) lastSent.clear()
                if (lastSent.put(sbn.key, signature) == signature) return@onSuccess
                Timber.i("Notification received: $notificationInfo")
                // Our own id, kept per key, so the watch's entry can be removed when the phone's notification goes away.
                createAppNotification(notificationInfo).copy(id = org.avmedia.gshockapi.NotificationIds.next())
                    .also { if (sentIds.size > 200) sentIds.clear(); sentIds[sbn.key] = it.id }
                    .let { appNotification ->
                        ProgressEvents.onNext("AppNotification", appNotification)
                    }
            }
            .onFailure { error ->
                Timber.e(error, "Error processing notification")
            }
    }

    private fun importanceOf(sbn: StatusBarNotification): Int = try {
        Ranking().let { r -> if (currentRanking.getRanking(sbn.key, r)) r.importance else PhoneNotificationPolicy.IMPORTANCE_UNKNOWN }
    } catch (t: Throwable) {
        PhoneNotificationPolicy.IMPORTANCE_UNKNOWN
    }

    private fun processNotification(sbn: StatusBarNotification): Result<NotificationInfo> =
        runCatching {
            val notification = sbn.notification
            val extras = notification.extras

            NotificationInfo(
                packageName = sbn.packageName,
                appName = getAppName(sbn.packageName),
                title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                text = latestBody(notification),
                shortText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty(),
                type = classifyNotificationType(sbn.packageName, notification),
                timestamp = sbn.postTime
            )
        }

    /**
     * The newest message of a notification. A chat app keeps its last messages in the notification, oldest first, and a plain
     * join of those lines sent an old one to the watch. So: the last chat message, else the short text (the newest in most
     * apps), widened to the expanded text only when that is the same text in full, else the last bundled line.
     */
    private fun latestBody(n: Notification): String {
        val extras = n.extras
        val chat = runCatching {
            val raw = extras.getParcelableArray(Notification.EXTRA_MESSAGES) ?: return@runCatching null
            val last = Notification.MessagingStyle.Message.getMessagesFromBundleArray(raw).lastOrNull() ?: return@runCatching null
            val text = last.text?.toString()?.takeIf { it.isNotBlank() } ?: return@runCatching null
            val who = last.senderPerson?.name?.toString()
            if (extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION) && !who.isNullOrBlank()) "$who: $text" else text
        }.getOrNull()
        if (chat != null) return chat
        val short = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
        return when {
            short.isNotBlank() && big.isNotBlank() && big.startsWith(short.trimEnd('…', '.', ' ')) -> big
            short.isNotBlank() -> short
            lines != null && lines.isNotEmpty() -> lines.last().toString()
            else -> big
        }
    }

    /** What was last sent for each notification key: an update that changed nothing the person sees is not sent again. */
    private val lastSent = HashMap<String, Int>()

    /** The watch id of the last notification sent for each key. */
    private val sentIds = HashMap<String, Int>()

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        lastSent.remove(sbn.key)
        // Dismissed or answered on the phone (a ringing call that ended too): remove it from the watch's list as well.
        val id = sentIds.remove(sbn.key) ?: return
        if (!sessionManager.isReady) return
        val shows = org.avmedia.gshockGoogleSync.notifications.PhoneNotificationForwarder.watchShows(
            org.avmedia.gshockapi.ble.Connection.serviceFound(org.avmedia.gshockapi.ble.GetSetMode.NOTIFY),
        )
        if (!shows) return
        Timber.i("Notification removed on the phone, deleting watch entry $id")
        org.avmedia.gshockapi.casio.NotificationSender.delete(id)
    }

    private fun getAppName(packageName: String): String {
        return try {
            val packageManager = applicationContext.packageManager
            val applicationInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(applicationInfo).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    private fun classifyNotificationType(
        packageName: String,
        notification: Notification
    ): NotificationType = classify(packageName, notification.category)

    companion object {
        private val dialers = setOf(
            "com.google.android.dialer", "com.samsung.android.dialer", "com.android.dialer", "com.android.incallui",
        )

        private val knownAppCategories = mapOf(
        "com.google.android.calendar" to NotificationType.CALENDAR,
        // The watch's category 6 is e-mail; 3 (NotificationType.EMAIL) shows as voicemail.
        "com.google.android.gm" to NotificationType.EMAIL_SMS,
        "com.microsoft.office.outlook" to NotificationType.EMAIL_SMS,
        "com.whatsapp" to NotificationType.MESSAGE,
        "org.thoughtcrime.securesms" to NotificationType.MESSAGE,
        "org.telegram.messenger" to NotificationType.MESSAGE,
        "com.discord" to NotificationType.MESSAGE,
        "com.slack" to NotificationType.MESSAGE,
        "com.google.android.apps.messaging" to NotificationType.MESSAGE,
        "com.facebook.messenger" to NotificationType.MESSAGE,
        "com.facebook.katana" to NotificationType.GENERIC,      // Social
        "com.twitter.android" to NotificationType.GENERIC,      // Social
        "com.instagram.android" to NotificationType.GENERIC,    // Social
        "com.linkedin.android" to NotificationType.GENERIC      // Social
    )

        /**
         * The watch category for a phone notification. The watch reads 1 as an incoming call, 2 as a missed call, 4 as a
         * chat, 5 as schedule and alarm, 6 as e-mail, 0 as other. A ringing call (category "call") is 1; a dialer's other
         * notices are missed calls (2).
         */
        internal fun classify(packageName: String, category: String?): NotificationType {
            if (category == Notification.CATEGORY_CALL) return NotificationType.PHONE_CALL_URGENT
            if (packageName in dialers || category == "missed_call") return NotificationType.PHONE_CALL
            knownAppCategories[packageName]?.let { return it }
            return when (category) {
                Notification.CATEGORY_EMAIL -> NotificationType.EMAIL_SMS
                Notification.CATEGORY_MESSAGE -> NotificationType.MESSAGE
                Notification.CATEGORY_EVENT, Notification.CATEGORY_ALARM, Notification.CATEGORY_REMINDER -> NotificationType.CALENDAR
                else -> NotificationType.GENERIC
            }
        }

        private var isBound = false

        @Volatile private var shared: org.avmedia.gshockGoogleSync.notifications.PhoneNotificationForwarder? = null

        /** One forwarder for the process, so the once-per-session lines stay once. */
        fun forwarder(context: Context): org.avmedia.gshockGoogleSync.notifications.PhoneNotificationForwarder =
            shared ?: synchronized(this) {
                shared ?: org.avmedia.gshockGoogleSync.notifications.PhoneNotificationForwarder(
                    AppStores.phoneNotifications(context.applicationContext),
                    supported = {
                        org.avmedia.gshockGoogleSync.notifications.PhoneNotificationForwarder.watchShows(
                            org.avmedia.gshockapi.ble.Connection.serviceFound(org.avmedia.gshockapi.ble.GetSetMode.NOTIFY),
                        )
                    },
                    watch = { org.avmedia.gshockGoogleSync.watch.CurrentWatch.key() },
                    log = { org.avmedia.gshockGoogleSync.log.AppLog.log(org.avmedia.gshockGoogleSync.log.LogSource.App, it) },
                ).also { shared = it }
            }

        /** True when Android lets this app read notifications (Settings, notification access). */
        fun isNotificationGranted(context: Context): Boolean {
            val packageName = context.packageName
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            )
            return flat?.contains(packageName) == true
        }


        fun startService(context: Context) {
            if (!isNotificationGranted(context)) {
                openNotificationListenerSettings(context)
            } else {
                if (!isBound) {
                    requestRebind(ComponentName(context, NotificationMonitorService::class.java))
                } else {
                    Timber.d("NotificationMonitorService already bound. Skipping rebind.")
                }
            }
        }

        fun openNotificationListenerSettings(context: Context) {
            val intent = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }

        /** [s] cut to at most [maxBytes] UTF-8 bytes (never in the middle of a character), ending in ".." when cut. */
        internal fun truncateUtf8(s: String, maxBytes: Int): String {
            if (s.toByteArray(Charsets.UTF_8).size <= maxBytes) return s
            val room = maxBytes - 2
            var out = StringBuilder()
            var used = 0
            for (cp in s.codePoints().toArray()) {
                val ch = String(Character.toChars(cp))
                val n = ch.toByteArray(Charsets.UTF_8).size
                if (used + n > room) break
                out.append(ch); used += n
            }
            return out.toString() + ".."
        }

        /** [s] without emoji, symbols and invisible joiners: the watch font has no glyph for them and draws a black block. */
        internal fun withoutEmoji(s: String): String {
            val sb = StringBuilder()
            for (cp in s.codePoints().toArray()) {
                val type = Character.getType(cp)
                val drop = cp >= 0x1F000 || (cp >= 0x100 && (
                    type == Character.OTHER_SYMBOL.toInt() || type == Character.FORMAT.toInt() ||
                        type == Character.NON_SPACING_MARK.toInt() || type == Character.SURROGATE.toInt()))
                if (!drop) sb.appendCodePoint(cp)
            }
            return sb.toString().replace(Regex("[ \\t]{2,}"), " ").trim()
        }

        /** Common emoji as plain-text smileys the watch font can draw. Anything not listed is dropped by [withoutEmoji]. */
        private val SMILEYS: List<Pair<String, String>> = listOf(
            "😀" to ":)", "😃" to ":)", "😄" to ":)", "😁" to ":D", "😊" to ":)", "🙂" to ":)", "☺" to ":)", "😆" to "XD",
            "😂" to "XD", "🤣" to "XD", "😅" to ":)", "😉" to ";)", "😢" to ":'(", "😭" to ":'(", "☹" to ":(", "🙁" to ":(",
            "😞" to ":(", "😔" to ":(", "😟" to ":(", "😮" to ":O", "😲" to ":O", "😯" to ":O", "😱" to ":O", "😛" to ":P",
            "😜" to ";P", "😝" to "XP", "😋" to ":P", "😍" to "<3", "🥰" to "<3", "😘" to ":*", "😗" to ":*", "❤" to "<3",
            "💕" to "<3", "💖" to "<3", "💗" to "<3", "💙" to "<3", "💚" to "<3", "💛" to "<3", "💜" to "<3", "🖤" to "<3",
            "🤍" to "<3", "💔" to "</3", "😎" to "B)", "😐" to ":|", "😑" to ":|", "😕" to ":/", "🤔" to ":/", "😡" to ">:(",
            "😠" to ">:(", "😇" to "O:)", "😈" to ">:)", "👍" to "(y)", "👎" to "(n)", "👌" to "OK", "🙏" to "(pray)",
            "👏" to "(clap)", "🎉" to "(party)", "🔥" to "(fire)", "✅" to "(ok)", "✔" to "(ok)", "❌" to "(x)", "😴" to "zzz",
        )

        internal fun emojiToText(s: String): String =
            SMILEYS.fold(s) { acc, (emoji, text) -> if (emoji in acc) acc.replace(emoji, " $text ") else acc }

        /** [s] ready for the watch screen: smileys as text, other emoji removed. */
        internal fun watchSafe(s: String): String = withoutEmoji(emojiToText(s))

        fun createAppNotification(raw: NotificationInfo): AppNotification {
            val isMove = org.avmedia.gshockapi.WatchInfo.protocol === org.avmedia.gshockapi.protocols.MoveProtocol
            // No Casio watch font has emoji glyphs, so every watch gets the cleaned text.
            val info = raw.copy(title = watchSafe(raw.title), text = watchSafe(raw.text))
            // Move-family watches (GBD-200 ...) show the first two lines on the watch. Messages get the sender in the first
            // line and a 20 byte preview in the second, so the message reads at a glance. Everything else (calls, e-mail,
            // other apps) keeps the app name in the first line and the title in the second.
            val move = isMove && info.type == NotificationType.MESSAGE && info.text.isNotBlank()
            val firstLine = if (move) info.title.ifBlank { info.appName } else info.appName
            val titleLine = if (move) truncateUtf8(info.text.replace('\n', ' '), 20) else info.title
            return AppNotification(
                title = titleLine,
                text = info.text,
                // Move watches: the app name goes in the subtitle slot (Gadgetbridge leaves it empty), so it is not lost.
                shortText = if (move) truncateUtf8(info.appName, 32) else info.shortText,
                app = firstLine,
                type = info.type,
                // The time zero padded: "%2d" put a space in the seconds below 10 (a broken frame time).
                timestamp = org.avmedia.gshockapi.NotificationIds.timestamp(
                    java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(info.timestamp), java.time.ZoneId.systemDefault())
                )
            )
        }
    }
}
