package org.avmedia.gshockGoogleSync.history

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Steps the user took out of one hour ([hour] 0..23, the same key as [HourRow]) or out of the whole day ([hour] = [DAY]).
 * The watch's own count stays in [DayRow] / [HourRow]: this is laid over it, so a fix can always be undone.
 */
@Entity(tableName = "step_fix", primaryKeys = ["date", "hour"])
data class StepFixRow(
    val date: String,
    val hour: Int,
    val removed: Int,
) {
    companion object { const val DAY = -1 }
}

/** One time the phone saw the user in a vehicle. [endMs] null = still riding (or the end was missed). */
@Entity(tableName = "ride")
data class RideRow(
    @PrimaryKey val startMs: Long,
    val endMs: Long? = null,
)

/**
 * False steps from rides: the watch counts the shaking of a bumpy ride as steps, and its count cannot be changed.
 * The app keeps the watch's count and shows it minus what the user removed. A ride only suggests a number; nothing
 * is removed until the user says so.
 */
object StepFixes {
    /** Brisk walking: an hour cannot hold more real steps than this for each minute outside a vehicle. */
    const val MAX_STEPS_PER_MIN = 110

    /** Shorter rides are ignored: the phone's ride detection is not that precise. */
    const val MIN_RIDE_MIN = 5

    /** A ride whose end was never seen counts for at most this long. */
    private const val MAX_OPEN_RIDE_MS = 3 * 60 * 60 * 1000L

    fun removedOn(fixes: List<StepFixRow>, date: String): Int = fixes.filter { it.date == date }.sumOf { it.removed }

    /** [days] with the removed steps taken off; distance and calories shrink in the same ratio as the steps. */
    fun applyDays(days: List<DayRow>, fixes: List<StepFixRow>): List<DayRow> {
        if (fixes.isEmpty()) return days
        return days.map { applyDay(it, removedOn(fixes, it.date)) }
    }

    fun applyDay(day: DayRow, removed: Int): DayRow {
        val raw = day.steps ?: return day
        if (removed <= 0 || raw <= 0) return day
        val left = (raw - removed).coerceAtLeast(0)
        val ratio = left.toFloat() / raw
        return day.copy(
            steps = left,
            distanceM = day.distanceM?.let { (it * ratio).roundToInt() },
            kcal = day.kcal?.let { (it * ratio).roundToInt() },
        )
    }

    fun applyHours(hours: List<HourRow>, fixes: List<StepFixRow>): List<HourRow> = hours.map { h ->
        val removed = fixes.firstOrNull { it.date == h.date && it.hour == h.hour }?.removed ?: 0
        if (removed <= 0 || h.steps == null) h else h.copy(steps = (h.steps - removed).coerceAtLeast(0))
    }

    /**
     * When hour [hour] of [date] starts. The watch's hours start on the UTC hour, so in a zone like India (+5:30)
     * hour 9 runs 9:30 to 10:30.
     */
    fun hourStart(date: LocalDate, hour: Int, zone: ZoneId): LocalDateTime {
        val probe = date.atTime(hour, 0).atZone(zone)
        val minute = Math.floorMod(probe.offset.totalSeconds / 60, 60)
        return date.atTime(hour, minute)
    }

    /** Minutes of hour [hour] of [date] spent in a vehicle, 0..60. */
    fun rideMinutes(date: LocalDate, hour: Int, rides: List<RideRow>, zone: ZoneId, nowMs: Long): Int {
        val from = hourStart(date, hour, zone).atZone(zone).toInstant().toEpochMilli()
        val to = from + 60 * 60 * 1000L
        val ms = rides.sumOf { r ->
            val end = r.endMs ?: minOf(nowMs, r.startMs + MAX_OPEN_RIDE_MS)
            (minOf(end, to) - maxOf(r.startMs, from)).coerceAtLeast(0)
        }
        return (ms / 60_000L).toInt().coerceIn(0, 60)
    }

    /**
     * Steps to take out of an hour of [steps] with [rideMin] minutes in a vehicle: whatever is above brisk walking in
     * the minutes outside the vehicle. 0 = nothing to suggest. Only a suggestion: the real steps of a mixed hour
     * cannot be known.
     */
    fun suggest(steps: Int, rideMin: Int): Int {
        if (rideMin < MIN_RIDE_MIN || steps <= 0) return 0
        val walkMin = (60 - rideMin).coerceAtLeast(0)
        return (steps - walkMin * MAX_STEPS_PER_MIN).coerceAtLeast(0)
    }
}
