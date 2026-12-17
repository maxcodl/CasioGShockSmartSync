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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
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

// The watch itself, as in the supplied artwork.
private val STRAP = Color(0xFF18181C)
private val STRAP_CAP = Color(0xFF121215)
private val GROOVE = Color(0xFF0F0F12)
private val CASE = Color(0xFF212126)
private val BEZEL = Color(0xFF2E2E35)
private val RECESS = Color(0xFF17171B)
private val CHIN = Color(0xFF24242A)
private val BUTTON = Color(0xFF3A3A42)
private val LIGHT_BUTTON = Color(0xFF8C8C94)

// The LCD is a fixed memory-in-pixel panel, so its colours do not follow the theme.
private val CRYSTAL = Color(0xFF0A0A0C)
private val LCD_BG = Color(0xFF141517)
private val LCD_FG = Color(0xFFE0E0E5)
private val LCD_DIM = Color(0xFF2A2D2B)
private val LCD_INK_DIM = Color(0xFFC2C2C7)
private val LCD_ICON = Color(0xFFC6C6CC)

// The printed names on the case
private val BRAND_DIM = Color(0xFF9DA1A8)
private val BRAND_LIGHT = Color(0xFFC8CCD4)

/** The outlines of the drawing, in a 320 x 480 space. */
private class WatchPaths {
    private fun p(d: String): Path = PathParser().parsePathString(d).toPath()
    val topStrap = p("M100 14 C142 10, 178 10, 220 14 Q233 16 239 28 L250 62 H70 L81 28 Q87 16 100 14 Z")
    val topCap = p("M76 62 H244 L248 70 H72 Z")
    val botStrap = p("M70 418 H250 L239 452 Q233 464 220 466 C178 470, 142 470, 100 466 Q87 464 81 452 Z")
    val botCap = p("M72 410 H248 L244 418 H76 Z")
    val mainCase = p("M68 70 H252 L262 92 Q272 102 272 118 L280 136 L300 174 Q306 182 306 192 V208 L298 213 V245 L306 250 V266 Q306 276 300 284 L280 322 L272 340 Q272 356 262 368 L252 410 H68 L58 368 Q48 356 48 340 L40 322 L20 284 Q14 276 14 266 V250 L22 245 V213 L14 208 V192 Q14 182 20 174 L40 136 L48 118 Q48 102 58 92 Z")
    val recess = p("M104 128 H216 Q229 128 239 138 L259 162 Q267 173 267 187 V271 Q267 285 259 296 L239 320 Q229 330 216 330 H104 Q91 330 81 320 L61 296 Q53 285 53 271 V187 Q53 173 61 162 L81 138 Q91 128 104 128 Z")
    val bezel = p("M98 97 H222 Q241 97 255 110 L287 149 Q297 162 297 181 V277 Q297 296 287 309 L255 348 Q241 361 222 361 H98 Q79 361 65 348 L33 309 Q23 296 23 277 V181 Q23 162 33 149 L65 110 Q79 97 98 97 Z")
    val crystal = p("M107 136 H213 Q225 136 234 145 L252 167 Q259 177 259 190 V268 Q259 281 252 291 L234 313 Q225 322 213 322 H107 Q95 322 86 313 L68 291 Q61 281 61 268 V190 Q61 177 68 167 L86 145 Q95 136 107 136 Z")
    val lcdPanel = p("M107 166 H213 L233 186 V278 L213 296 H107 L87 278 V186 Z")
    val chin = p("M100 315 H220 Q230 315 235 325 L253 379 Q256 391 244 393 H76 Q64 391 67 379 L85 325 Q90 315 100 315 Z")
    val lightPocket = p("M114 351 H206 L216 377 Q218 383 210 383 H110 Q102 383 104 377 Z")
    val bluetooth = p("M103.5 173.5 L108.5 178.5 L106 181 V171 L108.5 173.5 L103.5 178.5")

