package org.avmedia.gshockGoogleSync.fitness

import org.avmedia.gshockGoogleSync.healthconnect.FusedHealthDay
import org.avmedia.gshockGoogleSync.history.WorkoutRow
import org.avmedia.gshockGoogleSync.history.WorkoutSampleRow
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

/** Heart rate zone breakdown (Zones 1..5) in seconds and percentages. */
data class HrZoneBreakdown(
    val zone1Seconds: Int,
    val zone2Seconds: Int,
    val zone3Seconds: Int,
    val zone4Seconds: Int,
    val zone5Seconds: Int,
) {
    val totalSeconds: Int
        get() = zone1Seconds + zone2Seconds + zone3Seconds + zone4Seconds + zone5Seconds

    fun secondsList(): List<Int> =
        listOf(zone1Seconds, zone2Seconds, zone3Seconds, zone4Seconds, zone5Seconds)

    fun percentList(): List<Int> {
        val total = totalSeconds
        if (total <= 0) return listOf(0, 0, 0, 0, 0)
        return secondsList().map { ((it * 100.0) / total).roundToInt() }
    }
}

/** Acute (7d) vs chronic (28d) training load summary derived locally from stored workouts. */
data class TrainingLoadMetrics(
    val lastSessionTrimp: Double,
    val acuteLoad7d: Double,
    val chronicLoad28d: Double,
    val acwrRatio: Double,
    val status: String,
)

/** Local recovery/readiness assessment computed strictly on-device from sleep, resting HR, and strain. */
data class ReadinessScore(
    val score: Int,
    val label: String,
    val sleepScore: Int,
    val restingHrScore: Int,
    val strainScore: Int,
    val note: String,
)

data class PeriodTotals(
    val days: Int,
    val steps: Int,
    val distanceMeters: Int,
    val activeCalories: Int,
    val workouts: Int,
    val avgSleepMinutes: Int?,
    val avgRestingHr: Int?,
    val goalHitDays: Int,
)

data class FitnessDashboardSummary(
    val weekly: PeriodTotals,
    val monthly: PeriodTotals,
    val trainingLoad: TrainingLoadMetrics,
    val readiness: ReadinessScore,
    val estimatedVo2Max: Int?,
    val latestZoneBreakdown: HrZoneBreakdown?,
)

/**
 * 100% offline local fitness & recovery computation engine.
 * Combines fused watch + phone Health Connect timelines and stored workouts without network I/O.
 */
object LocalFitnessAnalytics {
    private const val MS_PER_DAY = 86_400_000L

    /** Classifies HR sample distribution into Zones 1..5 relative to [maxHr]. */
    fun hrZones(
        samples: List<WorkoutSampleRow>,
        maxHr: Int = 190,
        sampleIntervalSeconds: Int = 5,
    ): HrZoneBreakdown {
        val safeMax = maxHr.coerceIn(120, 230).toDouble()
        var z1 = 0
        var z2 = 0
        var z3 = 0
        var z4 = 0
        var z5 = 0

        val valid = samples.filter { (it.hr ?: 0) in 35..240 }
        for (i in valid.indices) {
            val s = valid[i]
            val hr = s.hr ?: continue
            val dt = if (i + 1 < valid.size) {
                val a = s.elapsedSec
                val b = valid[i + 1].elapsedSec
                if (a != null && b != null && b > a && b - a <= 120) b - a else sampleIntervalSeconds
            } else {
                sampleIntervalSeconds
            }
            val pct = hr / safeMax
            when {
                pct < 0.60 -> z1 += dt
                pct < 0.70 -> z2 += dt
                pct < 0.80 -> z3 += dt
                pct < 0.90 -> z4 += dt
                else -> z5 += dt
            }
        }
        return HrZoneBreakdown(z1, z2, z3, z4, z5)
    }

    /**
     * Banister TRIMP score for a single workout using average HR, duration, resting HR, and max HR.
     * Falls back to duration-scaled aerobic estimate when HR was not recorded.
     */
    fun sessionTrimp(
        workout: WorkoutRow,
        restingHr: Int = 60,
        maxHr: Int = 190,
        isFemale: Boolean = false,
    ): Double {
        val durationMin = ((workout.totalSec ?: 0) / 60.0).coerceAtLeast(
            workout.endMs?.let { ((it - workout.startMs) / 60_000.0).coerceAtLeast(0.0) } ?: 0.0,
        )
        if (durationMin <= 0.0) return 0.0
        val hrAvg = workout.hrAvg ?: return durationMin * 1.15
        val span = (maxHr - restingHr).coerceAtLeast(30).toDouble()
        val reserve = ((hrAvg - restingHr) / span).coerceIn(0.05, 1.0)
        val b = if (isFemale) 1.67 else 1.92
        return durationMin * reserve * 0.64 * exp(b * reserve)
    }

