package org.avmedia.gshockGoogleSync.healthconnect

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseLap
import androidx.health.connect.client.records.ExerciseRoute
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Percentage
import androidx.health.connect.client.units.Velocity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.avmedia.gshockGoogleSync.history.DayRow
import org.avmedia.gshockGoogleSync.history.HistoryDb
import org.avmedia.gshockGoogleSync.history.NightRow
import org.avmedia.gshockGoogleSync.history.WorkoutLapRow
import org.avmedia.gshockGoogleSync.history.WorkoutRow
import org.avmedia.gshockGoogleSync.history.WorkoutSampleRow
import timber.log.Timber
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class HealthConnectAvailability {
    AVAILABLE,
    PROVIDER_UPDATE_REQUIRED,
    UNAVAILABLE,
}

data class HealthConnectSnapshot(
    val availability: HealthConnectAvailability,
    val grantedPermissions: Set<String> = emptySet(),
    val requiredPermissions: Set<String> = emptySet(),
    val phoneDays: List<PhoneHealthDay> = emptyList(),
    val phoneWorkouts: List<PhoneWorkoutSummary> = emptyList(),
    val fusedDays: List<FusedHealthDay> = emptyList(),
    val lastSyncedAtMs: Long? = null,
    val statusNote: String = "",
)

/**
 * 100% local on-device bidirectional Android Health Connect bridge.
 * Reads phone & third-party health metrics stored in Health Connect on this device and writes
 * watch / local-tracker workouts, routes, heart rate, steps, calories, SpO2, and sleep back locally.
 * Zero network calls or cloud accounts are used.
 */
object HealthConnectLocalSync {
    val READ_PERMISSIONS: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(OxygenSaturationRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(ElevationGainedRecord::class),
        HealthPermission.getReadPermission(SpeedRecord::class),
    )

    val WRITE_PERMISSIONS: Set<String> = setOf(
        HealthPermission.getWritePermission(StepsRecord::class),
        HealthPermission.getWritePermission(DistanceRecord::class),
        HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getWritePermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getWritePermission(HeartRateRecord::class),
        HealthPermission.getWritePermission(RestingHeartRateRecord::class),
        HealthPermission.getWritePermission(OxygenSaturationRecord::class),
        HealthPermission.getWritePermission(SleepSessionRecord::class),
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(ElevationGainedRecord::class),
        HealthPermission.getWritePermission(SpeedRecord::class),
        HealthPermission.PERMISSION_WRITE_EXERCISE_ROUTE,
    )

    val ALL_PERMISSIONS: Set<String> = READ_PERMISSIONS + WRITE_PERMISSIONS

