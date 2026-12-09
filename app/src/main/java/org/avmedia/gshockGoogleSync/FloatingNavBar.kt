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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import org.avmedia.gshockGoogleSync.ui.common.magnetic
import org.avmedia.gshockGoogleSync.ui.common.pressScale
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
            // 02 Tab indicator: one pill slides between the tabs (stretching a little as it goes).
            val selectedIndex = items.indexOfFirst { it.route == selectedRoute }
            val slide = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.7f, stiffness = 380f)
            val pillX by androidx.compose.animation.core.animateFloatAsState(selectedIndex.coerceAtLeast(0).toFloat(), slide, label = "tab")
            val pillAlpha by androidx.compose.animation.core.animateFloatAsState(if (selectedIndex >= 0) 1f else 0f, label = "tabAlpha")
            val pillColor = MaterialTheme.colorScheme.primaryContainer
            val pillCorner = (ThemePrefs.navCorners - 6f).coerceAtLeast(4f)
            Row(
                modifier = Modifier
                    .padding(6.dp)
                    .drawBehind {
                        val gap = 4.dp.toPx()
                        val w = (size.width - gap * (items.size - 1)) / items.size
                        drawRoundRect(
                            pillColor.copy(alpha = pillAlpha),
                            topLeft = androidx.compose.ui.geometry.Offset(pillX * (w + gap), 0f),
                            size = androidx.compose.ui.geometry.Size(w, size.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(pillCorner.dp.toPx()),
                        )
                    },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    val selected = item.route == selectedRoute
                    val source = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .magnetic()
                            .pressScale(source, 0.9f)
                            .clip(RoundedCornerShape(pillCorner.dp))
                            .clickable(
                                interactionSource = source,
                                indication = null,
                            ) { onSelect(item) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        org.avmedia.gshockGoogleSync.ui.common.MorphIcon(
                            if (selected) item.selectedIcon else item.icon,
                            item.label,
                            Modifier.size(24.dp),
                            org.avmedia.gshockGoogleSync.ui.common.animatedColor(if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant),
                        )
                        Text(
                            item.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            color = org.avmedia.gshockGoogleSync.ui.common.animatedColor(if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant),
                        )
                    }
                }
            }
        }
    }
    }
}