    // The time screen's footer marks: alarm, mute and VIB
    val alarmDome = p("M126 282.5 H129 L131 284.5 V287.5 L129 289.5 H126 Z")
    val alarmWaves = p("M132.5 283 L134 284.5 V287.5 L132.5 289 M135.5 283 L137 284.5 V287.5 L135.5 289")
    val alarmWaveOuter = p("M138.5 283 L140 284.5 V287.5 L138.5 289")
    val muteHead = p("M148 287.5 H151.5 V289.5 H148 Z")
    val muteStem = p("M151 288 V282.5 H152.5 L155 285 V286.5 M149 282.5 L154.5 290")
    val vibZigzags = p(
        "M163 282.2 L164.5 281 L166 282.2 L167.5 281 L169 282.2 L170.5 281 L172 282.2 L173.5 281 L175 282.2 L176.5 281 L178 282.2 " +
            "M163 290.8 L164.5 289.6 L166 290.8 L167.5 289.6 L169 290.8 L170.5 289.6 L172 290.8 L173.5 289.6 L175 290.8 L176.5 289.6 L178 290.8"
    )
    val vibLetters = p("M163.5 283.8 L165.5 288.2 L167.5 283.8 M170.5 283.8 V288.2 M173.5 283.8 H177 V285.8 H173.5 M173.5 285.8 H177.5 V288.2 H173.5 V283.8")

    // The dual time screen's mute note
    val dualNote = p("M146.5 289 V283.5 L149.5 285 M142.5 284 L149.8 290.2")
}

/**
 * The CASIO GBD-200 drawn as a vector (320 x 480 units): strap, case, octagonal bezel with G-SHOCK / CASIO / WR20BAR /
 * PROTECTION lettering, crystal and the live screen. The four side buttons sink and glow when pressed, and the pairing demo
 * changes the screen. Only the press highlight follows the Material 3 theme.
 *
 * @param clock seconds into the script's loop from [rememberWatchClock]; null shows the first frame.
 */
@Composable
fun GbdWatch(
    modifier: Modifier = Modifier,
    script: WatchScript = WatchScript.IDLE,
    clock: State<Float>? = null,
    connected: Boolean = false,
    screen: GbdScreen? = null,
) {
    val measurer = rememberTextMeasurer()
    // The live time on the watch screen, ticking each second.
    val now by androidx.compose.runtime.produceState(java.time.LocalDateTime.now()) {
        while (true) {
            kotlinx.coroutines.delay(1000L - System.currentTimeMillis() % 1000L)
            value = java.time.LocalDateTime.now()
        }
    }
    val paths = remember { WatchPaths() }
    val blink = rememberInfiniteTransition(label = "lcd blink").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "lcd blink value",
    )
    // Only the press highlight follows the theme; the watch itself is the fixed dark G-SHOCK.
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier.aspectRatio(GBD_WATCH_RATIO)) {
        val scene = sceneAt(script, clock?.value ?: 0f, connected)
        val blinkOn = blink.value < 0.5f
        withTransform({ scale(size.width / 320f, size.height / 480f, pivot = Offset.Zero) }) {
            drawPath(paths.topStrap, STRAP)
            drawLine(GROOVE, Offset(79f, 33f), Offset(241f, 33f), strokeWidth = 3.5f)
            drawLine(GROOVE, Offset(74f, 47f), Offset(246f, 47f), strokeWidth = 3.5f)
            drawPath(paths.topCap, STRAP_CAP)
            drawPath(paths.botStrap, STRAP)
            drawLine(GROOVE, Offset(74f, 433f), Offset(246f, 433f), strokeWidth = 3.5f)
            drawLine(GROOVE, Offset(79f, 447f), Offset(241f, 447f), strokeWidth = 3.5f)
            drawPath(paths.botCap, STRAP_CAP)

            drawButtons(scene, accent)
            drawPath(paths.mainCase, CASE)
            drawPath(paths.bezel, BEZEL)
            drawPath(paths.recess, RECESS)
            drawPath(paths.crystal, CRYSTAL)
            drawPath(paths.lcdPanel, LCD_BG)

            val bt = when {
                scene.btSolid || (scene.btBlink && blinkOn) -> LCD_FG
                else -> LCD_DIM
            }
            if (screen != null) svgScreen(measurer, paths, if (connected) LCD_FG else LCD_DIM, screen, now) else when (scene.screen) {
                Screen.TIME -> svgScreen(measurer, paths, bt, GbdScreen.TIME, now)
                Screen.MENU -> menuScreen(measurer, paths, bt, scene.row, now)
                // While pairing the watch flashes its G-SHOCK splash, light and dark in turn.
                Screen.PAIR -> splashScreen(measurer, paths, if (blinkOn) SPLASH_POSITIVE else SPLASH_NEGATIVE)
                Screen.CONNECTED -> {
                    bluetooth(160f, 214f, 7f, LCD_FG)
                    text(measurer, "CONNECTED", 160f, 258f, 13f, LCD_FG)
                }
            }

            // The chin with the light button
            drawPath(paths.chin, CHIN)
            drawPath(paths.lightPocket, STRAP_CAP)
            drawRoundRect(LIGHT_BUTTON, Offset(132f, 365f), Size(56f, 6f), CornerRadius(3f))

            // The printed names: wide, squat letters on the bezel, crystal and chin
            brand(measurer, "G-SHOCK", 117f, 14f, BRAND_DIM, 1.35f, 0.82f, 0.8f)
            brand(measurer, "CASIO", 155f, 9.5f, BRAND_LIGHT, 1.3f, 0.85f, 1.1f)
            brand(measurer, "WR20BAR", 308f, 8.5f, BRAND_LIGHT, 1.28f, 0.85f, 0.6f)
            brand(measurer, "PROTECTION", 336f, 10.5f, BRAND_DIM, 1.3f, 0.82f, 0.6f)
        }
    }
}

