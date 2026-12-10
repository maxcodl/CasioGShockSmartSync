package org.avmedia.gshockGoogleSync.history

import java.time.LocalDate
import java.time.YearMonth

/** One month of the stored days, summed up. Only days the app has really read are counted; nothing is filled in. */
data class MonthlyReport(
    val month: YearMonth,
    val daysInMonth: Int,
    val daysRecorded: Int,
    val totalSteps: Int,
    val averageSteps: Int,
    val bestDay: LocalDate?,
    val bestDaySteps: Int,
    val totalKm: Float,
    val totalKcal: Int,
    val daysOver: Int,
    /** Average steps change against the month before, in percent; null when either month has no data. */
    val changeVsPrevious: Int?,
    /** Average steps of the last 7 recorded days against the 7 before them, in percent; null with fewer than 14 days. */
    val trendPercent: Int?,
    val insights: List<String>,
) {
    companion object {
        const val GOOD_DAY_STEPS = 7_500

        fun build(rows: Collection<DayRow>, month: YearMonth, today: LocalDate = LocalDate.now()): MonthlyReport {
            val byDate = rows.mapNotNull { r -> runCatching { LocalDate.parse(r.date) }.getOrNull()?.let { it to r } }
            fun stepsOf(m: YearMonth) = byDate.filter { YearMonth.from(it.first) == m && (it.second.steps ?: 0) > 0 }
            val days = stepsOf(month)
            val total = days.sumOf { it.second.steps ?: 0 }
            val avg = if (days.isEmpty()) 0 else total / days.size
            val best = days.maxByOrNull { it.second.steps ?: 0 }
            val prev = stepsOf(month.minusMonths(1))
            val prevAvg = if (prev.isEmpty()) null else prev.sumOf { it.second.steps ?: 0 } / prev.size
            val change = if (prevAvg != null && prevAvg > 0 && days.isNotEmpty()) Math.round((avg - prevAvg) * 100f / prevAvg) else null

            val recent = byDate.filter { (it.second.steps ?: 0) > 0 && !it.first.isAfter(today) }.sortedByDescending { it.first }
            val trend = if (recent.size >= 14) {
                val last = recent.take(7).map { it.second.steps ?: 0 }.average()
                val before = recent.drop(7).take(7).map { it.second.steps ?: 0 }.average()
                if (before > 0) Math.round(((last - before) * 100 / before).toFloat()) else null
            } else null

            val over = days.count { (it.second.steps ?: 0) >= GOOD_DAY_STEPS }
            val km = days.sumOf { (it.second.distanceM ?: 0).toLong() } / 1000f
            val kcal = days.sumOf { it.second.kcal ?: 0 }

            val insights = buildList {
                if (days.isEmpty()) add("No steps stored for this month yet. Open Health with the watch connected and they are saved.")
                else {
                    add("Recorded ${days.size} of ${month.lengthOfMonth()} days. Days the app never read are left out, not counted as zero.")
                    if (over > 0) add("$over day${if (over == 1) "" else "s"} reached $GOOD_DAY_STEPS steps or more.")
                    else add("No day reached $GOOD_DAY_STEPS steps yet.")
                    best?.let { add("Best day: ${it.first.dayOfMonth} ${it.first.month.name.lowercase().replaceFirstChar(Char::uppercase)} with ${it.second.steps} steps.") }
                    if (change != null) add(if (change >= 0) "Daily average is $change% higher than last month." else "Daily average is ${-change}% lower than last month.")
                    if (trend != null) add(if (trend >= 0) "The last 7 days are $trend% more active than the 7 before." else "The last 7 days are ${-trend}% less active than the 7 before.")
                    // Fewer than 14 days: the trend needs more data; say so instead of guessing.
                    if (trend == null && days.size < 14) add("Trends appear after 14 recorded days.")
                }
            }
            return MonthlyReport(month, month.lengthOfMonth(), days.size, total, avg, best?.first, best?.second?.steps ?: 0, km, kcal, over, change, trend, insights)
        }
    }
}
