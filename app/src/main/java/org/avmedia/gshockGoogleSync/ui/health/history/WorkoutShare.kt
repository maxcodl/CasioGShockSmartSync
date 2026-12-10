package org.avmedia.gshockGoogleSync.ui.health.history

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import org.avmedia.gshockGoogleSync.fitness.GpxExporter
import org.avmedia.gshockGoogleSync.history.HistoryDb
import org.avmedia.gshockGoogleSync.history.WorkoutExport

/** Writes all workouts to a file in the share folder and hands it to the Android share sheet. Nothing is uploaded. */
internal object WorkoutShare {
    /** Call off the main thread. Returns false when there is nothing to share yet. */
    fun share(context: Context, json: Boolean): Boolean {
        val dao = HistoryDb.get(context).dao()
        val workouts = dao.allWorkouts()
        if (workouts.isEmpty()) return false
        val laps = dao.allLaps()
        val samples = dao.allSamples()
        val name = if (json) "workouts.json" else "workouts.csv"
        val text = if (json) WorkoutExport.json(workouts, laps, samples) else WorkoutExport.csv(workouts, laps, samples)
        return shareFile(context, name, if (json) "application/json" else "text/csv", text)
    }

    /** Writes one stored workout as GPX 1.1 and opens the local Android share sheet. */
    fun shareGpx(context: Context, startMs: Long, sport: Int): Boolean {
        val dao = HistoryDb.get(context).dao()
        val workout = dao.allWorkouts().firstOrNull { it.startMs == startMs && it.sport == sport } ?: return false
        val laps = dao.lapsOf(startMs, sport)
        val samples = dao.samplesOf(startMs, sport)
        val gpx = GpxExporter.toGpx(workout, laps, samples)
        val name = "workout-$startMs.gpx"
        return shareFile(context, name, "application/gpx+xml", gpx)
    }

    private fun shareFile(context: Context, name: String, mimeType: String, content: String): Boolean {
        val folder = File(context.cacheDir, "health-log-share").apply { mkdirs() }
        val file = File(folder, name).apply { writeText(content) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.healthlog", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }
}