/**
 * The four angled side buttons: DISP (top left), MODE, START (top right), LAP. Each sinks towards the case and glows when
 * pressed, and a slim bar beside DISP fills during the 3-second hold.
 */
private fun DrawScope.drawButtons(s: Scene, accent: Color) {
    // centre x, centre y, tilt in degrees, press 0..1
    data class B(val cx: Float, val cy: Float, val tilt: Float, val down: Float)
    listOf(
        B(27f, 153f, 28f, s.disp), B(27f, 305f, -28f, s.mode),
        B(293f, 153f, -28f, s.start), B(293f, 305f, 28f, s.lap),
    ).forEach { b ->
        val inward = (if (b.cx < 160f) 1f else -1f) * 4f * b.down
        if (b.down > 0f) {
            val c = Offset(b.cx, b.cy)
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.55f * b.down), Color.Transparent), c, 40f), 40f, c)
        }
        rotate(b.tilt, Offset(b.cx, b.cy)) {
            drawRoundRect(lerp(BUTTON, accent, b.down), Offset(b.cx - 5f + inward, b.cy - 19f), Size(10f, 38f), CornerRadius(3.5f))
        }
    }
    if (s.disp > 0f) {
        val track = Offset(5f, 128f)
        drawRoundRect(BUTTON, track, Size(5f, 50f), CornerRadius(3f))
        val h = 50f * s.hold
        if (h > 0f) drawRoundRect(accent, Offset(track.x, 178f - h), Size(5f, h), CornerRadius(3f))
    }
}

/**
 * The pairing demo's menu: the watch's SETTING list. MODE moves down it: PROFILE, BEEP (page 2), then PAIRING (page 3).
 * [selected] is 0..2 in that order.
 */
private fun DrawScope.menuScreen(m: TextMeasurer, p: WatchPaths, bt: Color, selected: Int, now: java.time.LocalDateTime) {
    if (selected < 2) settingPage(m, p, bt, 2, selected, now) else settingPage(m, p, bt, 3, 0, now)
}

/** The colours of one splash look: display background, the emblem (ring, banner, badge), and the text and notch on it. */
private data class SplashColors(val bg: Color, val emblem: Color, val onEmblem: Color, val notch: Color, val badgeEdge: Color)

private val SPLASH_POSITIVE = SplashColors(
    bg = Color(0xFFB4B8BE), emblem = Color(0xFF3A3E44), onEmblem = Color(0xFF16181B), notch = Color(0xFF16181B), badgeEdge = Color(0xFF16181B),
)
private val SPLASH_NEGATIVE = SplashColors(
    bg = Color(0xFF0E0F11), emblem = Color(0xFFB9BDC2), onEmblem = Color(0xFFF4F5F7), notch = Color(0xFFF4F5F7), badgeEdge = Color(0xFFF4F5F7),
)

/**
 * The watch's own G-SHOCK splash, shown while it pairs: a ring of short separate dashes, open at 12 o'clock where a
 * down-pointing triangle sits, the wide heavy G-SHOCK wordmark across the middle with nothing behind it, and a shield-shaped
 * SHOCK / RESIST badge below (rounded top, pointed bottom, outlined, lower part dotted). All in the 320 x 480 space,
 * clipped to the display.
 */
