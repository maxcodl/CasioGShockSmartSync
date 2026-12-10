package org.avmedia.gshockGoogleSync.ui.others

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer

/** What the drawn watch is doing. */
enum class WatchScript {
    /** The time screen; the Bluetooth icon is solid when [GbdWatch]'s `connected` is true. */
    IDLE,

    /** Hold DISP for 3 s, then the Bluetooth icon blinks. */
    HOLD_HINT,

    /** The whole pairing: hold DISP, scroll to PAIRING with MODE, START turns it on, LAP runs Actions. */
    GUIDE,
}

/** Width over height of the drawing. */
const val GBD_WATCH_RATIO = 320f / 480f

/** Seconds in one loop of the script's animation. */
fun loopSeconds(script: WatchScript): Float = when (script) {
    WatchScript.IDLE -> 1f
    WatchScript.HOLD_HINT -> 5.5f
    WatchScript.GUIDE -> 13f
}

/** Which instruction (1..4) the pairing demo is on at [t] seconds. */
fun guideStep(t: Float): Int = when {
    t < 4.5f -> 1
    t < 7f -> 2
    t < 10f -> 3
    else -> 4
}

/** The seconds into the script's loop. Read it in a draw or `derivedStateOf`, not in composition, so the page does not redraw every frame. */
@Composable
fun rememberWatchClock(script: WatchScript): State<Float> =
    rememberInfiniteTransition(label = "watch clock").animateFloat(
        initialValue = 0f,
        targetValue = loopSeconds(script),
        animationSpec = infiniteRepeatable(tween((loopSeconds(script) * 1000).toInt(), easing = LinearEasing)),
        label = "watch seconds",
    )

private enum class Screen { TIME, MENU, PAIR, CONNECTED }

private class Scene(
    val screen: Screen = Screen.TIME,
    val row: Int = 0,
    val btBlink: Boolean = false,
    val btSolid: Boolean = false,
    val disp: Float = 0f,
    val mode: Float = 0f,
    val start: Float = 0f,
    val lap: Float = 0f,
    val hold: Float = 0f,
)

/** 0..1: the button is down between [a] and [b] seconds, with a short ease at both ends. */
private fun press(t: Float, a: Float, b: Float): Float = (minOf(t - a, b - t) / 0.12f).coerceIn(0f, 1f)

private fun sceneAt(script: WatchScript, t: Float, connected: Boolean): Scene = when (script) {
    WatchScript.IDLE -> Scene(btSolid = connected)
    WatchScript.HOLD_HINT -> Scene(
        disp = press(t, 1f, 4f), hold = ((t - 1f) / 3f).coerceIn(0f, 1f), btBlink = t > 4f,
    )
    WatchScript.GUIDE -> Scene(
        screen = when {
            t < 4f -> Screen.TIME
            t < 7.15f -> Screen.MENU
            t < 10f -> Screen.PAIR
            else -> Screen.CONNECTED
        },
        row = when {
            t < 5.15f -> 0
            t < 6.15f -> 1
            else -> 2
        },
        btBlink = t in 7.15f..10f,
        btSolid = t >= 10f,
        disp = press(t, 1f, 4f),
        hold = if (t in 1f..4f) (t - 1f) / 3f else 0f,
        mode = maxOf(press(t, 5f, 5.3f), press(t, 6f, 6.3f)),
        start = press(t, 7f, 7.3f),
        lap = press(t, 11f, 11.3f),
    )
}

// The LCD is a fixed memory-in-pixel panel, so its colours do not follow the theme.
private val CRYSTAL = Color(0xFF0A0A0C)
private val LCD_BG = Color(0xFF141517)
private val LCD_FG = Color(0xFFE0E0E5)
private val LCD_DIM = Color(0xFF2A2D2B)
private val LCD_INK_DIM = Color(0xFFC2C2C7)

