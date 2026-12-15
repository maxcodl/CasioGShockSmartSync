package org.avmedia.gshockGoogleSync.history

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class StepFixesTest {
    private val india = ZoneId.of("Asia/Kolkata")

    @Test fun anHourStartsOnTheUtcHour() {
        assertEquals(30, StepFixes.hourStart(LocalDate.of(2026, 12, 15), 9, india).minute)
        assertEquals(0, StepFixes.hourStart(LocalDate.of(2026, 12, 15), 9, ZoneId.of("UTC")).minute)
    }

    @Test fun rideMinutesAreTheOverlapWithTheHour() {
        val day = LocalDate.of(2026, 12, 15)
        val start = StepFixes.hourStart(day, 9, india).atZone(india).toInstant().toEpochMilli()
        // Ride from 20 minutes into the hour until 30 minutes into the next one: 40 minutes of this hour.
        val ride = RideRow(start + 20 * 60_000L, start + 90 * 60_000L)
        assertEquals(40, StepFixes.rideMinutes(day, 9, listOf(ride), india, start + 5 * 3_600_000L))
        assertEquals(30, StepFixes.rideMinutes(day, 10, listOf(ride), india, start + 5 * 3_600_000L))
        assertEquals(0, StepFixes.rideMinutes(day, 8, listOf(ride), india, start + 5 * 3_600_000L))
    }

    @Test fun suggestKeepsBriskWalkingOutsideTheRide() {
        // 40 min ride, 20 min outside: at most 2 200 real steps, the rest is suggested.
        assertEquals(1_000, StepFixes.suggest(3_200, 40))
        assertEquals(0, StepFixes.suggest(1_500, 40))
        assertEquals(900, StepFixes.suggest(900, 60))
        assertEquals(0, StepFixes.suggest(3_000, 3))
    }

    @Test fun aFixLowersTheDayAndItsDistanceAndCalories() {
        val day = DayRow("2026-12-15", steps = 10_000, distanceM = 7_000, kcal = 300)
        val fixed = StepFixes.applyDays(listOf(day), listOf(StepFixRow("2026-12-15", 9, 2_000), StepFixRow("2026-12-15", StepFixRow.DAY, 500))).single()
        assertEquals(7_500, fixed.steps)
        assertEquals(5_250, fixed.distanceM)
        assertEquals(225, fixed.kcal)
        assertEquals(0, StepFixes.applyDay(day, 20_000).steps)
    }

    @Test fun aFixLowersOnlyItsHour() {
        val hours = listOf(HourRow("2026-12-15", 9, 3_000), HourRow("2026-12-15", 10, 500))
        val fixed = StepFixes.applyHours(hours, listOf(StepFixRow("2026-12-15", 9, 2_500)))
        assertEquals(listOf(500, 500), fixed.map { it.steps })
    }
}
