package org.avmedia.gshockGoogleSync.ui.time

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Dehaze
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.vector.ImageVector
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.avmedia.gshockGoogleSync.services.LocationProvider
import org.json.JSONObject

/** Weather where the phone is, from Open-Meteo (no account). Kept for 30 minutes. */
internal object Weather {
    data class Hour(val label: String, val tempC: Int, val code: Int, val isDay: Boolean)

    data class Now(
        val place: String?,
        val tempC: Int,
        val feelsC: Int,
        val code: Int,
        val isDay: Boolean,
        val highC: Int,
        val lowC: Int,
        val rainPct: Int?,
        val next: List<Hour>,
        val atMs: Long,
    )

    enum class Sky { CLEAR, CLOUDS, FOG, RAIN, SNOW, STORM }

    private const val PREFS = "home_weather"
    private const val KEEP_MS = 30 * 60_000L

    fun sky(code: Int): Sky = when (code) {
        0, 1 -> Sky.CLEAR
        2, 3 -> Sky.CLOUDS
        45, 48 -> Sky.FOG
        in 51..67, in 80..82 -> Sky.RAIN
        in 71..77, 85, 86 -> Sky.SNOW
        in 95..99 -> Sky.STORM
        else -> Sky.CLOUDS
    }

    /** WMO weather code in plain words. */
    fun describe(code: Int, isDay: Boolean): String = when (code) {
        0 -> if (isDay) "Sunny" else "Clear"
        1 -> if (isDay) "Mostly sunny" else "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        in 51..57 -> "Drizzle"
        in 61..65, in 80..82 -> "Rain"
        66, 67 -> "Freezing rain"
        in 71..77, 85, 86 -> "Snow"
        in 95..99 -> "Thunderstorm"
        else -> "—"
    }

    fun icon(code: Int, isDay: Boolean): ImageVector = when (sky(code)) {
        Sky.CLEAR -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
        Sky.CLOUDS -> Icons.Rounded.Cloud
        Sky.FOG -> Icons.Rounded.Dehaze
        Sky.RAIN -> Icons.Rounded.Umbrella
        Sky.SNOW -> Icons.Rounded.AcUnit
        Sky.STORM -> Icons.Rounded.Thunderstorm
    }

    private fun parse(text: String, place: String?, atMs: Long): Now? = runCatching {
        val json = JSONObject(text)
        val cur = json.getJSONObject("current")
        val day = json.getJSONObject("daily")
        val hourly = json.getJSONObject("hourly")
        val times = hourly.getJSONArray("time")
        val now = LocalDateTime.parse(cur.getString("time")).withMinute(0)
        val next = (0 until times.length())
            .map { i -> i to LocalDateTime.parse(times.getString(i)) }
            .filter { (_, t) -> t.isAfter(now) }
            .take(12)
            .map { (i, t) ->
                Hour(
                    label = t.hour.let { h -> if (h == 0) "12 AM" else if (h < 12) "$h AM" else if (h == 12) "12 PM" else "${h - 12} PM" },
                    tempC = hourly.getJSONArray("temperature_2m").getDouble(i).roundToInt(),
                    code = hourly.getJSONArray("weather_code").getInt(i),
                    isDay = hourly.getJSONArray("is_day").getInt(i) == 1,
                )
            }
        Now(
            place = place,
            tempC = cur.getDouble("temperature_2m").roundToInt(),
            feelsC = cur.getDouble("apparent_temperature").roundToInt(),
            code = cur.getInt("weather_code"),
            isDay = cur.getInt("is_day") == 1,
            highC = day.getJSONArray("temperature_2m_max").getDouble(0).roundToInt(),
            lowC = day.getJSONArray("temperature_2m_min").getDouble(0).roundToInt(),
            rainPct = day.optJSONArray("precipitation_probability_max")?.takeIf { !it.isNull(0) }?.getInt(0),
            next = next,
            atMs = atMs,
        )
    }.getOrNull()

