package org.avmedia.gshockGoogleSync.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// All of these run on springs or Animatables, so a new target mid-flight redirects the motion (12: interruptible).

/** 01 Button press: the element shrinks while a finger is down and springs back on release. */
fun Modifier.pressScale(source: InteractionSource, pressedScale: Float = 0.94f): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) pressedScale else 1f, spring(dampingRatio = 0.5f, stiffness = 520f), label = "press")
    graphicsLayer { scaleX = s; scaleY = s }
}

/** [clickable] with the press squish (01). */
fun Modifier.pressClickable(enabled: Boolean = true, pressedScale: Float = 0.97f, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    pressScale(source, pressedScale).clickable(
        interactionSource = source,
        indication = LocalIndication.current,
        enabled = enabled,
        onClick = onClick,
    )
}

/** 05 Magnetic: while touched, the element leans toward the finger, then springs back. Never consumes touches. */
fun Modifier.magnetic(strength: Float = 0.14f, maxPull: Dp = 8.dp): Modifier = composed {
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    val max = with(LocalDensity.current) { maxPull.toPx() }
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val centre = Offset(size.width / 2f, size.height / 2f)
            fun pull(p: Offset) {
                val d = (p - centre) * strength
                val len = d.getDistance()
                val t = if (len > max) d * (max / len) else d
                scope.launch { offset.animateTo(t, spring(dampingRatio = 0.6f, stiffness = 420f)) }
            }
            pull(down.position)
            do {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                e.changes.firstOrNull()?.let { pull(it.position) }
            } while (e.changes.any { it.pressed })
            scope.launch { offset.animateTo(Offset.Zero, spring(dampingRatio = 0.4f, stiffness = 300f)) }
        }
    }.graphicsLayer { translationX = offset.value.x; translationY = offset.value.y }
}

private class SpotlightHolder {
    var center: Offset = Offset.Zero
}

/** 06 Spotlight: a soft light follows the finger across the element while touched (draw-phase only, zero recomposition). */
fun Modifier.touchSpotlight(color: Color = Color.White, radius: Dp = 150.dp, intensity: Float = 0.14f): Modifier = composed {
    val holder = remember { SpotlightHolder() }
    val alpha = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val r = with(LocalDensity.current) { radius.toPx() }
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            holder.center = down.position
            scope.launch { alpha.animateTo(1f, tween(160)) }
            do {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                e.changes.firstOrNull()?.let { holder.center = it.position }
            } while (e.changes.any { it.pressed })
            scope.launch { alpha.animateTo(0f, tween(240)) }
        }
    }.drawWithContent {
        drawContent()
        val a = alpha.value
        if (a > 0.01f) {
            drawRect(Brush.radialGradient(listOf(color.copy(alpha = intensity * a), Color.Transparent), center = holder.center, radius = r))
        }
    }
}

/** 03 Number counter: every digit rolls up or down to its new value. Digits line up from the right. */
@Composable
fun AnimatedNumber(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    color: Color = Color.Unspecified,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        text.forEachIndexed { i, ch ->
            key(text.length - i) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val up = (targetState.digitToIntOrNull() ?: 0) >= (initialState.digitToIntOrNull() ?: 0)
                        (slideInVertically(spring(stiffness = 450f)) { if (up) it else -it } + fadeIn(tw(180))) togetherWith
                            (slideOutVertically(spring(stiffness = 450f)) { if (up) -it else it } + fadeOut(tw(120))) using
                            SizeTransform(clip = false)
                    },
                    label = "digit",
                ) { c ->
                    Text(c.toString(), style = style, fontSize = fontSize, fontWeight = fontWeight, color = color, maxLines = 1)
                }
            }
        }
    }
}

/** 07 Icon morphing: the old icon shrinks and turns away while the new one turns in. */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun MorphIcon(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    AnimatedContent(
        targetState = icon,
        transitionSpec = {
            (fadeIn(tw(220, 80)) + scaleIn(spring(dampingRatio = 0.6f, stiffness = 380f), initialScale = 0.3f)) togetherWith
                (fadeOut(tw(120)) + scaleOut(tw(160), targetScale = 0.3f))
        },
        label = "morph",
    ) { target ->
        val turn by transition.animateFloat(transitionSpec = { tween(260) }, label = "turn") {
            if (it == EnterExitState.Visible) 0f else -90f
        }
        Icon(target, contentDescription, modifier.graphicsLayer { rotationZ = turn }, tint = tint)
    }
}

