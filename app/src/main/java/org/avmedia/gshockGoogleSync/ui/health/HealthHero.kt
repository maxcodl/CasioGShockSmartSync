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
fun StepsHero(state: HealthState, modifier: Modifier = Modifier) {
    val steps = state.stepCounterData.currentDaySteps
    val goal = state.stepGoal.coerceAtLeast(1)
    val target = ((steps ?: 0).toFloat() / goal).coerceIn(0f, 1f)
    val progress by animateFloatAsState(target, spring(dampingRatio = 0.8f, stiffness = 120f), label = "steps")
    val c = MaterialTheme.colorScheme

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier.entrance(0).fillMaxWidth(),
            shape = RoundedCornerShape(36.dp.card()),
            color = c.primaryContainer,
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CookieBadge(Sym.Watch, size = 40.dp, container = c.primary, content = c.onPrimary)
                    Spacer(Modifier.width(12.dp))
                    Text("Steps today", style = MaterialTheme.typography.titleMedium, color = c.onPrimaryContainer)
                }
                Text(
                    steps?.let { "%,d".format(it) } ?: "-",
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                    color = c.onPrimaryContainer,
                )
                LinearWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = c.primary,
                    trackColor = c.onPrimaryContainer.copy(alpha = 0.18f),
                )
                Text(
                    if (steps == null) "Waiting for the watch" else "${(progress * 100).toInt()}% of your ${"%,d".format(goal)} step goal",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onPrimaryContainer.copy(alpha = 0.8f),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroTile("Distance", if (steps == null) "-" else "%.1f km".format(state.distanceKm), "estimate", Modifier.weight(1f).entrance(1))
            HeroTile(
                "Energy",
                if (steps == null || state.calories <= 0f) "-" else "${Math.round(state.calories)} kcal",
                "from the watch",
                Modifier.weight(1f).entrance(2),
            )
            HeroTile(
                "Last read",
                state.stepCounterData.timestamp?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "-",
                "today",
                Modifier.weight(1f).entrance(3),
            )
        }
    }
}

@Composable
private fun HeroTile(label: String, value: String, note: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(28.dp.card()), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