    fun stored(context: Context): Now? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val text = p.getString("json", null) ?: return null
        return parse(text, p.getString("place", null), p.getLong("at", 0))
    }

    @Suppress("DEPRECATION")
    private fun placeName(context: Context, lat: Double, lon: Double): String? = runCatching {
        val a = Geocoder(context, Locale.getDefault()).getFromLocation(lat, lon, 1)?.firstOrNull()
        a?.subLocality ?: a?.locality ?: a?.subAdminArea
    }.getOrNull()

    /** The stored weather if fresh, else a new read; the old one without a location or a network. Blocking. */
    fun get(context: Context, force: Boolean = false): Now? {
        val old = stored(context)
        if (!force && old != null && System.currentTimeMillis() - old.atMs < KEEP_MS) return old
        val loc = LocationProvider.getLocation(context) ?: return old
        // Two decimals (about 1 km) is plenty for weather and sends no exact position.
        val lat = String.format(Locale.US, "%.2f", loc.latitude)
        val lon = String.format(Locale.US, "%.2f", loc.longitude)
        val url = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,apparent_temperature,weather_code,is_day" +
                "&hourly=temperature_2m,weather_code,is_day" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                "&timezone=auto&forecast_days=2",
        )
        val text = runCatching {
            val c = url.openConnection() as HttpURLConnection
            c.connectTimeout = 8_000
            c.readTimeout = 8_000
            try { c.inputStream.bufferedReader().readText() } finally { c.disconnect() }
        }.getOrNull() ?: return old
        val place = placeName(context, loc.latitude, loc.longitude) ?: old?.place
        val at = System.currentTimeMillis()
        val fresh = parse(text, place, at) ?: return old
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("json", text).putString("place", place).putLong("at", at).apply()
        return fresh
    }
}


