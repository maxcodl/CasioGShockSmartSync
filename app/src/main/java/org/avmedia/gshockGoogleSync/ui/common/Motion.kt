package org.avmedia.gshockGoogleSync.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Multiplies every animation duration (0 = instant). */
const val ANIM_SCALE = 0.6f

/** A smooth tween whose duration and delay follow [ANIM_SCALE]. */
fun <T> tw(ms: Int, delayMs: Int = 0, easing: Easing = EaseInOutCubic): TweenSpec<T> =
    tween((ms * ANIM_SCALE).toInt(), (delayMs * ANIM_SCALE).toInt(), easing)

/** Fades and slides an item up when its screen opens. Higher [index] starts a little later, so lists cascade in. */
@Composable
fun Modifier.entrance(index: Int = 0): Modifier {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(6) * 25 * ANIM_SCALE).toLong())
        shown = true
    }
    val a by animateFloatAsState(if (shown) 1f else 0f, tw(300, easing = EaseOutCubic), label = "entrance")
    return this.graphicsLayer {
        alpha = a
        translationY = (1f - a) * 16.dp.toPx()
    }
}

/** An icon that pops with a little bounce when [selected]. */
@Composable
fun PopIcon(icon: ImageVector, selected: Boolean, tint: Color, contentDescription: String?, modifier: Modifier = Modifier) {
    val pop by animateFloatAsState(if (selected) 1.18f else 1f, spring(dampingRatio = 0.55f, stiffness = 300f), label = "pop")
    Icon(
        icon, contentDescription,
        modifier = modifier.graphicsLayer { scaleX = pop; scaleY = pop },
        tint = tint,
    )
}

@Composable
fun animatedColor(target: Color): Color = animateColorAsState(target, tw(450), label = "color").value

/** A slowly rotating expressive shape, optionally holding content. */
@Composable
fun SpinningShape(shape: Shape, size: Dp, color: Color, seconds: Int = 24, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val rot by rememberInfiniteTransition(label = "spin").animateFloat(
        0f, 360f, infiniteRepeatable(tween(seconds * 1000, easing = LinearEasing), RepeatMode.Restart), label = "rot",
    )
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = rot }.clip(shape).background(color))
        content()
    }
}
