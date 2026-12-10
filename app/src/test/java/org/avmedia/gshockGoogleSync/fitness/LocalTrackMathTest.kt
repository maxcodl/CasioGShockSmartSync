package org.avmedia.gshockGoogleSync.fitness

import org.avmedia.gshockapi.model.WorkoutSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalTrackMathTest {
    @Test
    fun haversinePaceCaloriesAndSessionConversionWorkAccurately() {
        val dist = LocalTrackMath.haversineMeters(35.6812, 139.7671, 35.6902, 139.7671)
        assertTrue("Expected ~1000m for 0.009 deg lat, got $dist", dist in 995.0..1010.0)

        val pace = LocalTrackMath.paceSecPerKm(5000.0, 1500)
        assertEquals(300, pace)

        val kcal = LocalTrackMath.estimateCalories(sportCode = 1, durationSeconds = 1800, distanceMeters = 5000.0, weightKg = 70)
        assertTrue(kcal in 320..420)

        val session = LocalTrackMath.buildSession(
            sportCode = 1,
            startUtcMillis = 1_765_324_800_000L,
            endUtcMillis = 1_765_326_300_000L,
            elapsedSeconds = 1500,
            distanceMeters = 5000.0,
            ascentMeters = 42.0,
            descentMeters = 38.0,
            kcal = kcal,
            laps = emptyList(),
            samples = listOf(WorkoutSample(elapsedSeconds = 60, paused = false, heartRate = 148, latitude = 35.68, longitude = 139.76)),
        )
        assertTrue(session.hasGps)
        assertEquals(5.0, session.summary.distance!!, 0.001)
        assertEquals(148, session.summary.hrAvg)
    }
}
