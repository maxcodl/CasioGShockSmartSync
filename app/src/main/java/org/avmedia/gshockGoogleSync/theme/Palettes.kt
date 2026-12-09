package org.avmedia.gshockGoogleSync.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** A selectable app color theme, built from one hue so every palette is consistent. */
data class Palette(val id: String, val name: String, val hue: Float, val sat: Float = 1f)

val Palettes = listOf(
    Palette("shock", "G-Shock", 2f),
    Palette("ocean", "Ocean", 205f),
    Palette("mint", "Mint", 158f, 0.8f),
    Palette("sunset", "Sunset", 26f),
    Palette("violet", "Violet", 265f),
    Palette("rose", "Rose", 335f),
)

fun paletteById(id: String): Palette = Palettes.firstOrNull { it.id == id } ?: Palettes.first()

private fun c(h: Float, s: Float, l: Float) = Color.hsl(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))

fun paletteScheme(p: Palette, dark: Boolean): ColorScheme {
    val h = p.hue
    val k = p.sat
    val t = h + 38f
    return if (dark) darkColorScheme(
        primary = c(h, .85f * k, .74f), onPrimary = c(h, .9f * k, .14f),
        primaryContainer = c(h, .6f * k, .26f), onPrimaryContainer = c(h, .9f * k, .90f),
        secondary = c(h, .32f * k, .76f), onSecondary = c(h, .3f * k, .15f),
        secondaryContainer = c(h, .22f * k, .27f), onSecondaryContainer = c(h, .3f * k, .90f),
        tertiary = c(t, .6f * k, .76f), onTertiary = c(t, .6f * k, .15f),
        tertiaryContainer = c(t, .4f * k, .28f), onTertiaryContainer = c(t, .6f * k, .90f),
        background = c(h, .12f * k, .07f), onBackground = c(h, .1f, .92f),
        surface = c(h, .12f * k, .07f), onSurface = c(h, .1f, .92f),
        surfaceVariant = c(h, .12f * k, .22f), onSurfaceVariant = c(h, .1f, .78f),
        outline = c(h, .08f, .55f), outlineVariant = c(h, .12f * k, .28f),
        surfaceDim = c(h, .12f * k, .06f), surfaceBright = c(h, .1f * k, .24f),
        surfaceContainerLowest = c(h, .12f * k, .05f), surfaceContainerLow = c(h, .12f * k, .09f),
        surfaceContainer = c(h, .12f * k, .12f), surfaceContainerHigh = c(h, .11f * k, .16f),
        surfaceContainerHighest = c(h, .1f * k, .20f),
    ) else lightColorScheme(
        primary = c(h, .75f * k, .40f), onPrimary = Color.White,
        primaryContainer = c(h, .95f * k, .90f), onPrimaryContainer = c(h, .9f * k, .14f),
        secondary = c(h, .28f * k, .38f), onSecondary = Color.White,
        secondaryContainer = c(h, .45f * k, .91f), onSecondaryContainer = c(h, .4f * k, .14f),
        tertiary = c(t, .5f * k, .38f), onTertiary = Color.White,
        tertiaryContainer = c(t, .6f * k, .91f), onTertiaryContainer = c(t, .5f * k, .14f),
        background = c(h, .35f * k, .97f), onBackground = c(h, .2f, .10f),
        surface = c(h, .35f * k, .97f), onSurface = c(h, .2f, .10f),
        surfaceVariant = c(h, .3f * k, .91f), onSurfaceVariant = c(h, .15f, .30f),
        outline = c(h, .1f, .50f), outlineVariant = c(h, .2f * k, .82f),
        surfaceDim = c(h, .2f * k, .86f), surfaceBright = c(h, .35f * k, .98f),
        surfaceContainerLowest = Color.White, surfaceContainerLow = c(h, .35f * k, .95f),
        surfaceContainer = c(h, .3f * k, .93f), surfaceContainerHigh = c(h, .28f * k, .91f),
        surfaceContainerHighest = c(h, .25f * k, .89f),
    )
}
