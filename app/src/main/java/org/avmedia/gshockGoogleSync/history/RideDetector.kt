package org.avmedia.gshockGoogleSync.history

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Watches for rides: the phone reports when the user gets into and out of a vehicle (Google Play services activity
 * transitions, low power, no location). Each ride is kept as a [RideRow] so the history can suggest removing the
 * false steps the watch counted on it. Everything stays on the phone.
 */
object RideDetector {
    private const val PREFS = "ride_detection"
    private const val KEY_ON = "on"
    private const val REQUEST_CODE = 4711

    fun isOn(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON, false)

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    fun setOn(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ON, on).apply()
        if (on) startIfOn(context) else stop(context)
    }

    @SuppressLint("MissingPermission") // checked by hasPermission
    fun startIfOn(context: Context) {
        if (!isOn(context) || !hasPermission(context)) return
        val transitions = listOf(ActivityTransition.ACTIVITY_TRANSITION_ENTER, ActivityTransition.ACTIVITY_TRANSITION_EXIT).map {
            ActivityTransition.Builder().setActivityType(DetectedActivity.IN_VEHICLE).setActivityTransition(it).build()
        }
        runCatching {
            ActivityRecognition.getClient(context)
                .requestActivityTransitionUpdates(ActivityTransitionRequest(transitions), pendingIntent(context))
                .addOnFailureListener { Timber.w(it, "Ride detection could not start") }
        }.onFailure { Timber.w(it, "Ride detection is not available (no Google Play services?)") }
    }

    @SuppressLint("MissingPermission")
    private fun stop(context: Context) {
        runCatching { ActivityRecognition.getClient(context).removeActivityTransitionUpdates(pendingIntent(context)) }
    }

    // Mutable: Google Play services adds the transition result to it.
    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, REQUEST_CODE, Intent(context, RideReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0),
    )
}

/** Stores the start and end of each ride. Times come from the event itself: delivery can be late. */
class RideReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = ActivityTransitionResult.extractResult(intent) ?: return
        val wallNow = System.currentTimeMillis()
        val elapsedNow = SystemClock.elapsedRealtimeNanos()
        val pending = goAsync()
        scope.launch {
            try {
                val dao = HistoryDb.get(context).dao()
                result.transitionEvents.filter { it.activityType == DetectedActivity.IN_VEHICLE }.forEach { e ->
                    val at = wallNow - (elapsedNow - e.elapsedRealTimeNanos) / 1_000_000L
                    val open = dao.openRide()
                    if (e.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER) {
                        // A ride still open here lost its end: close it (at most 3 hours) before the new one.
                        if (open != null && at > open.startMs) dao.putRide(open.copy(endMs = minOf(at, open.startMs + 3 * 3_600_000L)))
                        if (open == null || at > open.startMs) dao.putRide(RideRow(at))
                    } else if (open != null && at > open.startMs) {
                        dao.putRide(open.copy(endMs = at))
                    }
                    Timber.i("Ride ${if (e.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER) "started" else "ended"} at $at")
                }
            } catch (e: Exception) {
                Timber.w(e, "Saving a ride failed")
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
