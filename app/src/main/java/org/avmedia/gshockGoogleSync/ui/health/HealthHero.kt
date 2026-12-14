package org.avmedia.gshockGoogleSync.ui.health

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter
import org.avmedia.gshockGoogleSync.theme.card
import org.avmedia.gshockGoogleSync.ui.common.CookieBadge
import org.avmedia.gshockGoogleSync.ui.common.Sym
import org.avmedia.gshockGoogleSync.ui.common.entrance

/**
 * Today's steps as a Material 3 Expressive hero: a big number, a wavy progress line to the goal, and three small tiles.
 * Shows only what the watch sent; "-" while nothing has been read.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StepsHero(state: HealthState, modifier: Modifier = Modifier, week: List<Float?> = emptyList()) {
    val steps = state.stepCounterData.currentDaySteps
    val goal = state.stepGoal.coerceAtLeast(1)
    val target = ((steps ?: 0).toFloat() / goal).coerceIn(0f, 1f)
    val progress by animateFloatAsState(target, spring(dampingRatio = 0.8f, stiffness = 120f), label = "steps")
    val c = MaterialTheme.colorScheme

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier.entrance(0).fillMaxWidth(),
            shape = RoundedCornerShape(36.dp.card()),
            color = c.surfaceContainer,
        ) {
            Column(
                Modifier.padding(vertical = 28.dp, horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                androidx.compose.foundation.layout.Box(Modifier.size(248.dp), contentAlignment = Alignment.Center) {
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    val stroke = with(density) { androidx.compose.ui.graphics.drawscope.Stroke(width = 12.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round) }
                    androidx.compose.material3.CircularWavyProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(248.dp),
                        color = c.primary,
                        trackColor = c.surfaceContainerHighest,
                        stroke = stroke,
                        trackStroke = stroke,
                        wavelength = 64.dp, // the default is tuned for a thin line; a thick one needs longer waves
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        RollingNumber(steps, MaterialTheme.typography.displayLarge, c.onSurface, FontWeight.Bold)
                        Text(
                            if (steps == null) "Waiting for the watch" else "of ${"%,d".format(goal)} steps",
                            style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant,
                        )
                    }
                }
                if (steps != null) Text(
                    if (steps >= goal) "Goal reached!" else "${"%,d".format(goal - steps)} steps to go",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = c.primary,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CookieBadge(Sym.Watch, size = 28.dp, container = c.secondaryContainer, content = c.onSecondaryContainer)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "From your watch" + (state.stepCounterData.timestamp?.let { " · read ${it.format(DateTimeFormatter.ofPattern("HH:mm"))}" } ?: ""),
                        style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant,
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroTile(Icons.Rounded.Straighten, "Distance", if (steps == null) "-" else "%.2f km".format(state.distanceKm), Modifier.weight(1f).entrance(1))
            HeroTile(
                Icons.Rounded.LocalFireDepartment, "Calories",
                if (steps == null || state.calories <= 0f) "-" else "${Math.round(state.calories)}",
                Modifier.weight(1f).entrance(2),
            )
            HeroTile(
                Icons.Rounded.Schedule, "Last read",
                state.stepCounterData.timestamp?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "-",
                Modifier.weight(1f).entrance(3),
            )
        }
        if (week.size == 7) WeekStreak(week, goal, Modifier.entrance(4))
    }
}

/**
 * The last seven days as dots, today last: full when the goal was reached, a soft ring for some steps, faint for
 * no data. Above them the streak of goal days ending today (or yesterday, while today is still going).
 */
@Composable
private fun WeekStreak(week: List<Float?>, goal: Int, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val hit = week.map { (it ?: 0f) >= goal }
    val streak = hit.dropLast(if (hit.last()) 0 else 1).reversed().takeWhile { it }.size
    val today = java.time.LocalDate.now()
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp.card()), color = c.surfaceContainer) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (streak > 0) Row(verticalAlignment = Alignment.Bottom) {
                Text("$streak", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Light, color = c.primary)
                Text(
                    " day streak",
                    style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            } else Column {
                Text("Reach your goal to start a streak", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            val total = week.sumOf { (it ?: 0f).toDouble() }.toInt()
            val weekGoal = goal * 7
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Last 7 days", style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
                Text(
                    "${"%,d".format(total)} / ${if (weekGoal >= 1000) "${Math.round(weekGoal / 1000f)}k" else weekGoal}",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = c.primary,
                )
            }
            val weekP by animateFloatAsState((total.toFloat() / weekGoal.coerceAtLeast(1)).coerceIn(0f, 1f), spring(dampingRatio = 0.8f, stiffness = 120f), label = "week")
            LinearWavyProgressIndicator(progress = { weekP }, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                week.forEachIndexed { i, v ->
                    val day = today.minusDays((6 - i).toLong())
                    val isToday = i == 6
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            day.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, androidx.compose.ui.platform.LocalConfiguration.current.locales[0]),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (isToday) c.onSurface else c.onSurfaceVariant,
                        )
                        val fill = when {
                            hit[i] -> c.primary
                            (v ?: 0f) > 0f -> c.primary.copy(alpha = 0.3f)
                            else -> c.surfaceContainerHighest
                        }
                        androidx.compose.foundation.layout.Box(
                            Modifier.size(28.dp).clip(androidx.compose.foundation.shape.CircleShape).background(fill)
                                .then(if (isToday) Modifier.border(2.dp, c.onSurface, androidx.compose.foundation.shape.CircleShape) else Modifier),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(28.dp.card()), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier.padding(horizontal = 10.dp, vertical = 16.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CookieBadge(icon, size = 44.dp)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
