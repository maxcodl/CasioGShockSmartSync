package org.avmedia.gshockGoogleSync

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import org.avmedia.gshockGoogleSync.theme.ThemePrefs
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

/** The pill-shaped navigation bar that floats above the screen. With a [backdrop] it is liquid glass. */
@Composable
fun FloatingNavBar(
    items: List<BottomNavigationItem>,
    selectedRoute: String?,
    onSelect: (BottomNavigationItem) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ThemePrefs.navCorners.dp)
    val container = MaterialTheme.colorScheme.surfaceContainerHigh
    val barModifier = if (backdrop != null) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                if (ThemePrefs.glassVibrancy) vibrancy()
                colorControls(
                    brightness = ThemePrefs.glassBrightness,
                    contrast = ThemePrefs.glassContrast,
                    saturation = ThemePrefs.glassSaturation,
                )
                blur(ThemePrefs.glassBlur.dp.toPx())
                lens(
                    // Deeper than the corner radius makes the bend fold over itself (a crease at the corners).
                    minOf(ThemePrefs.glassLensHeight, ThemePrefs.navCorners).dp.toPx(),
                    ThemePrefs.glassLensAmount.dp.toPx(),
                    depthEffect = ThemePrefs.glassDepth,
                    chromaticAberration = ThemePrefs.glassDispersion,
                )
            },
            highlight = if (ThemePrefs.edgeWidth > 0f) {
                {
                    Highlight(
                        width = ThemePrefs.edgeWidth.dp,
                        alpha = ThemePrefs.edgeAlpha,
                        style = when (ThemePrefs.edgeStyle) {
                            1 -> HighlightStyle.Ambient
                            2 -> HighlightStyle.Plain
                            else -> HighlightStyle.Default
                        },
                    )
                }
            } else null,
            shadow = if (ThemePrefs.shadowStrength > 0f) {
                { Shadow(radius = ThemePrefs.shadowSize.dp, color = Color.Black.copy(alpha = ThemePrefs.shadowStrength)) }
            } else null,
            innerShadow = if (ThemePrefs.glowStrength > 0f) {
                { InnerShadow(radius = ThemePrefs.glowSize.dp, alpha = ThemePrefs.glowStrength) }
            } else null,
            onDrawSurface = { drawRect(container.copy(alpha = ThemePrefs.glassTint)) },
        )
    } else Modifier

    // Recreate the glass layer when the radius changes, so it never keeps a stale clip shape.
    androidx.compose.runtime.key(ThemePrefs.navCorners) {
    Box(modifier = modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        Surface(
            shape = shape,
            color = if (backdrop != null) Color.Transparent else container,
            shadowElevation = if (backdrop != null) 0.dp else 8.dp,
            modifier = barModifier.fillMaxWidth().height(68.dp),
        ) {
            Row(
                modifier = Modifier.padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    val selected = item.route == selectedRoute
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(RoundedCornerShape((ThemePrefs.navCorners - 6f).coerceAtLeast(4f).dp))
                            .background(org.avmedia.gshockGoogleSync.ui.common.animatedColor(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent))
                            .clickable(
                                interactionSource = MutableInteractionSource(),
                                indication = null,
                            ) { onSelect(item) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        org.avmedia.gshockGoogleSync.ui.common.PopIcon(
                            if (selected) item.selectedIcon else item.icon,
                            selected,
                            org.avmedia.gshockGoogleSync.ui.common.animatedColor(if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant),
                            item.label,
                            Modifier.size(24.dp),
                        )
                        Text(
                            item.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    }
}
