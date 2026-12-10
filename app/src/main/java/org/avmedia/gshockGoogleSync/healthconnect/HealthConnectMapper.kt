package org.avmedia.gshockGoogleSync.healthconnect

import androidx.health.connect.client.records.ExerciseSessionRecord
import org.avmedia.gshockGoogleSync.history.DayRow
import org.avmedia.gshockGoogleSync.history.NightRow
import org.avmedia.gshockGoogleSync.history.WorkoutRow
import kotlin.math.roundToInt

/** Aggregated daily snapshot read locally from Android Health Connect (all installed sources on the phone). */
data class PhoneHealthDay(
    val date: String,
    val steps: Int = 0,
    val distanceMeters: Int = 0,
    val activeCalories: Int = 0,
    val totalCalories: Int = 0,
    val hrAvg: Int? = null,
    val hrMin: Int? = null,
    val hrMax: Int? = null,
    val restingHr: Int? = null,
    val spo2Pct: Int? = null,
    val sleepMinutes: Int? = null,
    val elevationGainMeters: Int? = null,
    val workoutCount: Int = 0,
)

/** Summary of an exercise session read locally from Health Connect. */
data class PhoneWorkoutSummary(
    val id: String,
    val title: String,
    val exerciseType: Int,
    val watchSportCode: Int,
    val startMs: Long,
    val endMs: Long,
    val distanceMeters: Double? = null,
    val kcal: Double? = null,
    val hasRoute: Boolean = false,
)

/**
 * Combined daily view of watch data ([DayRow]/[NightRow]) and phone [PhoneHealthDay].
 * Uses max/priority fusion so steps and calories tracked by both watch and phone are never double-counted.
 */
data class FusedHealthDay(
    val date: String,
    val watchSteps: Int,
    val phoneSteps: Int,
    val fusedSteps: Int,
    val distanceMeters: Int,
    val activeCalories: Int,
    val hrAvg: Int?,
    val hrMin: Int?,
    val hrMax: Int?,
    val restingHr: Int?,
    val spo2Pct: Int?,
    val sleepMinutes: Int?,
    val elevationGainMeters: Int?,
    val workoutCount: Int,
)

/** Pure conversion, idempotent ID derivation, and watch+phone deduplicating fusion. */
object HealthConnectMapper {
    fun workoutClientId(startMs: Long, sport: Int): String = "gshock-workout-$startMs-$sport"

    fun dailyStepsClientId(date: String): String = "gshock-steps-$date"

    fun dailyDistanceClientId(date: String): String = "gshock-distance-$date"

    fun dailyCaloriesClientId(date: String): String = "gshock-calories-$date"

    fun dailyRestingHrClientId(date: String): String = "gshock-rhr-$date"

    fun dailySpo2ClientId(date: String): String = "gshock-spo2-$date"

    fun dailySleepClientId(date: String): String = "gshock-sleep-$date"

    /** Maps watch `WorkoutSports` code (1..14) to Health Connect `ExerciseSessionRecord.EXERCISE_TYPE_*`. */
    fun mapSportToExerciseType(watchSportCode: Int): Int = when (watchSportCode) {
        1 -> ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
        2 -> ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL
        3 -> ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
        4 -> ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
        5 -> ExerciseSessionRecord.EXERCISE_TYPE_WALKING
        6 -> ExerciseSessionRecord.EXERCISE_TYPE_WALKING
        7 -> ExerciseSessionRecord.EXERCISE_TYPE_WALKING
        8 -> ExerciseSessionRecord.EXERCISE_TYPE_BIKING
        9 -> ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL
        10 -> ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER
        11 -> ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING
        12 -> ExerciseSessionRecord.EXERCISE_TYPE_HIKING
        14 -> ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING
        else -> ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT
    }

    /** Maps Health Connect exercise type back to watch `WorkoutSports` code (1..14). */
    fun mapExerciseTypeToWatchSport(exerciseType: Int): Int = when (exerciseType) {
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> 1
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> 2
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> 5
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> 8
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL -> 9
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> 10
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
        ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS,
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> 11
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> 12
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> 14
        else -> 13
    }

    /**
     * Merges a local watch [DayRow] + [NightRow] with a local Health Connect [PhoneHealthDay].
     * Never adds watch steps and phone steps together: takes whichever recorded more complete coverage.
     */
    fun fuseDay(
        date: String,
        watch: DayRow?,
        night: NightRow?,
        phone: PhoneHealthDay?,
        workoutsOnDate: Int = 0,
    ): FusedHealthDay {
        val wSteps = watch?.steps ?: 0
        val pSteps = phone?.steps ?: 0
        val wDist = watch?.distanceM ?: 0
        val pDist = phone?.distanceMeters ?: 0
        val wKcal = watch?.kcal ?: 0
        val pKcal = phone?.activeCalories?.takeIf { it > 0 } ?: phone?.totalCalories ?: 0
        val hrMin = minOfNullable(watch?.hrMin, phone?.hrMin)
        val hrMax = maxOfNullable(watch?.hrMax, phone?.hrMax)
        val hrAvg = phone?.hrAvg ?: if (hrMin != null && hrMax != null) ((hrMin + hrMax) / 2.0).roundToInt() else null

        return FusedHealthDay(
            date = date,
            watchSteps = wSteps,
            phoneSteps = pSteps,
            fusedSteps = maxOf(wSteps, pSteps),
            distanceMeters = maxOf(wDist, pDist),
            activeCalories = maxOf(wKcal, pKcal),
            hrAvg = hrAvg,
            hrMin = hrMin,
            hrMax = hrMax,
            restingHr = watch?.hrRest ?: phone?.restingHr,
            spo2Pct = watch?.spo2 ?: phone?.spo2Pct,
            sleepMinutes = night?.totalMin ?: phone?.sleepMinutes,
            elevationGainMeters = phone?.elevationGainMeters,
            workoutCount = maxOf(workoutsOnDate, phone?.workoutCount ?: 0),
        )
    }

    fun fuseTimeline(
        days: List<DayRow>,
        nights: List<NightRow>,
        phoneDays: List<PhoneHealthDay>,
        workouts: List<WorkoutRow>,
    ): List<FusedHealthDay> {
        val watchByDate = days.associateBy { it.date }
        val nightByDate = nights.associateBy { it.date }
        val phoneByDate = phoneDays.associateBy { it.date }
        val workoutsByDate = workouts.groupBy {
            java.time.Instant.ofEpochMilli(it.startMs)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDate()
                .toString()
        }
        val allDates = (watchByDate.keys + nightByDate.keys + phoneByDate.keys + workoutsByDate.keys).sortedDescending()
        return allDates.map { date ->
            fuseDay(
                date = date,
                watch = watchByDate[date],
                night = nightByDate[date],
                phone = phoneByDate[date],
                workoutsOnDate = workoutsByDate[date]?.size ?: 0,
            )
        }
    }

    private fun minOfNullable(a: Int?, b: Int?): Int? = when {
        a == null -> b
        b == null -> a
        else -> minOf(a, b)
    }

    private fun maxOfNullable(a: Int?, b: Int?): Int? = when {
        a == null -> b
        b == null -> a
        else -> maxOf(a, b)
    }
}
