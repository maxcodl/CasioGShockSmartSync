package org.avmedia.gshockGoogleSync.fitness

import org.avmedia.gshockGoogleSync.history.WorkoutLapRow
import org.avmedia.gshockGoogleSync.history.WorkoutRow
import org.avmedia.gshockGoogleSync.history.WorkoutSampleRow
import org.junit.Assert.assertTrue
import org.junit.Test

class GpxExporterTest {
    @Test
    fun exportsValidGpx11WithTrackPointsExtensionsAndLapWaypoints() {
        val workout = WorkoutRow(
            startMs = 1_765_324_800_000L,
            sport = 1,
            sportName = "Running & Trail <Test>",
            totalSec = 1200,
            hasGps = true,
        )
        val laps = listOf(WorkoutLapRow(startMs = workout.startMs, sport = 1, idx = 0, lapSec = 600, manual = true))
        val samples = listOf(
            WorkoutSampleRow(startMs = workout.startMs, sport = 1, idx = 0, elapsedSec = 0, hr = 135, altitude = 120, cadence = 170, latitude = 35.6812, longitude = 139.7671),
            WorkoutSampleRow(startMs = workout.startMs, sport = 1, idx = 1, elapsedSec = 600, hr = 152, altitude = 128, cadence = 176, latitude = 35.6850, longitude = 139.7701),
        )

        val gpx = GpxExporter.toGpx(workout, laps, samples)
        assertTrue(gpx.contains("""<gpx version="1.1""""))
        assertTrue(gpx.contains("Running &amp; Trail &lt;Test&gt;"))
        assertTrue(gpx.contains("""<wpt lat="35.685" lon="139.7701">"""))
        assertTrue(gpx.contains("<name>Lap 1</name>"))
        assertTrue(gpx.contains("""<trkpt lat="35.6812" lon="139.7671">"""))
        assertTrue(gpx.contains("<gpxtpx:hr>152</gpxtpx:hr>"))
        assertTrue(gpx.contains("<gpxtpx:cad>176</gpxtpx:cad>"))
        assertTrue(gpx.contains("</gpx>"))
    }
}
