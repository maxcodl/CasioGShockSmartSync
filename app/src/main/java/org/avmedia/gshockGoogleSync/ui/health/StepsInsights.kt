package org.avmedia.gshockGoogleSync.ui.health

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import org.avmedia.gshockGoogleSync.history.DayRow
import org.avmedia.gshockGoogleSync.theme.card
import org.avmedia.gshockGoogleSync.ui.common.entrance

/** Daily step totals by date: the stored days, with today raised to the live count when that is newer. */
internal fun stepsByDay(days: List<DayRow>, today: LocalDate, live: Int?): Map<LocalDate, Int> {
    val map = days.mapNotNull { d -> d.steps?.let { LocalDate.parse(d.date) to it } }.toMap().toMutableMap()
    if (live != null) map[today] = maxOf(map[today] ?: 0, live)
    return map
}

/** Longest run of consecutive days at or over [goal]. */
internal fun bestStreak(steps: Map<LocalDate, Int>, goal: Int): Int {
    var best = 0
    var run = 0
    var prev: LocalDate? = null
    for (d in steps.keys.sorted()) {
        if ((steps[d] ?: 0) < goal) { run = 0; prev = d; continue }
        run = if (prev != null && prev.plusDays(1) == d && run > 0) run + 1 else 1
        best = maxOf(best, run)
        prev = d
    }
    return best
}

internal data class Award(val title: String, val note: String, val earned: Boolean)

/** The 14 awards, from first steps to 30 000 in a day, each judged on the stored history. */
internal fun awards(steps: Map<LocalDate, Int>, goal: Int): List<Award> {
    val best = steps.values.maxOrNull() ?: 0
    val total = steps.values.sumOf { it.toLong() }
    val streak = bestStreak(steps, goal)
    val goalDays = steps.values.count { it >= goal }
    return listOf(
        Award("First steps", "Any steps on a day", best > 0),
        Award("Goal getter", "Reach your goal once", goalDays >= 1),
        Award("5K day", "5,000 steps in a day", best >= 5_000),
        Award("10K day", "10,000 steps in a day", best >= 10_000),
        Award("15K day", "15,000 steps in a day", best >= 15_000),
        Award("20K day", "20,000 steps in a day", best >= 20_000),
        Award("Ultra walker", "30,000 steps in a day", best >= 30_000),
        Award("3-day streak", "Goal 3 days in a row", streak >= 3),
        Award("Week strong", "Goal 7 days in a row", streak >= 7),
        Award("Month strong", "Goal 30 days in a row", streak >= 30),
        Award("100K club", "100,000 steps in all", total >= 100_000),
        Award("Half million", "500,000 steps in all", total >= 500_000),
        Award("Millionaire", "1,000,000 steps in all", total >= 1_000_000),
        Award("Regular", "Goal on 20 days", goalDays >= 20),
    )
}

/** A number whose digits roll up or down one by one when it changes (an odometer). */
@Composable
fun RollingNumber(value: Int?, style: TextStyle, color: androidx.compose.ui.graphics.Color, weight: FontWeight = FontWeight.Light) {
    if (value == null) { Text("-", style = style, color = color, fontWeight = weight); return }
    val text = "%,d".format(value)
    Row {
        text.forEachIndexed { i, ch ->
            // Keyed from the right, so a new leading digit does not shift the others' animations.
            androidx.compose.runtime.key(text.length - i) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val up = targetState > initialState
                        (slideInVertically(spring(dampingRatio = 0.7f, stiffness = 300f)) { if (up) it else -it }) togetherWith
                            (slideOutVertically(spring(stiffness = 300f)) { if (up) -it else it })
                    },
                    label = "digit",
                ) { Text(it.toString(), style = style, color = color, fontWeight = weight) }
            }
        }
    }
}