/** 08 Expanding button: a round icon button that grows to show its label while [expanded]. */
@Composable
fun ExpandingButton(
    icon: ImageVector,
    label: String,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(animatedColor(container))
            .pressClickable(pressedScale = 0.92f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .animateContentSize(spring(dampingRatio = 0.75f, stiffness = 400f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label, Modifier.size(22.dp), tint = content)
        AnimatedVisibility(
            visible = expanded,
            enter = expandHorizontally(spring(stiffness = 400f)) + fadeIn(tw(200, 60)),
            exit = shrinkHorizontally(spring(stiffness = 500f)) + fadeOut(tw(120)),
        ) {
            Text(label, Modifier.padding(start = 8.dp), maxLines = 1, color = content, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

/** 10 Animated sorting: when this item's place in a column changes, it glides there from the old place. */
fun Modifier.animatePlacement(): Modifier = composed {
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf<IntOffset?>(null) }
    var anim by remember { mutableStateOf<Animatable<IntOffset, AnimationVector2D>?>(null) }
    onPlaced { target = it.positionInParent().let { p -> IntOffset(p.x.toInt(), p.y.toInt()) } }
        .offset {
            val t = target ?: return@offset IntOffset.Zero
            val a = anim ?: Animatable(t, IntOffset.VectorConverter).also { anim = it }
            if (a.targetValue != t) scope.launch { a.animateTo(t, spring(dampingRatio = 0.8f, stiffness = 380f)) }
            a.value - t
        }
}

/**
 * 10 + 11 A column whose rows can be dragged to a new place; the other rows glide out of the way.
 * Changing [items] from outside (sort, undo) glides the rows too. [itemContent] gets a `handle` modifier:
 * a finger dragging whatever carries it moves the row.
 */
@Composable
fun <T> ReorderableColumn(
    items: List<T>,
    itemKey: (T) -> Any,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = 10.dp,
    onDragEnd: () -> Unit = {},
    itemContent: @Composable (item: T, index: Int, handle: Modifier, dragging: Boolean) -> Unit,
) {
    val heights = remember { mutableStateMapOf<Any, Int>() }
    var draggedKey by remember { mutableStateOf<Any?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var release by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val spacingPx = with(LocalDensity.current) { spacing.toPx() }
    val latest by rememberUpdatedState(items)
    val latestMove by rememberUpdatedState(onMove)
    val latestEnd by rememberUpdatedState(onDragEnd)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing)) {
        items.forEachIndexed { index, item ->
            val k = itemKey(item)
            key(k) {
                val dragging = draggedKey == k
                val lift by animateFloatAsState(if (dragging) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "lift")
                val handle = Modifier.pointerInput(k) {
                    detectDragGestures(
                        onDragStart = { release?.cancel(); draggedKey = k; dragOffset = 0f },
                        onDragEnd = {
                            latestEnd()
                            release = scope.launch {
                                animate(dragOffset, 0f, animationSpec = spring(dampingRatio = 0.75f, stiffness = 500f)) { v, _ -> dragOffset = v }
                                draggedKey = null
                            }
                        },
                        onDragCancel = {
                            release = scope.launch {
                                animate(dragOffset, 0f, animationSpec = spring(dampingRatio = 0.75f, stiffness = 500f)) { v, _ -> dragOffset = v }
                                draggedKey = null
                            }
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            dragOffset += amount.y
                            val list = latest
                            val i = list.indexOfFirst { itemKey(it) == k }
                            if (i < 0) return@detectDragGestures
                            if (dragOffset > 0 && i < list.lastIndex) {
                                val step = (heights[itemKey(list[i + 1])] ?: 0) + spacingPx
                                if (step > spacingPx && dragOffset > step / 2f) { latestMove(i, i + 1); dragOffset -= step }
                            } else if (dragOffset < 0 && i > 0) {
                                val step = (heights[itemKey(list[i - 1])] ?: 0) + spacingPx
                                if (step > spacingPx && dragOffset < -step / 2f) { latestMove(i, i - 1); dragOffset += step }
                            }
                        },
                    )
                }
                Column(
                    Modifier
                        .zIndex(if (dragging) 1f else 0f)
                        .onSizeChanged { heights[k] = it.height }
                        .then(
                            if (dragging) Modifier.graphicsLayer {
                                translationY = dragOffset
                                scaleX = 1f + 0.03f * lift; scaleY = 1f + 0.03f * lift
                                shadowElevation = 16.dp.toPx() * lift
                            } else Modifier.animatePlacement(),
                        ),
                ) { itemContent(item, index, handle, dragging) }
            }
        }
    }
}
