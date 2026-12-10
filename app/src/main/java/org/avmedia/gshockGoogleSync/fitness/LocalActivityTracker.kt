package org.avmedia.gshockGoogleSync.fitness

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.avmedia.gshockapi.WatchInfo
import org.avmedia.gshockapi.io.MoveSettingCodecs
import org.avmedia.gshockapi.model.WorkoutLap
import org.avmedia.gshockapi.model.WorkoutSample
import org.avmedia.gshockapi.model.WorkoutSession
import org.avmedia.gshockapi.model.WorkoutSports
import org.avmedia.gshockapi.model.WorkoutSummary
import org.avmedia.gshockGoogleSync.history.WorkoutStore
import timber.log.Timber
import java.util.TimeZone
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

enum class TrackerRunState {
    IDLE,
    RUNNING,
    PAUSED,
}

data class ActiveWorkoutSnapshot(
    val runState: TrackerRunState = TrackerRunState.IDLE,
    val sportCode: Int = 1,
    val startUtcMs: Long = 0L,
    val elapsedSeconds: Int = 0,
    val distanceMeters: Double = 0.0,
    val currentSpeedKmh: Double = 0.0,
    val avgPaceSecPerKm: Int? = null,
    val currentHr: Int? = null,
    val steps: Int = 0,
    val cadenceSpm: Int? = null,
    val elevationGainMeters: Double = 0.0,
    val elevationLossMeters: Double = 0.0,
    val caloriesKcal: Int = 0,
    val hasGpsFix: Boolean = false,
    val gpsPointsCount: Int = 0,
    val laps: List<WorkoutLap> = emptyList(),
    val lastSavedStartMs: Long? = null,
    val watchAssistedGpsPushed: Boolean = false,
)

/** Pure math helpers for GPS distance, elevation smoothing, calories, and session conversion. */
object LocalTrackMath {
    private const val EARTH_RADIUS_M = 6_371_000.0

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_M * c
    }

    fun paceSecPerKm(distanceMeters: Double, elapsedSeconds: Int): Int? {
        if (distanceMeters < 20.0 || elapsedSeconds <= 0) return null
        return ((elapsedSeconds.toDouble() / distanceMeters) * 1000.0).roundToInt()
    }

    fun speedKmh(distanceMeters: Double, elapsedSeconds: Int): Double {
        if (elapsedSeconds <= 0 || distanceMeters <= 0.0) return 0.0
        return (distanceMeters / 1000.0) / (elapsedSeconds / 3600.0)
    }

    fun estimateCalories(
        sportCode: Int,
        durationSeconds: Int,
        distanceMeters: Double,
        weightKg: Int = 70,
    ): Int {
        if (durationSeconds <= 0) return 0
        val met = when (sportCode) {
            1, 3, 4 -> 9.2 // running
            2 -> 8.5 // treadmill
            5, 6, 7 -> 3.8 // walking
            8 -> 7.5 // biking
            12 -> 6.0 // trekking
            14 -> 10.0 // HIIT
            else -> 5.0
        }
        val metKcal = (met * 3.5 * weightKg / 200.0) * (durationSeconds / 60.0)
        val distKcal = if (distanceMeters > 50 && sportCode in listOf(1, 2, 3, 4, 5, 6, 7, 12)) {
            (distanceMeters / 1000.0) * weightKg * (if (sportCode in 5..7) 0.72 else 1.036)
        } else {
            0.0
        }
        return maxOf(metKcal, distKcal).roundToInt().coerceAtLeast(0)
    }

    fun buildSession(
        sportCode: Int,
        startUtcMillis: Long,
        endUtcMillis: Long,
        elapsedSeconds: Int,
        distanceMeters: Double,
        ascentMeters: Double,
        descentMeters: Double,
        kcal: Int,
        laps: List<WorkoutLap>,
        samples: List<WorkoutSample>,
        weightKg: Int = 70,
    ): WorkoutSession {
        val distKm = (distanceMeters / 1000.0).takeIf { it > 0.0 }
        val avgPace = paceSecPerKm(distanceMeters, elapsedSeconds)
        val avgSpeed = speedKmh(distanceMeters, elapsedSeconds).takeIf { it > 0.0 }
        val hrs = samples.mapNotNull { it.heartRate }
        val cads = samples.mapNotNull { it.cadence }
        val alts = samples.mapNotNull { it.altitude }
        val hasGps = samples.any { it.latitude != null && it.longitude != null }
        val offsetQuarters = TimeZone.getDefault().getOffset(startUtcMillis) / (15 * 60 * 1000)

        return WorkoutSession(
            slot = 0,
            sport = sportCode,
            sportName = WorkoutSports.name(sportCode),
            startUtcMillis = startUtcMillis,
            endUtcMillis = endUtcMillis,
            utcOffsetRaw = offsetQuarters,
            hasGps = hasGps,
            formatVersion = 1,
            summary = WorkoutSummary(
                totalSeconds = elapsedSeconds,
                distance = distKm,
                avgPace = avgPace,
                fastestPace = samples.mapNotNull { it.pace }.filter { it > 0 }.minOrNull(),
                slowestPace = samples.mapNotNull { it.pace }.filter { it > 0 }.maxOrNull(),
                avgSpeed = avgSpeed,
                maxSpeed = samples.mapNotNull { it.speed }.maxOrNull(),
                kcal = kcal.toLong(),
                hrAvg = hrs.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
                hrMax = hrs.maxOrNull(),
                hrMin = hrs.minOrNull(),
                altHigh = alts.maxOrNull(),
                altLow = alts.minOrNull(),
                ascent = ascentMeters.roundToLong().takeIf { it > 0 },
                descent = descentMeters.roundToLong().takeIf { it > 0 },
                cadenceAvg = cads.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
                cadenceMax = cads.maxOrNull(),
                lapCount = laps.size.takeIf { it > 0 },
                profile = mapOf("weight" to weightKg * 10),
            ),
            laps = laps,
            samples = samples,
        )
    }
}

