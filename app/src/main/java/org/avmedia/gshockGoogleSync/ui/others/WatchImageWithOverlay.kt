package org.avmedia.gshockGoogleSync.ui.others

import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.avmedia.gshockGoogleSync.R
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WatchImageWithOverlay(
    modifier: Modifier = Modifier,
    imageResId: Int = R.drawable.gbd_200,
    arrowsVerticalPosition: Float = 0.55f
) {
    var isAnimating by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(5000)
        isAnimating = false
    }

    val infiniteTransition = rememberInfiniteTransition(label = "arrow fade")
    val arrowAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isAnimating) 0.3f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arrow opacity"
    )

    val glow = MaterialTheme.colorScheme.primary
    val spots = buttonSpots(imageResId)
    val painter = painterResource(id = imageResId)
    // The GBD-200 is drawn, and its demo runs the four steps in turn; the others keep their picture.
    val drawn = imageResId == R.drawable.gbd_200
    val clock = rememberWatchClock(WatchScript.GUIDE)
    val step by remember { androidx.compose.runtime.derivedStateOf { guideStep(clock.value) } }
    Column(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val topPad = 72.dp
            val bottomPad = 8.dp
            val availW = maxWidth * 0.68f
            val availH = maxHeight - topPad - bottomPad
            val intrinsic = painter.intrinsicSize
            val ratio = if (drawn) 1f / GBD_WATCH_RATIO
                else if (intrinsic.width > 0f && intrinsic.height > 0f) intrinsic.height / intrinsic.width else 1.5f
            val drawnW = minOf(availW, availH / ratio)
            val drawnH = drawnW * ratio
            val imgLeft = (maxWidth - drawnW) / 2
            val imgTop = topPad + (availH - drawnH) / 2

            // A soft glow behind the watch gives it depth on the dark background.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                            radius = 700f
                        )
                    )
            )
            if (drawn) {
                GbdWatch(
                    Modifier.offset(x = imgLeft, y = imgTop).size(drawnW, drawnH),
                    WatchScript.GUIDE, clock, connecting = ConnectingLook.POSITIVE,
                )
            } else Image(
                painter = painter,
                contentDescription = "Watch Image",
                modifier = Modifier
                    .offset(x = imgLeft, y = imgTop)
                    .size(drawnW, drawnH),
                contentScale = ContentScale.Fit
            )
            // Numbered arrows that point at the buttons; the numbers match the steps below.
            spots.pointers.forEach { p ->
                ButtonPointer(
                    number = p.number,
                    pointsRight = p.fromLeft,
                    // The drawn watch lights the arrow of the step it is on; a picture only pulses the first.
                    alpha = if (drawn) (if (p.number == step) 1f else 0.3f) else if (p.number == 1) arrowAlpha else 1f,
                    tipX = imgLeft + drawnW * (if (p.fromLeft) spots.leftX else spots.rightX),
                    tipY = imgTop + drawnH * p.y
                )
            }
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 104.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (imageResId == R.drawable.gbd_200) {
                    // The GBD-200 pairs from its own menu: hold DISP, scroll to PAIRING with MODE, switch it on with START.
                    InstructionRow(number = 1, text = stringResource(R.string.gbd_200_pair_step_1), active = step == 1)
                    InstructionRow(number = 2, text = stringResource(R.string.gbd_200_pair_step_2), active = step == 2)
                    InstructionRow(number = 3, text = stringResource(R.string.gbd_200_pair_step_3), active = step == 3)
                    InstructionRow(number = 4, text = stringResource(R.string.gbd_200_actions_step), active = step == 4)
                } else {
                    InstructionRow(
                        number = 1,
                        text = stringResource(R.string.press_and_hold_for_3_seconds).replace("\n", " "),
                    )
                    InstructionRow(
                        number = 2,
                        text = stringResource(R.string.short_press_to_run_actions).replace("\n", " "),
                    )
                }
            }
        }
    }
}

/** Where the connect (left) and Actions (right) buttons sit on a watch picture, as fractions of the picture. */
private data class Pointer(val number: Int, val fromLeft: Boolean, val y: Float)

private data class ButtonSpots(val leftX: Float, val rightX: Float, val pointers: List<Pointer>)

private fun buttonSpots(imageResId: Int): ButtonSpots =
    if (imageResId == R.drawable.gbd_200) {
        // Top buttons (DISP left, START right) sit higher than the bottom ones (MODE left, LAP right).
        ButtonSpots(
            leftX = 0.06f, rightX = 0.94f,
            pointers = listOf(
                Pointer(1, fromLeft = true, y = 0.319f),   // DISP
                Pointer(2, fromLeft = true, y = 0.635f),   // MODE
                Pointer(3, fromLeft = false, y = 0.319f),  // START
                Pointer(4, fromLeft = false, y = 0.635f),  // LAP: runs Actions
            ),
        )
    } else {
        ButtonSpots(
            leftX = 0.04f, rightX = 0.96f,
            pointers = listOf(Pointer(1, fromLeft = true, y = 0.55f), Pointer(2, fromLeft = false, y = 0.55f)),
        )
    }

