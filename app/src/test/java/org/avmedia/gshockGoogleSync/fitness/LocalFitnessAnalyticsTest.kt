package org.avmedia.gshockGoogleSync.fitness

import org.avmedia.gshockGoogleSync.healthconnect.FusedHealthDay
import org.avmedia.gshockGoogleSync.history.WorkoutRow
import org.avmedia.gshockGoogleSync.history.WorkoutSampleRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalFitnessAnalyticsTest {
    @Test
    fun hrZonesDistributeTimeAcrossAllFiveZones() {
        val samples = listOf(
            WorkoutSampleRow(startMs = 1L, sport = 1, idx = 0, elapsedSec = 0, hr = 105),  // 55% Z1
            WorkoutSampleRow(startMs = 1L, sport = 1, idx = 1, elapsedSec = 60, hr = 124), // 65% Z2
            WorkoutSampleRow(startMs = 1L, sport = 1, idx = 2, elapsedSec = 120, hr = 143), // 75% Z3
            WorkoutSampleRow(startMs = 1L, sport = 1, idx = 3, elapsedSec = 180, hr = 162), // 85% Z4
            WorkoutSampleRow(startMs = 1L, sport = 1, idx = 4, elapsedSec = 240, hr = 181), // 95% Z5
        )
        val zones = LocalFitnessAnalytics.hrZones(samples, maxHr = 190, sampleIntervalSeconds = 60)
        assertEquals(60, zones.zone1Seconds)
        assertEquals(60, zones.zone2Seconds)
        assertEquals(60, zones.zone3Seconds)
        assertEquals(60, zones.zone4Seconds)
        assertEquals(60, zones.zone5Seconds)
        assertEquals(listOf(20, 20, 20, 20, 20), zones.percentList())
    }

    @Test
    fun trainingLoadReadinessAndVo2maxComputeDeterministicMetrics() {
        val now = 1_765_324_800_000L
        val workouts = listOf(
            WorkoutRow(startMs = now - 2 * 86_400_000L, sport = 1, sportName = "Running", totalSec = 2400, distance = 6.0, hrAvg = 152),
            WorkoutRow(startMs = now - 10 * 86_400_000L, sport = 1, sportName = "Running", totalSec = 2700, distance = 6.5, hrAvg = 148),
        )
        val load = LocalFitnessAnalytics.computeTrainingLoad(workouts, nowMs = now, restingHr = 54, maxHr = 190)
        assertTrue(load.acuteLoad7d > 0.0)
        assertTrue(load.chronicLoad28d > 0.0)
        assertTrue(load.acwrRatio > 0.0)

        val fused = listOf(
            FusedHealthDay("2026-12-10", 9000, 9200, 9200, 7200, 420, 70, 49, 158, 52, 98, 460, 45, 1),
            FusedHealthDay("2026-12-09", 6500, 6100, 6500, 4900, 310, 68, 50, 140, 55, 97, 430, 10, 0),
        )
        val readiness = LocalFitnessAnalytics.computeReadiness(fused, load)
        assertTrue(readiness.score in 50..100)

        val vo2 = LocalFitnessAnalytics.estimateVo2Max(workouts, restingHr = 54, maxHr = 190)
        assertNotNull(vo2)
        assertTrue(vo2!! in 25..80)
    }
}