/**
 * 100% offline phone GPS + step sensor + watch telemetry workout tracker.
 * Saves sessions locally into Room (`WorkoutStore`) and optionally pushes assisted GPS distance
 * frames (`0x48`) to Move-family G-SHOCK watches over BLE.
 */
class LocalActivityTracker(
    private val context: Context,
    private val scope: CoroutineScope,
    private val sendRawCommand: ((ByteArray) -> Unit)? = null,
) {
    private val _state = MutableStateFlow(ActiveWorkoutSnapshot())
    val state: StateFlow<ActiveWorkoutSnapshot> = _state.asStateFlow()

    private var timerJob: Job? = null
    private var locationListener: LocationListener? = null
    private var stepListener: SensorEventListener? = null
    private var baselineSteps: Float? = null
    private var lastLat: Double? = null
    private var lastLon: Double? = null
    private var lastAlt: Double? = null
    private var lastLapSec = 0
    private var lastLapDistM = 0.0
    private var lastPushedTenthsKm = -1
    private var weightKg = 70

    private val recordedLaps = mutableListOf<WorkoutLap>()
    private val recordedSamples = mutableListOf<WorkoutSample>()

    fun setUserWeightKg(kg: Int) {
        if (kg in 25..250) weightKg = kg
    }

    fun updateLiveWatchHeartRate(bpm: Int?) {
        if (_state.value.runState != TrackerRunState.RUNNING) return
        if (bpm == null || bpm !in 35..240) return
        _state.update { it.copy(currentHr = bpm) }
    }

    @SuppressLint("MissingPermission")
    fun start(sportCode: Int) {
        if (_state.value.runState != TrackerRunState.IDLE) return
        val now = System.currentTimeMillis()
        recordedLaps.clear()
        recordedSamples.clear()
        baselineSteps = null
        lastLat = null
        lastLon = null
        lastAlt = null
        lastLapSec = 0
        lastLapDistM = 0.0
        lastPushedTenthsKm = -1

        _state.value = ActiveWorkoutSnapshot(
            runState = TrackerRunState.RUNNING,
            sportCode = sportCode,
            startUtcMs = now,
        )
        registerSensors()
        startTicker()
    }

    fun pause() {
        if (_state.value.runState != TrackerRunState.RUNNING) return
        _state.update { it.copy(runState = TrackerRunState.PAUSED) }
    }

    fun resume() {
        if (_state.value.runState != TrackerRunState.PAUSED) return
        _state.update { it.copy(runState = TrackerRunState.RUNNING) }
    }

    fun markLap() {
        val snap = _state.value
        if (snap.runState == TrackerRunState.IDLE) return
        val lapDur = (snap.elapsedSeconds - lastLapSec).coerceAtLeast(1)
        val lapDistKm = ((snap.distanceMeters - lastLapDistM).coerceAtLeast(0.0)) / 1000.0
        val lapSamples = recordedSamples.filter { (it.elapsedSeconds ?: 0) >= lastLapSec }
        val hrs = lapSamples.mapNotNull { it.heartRate }
        recordedLaps += WorkoutLap(
            index = recordedLaps.size,
            atSeconds = snap.elapsedSeconds,
            lapSeconds = lapDur,
            manual = true,
            distance = lapDistKm.takeIf { it > 0.0 },
            pace = LocalTrackMath.paceSecPerKm(lapDistKm * 1000.0, lapDur),
            speed = LocalTrackMath.speedKmh(lapDistKm * 1000.0, lapDur).takeIf { it > 0.0 },
            hrAvg = hrs.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            hrMax = hrs.maxOrNull(),
            hrMin = hrs.minOrNull(),
            totalDistance = snap.distanceMeters / 1000.0,
        )
        lastLapSec = snap.elapsedSeconds
        lastLapDistM = snap.distanceMeters
        _state.update { it.copy(laps = recordedLaps.toList()) }
    }

    /** Stops the active session, writes it to Room (`WorkoutStore`), and resets state to `IDLE`. */
    fun stopAndSave(): WorkoutSession? {
        val snap = _state.value
        if (snap.runState == TrackerRunState.IDLE) return null
        unregisterSensors()
        timerJob?.cancel()
        timerJob = null

        val endNow = System.currentTimeMillis()
        if (snap.elapsedSeconds < 3 && snap.distanceMeters < 5.0) {
            _state.value = ActiveWorkoutSnapshot()
            return null
        }

        val session = LocalTrackMath.buildSession(
            sportCode = snap.sportCode,
            startUtcMillis = snap.startUtcMs,
            endUtcMillis = endNow,
            elapsedSeconds = snap.elapsedSeconds.coerceAtLeast(1),
            distanceMeters = snap.distanceMeters,
            ascentMeters = snap.elevationGainMeters,
            descentMeters = snap.elevationLossMeters,
            kcal = snap.caloriesKcal,
            laps = recordedLaps.toList(),
            samples = recordedSamples.toList(),
            weightKg = weightKg,
        )

        scope.launch(Dispatchers.IO) {
            runCatching { WorkoutStore.save(context, session) }
                .onFailure { Timber.w(it, "Local workout store failed") }
        }
        _state.value = ActiveWorkoutSnapshot(lastSavedStartMs = snap.startUtcMs)
        return session
    }

    fun discard() {
        unregisterSensors()
        timerJob?.cancel()
        timerJob = null
        _state.value = ActiveWorkoutSnapshot()
    }

    private fun startTicker() {
        timerJob?.cancel()
        timerJob = scope.launch(Dispatchers.Default) {
            while (isActive) {
                delay(1000L)
                val cur = _state.value
                if (cur.runState != TrackerRunState.RUNNING) continue
                val nextSec = cur.elapsedSeconds + 1
                val cadence = if (nextSec >= 5 && cur.steps > 0) ((cur.steps * 60.0) / nextSec).roundToInt() else null
                val pace = LocalTrackMath.paceSecPerKm(cur.distanceMeters, nextSec)
                val kcal = LocalTrackMath.estimateCalories(cur.sportCode, nextSec, cur.distanceMeters, weightKg)
                _state.update {
                    it.copy(
                        elapsedSeconds = nextSec,
                        avgPaceSecPerKm = pace,
                        cadenceSpm = cadence,
                        caloriesKcal = kcal,
                    )
                }
                if (nextSec % 5 == 0) {
                    val s = _state.value
                    recordedSamples += WorkoutSample(
                        elapsedSeconds = nextSec,
                        paused = false,
                        pace = s.avgPaceSecPerKm,
                        heartRate = s.currentHr,
                        altitude = lastAlt?.roundToInt(),
                        cadence = s.cadenceSpm,
                        latitude = lastLat,
                        longitude = lastLon,
                        speed = s.currentSpeedKmh.takeIf { it > 0.0 },
                        totalDistance = (s.distanceMeters / 1000.0).takeIf { it > 0.0 },
                    )
                }
                maybePushMoveAssistedGpsDistance(cur.distanceMeters)
            }
        }
    }

    private fun maybePushMoveAssistedGpsDistance(distanceMeters: Double) {
        val push = sendRawCommand ?: return
        if (!WatchInfo.isMoveFamily(WatchInfo.name)) return
        val tenthsKm = (distanceMeters / 100.0).toInt().coerceIn(0, 65000)
        if (tenthsKm > 0 && tenthsKm != lastPushedTenthsKm && tenthsKm % 2 == 0) {
            lastPushedTenthsKm = tenthsKm
            runCatching {
                push(MoveSettingCodecs.encodeRunModeLocation(command = 1, value = tenthsKm))
            }
            _state.update { it.copy(watchAssistedGpsPushed = true) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerSensors() {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val provider = when {
                hasFine && lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true -> LocationManager.GPS_PROVIDER
                lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true -> LocationManager.NETWORK_PROVIDER
                else -> null
            }
            if (lm != null && provider != null) {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        handleLocation(location)
                    }

                    @Deprecated("Deprecated in Android API")
                    override fun onStatusChanged(p: String?, status: Int, extras: Bundle?) {}
                }
                locationListener = listener
                runCatching {
                    lm.requestLocationUpdates(provider, 2000L, 2f, listener, Looper.getMainLooper())
                }.onFailure { Timber.w(it, "GPS listener failed") }
            }
        }

        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val stepSensor = sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (sm != null && stepSensor != null) {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val value = event.values.firstOrNull() ?: return
                    if (_state.value.runState != TrackerRunState.RUNNING) return
                    val base = baselineSteps ?: value.also { baselineSteps = it }
                    val delta = (value - base).toInt().coerceAtLeast(0)
                    _state.update { it.copy(steps = delta) }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            stepListener = listener
            runCatching { sm.registerListener(listener, stepSensor, SensorManager.SENSOR_DELAY_NORMAL) }
        }
    }

    private fun handleLocation(loc: Location) {
        if (_state.value.runState != TrackerRunState.RUNNING) return
        if (loc.hasAccuracy() && loc.accuracy > 55f) return

        val prevLat = lastLat
        val prevLon = lastLon
        var addedM = 0.0
        if (prevLat != null && prevLon != null) {
            val d = LocalTrackMath.haversineMeters(prevLat, prevLon, loc.latitude, loc.longitude)
            if (d in 1.0..150.0) addedM = d
        }
        var gain = 0.0
        var loss = 0.0
        if (loc.hasAltitude()) {
            val prevA = lastAlt
            if (prevA != null) {
                val diff = loc.altitude - prevA
                if (diff in 1.5..40.0) gain = diff
                else if (diff in -40.0..-1.5) loss = -diff
            }
            lastAlt = loc.altitude
        }
        lastLat = loc.latitude
        lastLon = loc.longitude

        _state.update { s ->
            val newDist = s.distanceMeters + addedM
            val speedKmh = if (loc.hasSpeed()) (loc.speed * 3.6) else LocalTrackMath.speedKmh(newDist, s.elapsedSeconds)
            s.copy(
                distanceMeters = newDist,
                currentSpeedKmh = speedKmh,
                elevationGainMeters = s.elevationGainMeters + gain,
                elevationLossMeters = s.elevationLossMeters + loss,
                hasGpsFix = true,
                gpsPointsCount = s.gpsPointsCount + 1,
            )
        }
    }

    private fun unregisterSensors() {
        locationListener?.let { listener ->
            runCatching {
                (context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager)?.removeUpdates(listener)
            }
        }
        locationListener = null
        stepListener?.let { listener ->
            runCatching {
                (context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)?.unregisterListener(listener)
            }
        }
        stepListener = null
    }
}
