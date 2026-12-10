package org.avmedia.gshockGoogleSync.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.avmedia.gshockGoogleSync.theme.Palettes
import org.avmedia.gshockGoogleSync.theme.ThemePrefs
import org.avmedia.gshockGoogleSync.theme.paletteScheme
import org.avmedia.gshockGoogleSync.ui.common.AccordionCard
import org.avmedia.gshockGoogleSync.ui.common.GroupDivider
import org.avmedia.gshockGoogleSync.ui.common.SingleChoice
import org.avmedia.gshockGoogleSync.ui.common.SwitchRow
import org.avmedia.gshockGoogleSync.ui.common.Sym

private val FONT_IDS = listOf("flex", "system", "serif", "mono")
private val FONT_LABELS = listOf("Flex", "System", "Serif", "Mono")

/** App look: color theme, font family, pure-black (AMOLED) dark mode, and wallpaper colors. */
@Composable
fun AppearanceCard() {
    val context = LocalContext.current
    val swatches = remember { Palettes.map { it to paletteScheme(it, dark = true).primary } }
    val activePaletteName = remember(ThemePrefs.palette, ThemePrefs.dynamic) {
        if (ThemePrefs.dynamic) "Wallpaper"
        else Palettes.firstOrNull { it.id == ThemePrefs.palette }?.name ?: "Shock"
    }

    AccordionCard(
        icon = Sym.Palette,
        title = "Theme & font",
        subtitle = "$activePaletteName • ${FONT_LABELS[FONT_IDS.indexOf(ThemePrefs.appFont).coerceAtLeast(0)]}",
    ) {
        Text(
            "Color palette",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            swatches.forEach { (p, swatch) ->
                val selected = ThemePrefs.palette == p.id && !ThemePrefs.dynamic
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .clickable {
                            ThemePrefs.setPalette(context, p.id)
                            ThemePrefs.setDynamic(context, false)
                        }
                        .padding(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .then(
                                if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(Sym.Check, null, tint = Color.Black.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                    }
                    Text(
                        p.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(top = 5.dp),
                        maxLines = 1,
                    )
                }
            }
        }
        GroupDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("App font", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Applied uniformly across tabs and controls",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                SingleChoice(
                    options = FONT_LABELS,
                    selected = FONT_IDS.indexOf(ThemePrefs.appFont).coerceAtLeast(0),
                    onSelect = { ThemePrefs.setAppFont(context, FONT_IDS[it]) },
                )
            }
        }
        GroupDivider()
        SwitchRow(
            title = "AMOLED black",
            subtitle = "Pure black background in dark mode",
            checked = ThemePrefs.amoled,
            onChange = { ThemePrefs.setAmoled(context, it) },
            icon = Sym.DarkMode,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            GroupDivider()
            SwitchRow(
                title = "Wallpaper colors",
                subtitle = "Use your phone's Material You colors",
                checked = ThemePrefs.dynamic,
                onChange = { ThemePrefs.setDynamic(context, it) },
                icon = Sym.Wallpaper,
            )
        }
    }
}