/** The outlines of the drawing, in a 320 x 480 space. */
private class WatchPaths {
    private fun p(d: String): Path = PathParser().parsePathString(d).toPath()
    val topStrap = p("M98 14 C142 10, 178 10, 222 14 Q236 16 242 28 L256 64 H64 L78 28 Q84 16 98 14 Z")
    val botStrap = p("M64 416 H256 L242 452 Q236 464 222 466 C178 470, 142 470, 98 466 Q84 464 78 452 Z")
    val mainCase = p("M68 64 H252 L262 88 Q272 98 272 114 L280 134 L302 174 Q310 182 310 192 V208 L302 212 V246 L310 250 V266 Q310 276 302 284 L280 324 L272 344 Q272 360 262 372 L252 416 H68 L58 372 Q48 360 48 344 L40 324 L18 284 Q10 276 10 266 V250 L18 246 V212 L10 208 V192 Q10 182 18 174 L40 134 L48 114 Q48 98 58 88 Z")
    val bezel = p("M98 97 H222 Q241 97 255 110 L287 149 Q297 162 297 181 V277 Q297 296 287 309 L255 348 Q241 361 222 361 H98 Q79 361 65 348 L33 309 Q23 296 23 277 V181 Q23 162 33 149 L65 110 Q79 97 98 97 Z")
    val crystal = p("M107 136 H213 Q225 136 234 145 L252 167 Q259 177 259 190 V268 Q259 281 252 291 L234 313 Q225 322 213 322 H107 Q95 322 86 313 L68 291 Q61 281 61 268 V190 Q61 177 68 167 L86 145 Q95 136 107 136 Z")
    val lcdPanel = p("M107 166 H213 L233 186 V278 L213 296 H107 L87 278 V186 Z")
    val chin = p("M100 315 H220 Q230 315 235 325 L253 379 Q256 391 244 393 H76 Q64 391 67 379 L85 325 Q90 315 100 315 Z")
    val lightPocket = p("M114 351 H206 L216 377 Q218 383 210 383 H110 Q102 383 104 377 Z")
    val bluetooth = p("M103.5 173.5 L108.5 178.5 L106 181 V171 L108.5 173.5 L103.5 178.5")
    val timeDigits = p(
        "M98 259 H104 V265 H100.5 V269 H98 Z M100.5 261 V263 H102 V261 Z " +
            "M112 253 H116 V275 H112 V257 H109.5 V254.5 Z " +
            "M123 253 H134 Q136 253 136 255 V273 Q136 275 134 275 H123 Q121 275 121 273 V255 Q121 253 123 253 Z M125 257 V271 H132 V257 Z " +
            "M148 253 H162 V257 H152 V262 H160 Q162 262 162 264 V273 Q162 275 160 275 H148 V271 H158 V266 H148 Z " +
            "M168 253 H179 Q181 253 181 255 V262 Q181 263.5 179.5 264 Q181 264.5 181 266 V273 Q181 275 179 275 H168 Q166 275 166 273 V266 Q166 264.5 167.5 264 Q166 263.5 166 262 V255 Q166 253 168 253 Z M170 256.5 V262 H177 V256.5 Z M170 266 V271.5 H177 V266 Z"
    )
}

/**
 * The CASIO GBD-200 drawn as a vector (320 x 480 units): strap, case, octagonal bezel, crystal and the screen with its Bluetooth
 * icon, message pill, MONTHLY tag, six bars and time. The four side buttons sink and glow when pressed, and the pairing demo
 * changes the screen. Body colours follow the Material 3 theme.
 *
 * @param clock seconds into the script's loop from [rememberWatchClock]; null shows the first frame.
 */
