package org.avmedia.gshockGoogleSync.history

import org.avmedia.gshockGoogleSync.log.AppLog
import org.avmedia.gshockGoogleSync.log.LogSource
import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.avmedia.gshockapi.model.StepCounterData
import timber.log.Timber

/** Keeps the history of the decoded transfers in [HistoryDb]. A failure is logged, never thrown into the watch session. */
object HistoryStore {
    /** [data] laid over the stored hours and heart rate slots of its day ([TodayHours], [DayHeartRate]); blocking, call off the main thread. */
    fun mergeDay(context: Context, data: StepCounterData): StepCounterData {
        val day = data.timestamp?.toLocalDate() ?: return data
        val dao = HistoryDb.get(context).dao()
        return DayHeartRate.merge(TodayHours.merge(data, dao.hoursOf(day.toString())), dao.hrSlotsOf(day.toString()))
    }

    /**
     * [data] as the app shows it: today's steps (and the watch's kcal, in the same ratio) minus the steps the user
     * removed (rides, see [StepFixes]). Only for showing: the watch's own count is what gets stored. Blocking.
     */
    fun withFixes(context: Context, data: StepCounterData): StepCounterData {
        val day = data.timestamp?.toLocalDate() ?: return data
        val raw = data.currentDaySteps ?: return data
        val fixes = runCatching { HistoryDb.get(context).dao().fixesOf(day.toString()) }.getOrDefault(emptyList())
        val removed = fixes.sumOf { it.removed }
        if (removed <= 0 || raw <= 0) return data
        val left = (raw - removed).coerceAtLeast(0)
        return data.copy(
            currentDaySteps = left,
            watchKcal = data.watchKcal?.let { Math.round(it * left.toFloat() / raw) },
            hourlyByHour = data.hourlyByHour.mapIndexed { h, s ->
                val cut = fixes.firstOrNull { it.hour == h }?.removed ?: 0
                s?.let { (it - cut).coerceAtLeast(0) }
            },
        )
    }

    /** Stores each LifeLog transfer before its completion is announced to plugins. */
    suspend fun record(context: Context, data: StepCounterData) {
        LastReadStore.save(context, data)
        try {
            withContext(Dispatchers.IO) {
                val dao = HistoryDb.get(context).dao()
                val day = data.timestamp?.toLocalDate()
                val spread = if (day == null) data else TodayHours.spread(data, dao.hoursOf(day.toString()))
                dao.upsert(HistoryMapper.map(spread))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Saving the health history failed")
            AppLog.failure(LogSource.Health, "Saving the health history failed", error)
        }
    }
}