/**
 * Layout ideas credit: Stride by Nikhil Kain, https://github.com/NikhilKain/stride (GPL-3.0). Written from its
 * screenshots and feature list; no Stride code is used. Also credited in Settings > About.
 *
 * The Stride-style cards under the hero: yesterday, the 7-day average, the personal best, this week against the
 * weekly goal, quick actions and the awards. Everything comes from the stored history; nothing asks the watch.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StepsInsights(
    days: List<DayRow>,
    live: Int?,
    goal: Int,
    onGoal: () -> Unit,
    onSync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = LocalDate.now()
    val steps = remember(days, live) { stepsByDay(days, today, live) }
    val c = MaterialTheme.colorScheme
    val goalSafe = goal.coerceAtLeast(1)
    val last7 = (1..7).mapNotNull { steps[today.minusDays(it.toLong())] }
    val best = steps.maxByOrNull { it.value }?.takeIf { it.value > 0 }
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekSteps = generateSequence(weekStart) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }.sumOf { steps[it] ?: 0 }
    val weekGoal = goalSafe * 7
    var showAwards by remember { mutableStateOf(false) }
    val awardList = remember(steps, goalSafe) { awards(steps, goalSafe) }
    val context = LocalContext.current

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Yesterday", steps[today.minusDays(1)], Modifier.weight(1f).entrance(2))
            StatTile("7-day average", last7.takeIf { it.isNotEmpty() }?.average()?.let { Math.round(it).toInt() }, Modifier.weight(1f).entrance(3))
        }
        Surface(Modifier.fillMaxWidth().entrance(3), shape = RoundedCornerShape(28.dp.card()), color = c.surfaceContainer) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                ShapeBadge(Icons.Rounded.EmojiEvents, MaterialShapes.Cookie12Sided.toShape(), c.tertiaryContainer, c.onTertiaryContainer, spin = true)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("Personal best", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                    RollingNumber(best?.value, MaterialTheme.typography.headlineMedium, c.onSurface, FontWeight.Bold)
                    Text(
                        best?.key?.format(DateTimeFormatter.ofPattern("EEE, d MMM")) ?: "Walk to set one",
                        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                    )
                }
            }
        }
        Surface(Modifier.fillMaxWidth().entrance(4), shape = RoundedCornerShape(28.dp.card()), color = c.surfaceContainer) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("This week", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("${"%,d".format(weekSteps)} / ${compact(weekGoal)}", style = MaterialTheme.typography.titleMedium, color = c.primary, fontWeight = FontWeight.SemiBold)
                }
                val p by animateFloatAsState((weekSteps.toFloat() / weekGoal).coerceIn(0f, 1f), spring(dampingRatio = 0.8f, stiffness = 120f), label = "week")
                LinearWavyProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).entrance(5), horizontalArrangement = Arrangement.SpaceEvenly) {
            QuickAction(Icons.Rounded.Share, "Share") { shareDay(context, steps[today] ?: live, goalSafe, weekSteps) }
            QuickAction(Icons.Rounded.Flag, "Goal", onGoal)
            QuickAction(Icons.Rounded.Sync, "Sync", onSync)
            QuickAction(Icons.Rounded.EmojiEvents, "Awards ${awardList.count { it.earned }}/${awardList.size}") { showAwards = !showAwards }
        }
        androidx.compose.animation.AnimatedVisibility(showAwards) { AwardsCard(awardList) }
    }
}

private fun compact(n: Int): String = if (n >= 1000) "${Math.round(n / 1000f)}k" else n.toString()

private fun shareDay(context: Context, today: Int?, goal: Int, week: Int) {
    val text = buildString {
        append("Today: ${"%,d".format(today ?: 0)} steps")
        if ((today ?: 0) >= goal) append(" - goal reached!") else append(" of my ${"%,d".format(goal)} goal")
        append("\nThis week: ${"%,d".format(week)} steps")
    }
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Share your steps").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
private fun StatTile(label: String, value: Int?, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(28.dp.card()), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            RollingNumber(value, MaterialTheme.typography.headlineSmall, MaterialTheme.colorScheme.onSurface, FontWeight.Bold)
        }
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FilledTonalIconButton(onClick, Modifier.size(64.dp)) { Icon(icon, label, Modifier.size(28.dp)) }
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

/** An icon in an expressive shape; [spin] turns the shape slowly while the icon stays upright. */
@Composable
private fun ShapeBadge(
    icon: ImageVector, shape: Shape, container: androidx.compose.ui.graphics.Color, content: androidx.compose.ui.graphics.Color,
    size: androidx.compose.ui.unit.Dp = 56.dp, spin: Boolean = false,
) {
    val angle = if (spin) {
        val t = rememberInfiniteTransition(label = "spin")
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(20_000, easing = LinearEasing), RepeatMode.Restart), label = "angle").value
    } else 0f
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size).graphicsLayer { rotationZ = angle }.clip(shape).background(container))
        Icon(icon, null, tint = content, modifier = Modifier.size(size * 0.5f))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AwardsCard(list: List<Award>) {
    val c = MaterialTheme.colorScheme
    val shapes = listOf(
        MaterialShapes.Cookie4Sided, MaterialShapes.Cookie6Sided, MaterialShapes.Cookie7Sided, MaterialShapes.Cookie9Sided,
        MaterialShapes.Cookie12Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Clover8Leaf, MaterialShapes.Sunny,
        MaterialShapes.VerySunny, MaterialShapes.Flower, MaterialShapes.SoftBurst, MaterialShapes.Gem,
        MaterialShapes.Pentagon, MaterialShapes.Puffy,
    )
    var open by remember { mutableStateOf<Int?>(null) }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp.card()), color = c.surfaceContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Awards", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            list.chunked(4).forEachIndexed { row, items ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    items.forEachIndexed { col, a ->
                        val i = row * 4 + col
                        val scale by animateFloatAsState(if (open == i) 1.15f else 1f, spring(dampingRatio = 0.4f, stiffness = 400f), label = "award")
                        Column(
                            Modifier.width(76.dp).clickable { open = if (open == i) null else i }.graphicsLayer { scaleX = scale; scaleY = scale },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ShapeBadge(
                                if (a.earned) awardIcon(i) else Icons.Rounded.Lock,
                                shapes[i % shapes.size].toShape(),
                                if (a.earned) c.primaryContainer else c.surfaceContainerHighest,
                                if (a.earned) c.onPrimaryContainer else c.onSurfaceVariant,
                                spin = a.earned && open == i,
                            )
                            Text(a.title, style = MaterialTheme.typography.labelMedium, maxLines = 2, color = if (a.earned) c.onSurface else c.onSurfaceVariant)
                        }
                    }
                    repeat(4 - items.size) { Spacer(Modifier.width(76.dp)) }
                }
            }
            open?.let { list.getOrNull(it) }?.let {
                Text("${it.title}: ${it.note}${if (it.earned) " - earned" else ""}", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
        }
    }
}

private fun awardIcon(i: Int): ImageVector = when (i) {
    1, 13 -> Icons.Rounded.Flag
    7, 8, 9 -> Icons.Rounded.LocalFireDepartment
    in 10..12 -> Icons.Rounded.EmojiEvents
    else -> Icons.AutoMirrored.Rounded.DirectionsWalk
}
