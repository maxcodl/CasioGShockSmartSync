package org.avmedia.gshockGoogleSync.ui.settings

import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import org.avmedia.gshockGoogleSync.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.avmedia.gshockGoogleSync.theme.ThemePrefs
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.avmedia.gshockGoogleSync.ui.common.SectionHeader
import org.avmedia.gshockGoogleSync.ui.common.SettingsGroup
import org.avmedia.gshockGoogleSync.ui.common.SingleChoice
import org.avmedia.gshockGoogleSync.ui.common.RowDivider
import org.avmedia.gshockGoogleSync.ui.common.SettingsSection
import org.avmedia.gshockGoogleSync.ui.common.SwitchRow

@Composable
private fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(format(value), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 2.dp),
    )
}

/** Every knob of the liquid glass bar: material, edge and shadow, with a reset. */
@Composable
fun LiquidGlassCard() {
    val context = LocalContext.current
    org.avmedia.gshockGoogleSync.ui.common.AccordionCard(
        Sym.BlurOn,
        "Glass",
        subtitle = "Blur %.0f dp • Saturation %.1fx".format(ThemePrefs.glassBlur, ThemePrefs.glassSaturation),
    ) {
            GroupLabel("Material")
            SliderRow("Blur", ThemePrefs.glassBlur, 0f..32f, { "%.0f dp".format(it) }) { ThemePrefs.setGlass(context, blur = it) }
            SliderRow("Refraction height", ThemePrefs.glassLensHeight, 0f..40f, { "%.0f dp".format(it) }) { ThemePrefs.setGlass(context, lensHeight = it) }
            SliderRow("Refraction amount", ThemePrefs.glassLensAmount, 0f..60f, { "%.0f dp".format(it) }) { ThemePrefs.setGlass(context, lensAmount = it) }
            SliderRow("Colour saturation", ThemePrefs.glassSaturation, 0f..2f, { "%.2f".format(it) }) { ThemePrefs.setGlass(context, saturation = it) }
            SliderRow("Brightness", ThemePrefs.glassBrightness, -0.5f..0.5f, { "%+.2f".format(it) }) { ThemePrefs.setGlass(context, brightness = it) }
            SliderRow("Contrast", ThemePrefs.glassContrast, 0.5f..1.5f, { "%.2f".format(it) }) { ThemePrefs.setGlass(context, contrast = it) }
            SliderRow("Tint", ThemePrefs.glassTint, 0f..1f, { "%.2f".format(it) }) { ThemePrefs.setGlass(context, tint = it) }
            SwitchRow(title = "Vibrancy", checked = ThemePrefs.glassVibrancy, onChange = { ThemePrefs.setGlass(context, vibrancy = it) })
            SwitchRow(title = "Depth effect", checked = ThemePrefs.glassDepth, onChange = { ThemePrefs.setGlass(context, depth = it) })
            SwitchRow(title = "Colour fringing", checked = ThemePrefs.glassDispersion, onChange = { ThemePrefs.setGlass(context, dispersion = it) })

            GroupLabel("Edge")
            SliderRow("Edge line width", ThemePrefs.edgeWidth, 0f..4f, { "%.1f dp".format(it) }) { ThemePrefs.setGlass(context, edgeW = it) }
            SliderRow("Edge brightness", ThemePrefs.edgeAlpha, 0f..1f, { "%.2f".format(it) }) { ThemePrefs.setGlass(context, edgeA = it) }
            Text("Edge reflection", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 6.dp))
            Box(Modifier.fillMaxWidth().padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
                SingleChoice(
                    options = listOf("Directional", "Ambient", "Plain"),
                    selected = ThemePrefs.edgeStyle,
                    onSelect = { ThemePrefs.setGlass(context, edgeS = it) },
                )
            }

            GroupLabel("Shadow")
            SliderRow("Outer shadow size", ThemePrefs.shadowSize, 0f..48f, { "%.0f dp".format(it) }) { ThemePrefs.setGlass(context, shadowSz = it) }
            SliderRow("Outer shadow strength", ThemePrefs.shadowStrength, 0f..1f, { "%.2f".format(it) }) { ThemePrefs.setGlass(context, shadowSt = it) }
            SliderRow("Inner glow size", ThemePrefs.glowSize, 0f..48f, { "%.0f dp".format(it) }) { ThemePrefs.setGlass(context, glowSz = it) }
            SliderRow("Inner glow strength", ThemePrefs.glowStrength, 0f..1f, { "%.2f".format(it) }) { ThemePrefs.setGlass(context, glowSt = it) }

            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                org.avmedia.gshockGoogleSync.ui.common.OutlinedButton(onClick = { ThemePrefs.resetGlass(context) }) { Text("Reset to defaults") }
            }
    }
}

/** Floating bar on/off, glass on/off and the bar's corner radius. */
@Composable
fun NavBarCard() {
    val context = LocalContext.current
    val navSummary = when {
        !ThemePrefs.floatingNav -> "Standard docked bar"
        ThemePrefs.liquidGlass -> "Floating • Liquid glass"
        else -> "Floating pill"
    }
    org.avmedia.gshockGoogleSync.ui.common.AccordionCard(Sym.Dock, "Navigation bar", subtitle = navSummary) {
        SwitchRow(
            title = "Floating navigation bar",
            subtitle = "A rounded bar that floats above the screen",
            checked = ThemePrefs.floatingNav,
            onChange = { ThemePrefs.setFloatingNav(context, it) },
            icon = Sym.Dock,
        )
        if (ThemePrefs.floatingNav) {
            SwitchRow(
                title = "Liquid glass",
                subtitle = "See-through glass bar that bends what is behind it",
                checked = ThemePrefs.liquidGlass,
                onChange = { ThemePrefs.setLiquidGlass(context, it) },
                icon = Sym.BlurOn,
            )
            SliderRow("Bar corners", ThemePrefs.navCorners, 0f..34f, { if (it >= 33.5f) "Pill" else "%.0f dp".format(it) }) { ThemePrefs.setCorners(context, nav = it) }
        }
    }
}

/** Corner radius for cards, dialogs and buttons. */
@Composable
fun CornersCard() {
    val context = LocalContext.current
    org.avmedia.gshockGoogleSync.ui.common.AccordionCard(
        Sym.RoundedCorner,
        "Corners",
        subtitle = "Cards %.0f%% • Controls %.0f%%".format(ThemePrefs.cardCorners * 100, ThemePrefs.controlCorners * 100),
    ) {
        SliderRow("Cards", ThemePrefs.cardCorners, 0f..1.5f, { "%.0f%%".format(it * 100) }) { ThemePrefs.setCorners(context, card = it) }
        SliderRow("Dialogs & fields", ThemePrefs.controlCorners, 0f..1.5f, { "%.0f%%".format(it * 100) }) { ThemePrefs.setCorners(context, control = it) }
        SliderRow("Buttons", ThemePrefs.buttonCorners, 0f..1.5f, { "%.0f%%".format(it * 100) }) { ThemePrefs.setCorners(context, button = it) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            org.avmedia.gshockGoogleSync.ui.common.OutlinedButton(onClick = { ThemePrefs.resetCorners(context) }) { Text("Reset corners") }
        }
    }
}