    fun computeTrainingLoad(
        workouts: List<WorkoutRow>,
        nowMs: Long = System.currentTimeMillis(),
        restingHr: Int = 60,
        maxHr: Int = 190,
        isFemale: Boolean = false,
    ): TrainingLoadMetrics {
        if (workouts.isEmpty()) {
            return TrainingLoadMetrics(0.0, 0.0, 0.0, 1.0, "Ready")
        }
        val sorted = workouts.sortedByDescending { it.startMs }
        val lastTrimp = sessionTrimp(sorted.first(), restingHr, maxHr, isFemale)
        val cutoff7 = nowMs - 7L * MS_PER_DAY
        val cutoff28 = nowMs - 28L * MS_PER_DAY

        val sum7 = sorted.filter { it.startMs in cutoff7..nowMs }
            .sumOf { sessionTrimp(it, restingHr, maxHr, isFemale) }
        val sum28 = sorted.filter { it.startMs in cutoff28..nowMs }
            .sumOf { sessionTrimp(it, restingHr, maxHr, isFemale) }

        val weeklyAvg28 = sum28 / 4.0
        val ratio = when {
            weeklyAvg28 <= 1.0 -> if (sum7 > 0.0) 1.25 else 1.0
            else -> (sum7 / weeklyAvg28).coerceIn(0.0, 3.0)
        }
        val status = when {
            sum7 <= 1.0 && weeklyAvg28 <= 1.0 -> "No load yet"
            ratio < 0.75 -> "Detraining"
            ratio <= 1.30 -> "Optimal"
            ratio <= 1.55 -> "Building"
            else -> "Overreaching"
        }
        return TrainingLoadMetrics(
            lastSessionTrimp = (lastTrimp * 10.0).roundToInt() / 10.0,
            acuteLoad7d = (sum7 * 10.0).roundToInt() / 10.0,
            chronicLoad28d = (weeklyAvg28 * 10.0).roundToInt() / 10.0,
            acwrRatio = (ratio * 100.0).roundToInt() / 100.0,
            status = status,
        )
    }

    /**
     * Readiness / Recovery score (0..100) derived strictly offline from recent sleep duration,
     * today's resting heart rate vs baseline, and the 7-to-28-day strain ratio.
     */
    fun computeReadiness(
        fusedDays: List<FusedHealthDay>,
        trainingLoad: TrainingLoadMetrics,
        targetSleepMinutes: Int = 450,
    ): ReadinessScore {
        val recentSleep = fusedDays.mapNotNull { it.sleepMinutes }.firstOrNull()
        val sleepScore = when {
            recentSleep == null -> 72
            else -> ((recentSleep.toDouble() / targetSleepMinutes.coerceAtLeast(240)) * 100.0)
                .roundToInt()
                .coerceIn(25, 100)
        }

        val rhrs = fusedDays.mapNotNull { it.restingHr }
        val todayRhr = rhrs.firstOrNull()
        val baselineRhr = if (rhrs.size > 1) rhrs.drop(1).take(14).average() else todayRhr?.toDouble()
        val rhrScore = if (todayRhr != null && baselineRhr != null) {
            val delta = todayRhr - baselineRhr // negative or zero = well recovered
            (88.0 - delta * 4.5).roundToInt().coerceIn(30, 100)
        } else {
            80
        }

        val strainScore = when {
            trainingLoad.acwrRatio <= 1.0 -> 92
            trainingLoad.acwrRatio <= 1.30 -> 82
            trainingLoad.acwrRatio <= 1.55 -> 64
            else -> 42
        }

        val composite = (sleepScore * 0.45 + rhrScore * 0.30 + strainScore * 0.25)
            .roundToInt()
            .coerceIn(0, 100)
        val label = when {
            composite >= 82 -> "Peak"
            composite >= 66 -> "Good"
            composite >= 48 -> "Moderate"
            else -> "Recover"
        }
        val note = when {
            recentSleep != null && recentSleep < 360 -> "Short sleep (${recentSleep / 60}h ${recentSleep % 60}m); favor light recovery."
            trainingLoad.acwrRatio > 1.5 -> "High recent strain vs 4-week baseline; schedule easy aerobic volume."
            composite >= 82 -> "Well recovered — primed for threshold or long aerobic session."
            else -> "Steady baseline — maintain planned training."
        }
        return ReadinessScore(
            score = composite,
            label = label,
            sleepScore = sleepScore,
            restingHrScore = rhrScore,
            strainScore = strainScore,
            note = note,
        )
    }

