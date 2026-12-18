package org.avmedia.gshockGoogleSync.ui.time

import android.text.format.DateFormat
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.avmedia.gshockGoogleSync.theme.card
import org.avmedia.gshockGoogleSync.ui.common.AnimatedNumber
import org.avmedia.gshockGoogleSync.ui.common.SingleChoice
import org.avmedia.gshockGoogleSync.ui.common.Sym
import org.avmedia.gshockGoogleSync.ui.common.animatedColor
import org.avmedia.gshockGoogleSync.ui.common.pressClickable
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class City(val name: String, val zone: String)

private val MORE_CITIES = listOf(
    City("London", "Europe/London"),
    City("Paris", "Europe/Paris"),
    City("New York", "America/New_York"),
    City("Los Angeles", "America/Los_Angeles"),
    City("Tokyo", "Asia/Tokyo"),
)

private const val CITIES_KEY = "WorldClocks"

/** The saved extra cities; the five defaults until the person first changes the list. */
private fun loadCities(context: android.content.Context): List<City> {
    val raw = org.avmedia.gshockGoogleSync.utils.LocalDataStorage.get(context, CITIES_KEY, null) ?: return MORE_CITIES
    return raw.lines().mapNotNull { line ->
        val parts = line.split('|')
        if (parts.size == 2 && runCatching { ZoneId.of(parts[1]) }.isSuccess) City(parts[0], parts[1]) else null
    }
}

private fun saveCities(context: android.content.Context, cities: List<City>) =
    org.avmedia.gshockGoogleSync.utils.LocalDataStorage.put(context, CITIES_KEY, cities.joinToString("\n") { "${it.name.replace('|', ' ')}|${it.zone}" })

private fun zoneName(zone: String) = zone.substringAfterLast('/').replace('_', ' ')

private val DIGIT_ROW = 104.dp

private val BIG = TextStyle(
    lineHeight = 100.sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
)

/** UTC offset as the design writes it: "UTC 0", "UTC +1", "UTC -8", "UTC +5:30". */
private fun utcLabel(totalSeconds: Int): String {
    if (totalSeconds == 0) return "UTC 0"
    val sign = if (totalSeconds > 0) "+" else "-"
    val abs = kotlin.math.abs(totalSeconds)
    val h = abs / 3600
    val m = abs % 3600 / 60
    return "UTC $sign$h" + if (m != 0) ":%02d".format(m) else ""
}

/**
 * A big world clock: the hour and minute stacked huge, the date and a rolling seconds reel beside them, the city
 * below, a grid of other cities (tap one to show it big), and a UTC ruler with a marker that slides to the city.
 */