    fun checkAvailability(context: Context): HealthConnectAvailability =
        when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.PROVIDER_UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }

    suspend fun getGrantedPermissions(context: Context): Set<String> = withContext(Dispatchers.IO) {
        if (checkAvailability(context) != HealthConnectAvailability.AVAILABLE) return@withContext emptySet()
        runCatching {
            HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions()
        }.getOrElse { emptySet() }
    }

    /** Reads up to [lookbackDays] of local Health Connect records and fuses them with local Room [HistoryDb]. */
    suspend fun readAndFuseLocal(
        context: Context,
        lookbackDays: Int = 30,
    ): HealthConnectSnapshot = withContext(Dispatchers.IO) {
        val availability = checkAvailability(context)
        val dao = HistoryDb.get(context).dao()
        val localDays = runCatching { dao.allDays() }.getOrDefault(emptyList())
        val localNights = runCatching { dao.allNights() }.getOrDefault(emptyList())
        val localWorkouts = runCatching { dao.allWorkouts() }.getOrDefault(emptyList())

        if (availability != HealthConnectAvailability.AVAILABLE) {
            return@withContext HealthConnectSnapshot(
                availability = availability,
                requiredPermissions = ALL_PERMISSIONS,
                fusedDays = HealthConnectMapper.fuseTimeline(localDays, localNights, emptyList(), localWorkouts),
                statusNote = if (availability == HealthConnectAvailability.PROVIDER_UPDATE_REQUIRED) {
                    "Health Connect provider needs an update on this phone."
                } else {
                    "Health Connect is unavailable on this device."
                },
            )
        }

        val client = HealthConnectClient.getOrCreate(context)
        val granted = runCatching { client.permissionController.getGrantedPermissions() }.getOrElse { emptySet() }
        val zone = ZoneId.systemDefault()
        val end = Instant.now()
        val start = LocalDate.now(zone).minusDays((lookbackDays - 1).coerceAtLeast(1).toLong())
            .atStartOfDay(zone).toInstant()
        val range = TimeRangeFilter.between(start, end)

        val stepsMap = mutableMapOf<String, Long>()
        val distMap = mutableMapOf<String, Double>()
        val activeKcalMap = mutableMapOf<String, Double>()
        val totalKcalMap = mutableMapOf<String, Double>()
        val hrValuesMap = mutableMapOf<String, MutableList<Int>>()
        val rhrMap = mutableMapOf<String, MutableList<Int>>()
        val spo2Map = mutableMapOf<String, MutableList<Int>>()
        val sleepMinMap = mutableMapOf<String, Int>()
        val elevMap = mutableMapOf<String, Double>()
        val workoutCountMap = mutableMapOf<String, Int>()
        val phoneWorkouts = mutableListOf<PhoneWorkoutSummary>()

        suspend fun <T : Record> safeRead(cls: kotlin.reflect.KClass<T>): List<T> {
            val perm = HealthPermission.getReadPermission(cls)
            if (perm !in granted) return emptyList()
            return runCatching {
                client.readRecords(ReadRecordsRequest(cls, timeRangeFilter = range)).records
            }.onFailure { Timber.w(it, "HC read failed for ${cls.simpleName}") }
                .getOrDefault(emptyList())
        }

        safeRead(StepsRecord::class).forEach { r ->
            val day = r.startTime.atZone(zone).toLocalDate().toString()
            stepsMap[day] = (stepsMap[day] ?: 0L) + r.count
        }
        safeRead(DistanceRecord::class).forEach { r ->
            val day = r.startTime.atZone(zone).toLocalDate().toString()
            distMap[day] = (distMap[day] ?: 0.0) + r.distance.inMeters
        }
        safeRead(ActiveCaloriesBurnedRecord::class).forEach { r ->
            val day = r.startTime.atZone(zone).toLocalDate().toString()
            activeKcalMap[day] = (activeKcalMap[day] ?: 0.0) + r.energy.inKilocalories
        }
        safeRead(TotalCaloriesBurnedRecord::class).forEach { r ->
            val day = r.startTime.atZone(zone).toLocalDate().toString()
            totalKcalMap[day] = (totalKcalMap[day] ?: 0.0) + r.energy.inKilocalories
        }
        safeRead(HeartRateRecord::class).forEach { r ->
            val day = r.startTime.atZone(zone).toLocalDate().toString()
            val list = hrValuesMap.getOrPut(day) { mutableListOf() }
            r.samples.forEach { list += it.beatsPerMinute.toInt() }
        }
        safeRead(RestingHeartRateRecord::class).forEach { r ->
            val day = r.time.atZone(zone).toLocalDate().toString()
            rhrMap.getOrPut(day) { mutableListOf() } += r.beatsPerMinute.toInt()
        }
        safeRead(OxygenSaturationRecord::class).forEach { r ->
            val day = r.time.atZone(zone).toLocalDate().toString()
            spo2Map.getOrPut(day) { mutableListOf() } += r.percentage.value.roundToInt()
        }
        safeRead(SleepSessionRecord::class).forEach { r ->
            val day = r.endTime.atZone(zone).toLocalDate().toString()
            val mins = java.time.Duration.between(r.startTime, r.endTime).toMinutes().toInt().coerceAtLeast(0)
            sleepMinMap[day] = (sleepMinMap[day] ?: 0) + mins
        }
        safeRead(ElevationGainedRecord::class).forEach { r ->
            val day = r.startTime.atZone(zone).toLocalDate().toString()
            elevMap[day] = (elevMap[day] ?: 0.0) + r.elevation.inMeters
        }
        safeRead(ExerciseSessionRecord::class).forEach { r ->
            val day = r.startTime.atZone(zone).toLocalDate().toString()
            workoutCountMap[day] = (workoutCountMap[day] ?: 0) + 1
            phoneWorkouts += PhoneWorkoutSummary(
                id = r.metadata.clientRecordId ?: r.metadata.id,
                title = r.title?.takeIf { it.isNotBlank() } ?: "Exercise (${r.exerciseType})",
                exerciseType = r.exerciseType,
                watchSportCode = HealthConnectMapper.mapExerciseTypeToWatchSport(r.exerciseType),
                startMs = r.startTime.toEpochMilli(),
                endMs = r.endTime.toEpochMilli(),
                distanceMeters = distMap[day],
                kcal = activeKcalMap[day],
                hasRoute = r.exerciseRouteResult is androidx.health.connect.client.records.ExerciseRouteResult.Data,
            )
        }

        val allPhoneDates = (
            stepsMap.keys + distMap.keys + activeKcalMap.keys + totalKcalMap.keys +
                hrValuesMap.keys + rhrMap.keys + spo2Map.keys + sleepMinMap.keys +
                elevMap.keys + workoutCountMap.keys
            ).toSortedSet()

        val phoneDays = allPhoneDates.map { d ->
            val hrs = hrValuesMap[d]
            val rhrs = rhrMap[d]
            val spo2s = spo2Map[d]
            PhoneHealthDay(
                date = d,
                steps = stepsMap[d]?.toInt() ?: 0,
                distanceMeters = distMap[d]?.roundToInt() ?: 0,
                activeCalories = activeKcalMap[d]?.roundToInt() ?: 0,
                totalCalories = totalKcalMap[d]?.roundToInt() ?: 0,
                hrAvg = hrs?.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
                hrMin = hrs?.minOrNull(),
                hrMax = hrs?.maxOrNull(),
                restingHr = rhrs?.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
                spo2Pct = spo2s?.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
                sleepMinutes = sleepMinMap[d],
                elevationGainMeters = elevMap[d]?.roundToInt(),
                workoutCount = workoutCountMap[d] ?: 0,
            )
        }

        val fused = HealthConnectMapper.fuseTimeline(localDays, localNights, phoneDays, localWorkouts)
        HealthConnectSnapshot(
            availability = availability,
            grantedPermissions = granted,
            requiredPermissions = ALL_PERMISSIONS,
            phoneDays = phoneDays,
            phoneWorkouts = phoneWorkouts.sortedByDescending { it.startMs },
            fusedDays = fused,
            lastSyncedAtMs = System.currentTimeMillis(),
            statusNote = if (granted.intersect(READ_PERMISSIONS).isEmpty()) {
                "Grant local Health Connect permissions to read phone sensor & workout data."
            } else {
                "Local on-device sync complete (${phoneDays.size} phone days, ${fused.size} fused days)."
            },
        )
    }

    /**
     * Pushes locally stored watch days, sleep nights, and workouts into Health Connect on this device.
     * Uses deterministic `clientRecordId` values so repeated syncs update cleanly without creating duplicates.
     */
    suspend fun pushLocalHistoryToHealthConnect(
        context: Context,
        watchName: String = org.avmedia.gshockapi.WatchInfo.name,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            if (checkAvailability(context) != HealthConnectAvailability.AVAILABLE) return@runCatching 0
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            val dao = HistoryDb.get(context).dao()
            val zone = ZoneId.systemDefault()
            val device = Device(
                manufacturer = "CASIO",
                model = watchName.ifBlank { "G-SHOCK" },
                type = Device.TYPE_WATCH,
            )
            val records = mutableListOf<Record>()

            // Days go out with the steps the user removed (rides) taken off. A day left with no steps loses its record.
            val fixes = dao.allFixes()
            val days = org.avmedia.gshockGoogleSync.history.StepFixes.applyDays(dao.allDays(), fixes)
            days.forEach { day ->
                addDayRecords(day, zone, device, granted, records)
            }
            val emptied = days.filter { it.steps == 0 && fixes.any { f -> f.date == it.date } }
            if (emptied.isNotEmpty() && HealthPermission.getWritePermission(StepsRecord::class) in granted) {
                runCatching {
                    client.deleteRecords(StepsRecord::class, emptyList(), emptied.map { HealthConnectMapper.dailyStepsClientId(it.date) })
                }.onFailure { Timber.w(it, "Removing emptied step days from Health Connect failed") }
            }
            dao.allNights().forEach { night ->
                addNightRecords(night, zone, device, granted, records)
            }
            dao.allWorkouts().forEach { w ->
                val laps = dao.lapsOf(w.startMs, w.sport)
                val samples = dao.samplesOf(w.startMs, w.sport)
                addWorkoutRecords(w, laps, samples, zone, device, granted, records)
            }

            if (records.isEmpty()) return@runCatching 0
            records.chunked(100).forEach { chunk ->
                client.insertRecords(chunk)
            }
            records.size
        }
    }

    private fun addDayRecords(
        day: DayRow,
        zone: ZoneId,
        device: Device,
        granted: Set<String>,
        out: MutableList<Record>,
    ) {
        val localDate = runCatching { LocalDate.parse(day.date) }.getOrNull() ?: return
        val start = localDate.atStartOfDay(zone).toInstant()
        val now = Instant.now()
        val endRaw = localDate.plusDays(1).atStartOfDay(zone).toInstant().minusSeconds(1)
        val end = if (endRaw.isAfter(now)) now else endRaw
        if (!end.isAfter(start)) return
        val offset = zone.rules.getOffset(start)

        val steps = day.steps ?: 0
        if (steps > 0 && HealthPermission.getWritePermission(StepsRecord::class) in granted) {
            out += StepsRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                count = steps.toLong(),
                metadata = Metadata.unknownRecordingMethod(
                    clientRecordId = HealthConnectMapper.dailyStepsClientId(day.date),
                    // A newer version always replaces the stored one, also when removed steps lower the count.
                    clientRecordVersion = System.currentTimeMillis(),
                    device = device,
                ),
            )
        }
        val distM = day.distanceM ?: 0
        if (distM > 0 && HealthPermission.getWritePermission(DistanceRecord::class) in granted) {
            out += DistanceRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                distance = Length.meters(distM.toDouble()),
                metadata = Metadata.unknownRecordingMethod(
                    clientRecordId = HealthConnectMapper.dailyDistanceClientId(day.date),
                    clientRecordVersion = System.currentTimeMillis(),
                    device = device,
                ),
            )
        }
        val kcal = day.kcal ?: 0
        if (kcal > 0 && HealthPermission.getWritePermission(ActiveCaloriesBurnedRecord::class) in granted) {
            out += ActiveCaloriesBurnedRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                energy = Energy.kilocalories(kcal.toDouble()),
                metadata = Metadata.unknownRecordingMethod(
                    clientRecordId = HealthConnectMapper.dailyCaloriesClientId(day.date),
                    clientRecordVersion = System.currentTimeMillis(),
                    device = device,
                ),
            )
        }
        val rhr = day.hrRest
        if (rhr != null && rhr in 25..160 && HealthPermission.getWritePermission(RestingHeartRateRecord::class) in granted) {
            out += RestingHeartRateRecord(
                time = end,
                zoneOffset = offset,
                beatsPerMinute = rhr.toLong(),
                metadata = Metadata.unknownRecordingMethod(
                    clientRecordId = HealthConnectMapper.dailyRestingHrClientId(day.date),
                    device = device,
                ),
            )
        }
        val spo2 = day.spo2
        if (spo2 != null && spo2 in 50..100 && HealthPermission.getWritePermission(OxygenSaturationRecord::class) in granted) {
            out += OxygenSaturationRecord(
                time = end,
                zoneOffset = offset,
                percentage = Percentage(spo2.toDouble()),
                metadata = Metadata.unknownRecordingMethod(
                    clientRecordId = HealthConnectMapper.dailySpo2ClientId(day.date),
                    device = device,
                ),
            )
        }
    }

    private fun addNightRecords(
        night: NightRow,
        zone: ZoneId,
        device: Device,
        granted: Set<String>,
        out: MutableList<Record>,
    ) {
        val totalMin = night.totalMin ?: return
        if (totalMin <= 0 || HealthPermission.getWritePermission(SleepSessionRecord::class) !in granted) return
        val wakeDate = runCatching { LocalDate.parse(night.date) }.getOrNull() ?: return
        val wakeInstant = wakeDate.atTime(7, 0).atZone(zone).toInstant()
        val sleepStart = wakeInstant.minusSeconds(totalMin * 60L)
        val offset = zone.rules.getOffset(sleepStart)
        out += SleepSessionRecord(
            startTime = sleepStart,
            startZoneOffset = offset,
            endTime = wakeInstant,
            endZoneOffset = offset,
            metadata = Metadata.unknownRecordingMethod(
                clientRecordId = HealthConnectMapper.dailySleepClientId(night.date),
                device = device,
            ),
        )
    }

    private fun addWorkoutRecords(
        w: WorkoutRow,
        laps: List<WorkoutLapRow>,
        samples: List<WorkoutSampleRow>,
        zone: ZoneId,
        device: Device,
        granted: Set<String>,
        out: MutableList<Record>,
    ) {
        val start = Instant.ofEpochMilli(w.startMs)
        val endMs = w.endMs ?: (w.startMs + (w.totalSec?.coerceAtLeast(1)?.toLong() ?: 60L) * 1000L)
        val end = Instant.ofEpochMilli(maxOf(endMs, w.startMs + 1000L))
        val offset: ZoneOffset = zone.rules.getOffset(start)
        val baseId = HealthConnectMapper.workoutClientId(w.startMs, w.sport)

        val routeLocations = if (HealthPermission.PERMISSION_WRITE_EXERCISE_ROUTE in granted) {
            samples.mapNotNull { s ->
                val lat = s.latitude
                val lon = s.longitude
                val sec = s.elapsedSec
                if (lat == null || lon == null || sec == null) null
                else ExerciseRoute.Location(
                    time = start.plusSeconds(sec.toLong()),
                    latitude = lat,
                    longitude = lon,
                    altitude = s.altitude?.let { Length.meters(it.toDouble()) },
                )
            }
        } else {
            emptyList()
        }

        val hcLaps = mutableListOf<ExerciseLap>()
        var cursorSec = 0L
        laps.forEach { lap ->
            val dur = (lap.lapSec ?: 0).coerceAtLeast(1).toLong()
            val lapStart = start.plusSeconds(cursorSec)
            val lapEnd = lapStart.plusSeconds(dur).let { if (it.isAfter(end)) end else it }
            if (lapEnd.isAfter(lapStart)) {
                hcLaps += ExerciseLap(
                    startTime = lapStart,
                    endTime = lapEnd,
                    length = lap.distance?.takeIf { it > 0 }?.let { Length.meters(it * 1000.0) },
                )
            }
            cursorSec += dur
        }

        if (HealthPermission.getWritePermission(ExerciseSessionRecord::class) in granted) {
            out += ExerciseSessionRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                exerciseType = HealthConnectMapper.mapSportToExerciseType(w.sport),
                title = w.sportName,
                laps = hcLaps,
                exerciseRoute = routeLocations.takeIf { it.size >= 2 }?.let { ExerciseRoute(it) },
                metadata = Metadata.unknownRecordingMethod(
                    clientRecordId = baseId,
                    device = device,
                ),
            )
        }

        w.distance?.takeIf { it > 0.0 }?.let { distKm ->
            if (HealthPermission.getWritePermission(DistanceRecord::class) in granted) {
                out += DistanceRecord(
                    startTime = start,
                    startZoneOffset = offset,
                    endTime = end,
                    endZoneOffset = offset,
                    distance = Length.meters(distKm * 1000.0),
                    metadata = Metadata.unknownRecordingMethod(
                        clientRecordId = "$baseId-dist",
                        device = device,
                    ),
                )
            }
        }

        w.kcal?.takeIf { it > 0L }?.let { kcal ->
            if (HealthPermission.getWritePermission(ActiveCaloriesBurnedRecord::class) in granted) {
                out += ActiveCaloriesBurnedRecord(
                    startTime = start,
                    startZoneOffset = offset,
                    endTime = end,
                    endZoneOffset = offset,
                    energy = Energy.kilocalories(kcal.toDouble()),
                    metadata = Metadata.unknownRecordingMethod(
                        clientRecordId = "$baseId-kcal",
                        device = device,
                    ),
                )
            }
        }

        w.ascent?.takeIf { it > 0L }?.let { asc ->
            if (HealthPermission.getWritePermission(ElevationGainedRecord::class) in granted) {
                out += ElevationGainedRecord(
                    startTime = start,
                    startZoneOffset = offset,
                    endTime = end,
                    endZoneOffset = offset,
                    elevation = Length.meters(asc.toDouble()),
                    metadata = Metadata.unknownRecordingMethod(
                        clientRecordId = "$baseId-elev",
                        device = device,
                    ),
                )
            }
        }

        val hrSamples = samples.mapNotNull { s ->
            val hr = s.hr
            val sec = s.elapsedSec
            if (hr == null || sec == null || hr !in 30..240) null
            else HeartRateRecord.Sample(time = start.plusSeconds(sec.toLong()), beatsPerMinute = hr.toLong())
        }
        if (hrSamples.isNotEmpty() && HealthPermission.getWritePermission(HeartRateRecord::class) in granted) {
            out += HeartRateRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                samples = hrSamples,
                metadata = Metadata.unknownRecordingMethod(
                    clientRecordId = "$baseId-hr",
                    device = device,
                ),
            )
        }

        val speedSamples = samples.mapNotNull { s ->
            val spd = s.speed
            val sec = s.elapsedSec
            if (spd == null || sec == null || spd <= 0.0) null
            else SpeedRecord.Sample(time = start.plusSeconds(sec.toLong()), speed = Velocity.kilometersPerHour(spd))
        }
        if (speedSamples.isNotEmpty() && HealthPermission.getWritePermission(SpeedRecord::class) in granted) {
            out += SpeedRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                samples = speedSamples,
                metadata = Metadata.unknownRecordingMethod(
                    clientRecordId = "$baseId-speed",
                    device = device,
                ),
            )
        }
    }
}
