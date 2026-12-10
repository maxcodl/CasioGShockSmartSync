package org.avmedia.gshockGoogleSync.healthconnect

import androidx.health.connect.client.records.ExerciseSessionRecord
import org.avmedia.gshockGoogleSync.history.DayRow
import org.avmedia.gshockGoogleSync.history.NightRow
import org.avmedia.gshockGoogleSync.history.WorkoutRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HealthConnectMapperTest {
    @Test
    fun fuseDayNeverDoubleCountsStepsAndPreservesGaps() {
        val watch = DayRow(date = "2026-12-10", steps = 7400, distanceM = 5300, kcal = 310, hrRest = 54, hrMin = 50, hrMax = 158, spo2 = 97)
        val phone = PhoneHealthDay(date = "2026-12-10", steps = 8250, distanceMeters = 5100, activeCalories = 290, hrAvg = 74, hrMin = 48, hrMax = 162, restingHr = 56, spo2Pct = 98, sleepMinutes = 430, workoutCount = 1)

        val fused = HealthConnectMapper.fuseDay("2026-12-10", watch, null, phone, workoutsOnDate = 2)
        assertEquals(7400, fused.watchSteps)
        assertEquals(8250, fused.phoneSteps)
        assertEquals(8250, fused.fusedSteps)
        assertEquals(5300, fused.distanceMeters)
        assertEquals(310, fused.activeCalories)
        assertEquals(54, fused.restingHr)
        assertEquals(48, fused.hrMin)
        assertEquals(162, fused.hrMax)
        assertEquals(430, fused.sleepMinutes)
        assertEquals(2, fused.workoutCount)
    }

    @Test
    fun fuseDayHandlesEmptyWatchSideAndNightPriority() {
        val night = NightRow(date = "2026-12-10", totalMin = 465)
        val phone = PhoneHealthDay(date = "2026-12-10", steps = 3100, sleepMinutes = 400)
        val fused = HealthConnectMapper.fuseDay("2026-12-10", null, night, phone)
        assertEquals(3100, fused.fusedSteps)
        assertEquals(465, fused.sleepMinutes)
        assertNull(fused.restingHr)
    }

    @Test
    fun mapsSportsBidirectionallyAndGeneratesDeterministicIds() {
        assertEquals(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, HealthConnectMapper.mapSportToExerciseType(1))
        assertEquals(ExerciseSessionRecord.EXERCISE_TYPE_BIKING, HealthConnectMapper.mapSportToExerciseType(8))
        assertEquals(11, HealthConnectMapper.mapExerciseTypeToWatchSport(ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING))
        assertEquals("gshock-workout-1700000000000-4", HealthConnectMapper.workoutClientId(1700000000000L, 4))
    }

    @Test
    fun fuseTimelineSortsNewestFirst() {
        val timeline = HealthConnectMapper.fuseTimeline(
            days = listOf(DayRow(date = "2026-12-08", steps = 4000)),
            nights = emptyList(),
            phoneDays = listOf(PhoneHealthDay(date = "2026-12-10", steps = 6000)),
            workouts = listOf(WorkoutRow(startMs = 1_765_238_400_000L, sport = 1, sportName = "Running")),
        )
        assertEquals("2026-12-10", timeline.first().date)
        assertTrueOrSize(timeline.size >= 2)
    }

    private fun assertTrueOrSize(ok: Boolean) = org.junit.Assert.assertTrue(ok)
}