@Composable
fun GbdWatch(
    modifier: Modifier = Modifier,
    script: WatchScript = WatchScript.IDLE,
    clock: State<Float>? = null,
    connected: Boolean = false,
) {
    val measurer = rememberTextMeasurer()
    val colors = MaterialTheme.colorScheme
    val paths = remember { WatchPaths() }
    val blink = rememberInfiniteTransition(label = "lcd blink").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "lcd blink value",
    )
    val strap = colors.surfaceContainer
    val groove = colors.surfaceContainerLowest
    val case = colors.surfaceContainerHigh
    val bezel = colors.surfaceContainerHighest
    val outline = colors.outlineVariant
    val accent = colors.primary
    Canvas(modifier.aspectRatio(GBD_WATCH_RATIO)) {
        val scene = sceneAt(script, clock?.value ?: 0f, connected)
        val blinkOn = blink.value < 0.5f
        withTransform({ scale(size.width / 320f, size.height / 480f, pivot = Offset.Zero) }) {
            drawPath(paths.topStrap, strap)
            drawLine(groove, Offset(76f, 34f), Offset(244f, 34f), strokeWidth = 3f)
            drawLine(groove, Offset(70f, 49f), Offset(250f, 49f), strokeWidth = 3f)
            drawPath(paths.botStrap, strap)
            drawLine(groove, Offset(70f, 431f), Offset(250f, 431f), strokeWidth = 3f)
            drawLine(groove, Offset(76f, 446f), Offset(244f, 446f), strokeWidth = 3f)

            drawButtons(scene, accent, case, outline)
            drawPath(paths.mainCase, case)
            drawPath(paths.bezel, bezel)
            drawPath(paths.bezel, outline, style = Stroke(width = 1.5f))
            drawPath(paths.crystal, CRYSTAL)
            drawPath(paths.lcdPanel, LCD_BG)

            val bt = when {
                scene.btSolid || (scene.btBlink && blinkOn) -> LCD_FG
                else -> LCD_DIM
            }
            when (scene.screen) {
                Screen.TIME -> timeScreen(measurer, paths, bt)
                Screen.MENU -> menuScreen(measurer, scene.row)
                Screen.PAIR -> {
                    bluetooth(160f, 214f, 7f, if (scene.btBlink && !blinkOn) LCD_DIM else LCD_FG)
                    text(measurer, "PAIRING", 160f, 254f, 16f, LCD_FG)
                    text(measurer, "ON", 160f, 276f, 15f, LCD_FG)
                }
                Screen.CONNECTED -> {
                    bluetooth(160f, 214f, 7f, LCD_FG)
                    text(measurer, "CONNECTED", 160f, 258f, 13f, LCD_FG)
                }
            }

            // The chin with the light button
            drawPath(paths.chin, case)
            drawPath(paths.chin, outline, style = Stroke(width = 1.5f))
            drawPath(paths.lightPocket, groove)
            drawRoundRect(accent, Offset(132f, 365f), Size(56f, 6f), CornerRadius(3f))
        }
    }
}

/**
 * The four side buttons: DISP (top left), MODE, START (top right), LAP. They sink and glow when pressed, and a slim bar beside
 * DISP fills during the 3-second hold.
 */
private fun DrawScope.drawButtons(s: Scene, accent: Color, case: Color, outline: Color) {
    data class B(val left: Boolean, val y: Float, val down: Float)
    listOf(B(true, 176f, s.disp), B(true, 252f, s.mode), B(false, 176f, s.start), B(false, 252f, s.lap)).forEach { b ->
        val x = if (b.left) 0f else 310f
        val dx = (if (b.left) 1 else -1) * 5f * b.down
        if (b.down > 0f) {
            val c = Offset(if (b.left) 8f else 312f, b.y + 15f)
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.55f * b.down), Color.Transparent), c, 38f), 38f, c)
        }
        drawRoundRect(lerp(outline, accent, b.down), Offset(x + dx, b.y), Size(10f, 30f), CornerRadius(3f))
    }
    if (s.disp > 0f) {
        val track = Offset(-12f, 176f)
        drawRoundRect(outline, track, Size(5f, 30f), CornerRadius(3f))
        val h = 30f * s.hold
        if (h > 0f) drawRoundRect(accent, Offset(track.x, 206f - h), Size(5f, h), CornerRadius(3f))
    }
}