    /**
     * Local VO2max estimate combining Uth resting/max HR (`15.3 * (HRmax / HRrest)`) with
     * running speed/HR efficiency when qualifying running workouts exist.
     */
    fun estimateVo2Max(
        workouts: List<WorkoutRow>,
        restingHr: Int?,
        maxHr: Int = 190,
    ): Int? {
        val paceCandidates = workouts.filter {
            it.sport in listOf(1, 2, 3, 4) &&
                (it.distance ?: 0.0) >= 2.0 &&
                (it.totalSec ?: 0) >= 600 &&
                (it.hrAvg ?: 0) in 100..maxHr
        }
        if (paceCandidates.isNotEmpty()) {
            val w = paceCandidates.first()
            val distM = (w.distance ?: 0.0) * 1000.0
            val durMin = (w.totalSec ?: 1) / 60.0
            val velocityMPerMin = distM / durMin
            // Daniels/Gilbert oxygen cost at submax velocity scaled by %HRmax reserve
            val vo2AtPace = -4.60 + 0.182258 * velocityMPerMin + 0.000104 * velocityMPerMin * velocityMPerMin
            val rest = (restingHr ?: 60).toDouble()
            val hrRatio = (((w.hrAvg ?: 150) - rest) / (maxHr - rest).coerceAtLeast(30.0)).coerceIn(0.45, 0.98)
            val est = (vo2AtPace / hrRatio).roundToInt()
            if (est in 20..85) return est
        }
        val rhr = restingHr?.takeIf { it in 35..110 } ?: return null
        val uth = (15.3 * (maxHr.toDouble() / rhr.toDouble())).roundToInt()
        return uth.coerceIn(20, 85)
    }

    fun summarizePeriod(
        fusedDays: List<FusedHealthDay>,
        days: Int,
        stepGoal: Int = 8000,
    ): PeriodTotals {
        val slice = fusedDays.take(days.coerceAtLeast(1))
        val sleeps = slice.mapNotNull { it.sleepMinutes }
        val rhrs = slice.mapNotNull { it.restingHr }
        return PeriodTotals(
            days = slice.size,
            steps = slice.sumOf { it.fusedSteps },
            distanceMeters = slice.sumOf { it.distanceMeters },
            activeCalories = slice.sumOf { it.activeCalories },
            workouts = slice.sumOf { it.workoutCount },
            avgSleepMinutes = sleeps.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            avgRestingHr = rhrs.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            goalHitDays = slice.count { it.fusedSteps >= stepGoal },
        )
    }

    fun buildDashboard(
        fusedDays: List<FusedHealthDay>,
        workouts: List<WorkoutRow>,
        latestSamples: List<WorkoutSampleRow> = emptyList(),
        stepGoal: Int = 8000,
        maxHr: Int = 190,
        isFemale: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): FitnessDashboardSummary {
        val resting = fusedDays.mapNotNull { it.restingHr }.firstOrNull() ?: 60
        val load = computeTrainingLoad(workouts, nowMs, resting, maxHr, isFemale)
        val readiness = computeReadiness(fusedDays, load)
        val vo2 = estimateVo2Max(workouts, resting, maxHr)
        val zones = latestSamples.takeIf { s -> s.any { (it.hr ?: 0) > 0 } }?.let { hrZones(it, maxHr) }
        return FitnessDashboardSummary(
            weekly = summarizePeriod(fusedDays, 7, stepGoal),
            monthly = summarizePeriod(fusedDays, 30, stepGoal),
            trainingLoad = load,
            readiness = readiness,
            estimatedVo2Max = vo2,
            latestZoneBreakdown = zones,
        )
    }

    fun paceFormulaCheck(secondsPerKm: Int): Int {
        if (secondsPerKm <= 0) return 0
        val mPerMin = 1000.0 / (secondsPerKm / 60.0)
        return ln(mPerMin.coerceAtLeast(1.0)).roundToInt()
    }
}
