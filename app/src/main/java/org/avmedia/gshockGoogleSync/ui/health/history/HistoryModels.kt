package org.avmedia.gshockGoogleSync.ui.health.history

import java.time.LocalDate
import java.time.YearMonth
import org.avmedia.gshockGoogleSync.history.DayRow
import org.avmedia.gshockGoogleSync.history.HourRow
import org.avmedia.gshockGoogleSync.history.NightRow

enum class HistoryRange(val days: Int, val label: String) { WEEK(7, "Week"), MONTH(30, "Month") }

/** What the history views show. [selected] is the day or night opened from the calendar. */
data class HistoryUi(
    val days: List<DayRow> = emptyList(),
    val nights: List<NightRow> = emptyList(),
    val range: HistoryRange = HistoryRange.WEEK,
    val today: LocalDate = LocalDate.now(),
    val month: YearMonth = YearMonth.from(today),
    val selected: LocalDate? = null,
    val selectedHours: List<HourRow> = emptyList(),
    /** Plain words after an export, empty when nothing happened. */
    val exportNote: String = "",
    /** The hours of [selected] with steps, with what was removed and what a ride suggests. */
    val selectedHourFixes: List<HourFix> = emptyList(),
    /** Steps removed from [selected] as a whole (not from one hour). */
    val selectedDayRemoved: Int = 0,
    /** Recent days with a ride whose steps are not yet reviewed, newest first. */
    val rideDays: List<LocalDate> = emptyList(),
    val rideDetectionOn: Boolean = false,
)

/** One hour of a day: [watchSteps] as the watch counted them, [removed] by the user, [suggested] by a ride. */
data class HourFix(
    val hour: Int,
    val label: String,
    val watchSteps: Int,
    val removed: Int,
    val rideMin: Int,
    val suggested: Int,
)

class HistoryEvents(
    val onRange: (HistoryRange) -> Unit = {},
    val onMonth: (Int) -> Unit = {},
    val onSelect: (LocalDate?) -> Unit = {},
    val onExportCsv: () -> Unit = {},
    val onExportJson: () -> Unit = {},
    /** Remove [steps] from hour [hour] of [date] ([org.avmedia.gshockGoogleSync.history.StepFixRow.DAY] = the whole day); 0 restores. */
    val onRemoveSteps: (date: LocalDate, hour: Int, steps: Int) -> Unit = { _, _, _ -> },
    val onRideDetection: (Boolean) -> Unit = {},
)