private fun DrawScope.splashScreen(m: TextMeasurer, p: WatchPaths, c: SplashColors) {
    clipPath(p.lcdPanel) {
        drawPath(p.lcdPanel, c.bg)
        val centre = Offset(160f, 231f)
        // Dashes every 10 degrees, skipping the gap around the top; colour drifts slightly from cool to warm round the ring.
        for (i in 0 until 36) {
            val deg = i * 10f
            if (deg < 20f || deg > 340f) continue
            val tone = lerp(c.emblem, if (deg < 180f) Color(0xFFA8C8B0) else Color(0xFFD0C4A0), 0.35f)
            withTransform({ rotate(deg, centre) }) {
                drawLine(tone, Offset(160f, 231f - 52f), Offset(160f, 231f - 44f), strokeWidth = 4.2f)
            }
        }
        drawPath(Path().apply { moveTo(151f, 177f); lineTo(169f, 177f); lineTo(160f, 192f); close() }, c.notch)
        splashText(m, "G-SHOCK", 160f, 238f, 21f, 0.4f, 1.2f, 0.92f, c.onEmblem)
        val badge = Path().apply {
            moveTo(138f, 250f); lineTo(182f, 250f); lineTo(182f, 268f); lineTo(160f, 283f); lineTo(138f, 268f); close()
        }
        drawPath(badge, c.bg)
        clipPath(badge) {
            var y = 270f
            while (y < 285f) {
                var x = 136f + if (((y - 270f) / 2f).toInt() % 2 == 0) 0f else 1f
                while (x < 184f) {
                    drawRect(c.badgeEdge, Offset(x, y), Size(0.8f, 0.8f))
                    x += 2f
                }
                y += 2f
            }
        }
        drawPath(badge, c.badgeEdge, style = Stroke(1.8f, join = StrokeJoin.Round))
        splashText(m, "SHOCK", 160f, 259f, 8f, 0.4f, 1.1f, 0.92f, c.onEmblem)
        splashText(m, "RESIST", 160f, 268f, 8f, 0.3f, 1.1f, 0.92f, c.onEmblem)
    }
}

/** Heaviest sans text centred on [cx] at [baseline], stretched by [sx] x [sy] around that point. */
private fun DrawScope.splashText(
    m: TextMeasurer, s: String, cx: Float, baseline: Float, size: Float, spacing: Float, sx: Float, sy: Float, color: Color,
) {
    withTransform({ scale(sx, sy, pivot = Offset(cx, baseline)) }) {
        val l = m.measure(
            s,
            TextStyle(color = color, fontSize = size.toSp(), fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black, letterSpacing = spacing.toSp()),
        )
        drawText(l, topLeft = Offset(cx - l.size.width / 2f, baseline - l.firstBaseline))
    }
}

// ---- The watch's own screens (from the supplied artwork) -------------------------------------------------------------

/** The screens of the GBD-200 that [GbdWatch] can draw. The time, date and day are live; counters show their empty state. */
enum class GbdScreen { TIME, DUAL_TIME, DAILY_STEPS, MONTHLY_DISTANCE, STOPWATCH, WORKOUT_TIMER, SETTING_2, SETTING_3, SETTING_4 }

/** The screens a connected watch picture cycles through: the ones that show no personal data. */
private val CYCLE = listOf(GbdScreen.TIME, GbdScreen.DUAL_TIME, GbdScreen.DAILY_STEPS, GbdScreen.MONTHLY_DISTANCE, GbdScreen.STOPWATCH)

/** The screen of the drawn watch, changing every few seconds like the watch does with its MODE button. */
@Composable
fun rememberGbdCycle(everyMs: Long = 4000L): State<GbdScreen> =
    androidx.compose.runtime.produceState(CYCLE[0]) {
        var i = 0
        while (true) {
            kotlinx.coroutines.delay(everyMs)
            i = (i + 1) % CYCLE.size
            value = CYCLE[i]
        }
    }

private val LCD_INK = Color(0xFFEAEAEF)
private val LCD_RULE = Color(0xFF45454D)

private enum class Anchor { START, CENTER, END }