private fun DrawScope.timeScreen(m: TextMeasurer, p: WatchPaths, bt: Color) {
    // Top row: Bluetooth, the message pill with its tail, the MONTHLY tag
    drawPath(p.bluetooth, bt, style = Stroke(width = 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawRoundRect(LCD_FG, Offset(114f, 171f), Size(15f, 8.5f), CornerRadius(1.5f))
    drawPath(Path().apply { moveTo(116f, 179.5f); lineTo(119.5f, 179.5f); lineTo(116f, 182.5f); close() }, LCD_FG)
    text(m, "10", 121.5f, 175.3f, 7f, LCD_BG)
    drawRoundRect(LCD_FG, Offset(167f, 170f), Size(48f, 10.5f), CornerRadius(2f))
    text(m, "MONTHLY", 191f, 175.3f, 7.5f, LCD_BG)
    // The month's distance
    text(m, "89.76", 160f, 189f, 12f, LCD_FG)
    text(m, "km", 200f, 191f, 8.5f, LCD_FG)
    // The 0..100 % axis with ticks, and six bars whose tops are dithered
    text(m, "100", 95f, 202f, 6.5f, LCD_INK_DIM)
    text(m, "0%", 98f, 229f, 6.5f, LCD_INK_DIM)
    for (i in 0 until 6) {
        val y = 203f + i * 5.5f
        drawLine(LCD_INK_DIM, Offset(108f, y), Offset(111f, y), strokeWidth = 1.1f)
        drawLine(LCD_INK_DIM, Offset(214f, y), Offset(218f, y), strokeWidth = 1.1f)
    }
    val dither = floatArrayOf(6f, 8f, 6f, 5f, 6f, 4f)
    for (i in 0 until 6) {
        val x = 115f + i * 16.5f
        drawRect(LCD_FG, Offset(x, 202f), Size(12.5f, 29f))
        // A checkerboard of 1-unit cells over the top of the bar
        var yy = 0
        while (yy < dither[i]) {
            var xx = if (yy % 2 == 0) 0 else 1
            while (xx < 12) { drawRect(LCD_BG, Offset(x + xx, 202f + yy), Size(1f, 1f)); xx += 2 }
            yy++
        }
        text(m, (i + 1).toString(), x + 6f, 238.5f, 7.5f, LCD_INK_DIM)
    }
    drawLine(LCD_INK_DIM, Offset(94f, 246f), Offset(195f, 246f), strokeWidth = 1f)
    drawRect(LCD_FG, Offset(197f, 244.5f), Size(13f, 2.8f))
    drawLine(LCD_INK_DIM, Offset(212f, 246f), Offset(225f, 246f), strokeWidth = 1f)
    // The time (the picture's 10:58), then today's date
    drawPath(p.timeDigits, LCD_FG)
    drawRect(LCD_FG, Offset(140.5f, 258.5f), Size(3.5f, 3.5f))
    drawRect(LCD_FG, Offset(140.5f, 267f), Size(3.5f, 3.5f))
    val date = java.time.LocalDate.now()
    text(m, "${date.monthValue}/${date.dayOfMonth}", 206f, 258.5f, 10.5f, LCD_FG)
    text(m, date.dayOfWeek.name.take(3), 206f, 271.5f, 10.5f, LCD_FG)
    // The bottom row of mode marks
    text(m, "SNZ", 127f, 286f, 7.5f, LCD_INK_DIM)
    text(m, "D)))", 150f, 286f, 7.5f, LCD_INK_DIM)
    text(m, "VIB", 183f, 286f, 7.5f, LCD_INK_DIM)
    text(m, "LT", 200f, 286f, 7.5f, LCD_INK_DIM)
}

private fun DrawScope.menuScreen(m: TextMeasurer, selected: Int) {
    drawRect(LCD_FG, Offset(95f, 172f), Size(130f, 16f))
    text(m, "MENU", 160f, 180f, 11f, LCD_BG, spacing = 1.5f)
    listOf("ALARM", "TIMER", "PAIRING").forEachIndexed { i, label ->
        val y = 194f + i * 31f
        val on = i == selected
        if (on) drawRoundRect(LCD_FG, Offset(95f, y), Size(130f, 27f), CornerRadius(4f))
        text(m, label, 160f, y + 13.5f, 15f, if (on) LCD_BG else LCD_FG)
    }
}

private fun DrawScope.bluetooth(cx: Float, cy: Float, s: Float, color: Color) {
    // The rune, 8 units tall at s = 1, centred on (cx, cy)
    val p = Path().apply {
        fun pt(x: Float, y: Float) = Offset(cx + x * s, cy + y * s)
        moveTo(pt(-2f, -2f).x, pt(-2f, -2f).y); lineTo(pt(2f, 2f).x, pt(2f, 2f).y); lineTo(pt(0f, 4f).x, pt(0f, 4f).y)
        lineTo(pt(0f, -4f).x, pt(0f, -4f).y); lineTo(pt(2f, -2f).x, pt(2f, -2f).y); lineTo(pt(-2f, 2f).x, pt(-2f, 2f).y)
    }
    drawPath(p, color, style = Stroke(2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Centred text; [size] is in drawing units. */
private fun DrawScope.text(m: TextMeasurer, s: String, cx: Float, cy: Float, size: Float, color: Color, spacing: Float = 0f) {
    val style = TextStyle(
        color = color, fontSize = size.toSp(), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
        letterSpacing = spacing.toSp(),
    )
    val layout = m.measure(s, style)
    drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f))
}
