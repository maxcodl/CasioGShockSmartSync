package org.avmedia.gshockGoogleSync.fitness

import org.avmedia.gshockGoogleSync.history.WorkoutLapRow
import org.avmedia.gshockGoogleSync.history.WorkoutRow
import org.avmedia.gshockGoogleSync.history.WorkoutSampleRow
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Pure GPX 1.1 exporter for stored workouts with elevation, timestamps, lap waypoints, and
 * Garmin TrackPointExtension heart-rate / cadence tags. Runs 100% locally.
 */
object GpxExporter {
    private val ISO_UTC: DateTimeFormatter = DateTimeFormatter.ISO_INSTANT

    fun toGpx(
        workout: WorkoutRow,
        laps: List<WorkoutLapRow>,
        samples: List<WorkoutSampleRow>,
        creator: String = "CasioGShockSmartSync-Local",
    ): String = buildString {
        val startInstant = Instant.ofEpochMilli(workout.startMs)
        val title = xmlEscape("${workout.sportName} (${startInstant.toString().substring(0, 10)})")

        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine(
            """<gpx version="1.1" creator="${xmlEscape(creator)}" """ +
                """xmlns="http://www.topografix.com/GPX/1/1" """ +
                """xmlns:gpxtpx="http://www.garmin.com/xmlschemas/TrackPointExtension/v1">""",
        )
        appendLine("  <metadata>")
        appendLine("    <name>$title</name>")
        appendLine("    <time>${ISO_UTC.format(startInstant.atOffset(ZoneOffset.UTC))}</time>")
        appendLine("  </metadata>")

        // Emit lap markers at the nearest matching sample coordinates when GPS points exist.
        val gpsSamples = samples.filter { it.latitude != null && it.longitude != null }
        if (gpsSamples.isNotEmpty() && laps.isNotEmpty()) {
            var lapElapsed = 0
            laps.forEach { lap ->
                lapElapsed += (lap.lapSec ?: 0).coerceAtLeast(0)
                val match = gpsSamples.minByOrNull { s ->
                    kotlin.math.abs((s.elapsedSec ?: 0) - lapElapsed)
                }
                if (match != null && match.latitude != null && match.longitude != null) {
                    val t = ISO_UTC.format(startInstant.plusSeconds((match.elapsedSec ?: lapElapsed).toLong()))
                    appendLine("""  <wpt lat="${match.latitude}" lon="${match.longitude}">""")
                    match.altitude?.let { appendLine("    <ele>$it</ele>") }
                    appendLine("    <time>$t</time>")
                    appendLine("    <name>Lap ${lap.idx + 1}</name>")
                    appendLine("  </wpt>")
                }
            }
        }

        appendLine("  <trk>")
        appendLine("    <name>$title</name>")
        appendLine("    <type>${xmlEscape(workout.sportName)}</type>")
        appendLine("    <trkseg>")
        gpsSamples.forEach { s ->
            val lat = s.latitude ?: return@forEach
            val lon = s.longitude ?: return@forEach
            appendLine("""      <trkpt lat="$lat" lon="$lon">""")
            s.altitude?.let { appendLine("        <ele>$it</ele>") }
            val sec = (s.elapsedSec ?: 0).coerceAtLeast(0).toLong()
            appendLine("        <time>${ISO_UTC.format(startInstant.plusSeconds(sec))}</time>")
            if (s.hr != null || s.cadence != null) {
                appendLine("        <extensions>")
                appendLine("          <gpxtpx:TrackPointExtension>")
                s.hr?.let { appendLine("            <gpxtpx:hr>$it</gpxtpx:hr>") }
                s.cadence?.let { appendLine("            <gpxtpx:cad>$it</gpxtpx:cad>") }
                appendLine("          </gpxtpx:TrackPointExtension>")
                appendLine("        </extensions>")
            }
            appendLine("      </trkpt>")
        }
        appendLine("    </trkseg>")
        appendLine("  </trk>")
        appendLine("</gpx>")
    }

    private fun xmlEscape(value: String): String =
        value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