@Composable
fun WeatherCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    fun allowed() = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    var hasPermission by remember { mutableStateOf(allowed()) }
    var weather by remember { mutableStateOf(Weather.stored(context)) }
    var tries by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPermission = it }

    LaunchedEffect(hasPermission, tries) {
        if (!hasPermission) return@LaunchedEffect
        loading = true
        weather = withContext(Dispatchers.IO) { Weather.get(context, force = tries > 0) } ?: weather
        loading = false
    }

    val c = MaterialTheme.colorScheme
    val w = weather
    // Same card as the watch card above: shape, colour, pink accents.
    AppCard(
        modifier = modifier.clickable {
            if (!hasPermission) ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION) else if (!loading) tries++
        },
        shape = HomeCardShape(),
        containerColor = c.surfaceContainerHigh,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Weather", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(
                    when {
                        loading -> "Updating..."
                        w != null -> updatedAgo(w.atMs)
                        else -> ""
                    },
                    style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant,
                )
            }
            when {
                !hasPermission -> Text(
                    "Tap to allow location and see the weather where you are.",
                    style = MaterialTheme.typography.bodyLarge, color = c.onSurface, modifier = Modifier.padding(top = 8.dp),
                )
                w == null -> Text(
                    if (loading) "Getting the weather..." else "No weather yet. Tap to try again.",
                    style = MaterialTheme.typography.bodyLarge, color = c.onSurface, modifier = Modifier.padding(top = 8.dp),
                )
                else -> {
                    w.place?.let { place ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                            Icon(Icons.Rounded.LocationOn, null, tint = c.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(place, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = c.onSurface)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        SkyIcon(Weather.sky(w.code), w.isDay, c.primary, Modifier.size(76.dp))
                        Spacer(Modifier.width(14.dp))
                        Text("${w.tempC}°", fontSize = 60.sp, lineHeight = 64.sp, fontWeight = FontWeight.Bold, color = c.onSurface)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(Weather.describe(w.code, w.isDay), style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                            Text("Feels like ${w.feelsC}°", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                        Stat(Icons.Rounded.ArrowUpward, "${w.highC}°")
                        Stat(Icons.Rounded.ArrowDownward, "${w.lowC}°")
                        w.rainPct?.let { Stat(Icons.Rounded.WaterDrop, "$it%") }
                    }
                    if (w.next.isNotEmpty()) {
                        Row(
                            Modifier
                                .padding(top = 16.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(c.surfaceContainerHighest)
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 12.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            w.next.forEach { h ->
                                Column(Modifier.width(56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(h.label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                                    Icon(Weather.icon(h.code, h.isDay), null, tint = c.primary, modifier = Modifier.padding(vertical = 6.dp).size(22.dp))
                                    Text("${h.tempC}°", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A small pill with an icon and a value, like the "Connected" pill on the watch card. */
@Composable
private fun Stat(icon: ImageVector, text: String) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(c.surfaceContainerHighest).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.primary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = c.onSurface)
    }
}

private fun updatedAgo(atMs: Long): String {
    val min = ((System.currentTimeMillis() - atMs) / 60_000).toInt()
    return when {
        min < 1 -> "Just now"
        min < 60 -> "$min min ago"
        else -> "${min / 60} h ago"
    }
}

/** The weather drawn and moving in the app's accent colour: turning sun, moon and stars, drifting cloud, rain, snow, fog, lightning. */
@Composable
private fun SkyIcon(sky: Weather.Sky, isDay: Boolean, tint: Color, modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "sky")
    val spin by t.animateFloat(0f, 1f, infiniteRepeatable(tween(14_000, easing = LinearEasing)), label = "spin")
    val fall by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1_000, easing = LinearEasing)), label = "fall")
    val bob by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2_400), RepeatMode.Reverse), label = "bob")
    Canvas(modifier) {
        val u = size.minDimension
        when (sky) {
            Weather.Sky.CLEAR -> if (isDay) sun(Offset(u * 0.5f, u * 0.5f), u * 0.2f, spin, bob, tint) else moon(u, bob, tint)
            Weather.Sky.CLOUDS -> {
                if (isDay) sun(Offset(u * 0.66f, u * 0.32f), u * 0.14f, spin, bob, tint.copy(alpha = 0.7f)) else moon(u, bob, tint.copy(alpha = 0.6f))
                cloud(u, (bob - 0.5f) * u * 0.06f, tint)
            }
            Weather.Sky.FOG -> for (i in 0 until 4) {
                val x = sin((spin * 4f + i * 0.5f) * PI.toFloat()) * u * 0.06f
                val y = u * (0.3f + i * 0.14f)
                drawLine(tint.copy(alpha = 0.5f + 0.15f * i), Offset(u * 0.18f + x, y), Offset(u * 0.82f + x, y), strokeWidth = u * 0.06f, cap = StrokeCap.Round)
            }
            Weather.Sky.RAIN, Weather.Sky.STORM -> {
                cloud(u, -u * 0.1f, tint)
                for (i in 0 until 4) {
                    val p = (fall + i * 0.25f) % 1f
                    val x = u * (0.3f + i * 0.13f)
                    val y = u * (0.62f + p * 0.3f)
                    drawLine(tint.copy(alpha = 1f - p), Offset(x, y), Offset(x - u * 0.03f, y + u * 0.08f), strokeWidth = u * 0.035f, cap = StrokeCap.Round)
                }
                if (sky == Weather.Sky.STORM && (spin * 4f) % 1f in 0.5f..0.62f) {
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(u * 0.55f, u * 0.5f); lineTo(u * 0.44f, u * 0.72f); lineTo(u * 0.53f, u * 0.72f); lineTo(u * 0.46f, u * 0.92f)
                    }
                    drawPath(path, Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(width = u * 0.04f, cap = StrokeCap.Round))
                }
            }
            Weather.Sky.SNOW -> {
                cloud(u, -u * 0.1f, tint)
                for (i in 0 until 4) {
                    val p = (spin * 3f + i * 0.25f) % 1f
                    val x = u * (0.3f + i * 0.13f) + sin((p * 2f + i) * PI.toFloat()) * u * 0.03f
                    drawCircle(tint.copy(alpha = 1f - p), u * 0.03f, Offset(x, u * (0.62f + p * 0.3f)))
                }
            }
        }
    }
}

private fun DrawScope.sun(c: Offset, r: Float, spin: Float, bob: Float, tint: Color) {
    drawCircle(tint.copy(alpha = 0.18f), r * (1.9f + 0.2f * bob), c)
    for (i in 0 until 8) {
        val a = (i / 8f + spin) * 2f * PI.toFloat()
        drawLine(
            tint, Offset(c.x + cos(a) * r * 1.4f, c.y + sin(a) * r * 1.4f), Offset(c.x + cos(a) * r * (1.9f + 0.15f * bob), c.y + sin(a) * r * (1.9f + 0.15f * bob)),
            strokeWidth = r * 0.28f, cap = StrokeCap.Round,
        )
    }
    drawCircle(tint, r, c)
}

private fun DrawScope.moon(u: Float, bob: Float, tint: Color) {
    val c = Offset(u * 0.5f, u * 0.45f)
    drawCircle(tint.copy(alpha = 0.15f + 0.1f * bob), u * 0.36f, c)
    drawCircle(tint, u * 0.24f, c)
    drawCircle(Color.Black.copy(alpha = 0.55f), u * 0.2f, Offset(c.x + u * 0.11f, c.y - u * 0.08f))
    listOf(Offset(0.15f, 0.2f), Offset(0.85f, 0.75f), Offset(0.2f, 0.8f)).forEachIndexed { i, o ->
        drawCircle(tint, u * 0.022f, Offset(o.x * u, o.y * u), alpha = if (i % 2 == 0) bob else 1f - bob)
    }
}

private fun DrawScope.cloud(u: Float, dy: Float, tint: Color) {
    val y = u * 0.58f + dy
    drawCircle(tint, u * 0.15f, Offset(u * 0.32f, y))
    drawCircle(tint, u * 0.2f, Offset(u * 0.5f, y - u * 0.08f))
    drawCircle(tint, u * 0.14f, Offset(u * 0.68f, y))
    drawRoundRect(
        tint, Offset(u * 0.2f, y - u * 0.02f), androidx.compose.ui.geometry.Size(u * 0.6f, u * 0.16f),
        androidx.compose.ui.geometry.CornerRadius(u * 0.08f),
    )
}