@Composable
fun WorldClockView(
    modifier: Modifier = Modifier,
    is24: Boolean = DateFormat.is24HourFormat(LocalContext.current),
    onIs24: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val local = remember { ZoneId.systemDefault() }
    // The local city is always first and stays; the rest are the person's own list (add and remove).
    val extra = remember { androidx.compose.runtime.mutableStateListOf<City>().also { it.addAll(loadCities(context).filter { c -> c.zone != local.id }) } }
    val cities = listOf(City(zoneName(local.id), local.id)) + extra
    var editing by rememberSaveable { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var selected by rememberSaveable { mutableIntStateOf(0) }

    androidx.activity.compose.BackHandler(enabled = editing || adding) {
        if (adding) adding = false else editing = false
    }
    val now by produceState(Instant.now()) {
        while (true) {
            value = Instant.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }

    val city = cities[selected.coerceIn(0, cities.lastIndex)]
    val zdt = now.atZone(ZoneId.of(city.zone))
    val ink = MaterialTheme.colorScheme.onBackground
    val faint = ink.copy(alpha = 0.3f)

    Column(modifier.padding(horizontal = 6.dp)) {
        HomeSectionTitle("World clock", inset = 6.dp) {
            // The pencil turns editing on (Add city and remove show); the tick turns it off.
            androidx.compose.material3.IconButton(onClick = { editing = !editing }) {
                Icon(if (editing) Sym.Check else Sym.Edit, if (editing) "Done" else "Edit cities", tint = MaterialTheme.colorScheme.primary)
            }
            SingleChoice(listOf("12h", "24h"), if (is24) 1 else 0) { onIs24(it == 1) }
        }

        // Two rows of digits, each exactly DIGIT_ROW tall, so they sit tight like the design instead of one font line apart.
        Row(Modifier.fillMaxWidth().padding(top = 4.dp).height(DIGIT_ROW * 2), verticalAlignment = Alignment.Top) {
            Column {
                val tight = Modifier.height(DIGIT_ROW).wrapContentHeight(Alignment.CenterVertically, unbounded = true)
                // Thick big digits, the hour bright and the minutes in the accent.
                AnimatedNumber(zdt.format(DateTimeFormatter.ofPattern(if (is24) "HH" else "hh")), tight, style = BIG, fontSize = 128.sp, fontWeight = FontWeight.Black, color = ink)
                AnimatedNumber(zdt.format(DateTimeFormatter.ofPattern("mm")), tight, style = BIG, fontSize = 128.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.padding(start = 14.dp).fillMaxHeight()) {
                // Date level with the hour.
                Column(Modifier.height(DIGIT_ROW).padding(top = 14.dp)) {
                    Text(zdt.format(DateTimeFormatter.ofPattern("EEE,")), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = ink, lineHeight = 28.sp)
                    Text(zdt.format(DateTimeFormatter.ofPattern("d MMM")), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = ink, lineHeight = 28.sp)
                    if (!is24) Text(zdt.format(DateTimeFormatter.ofPattern("a")), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = ink.copy(alpha = 0.5f))
                }
                // Seconds reel level with the minutes: the one that just passed and the next fade, the current is bold.
                Box(Modifier.height(DIGIT_ROW), contentAlignment = Alignment.CenterStart) {
                    Column {
                        val sec = zdt.second
                        AnimatedNumber("%02d".format((sec + 59) % 60), fontSize = 20.sp, fontWeight = FontWeight.Medium, color = faint)
                        AnimatedNumber("%02d".format(sec), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ink)
                        AnimatedNumber("%02d".format((sec + 1) % 60), fontSize = 20.sp, fontWeight = FontWeight.Medium, color = faint)
                    }
                }
            }
        }

        Text(city.name, fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = ink, lineHeight = 42.sp, letterSpacing = (-1).sp, modifier = Modifier.padding(top = 14.dp))
        Text(
            city.zone.substringBefore('/', "") + (if ('/' in city.zone) " · " else "") + utcLabel(zdt.offset.totalSeconds),
            fontSize = 14.sp, color = ink.copy(alpha = 0.55f),
        )

        Spacer(Modifier.height(16.dp))
        // The cities, then (only while editing) an "Add city" tile (null) at the end.
        (if (editing) cities + null else cities).chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { col, c ->
                    val index = row * 2 + col
                    if (c == null) {
                        AddCityCard(Modifier.weight(1f)) { adding = true }
                    } else {
                        val removing = editing && index > 0
                        CityCard(c, now, is24, selected = index == selected && !removing, removing = removing, modifier = Modifier.weight(1f)) {
                            if (removing) {
                                extra.removeAt(index - 1)
                                saveCities(context, extra)
                                selected = selected.coerceAtMost(extra.size)
                            } else selected = index
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        UtcRuler(offsetHours = zdt.offset.totalSeconds / 3600f)
    }

    if (adding) {
        CityPicker(
            taken = cities.map { it.zone }.toSet(),
            onPick = { zone ->
                extra.add(City(zoneName(zone), zone))
                saveCities(context, extra)
                adding = false
            },
            onDismiss = { adding = false },
        )
    }
}

@Composable
private fun AddCityCard(modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(28.dp.card()))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .pressClickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = "Add city"
            }
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("+", fontSize = 30.sp, color = MaterialTheme.colorScheme.primary)
        Text("Add city", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Search the time zones and pick one; zones already shown are left out. */
@Composable
private fun CityPicker(taken: Set<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val zones = remember {
        ZoneId.getAvailableZoneIds()
            .filter { '/' in it && !it.startsWith("Etc/") && !it.startsWith("SystemV/") }
            .sorted()
    }
    val shown = remember(query, taken) {
        val q = query.trim().replace(' ', '_')
        zones.filter { it !in taken && (q.isEmpty() || it.contains(q, ignoreCase = true)) }.take(80)
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a city") },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    label = { Text("Search, e.g. Dubai or Sydney") }, modifier = Modifier.fillMaxWidth(),
                )
                androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth().height(280.dp).padding(top = 8.dp)) {
                    items(shown.size) { i ->
                        val zone = shown[i]
                        Column(Modifier.fillMaxWidth().pressClickable(onClick = { onPick(zone) }).padding(vertical = 10.dp)) {
                            Text(zoneName(zone), fontSize = 16.sp)
                            Text(zone.substringBefore('/') + " · " + utcLabel(java.time.ZonedDateTime.now(ZoneId.of(zone)).offset.totalSeconds), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CityCard(city: City, now: Instant, is24: Boolean, selected: Boolean, modifier: Modifier, removing: Boolean = false, onClick: () -> Unit) {
    val z = now.atZone(ZoneId.of(city.zone))
    val bg = animatedColor(if (selected) MaterialTheme.colorScheme.inverseSurface else MaterialTheme.colorScheme.surfaceContainerHigh)
    val fg = animatedColor(if (selected) MaterialTheme.colorScheme.inverseOnSurface else MaterialTheme.colorScheme.onSurface)
    val day = z.hour in 6..17
    Column(
        modifier
            .clip(RoundedCornerShape(28.dp.card()))
            .background(bg)
            .pressClickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = if (removing) "Remove ${city.name}" else "Select ${city.name}"
            }
            .padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(city.name, fontSize = 15.sp, color = fg, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
            if (removing) Text("✕ Remove", fontSize = 11.sp, color = MaterialTheme.colorScheme.error, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
            else Text(utcLabel(z.offset.totalSeconds), fontSize = 11.sp, color = fg.copy(alpha = 0.55f), maxLines = 1, modifier = Modifier.padding(start = 6.dp))
        }
        Text(if (day) "Day" else "Night", fontSize = 12.sp, color = fg.copy(alpha = 0.6f), modifier = Modifier.padding(top = 22.dp))
        AnimatedNumber(
            z.format(DateTimeFormatter.ofPattern(if (is24) "HH:mm:ss" else "hh:mm:ss")),
            fontSize = 26.sp, fontWeight = FontWeight.Medium, color = fg,
        )
    }
}

/** UTC -12 … +14 as a strip; the red marker slides to [offsetHours] and the strip scrolls to keep it in view. */
@Composable
private fun UtcRuler(offsetHours: Float) {
    val step = 72.dp
    val scroll = rememberScrollState()
    val px = with(LocalDensity.current) { step.toPx() }
    val mid = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx() } / 2f - with(LocalDensity.current) { 12.dp.toPx() }
    LaunchedEffect(offsetHours) { scroll.animateScrollTo(((offsetHours + 12f) * px + px / 2f - mid).toInt().coerceAtLeast(0)) }
    val markerX by animateDpAsState(step * (offsetHours + 12f) + step / 2f, spring(dampingRatio = 0.75f, stiffness = 300f), label = "utc")
    val ink = MaterialTheme.colorScheme.onBackground
    Box(Modifier.fillMaxWidth().horizontalScroll(scroll).padding(top = 8.dp)) {
        Row {
            for (h in -12..14) {
                val near = kotlin.math.abs(h - offsetHours) < 0.5f
                val tick = ink.copy(alpha = 0.25f)
                Text(
                    utcLabel(h * 3600).replace("UTC ", "UTC").let { if (h == 0) "UTC 0" else it },
                    modifier = Modifier.width(step).height(40.dp).padding(top = 2.dp).drawBehind {
                        // Four ticks per hour, along the bottom of the cell.
                        for (i in 0 until 4) {
                            val x = size.width * (i + 0.5f) / 4f
                            drawLine(tick, androidx.compose.ui.geometry.Offset(x, size.height - 10.dp.toPx()), androidx.compose.ui.geometry.Offset(x, size.height), strokeWidth = 1.dp.toPx())
                        }
                    },
                    fontSize = 11.sp,
                    fontWeight = if (near) FontWeight.Bold else FontWeight.Normal,
                    color = if (near) ink else ink.copy(alpha = 0.35f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        // The marker: a thin red line down the strip with a dot on top, at the city's offset.
        Box(Modifier.offset(x = markerX - 4.dp).width(8.dp).height(40.dp), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.width(2.dp).fillMaxHeight().background(Color(0xFFE5483C)))
            Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFE5483C)))
        }
    }
}