/** Text placed by its baseline, as the artwork does. */
private fun DrawScope.textB(
    m: TextMeasurer, s: String, x: Float, baseline: Float, size: Float, color: Color,
    anchor: Anchor = Anchor.CENTER, sans: Boolean = false, spacing: Float = 0f, heavy: Boolean = false,
) {
    val style = TextStyle(
        color = color, fontSize = size.toSp(), fontFamily = if (sans || heavy) FontFamily.SansSerif else FontFamily.Monospace,
        fontWeight = if (heavy) FontWeight.Black else FontWeight.Bold, letterSpacing = spacing.toSp(),
    )
    val l = m.measure(s, style)
    val left = when (anchor) { Anchor.START -> x; Anchor.CENTER -> x - l.size.width / 2f; Anchor.END -> x - l.size.width }
    val at = Offset(left, baseline - l.firstBaseline)
    drawText(l, topLeft = at)
    // The watch's clock digits are thick and blocky: an outline pass fattens the strokes beyond the font's heaviest weight.
    if (heavy) drawText(l, topLeft = at, drawStyle = Stroke(width = size * 0.07f, join = StrokeJoin.Miter))
}

/** A small and a large run centred together, like "P 8:16". */
private fun DrawScope.textPair(m: TextMeasurer, small: String, big: String, cx: Float, baseline: Float, smallSize: Float, bigSize: Float, color: Color) {
    fun style(size: Float, sans: Boolean) = TextStyle(
        fontSize = size.toSp(), fontFamily = if (sans) FontFamily.SansSerif else FontFamily.Monospace, fontWeight = FontWeight.Bold,
    )
    val a = m.measure(small, style(smallSize, true)).size.width
    val b = m.measure(big, style(bigSize, false)).size.width
    val left = cx - (a + b) / 2f
    textB(m, small, left, baseline, smallSize, color, Anchor.START, sans = true)
    textB(m, big, left + a, baseline, bigSize, color, Anchor.START)
}

private fun hm(t: java.time.LocalDateTime): String = "${(t.hour % 12).let { if (it == 0) 12 else it }}:${"%02d".format(t.minute)}"
private fun ampm(t: java.time.LocalDateTime) = if (t.hour < 12) "A" else "P"
private fun dow(t: java.time.LocalDateTime) = t.dayOfWeek.name.take(3)
private fun md(t: java.time.LocalDateTime) = "${t.monthValue}/${t.dayOfMonth}"

