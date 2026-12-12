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
        val ringing = isRingingCall(n)
        if (n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0 && !ringing) return
        val importance = importanceOf(sbn)
        if (importance in 0 until NotificationManager.IMPORTANCE_DEFAULT) return
        // The connected watch's own choice: all apps (upstream's behaviour), only the chosen ones, or off. One App log
        // line per notification (app, sent or skipped and why); a watch without notifications gets nothing.
        // A ringing call (WhatsApp, dialer) is posted as ongoing, and WhatsApp also marks it a group summary: the policy
        // must not skip it as a status notice or a summary.
        val ongoing = Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE or Notification.FLAG_GROUP_SUMMARY
        val flags = if (ringing) n.flags and ongoing.inv() else n.flags
        val posted = PostedNotification(sbn.packageName, flags, importance)
        if (!forwarder(applicationContext).decide(posted, getAppName(sbn.packageName), packageName)) return

        // A group's summary only repeats its messages, which are posted on their own.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0 && !ringing) return

        processNotification(sbn)
            .onSuccess { notificationInfo ->
                // The same title, text and time as the last send for this key is a progress or read-state update.
                val signature = listOf(notificationInfo.title, notificationInfo.text, n.`when`).hashCode()
                if (lastSent.size > 200) lastSent.clear()
                if (lastSent.put(sbn.key, signature) == signature) return@onSuccess
                Timber.i("Notification received: $notificationInfo")
                val style = org.avmedia.gshockGoogleSync.notifications.NotificationStyleStore.load(applicationContext)
                org.avmedia.gshockGoogleSync.notifications.NotificationFormatter.skipReason(notificationInfo, style, java.time.LocalTime.now())?.let {
                    org.avmedia.gshockGoogleSync.log.AppLog.log(org.avmedia.gshockGoogleSync.log.LogSource.App, "Notification from ${notificationInfo.appName} not sent: $it")
                    return@onSuccess
                }
                // Our own id, kept per key, so the watch's entry can be removed when the phone's notification goes away.
                val id = send(notificationInfo, style)
                if (sentIds.size > 200) sentIds.clear()
                sentIds[sbn.key] = id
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
        val chat = if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) null else runCatching {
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
        if (!org.avmedia.gshockGoogleSync.notifications.NotificationStyleStore.load(applicationContext).deleteOnDismiss) return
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
    ): NotificationType = classify(packageName, if (isRingingCall(notification)) Notification.CATEGORY_CALL else notification.category)

    /**
     * A ringing incoming call. Chat apps (WhatsApp) post it with the call style template and a call type, not always with
     * the "call" category. Call type 1 is incoming; 2 (ongoing) and 3 (screening) are not ringing.
     */
    private fun isRingingCall(n: Notification): Boolean {
        val callType = n.extras.getInt("android.callType", 0)
        if (callType != 0) return callType == 1
        return n.category == Notification.CATEGORY_CALL ||
            n.extras.getString(Notification.EXTRA_TEMPLATE).orEmpty().endsWith("CallStyle")
    }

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

        /** [s] ready for the watch screen with the default style: smileys as text, other emoji removed. */
        internal fun watchSafe(s: String): String =
            org.avmedia.gshockGoogleSync.notifications.NotificationFormatter.clean(s, org.avmedia.gshockGoogleSync.notifications.NotificationStyle())

        fun isMoveWatch() = org.avmedia.gshockapi.WatchInfo.protocol === org.avmedia.gshockapi.protocols.MoveProtocol

        fun createAppNotification(
            raw: NotificationInfo,
            style: org.avmedia.gshockGoogleSync.notifications.NotificationStyle = org.avmedia.gshockGoogleSync.notifications.NotificationStyle(),
        ): AppNotification = org.avmedia.gshockGoogleSync.notifications.NotificationFormatter.format(raw, style, isMoveWatch())

        /** Sends [info] to the connected watch as a new entry, formatted with [style]; returns the watch id used. */
        fun send(info: NotificationInfo, style: org.avmedia.gshockGoogleSync.notifications.NotificationStyle): Int {
            val n = createAppNotification(info, style).copy(id = org.avmedia.gshockapi.NotificationIds.next())
            ProgressEvents.onNext("AppNotification", n)
            return n.id
        }
    }
}
