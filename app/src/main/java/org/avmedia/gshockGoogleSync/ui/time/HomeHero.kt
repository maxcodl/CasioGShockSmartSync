package org.avmedia.gshockGoogleSync.ui.time

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.avmedia.gshockGoogleSync.Screens
import org.avmedia.gshockGoogleSync.theme.card
import org.avmedia.gshockGoogleSync.ui.common.Sym
import org.avmedia.gshockGoogleSync.ui.common.entrance
import org.avmedia.gshockGoogleSync.ui.common.magnetic
import org.avmedia.gshockGoogleSync.ui.common.pressClickable
import org.avmedia.gshockGoogleSync.ui.common.touchSpotlight
import org.avmedia.gshockGoogleSync.ui.profile.ProfilePrefs

/**
 * Quick tiles, each with its icon in a round chip: sync the time (the main action) and, on watches with reminders, open
 * Events (it sends calendar events to the watch's reminders).
 */
@Composable
fun HomeHero(onSyncTime: () -> Unit, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp).entrance(1), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile("Sync time", Sym.Sync, c.primary, c.onPrimary, c.onPrimary.copy(alpha = 0.16f), c.onPrimary, Modifier.weight(1f), onSyncTime)
        // Alarms and Actions are already in the nav bar.
        if (org.avmedia.gshockapi.WatchInfo.hasReminders) Tile("Events", Sym.CalendarMonth, c.surfaceContainerHigh, c.onSurface, c.surfaceContainerHighest, c.primary, Modifier.weight(1f)) { onNavigate(Screens.Events.route) }
    }
}

@Composable
private fun Tile(label: String, icon: ImageVector, container: Color, content: Color, chip: Color, chipIcon: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .height(96.dp)
            .magnetic()
            .clip(HomeCardShape())
            .background(container)
            .pressClickable(pressedScale = 0.95f, onClick = onClick)
            .touchSpotlight(content),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(chip), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = chipIcon, modifier = Modifier.size(22.dp))
        }
        Text(label, color = content, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
    }
}