/** Bluetooth rune and the message pill, at the top left of every screen. */
private fun DrawScope.header(m: TextMeasurer, p: WatchPaths, bt: Color, withPill: Boolean = true) {
    drawPath(p.bluetooth, bt, style = Stroke(width = 0.95f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    if (!withPill) return
    drawRoundRect(LCD_FG, Offset(114f, 171f), Size(15f, 8.5f), CornerRadius(1.5f))
    drawPath(Path().apply { moveTo(116f, 179.5f); lineTo(119.5f, 179.5f); lineTo(116f, 182.5f); close() }, LCD_FG)
    textB(m, "10", 121.5f, 177.8f, 7f, LCD_BG)
}

private fun DrawScope.tag(m: TextMeasurer, label: String, x: Float, w: Float) {
    drawRoundRect(LCD_FG, Offset(x, 170f), Size(w, 10.5f), CornerRadius(2f))
    textB(m, label, x + w / 2f, 178f, 8f, LCD_BG, sans = true)
}

private fun DrawScope.rule(y: Float, x1: Float = 94f, x2: Float = 226f) =
    drawLine(LCD_INK_DIM, Offset(x1, y), Offset(x2, y), strokeWidth = 1f)

/** The time screen's footer: alarm on, mute, and VIB between two zigzags. */
private fun DrawScope.timeFooter(p: WatchPaths) {
    val square = { w: Float -> Stroke(w, cap = StrokeCap.Square, join = StrokeJoin.Miter) }
    drawPath(p.alarmDome, LCD_ICON)
    drawPath(p.alarmWaves, LCD_ICON, style = square(1.3f))
    drawPath(p.alarmWaveOuter, LCD_ICON, style = square(1.1f))
    drawPath(p.muteHead, LCD_ICON)
    drawPath(p.muteStem, LCD_ICON, style = square(1.1f))
    drawPath(p.vibZigzags, LCD_ICON, style = square(0.9f))
    drawPath(p.vibLetters, LCD_ICON, style = square(1.1f))
}

/** Printed case text, centred on x 160, stretched wide and squat around its baseline like the real lettering. */
private fun DrawScope.brand(m: TextMeasurer, s: String, baseline: Float, size: Float, color: Color, sx: Float, sy: Float, spacing: Float) {
    withTransform({ scale(sx, sy, pivot = Offset(160f, baseline)) }) {
        val style = TextStyle(
            color = color, fontSize = size.toSp(), fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black,
            letterSpacing = spacing.toSp(),
        )
        val l = m.measure(s, style)
        drawText(l, topLeft = Offset(160f - l.size.width / 2f, baseline - l.firstBaseline))
    }
}

/** The bottom row of the counter screens: the time at the left, the date and day at the right. */
private fun DrawScope.counterFooter(m: TextMeasurer, now: java.time.LocalDateTime) {
    rule(246f, x2 = 225f)
    textB(m, ampm(now), 98f, 264f, 9f, LCD_INK, Anchor.START, sans = true)
    textB(m, hm(now), 146f, 274f, 25f, LCD_INK, heavy = true)
    textB(m, md(now), 204f, 262f, 10f, LCD_INK)
    textB(m, dow(now), 204f, 274f, 10f, LCD_INK, sans = true)
    textB(m, "VIB", 160f, 289f, 7.5f, LCD_INK_DIM, sans = true)
}

private fun DrawScope.axis(m: TextMeasurer, labelSize: Float, xLabel: Float) {
    textB(m, "100", xLabel, 205f, labelSize, LCD_INK_DIM, Anchor.END)
    textB(m, "0%", xLabel, 232f, labelSize, LCD_INK_DIM, Anchor.END)
    for (i in 0 until 6) {
        val y = 203f + i * 5.5f
        drawLine(LCD_INK_DIM, Offset(xLabel + 2f, y), Offset(xLabel + 5f, y), strokeWidth = 1f)
        drawLine(LCD_INK_DIM, Offset(214f, y), Offset(217f, y), strokeWidth = 1f)
    }
}

private fun DrawScope.settingPage(m: TextMeasurer, p: WatchPaths, bt: Color, page: Int, selected: Int, now: java.time.LocalDateTime) {
    header(m, p, bt, withPill = false)
    textB(m, "SETTING", 160f, 180f, 10.5f, LCD_INK, sans = true, spacing = 1f)
    rule(185f)
    textB(m, "MENU($page/4)", 160f, 195f, 8f, LCD_INK_DIM)
    val rows = when (page) {
        2 -> listOf("PROFILE", "BEEP", "LIGHT", "VIBRATION")
        3 -> listOf("PAIRING", "AIRPLANE M", "PHONE FIND", "UNIT")
        else -> listOf("RESET ALL", "REGULATORY")
    }
    rows.forEachIndexed { i, label ->
        val y = 211f + i * 16f
        val on = i == selected
        if (on) drawPath(Path().apply { moveTo(100f, y - 8f); lineTo(107f, y - 4f); lineTo(100f, y); close() }, LCD_INK)
        textB(m, label, 112f, y, 10.5f, if (on) LCD_INK else LCD_INK_DIM, Anchor.START, sans = true)
        if (i < rows.lastIndex && i < 3) drawLine(LCD_RULE, Offset(100f, y + 5f), Offset(220f, y + 5f), strokeWidth = 0.8f)
    }
    rule(265f)
    textPair(m, ampm(now), hm(now), 155f, 284f, 9f, 14f, LCD_INK_DIM)
}

private fun DrawScope.svgScreen(m: TextMeasurer, p: WatchPaths, bt: Color, screen: GbdScreen, now: java.time.LocalDateTime) {
    when (screen) {
        GbdScreen.TIME -> {
            header(m, p, bt)
            textB(m, md(now), 215f, 183f, 14f, LCD_INK, Anchor.END)
            rule(191f)
            textB(m, hm(now), 160f, 236f, 43f, LCD_INK, spacing = -2f, heavy = true)
            rule(246f)
            textB(m, dow(now), 100f, 270f, 17f, LCD_INK, Anchor.START, sans = true, spacing = 1f)
            textB(m, "%02d".format(now.second), 216f, 271f, 22f, LCD_INK, Anchor.END, heavy = true)
            timeFooter(p)
        }
        GbdScreen.DUAL_TIME -> {
            header(m, p, bt)
            textB(m, "WORLD TIME", 215f, 179f, 7.5f, LCD_INK_DIM, Anchor.END)
            // The second zone is UTC: a fixed, honest reference.
            val utc = now.atZone(java.time.ZoneId.systemDefault()).withZoneSameInstant(java.time.ZoneOffset.UTC).toLocalDateTime()
            textB(m, ampm(utc), 98f, 200f, 9f, LCD_INK, Anchor.START, sans = true)
            textB(m, hm(utc), 142f, 218f, 25f, LCD_INK, heavy = true)
            textB(m, md(utc), 200f, 204f, 10f, LCD_INK)
            textB(m, dow(utc), 200f, 217f, 10f, LCD_INK, sans = true)
            rule(227f)
            textB(m, ampm(now), 98f, 246f, 9f, LCD_INK, Anchor.START, sans = true)
            textB(m, hm(now), 148f, 266f, 28f, LCD_INK, heavy = true)
            textB(m, "%02d".format(now.second), 196f, 266f, 14f, LCD_INK)
            textB(m, "${md(now)} ${dow(now)}", 160f, 279f, 9.5f, LCD_INK_DIM)
            rotate(-20f, Offset(145f, 289.5f)) { drawOval(LCD_ICON, Offset(143.3f, 288.3f), Size(3.4f, 2.4f)) }
            drawPath(p.dualNote, LCD_ICON, style = Stroke(0.95f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            textB(m, "VIB", 160f, 290f, 7.5f, LCD_ICON, Anchor.START, sans = true)
        }
        GbdScreen.DAILY_STEPS -> {
            header(m, p, bt)
            tag(m, "DAILY", 175f, 40f)
            textB(m, "0", 166f, 195f, 12f, LCD_INK, Anchor.END)
            textB(m, "STEPS", 170f, 195f, 8f, LCD_INK, Anchor.START)
            axis(m, 6f, 105f)
            val letters = listOf("M", "T", "W", "T", "F", "S", "Su")
            for (i in 0 until 7) {
                val x = 113f + i * 14f
                drawRect(LCD_FG.copy(alpha = 0.35f), Offset(x, 202f), Size(11f, 29f))
                textB(m, letters[now.minusDays((6 - i).toLong()).dayOfWeek.value - 1], x + 5.5f, 241f, 7f, LCD_INK_DIM)
            }
            counterFooter(m, now)
        }
        GbdScreen.MONTHLY_DISTANCE -> {
            header(m, p, bt)
            tag(m, "MONTHLY", 167f, 48f)
            textB(m, "0.00", 166f, 195f, 12f, LCD_INK, Anchor.END)
            textB(m, "km", 170f, 195f, 8.5f, LCD_INK, Anchor.START)
            axis(m, 6.5f, 106f)
            for (i in 0 until 6) {
                val x = 115f + i * 16.5f
                drawRect(LCD_FG.copy(alpha = 0.35f), Offset(x, 202f), Size(12.5f, 29f))
                textB(m, now.minusMonths((5 - i).toLong()).monthValue.toString(), x + 6f, 241f, 7.5f, LCD_INK_DIM)
            }
            counterFooter(m, now)
        }
        GbdScreen.STOPWATCH -> {
            header(m, p, bt, withPill = false)
            textB(m, "STOPWATCH", 160f, 196f, 11f, LCD_INK, sans = true, spacing = 1f)
            textB(m, "0:00'00", 160f, 236f, 28f, LCD_INK)
            rule(258f)
            textPair(m, ampm(now), hm(now), 160f, 281f, 9f, 15f, LCD_INK_DIM)
        }
        GbdScreen.WORKOUT_TIMER -> {
            header(m, p, bt, withPill = false)
            textB(m, "SET: 1/ 1", 160f, 186f, 8.5f, LCD_INK_DIM)
            textB(m, "WORKOUT_1", 160f, 201f, 10.5f, LCD_INK, sans = true, spacing = 0.8f)
            textB(m, "10'00", 160f, 233f, 30f, LCD_INK)
            textB(m, "TOTAL", 100f, 250f, 8f, LCD_INK_DIM, Anchor.START, sans = true)
            textB(m, "0:10'00", 220f, 250f, 13f, LCD_INK, Anchor.END)
            rule(258f)
            textPair(m, ampm(now), hm(now), 160f, 281f, 9f, 15f, LCD_INK_DIM)
        }
        GbdScreen.SETTING_2 -> settingPage(m, p, bt, 2, 0, now)
        GbdScreen.SETTING_3 -> settingPage(m, p, bt, 3, 0, now)
        GbdScreen.SETTING_4 -> settingPage(m, p, bt, 4, 0, now)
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
