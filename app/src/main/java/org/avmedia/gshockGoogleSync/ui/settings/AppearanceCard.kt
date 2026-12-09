package org.avmedia.gshockGoogleSync.ui.settings

import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.BlurOn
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.avmedia.gshockGoogleSync.theme.Palettes
import org.avmedia.gshockGoogleSync.theme.ThemePrefs
import org.avmedia.gshockGoogleSync.theme.paletteScheme
import org.avmedia.gshockGoogleSync.ui.common.RowDivider
import org.avmedia.gshockGoogleSync.ui.common.SettingsSection
import org.avmedia.gshockGoogleSync.ui.common.SwitchRow

/** App look: color theme, pure-black (AMOLED) dark mode and the phone's wallpaper colors. */
@Composable
fun AppearanceCard() {
    val context = LocalContext.current
    org.avmedia.gshockGoogleSync.ui.common.AccordionCard(Sym.Palette, "Theme") {
        Text(
            "Color theme",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 12.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Palettes.forEach { p ->
                val selected = ThemePrefs.palette == p.id && !ThemePrefs.dynamic
                val swatch = paletteScheme(p, dark = true).primary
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
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .then(
                                if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(Sym.Check, null, tint = Color.Black.copy(alpha = 0.8f))
                    }
                    Text(
                        p.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                        maxLines = 1,
                    )
                }
            }
        }
        RowDivider()
        run {
            val ids = listOf("flex", "system", "serif", "mono")
            org.avmedia.gshockGoogleSync.ui.common.SettingRow(
                title = "App font",
                subtitle = "Typeface used across the app",
                leading = org.avmedia.gshockGoogleSync.ui.common.rowIcon(Sym.TextFields),
                trailing = {},
            )
            Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
                org.avmedia.gshockGoogleSync.ui.common.SingleChoice(
                    options = listOf("Flex", "System", "Serif", "Mono"),
                    selected = ids.indexOf(ThemePrefs.appFont).coerceAtLeast(0),
                    onSelect = { ThemePrefs.setAppFont(context, ids[it]) },
                )
            }
        }
        RowDivider()
        SwitchRow(
            title = "AMOLED black",
            subtitle = "Pure black background in dark mode",
            checked = ThemePrefs.amoled,
            onChange = { ThemePrefs.setAmoled(context, it) },
            icon = Sym.DarkMode,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RowDivider()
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
