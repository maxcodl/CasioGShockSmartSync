package org.avmedia.gshockGoogleSync.history

import java.time.LocalDate
import java.time.LocalDateTime
import org.avmedia.gshockapi.model.StepCounterData

/**
 * The one day of hourly steps that the Health screen, and Home Assistant show: the stored hours of that day
 * with the newest transfer laid over them. The watch sends only the slots since the last read (one read has
 * hours 13 to 15, the next only 16), so the newest transfer alone is a partial day. Hours after now stay empty.
 */
object TodayHours {
    /** 24 entries for [day]: stored hours of that day, then the newest transfer (the larger value wins), nothing after [now]. */
    fun hours(newest: List<Int?>, stored: List<HourRow>, day: LocalDate, now: LocalDateTime): List<Int?> {
        val out = MutableList<Int?>(HOURS) { null }
        stored.filter { it.date == day.toString() && it.hour in 0 until HOURS }.forEach { out[it.hour] = it.steps }
        newest.take(HOURS).forEachIndexed { h, s -> if (s != null) out[h] = out[h]?.let { maxOf(it, s) } ?: s }
        val today = now.toLocalDate()
        val firstEmpty = when {
            day.isBefore(today) -> HOURS
            day == today -> now.hour + 1
            else -> 0
        }
        for (h in firstEmpty until HOURS) out[h] = null
        return out
    }

    /** [fresh] with its hours replaced by the merged day. */
    fun merge(fresh: StepCounterData, stored: List<HourRow>, now: LocalDateTime = LocalDateTime.now()): StepCounterData {
        val day = fresh.timestamp?.toLocalDate() ?: return fresh
        val merged = hours(spread(fresh, stored).hourlyByHour, stored, day, now)
        return fresh.copy(hourlyByHour = merged, hourlySteps = merged)
    }

    /**
     * A Move read (no h5600 block) has today's total and only the hours not sent before, so the library puts all of the
     * total the read does not place into the hour of the read. Without the hours stored by earlier reads that is the
     * running total, not that hour's steps. Here the read's hour gets the total minus every other hour of the day.
     */
    fun spread(fresh: StepCounterData, stored: List<HourRow>): StepCounterData {
        val ts = fresh.timestamp ?: return fresh
        val total = fresh.currentDaySteps ?: return fresh
        if (fresh.h5600 != null) return fresh
        val day = ts.toLocalDate()
        val now = ts.hour
        val sent = fresh.pastHours.filter { it.start.toLocalDate() == day }
            .groupBy { it.start.hour }.mapValues { (_, l) -> l.sumOf { it.steps } }
        val out = MutableList<Int?>(HOURS) { null }
        stored.filter { it.date == day.toString() && it.hour in 0 until now }.forEach { out[it.hour] = it.steps }
        sent.forEach { (h, s) -> if (h in 0 until now) out[h] = maxOf(out[h] ?: 0, s) }
        val rest = total - out.sumOf { it ?: 0 }
        out[now] = maxOf(rest, sent[now] ?: 0).takeIf { it > 0 }
        return fresh.copy(hourlyByHour = out, hourlySteps = out)
    }

    private const val HOURS = 24
}