/** A pulsing arrow whose tip touches a watch button, with the step number above it. */
@Composable
private fun BoxScope.ButtonPointer(number: Int, pointsRight: Boolean, alpha: Float, tipX: Dp, tipY: Dp) {
    val arrowSize = 34.dp
    val color = MaterialTheme.colorScheme.primary.copy(alpha = alpha)
    // The arrow sits outside the button, its tip at (tipX, tipY); the number badge is on the arrow's far side.
    val badge = 24.dp
    val gap = 4.dp
    val rowWidth = badge + gap + arrowSize
    val left = if (pointsRight) tipX - rowWidth + 4.dp else tipX - 4.dp
    Row(
        modifier = Modifier.offset(x = left, y = tipY - arrowSize / 2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        if (pointsRight) NumberBadge(number, badge)
        Icon(
            if (pointsRight) Sym.ArrowForward else Sym.ArrowBack,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(arrowSize)
        )
        if (!pointsRight) NumberBadge(number, badge)
    }
}

@Composable
private fun NumberBadge(number: Int, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** One watch-button step: its number, then the sentence. */
@Composable
private fun InstructionRow(number: Int, text: String, active: Boolean = true) {
    Row(
        modifier = Modifier.alpha(if (active) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        NumberBadge(number, 36.dp)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private val REMINDER_BLOCK_HEIGHT = 80.dp

@Composable
fun WatchImageWithOverlayAlwaysConnected(
    modifier: Modifier = Modifier,
    imageResId: Int = R.drawable.gbd_200,
    instructionResId: Int = R.string.find_phone_instruction,
) {
    BoxWithConstraints(modifier = modifier) {
        val painter = painterResource(id = imageResId)

        // The picture is drawn centred ("Fit"), so its top edge depends on its proportions.
        // Work it out, so the reminder can sit directly above it without moving the picture.
        val intrinsic = painter.intrinsicSize
        val drawnHeight: Dp =
            if (intrinsic.width > 0f && intrinsic.height > 0f) {
                minOf(maxHeight.value, maxWidth.value * intrinsic.height / intrinsic.width).dp
            } else {
                maxHeight
            }
        val pictureTop = (maxHeight - drawnHeight) / 2

        // Background watch image, exactly as before
        Image(
            painter = painter,
            contentDescription = "Watch Image",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )

        // Reminder, bottom-aligned in a block that ends where the picture starts
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(REMINDER_BLOCK_HEIGHT)
                .offset(y = pictureTop - REMINDER_BLOCK_HEIGHT)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Text(
                text = stringResource(instructionResId),
                color = Color.Red,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                lineHeight = 24.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun OverlayText(
    text: String,
    alignment: Alignment,
    verticalOffset: Dp,
    horizontalPadding: Dp
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = if (alignment == Alignment.BottomStart) horizontalPadding else 0.dp,
                end = if (alignment == Alignment.BottomEnd) horizontalPadding else 0.dp,
                bottom = verticalOffset
            ),
        contentAlignment = alignment
    ) {
        Text(
            text = text,
            color = Color.Red,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
fun ArrowsOverlay(arrowAlpha: Float, arrowsVerticalPosition: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val strokeWidth = 20f

        // Left arrow
        drawArrow(
            startX = size.width * 0.03f,
            startY = size.height * arrowsVerticalPosition,
            endX = size.width * 0.10f,
            endY = size.height * arrowsVerticalPosition,
            arrowAlpha = arrowAlpha,
            strokeWidth = strokeWidth,
            isLeft = true
        )

        // Right arrow
        drawArrow(
            startX = size.width * 0.97f,
            startY = size.height * arrowsVerticalPosition,
            endX = size.width * 0.90f,
            endY = size.height * arrowsVerticalPosition,
            arrowAlpha = arrowAlpha,
            strokeWidth = strokeWidth,
            isLeft = false
        )
    }
}

fun DrawScope.drawArrow(
    startX: Float,
    startY: Float,
    endX: Float,
    endY: Float,
    arrowAlpha: Float,
    strokeWidth: Float,
    isLeft: Boolean
) {
    val arrowPath = Path().apply {
        moveTo(startX, startY)
        lineTo(endX, endY)

        val arrowLength = 20f
        val angle = 40f
        val angleRad = Math.toRadians(angle.toDouble())
        val perpOffset = strokeWidth / 2f

        val x1 =
            if (isLeft) endX - arrowLength * cos(angleRad).toFloat() else endX + arrowLength * cos(
                angleRad
            ).toFloat()
        val y1 = endY - arrowLength * sin(angleRad).toFloat() - perpOffset
        val x2 =
            if (isLeft) endX - arrowLength * cos(angleRad).toFloat() else endX + arrowLength * cos(
                angleRad
            ).toFloat()
        val y2 = endY + arrowLength * sin(angleRad).toFloat() + perpOffset

        moveTo(endX, endY)
        lineTo(x1, y1)
        moveTo(endX, endY)
        lineTo(x2, y2)
    }

    drawPath(
        path = arrowPath,
        color = Color.Red.copy(alpha = arrowAlpha),
        style = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round
        )
    )
}