package org.avmedia.gshockGoogleSync.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.avmedia.gshockGoogleSync.utils.LocalDataStorage

/** Appearance choices, kept in the app's storage. Reading a property in a composable recomposes it on change. */
object ThemePrefs {
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var glassPersistJob: Job? = null
    private var cornerPersistJob: Job? = null
    private const val KEY_AMOLED = "ThemeAmoled"
    private const val KEY_DYNAMIC = "ThemeDynamic"
    private const val KEY_PALETTE = "ThemePalette"

    var amoled by mutableStateOf(false)
        private set
    var dynamic by mutableStateOf(false)
        private set

    var palette by mutableStateOf("shock")
        private set

    var floatingNav by mutableStateOf(false)
        private set
    var liquidGlass by mutableStateOf(false)
        private set

    // Liquid glass tuning (see Kyant0 Backdrop). Defaults match the original look.
    var glassBlur by mutableStateOf(8f)          // dp
        private set
    var glassLensHeight by mutableStateOf(20f)   // dp, 0 = no refraction
        private set
    var glassLensAmount by mutableStateOf(20f)   // dp
        private set
    var glassDepth by mutableStateOf(false)
        private set
    var glassDispersion by mutableStateOf(false)
        private set
    var glassVibrancy by mutableStateOf(true)
        private set
    var glassBrightness by mutableStateOf(0f)    // -0.5..0.5
        private set
    var glassContrast by mutableStateOf(1f)      // 0.5..1.5
        private set
    var glassSaturation by mutableStateOf(1f)    // 0..2 (on top of vibrancy)
        private set
    var glassTint by mutableStateOf(0.45f)       // surface tint opacity
        private set

    var edgeWidth by mutableStateOf(0.5f)        // dp, 0 = no edge line
        private set
    var edgeAlpha by mutableStateOf(1f)
        private set
    var edgeStyle by mutableStateOf(0)           // 0 directional, 1 ambient, 2 plain
        private set
    var shadowSize by mutableStateOf(24f)        // dp
        private set
    var shadowStrength by mutableStateOf(0f)
        private set
    var glowSize by mutableStateOf(16f)          // dp
        private set
    var glowStrength by mutableStateOf(0f)
        private set

    // Corner radii. Scales are multipliers of the built-in radii; nav radius is in dp (34 = full pill).
    var cardCorners by mutableStateOf(1f)
        private set
    var controlCorners by mutableStateOf(1f)
        private set
    var buttonCorners by mutableStateOf(1f)
        private set
    var navCorners by mutableStateOf(34f)
        private set

    var appFont by mutableStateOf("flex")
        private set

    fun setAppFont(context: Context, id: String) {
        appFont = id
        LocalDataStorage.put(context, "AppFont", id)
    }

    private var loaded = false

    private fun f(context: Context, key: String, def: Float) =
        LocalDataStorage.get(context, key, def.toString())?.toFloatOrNull() ?: def

    private fun putF(context: Context, key: String, v: Float) =
        LocalDataStorage.put(context, key, v.toString())

    fun setGlass(
        context: Context,
        blur: Float = glassBlur, lensHeight: Float = glassLensHeight, lensAmount: Float = glassLensAmount,
        depth: Boolean = glassDepth, dispersion: Boolean = glassDispersion, vibrancy: Boolean = glassVibrancy,
        brightness: Float = glassBrightness, contrast: Float = glassContrast,
        saturation: Float = glassSaturation, tint: Float = glassTint,
        edgeW: Float = edgeWidth, edgeA: Float = edgeAlpha, edgeS: Int = edgeStyle,
        shadowSz: Float = shadowSize, shadowSt: Float = shadowStrength,
        glowSz: Float = glowSize, glowSt: Float = glowStrength,
    ) {
        edgeWidth = edgeW; edgeAlpha = edgeA; edgeStyle = edgeS
        shadowSize = shadowSz; shadowStrength = shadowSt; glowSize = glowSz; glowStrength = glowSt
        glassBlur = blur; glassLensHeight = lensHeight; glassLensAmount = lensAmount
        glassDepth = depth; glassDispersion = dispersion; glassVibrancy = vibrancy
        glassBrightness = brightness; glassContrast = contrast; glassSaturation = saturation; glassTint = tint

        val appCtx = context.applicationContext
        glassPersistJob?.cancel()
        glassPersistJob = persistScope.launch {
            delay(150)
            putF(appCtx, "GlassEdgeW", edgeW); putF(appCtx, "GlassEdgeA", edgeA)
            LocalDataStorage.put(appCtx, "GlassEdgeS", edgeS.toString())
            putF(appCtx, "GlassShadowSz", shadowSz); putF(appCtx, "GlassShadowSt", shadowSt)
            putF(appCtx, "GlassGlowSz", glowSz); putF(appCtx, "GlassGlowSt", glowSt)
            putF(appCtx, "GlassBlur", blur); putF(appCtx, "GlassLensH", lensHeight); putF(appCtx, "GlassLensA", lensAmount)
            LocalDataStorage.put(appCtx, "GlassDepth", depth.toString())
            LocalDataStorage.put(appCtx, "GlassDisp", dispersion.toString())
            LocalDataStorage.put(appCtx, "GlassVib", vibrancy.toString())
            putF(appCtx, "GlassBright", brightness); putF(appCtx, "GlassContrast", contrast)
            putF(appCtx, "GlassSat", saturation); putF(appCtx, "GlassTint", tint)
        }
    }

    fun resetGlass(context: Context) =
        setGlass(context, 8f, 20f, 20f, false, false, true, 0f, 1f, 1f, 0.45f, 0.5f, 1f, 0, 24f, 0f, 16f, 0f)

    fun setCorners(
        context: Context,
        card: Float = cardCorners, control: Float = controlCorners,
        button: Float = buttonCorners, nav: Float = navCorners,
    ) {
        cardCorners = card; controlCorners = control; buttonCorners = button; navCorners = nav
        val appCtx = context.applicationContext
        cornerPersistJob?.cancel()
        cornerPersistJob = persistScope.launch {
            delay(150)
            putF(appCtx, "RadCard", card); putF(appCtx, "RadControl", control)
            putF(appCtx, "RadButton", button); putF(appCtx, "RadNav", nav)
        }
    }

    fun resetCorners(context: Context) = setCorners(context, 1f, 1f, 1f, 34f)

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        amoled = LocalDataStorage.get(context, KEY_AMOLED, "false") == "true"
        dynamic = LocalDataStorage.get(context, KEY_DYNAMIC, "false") == "true"
        palette = LocalDataStorage.get(context, KEY_PALETTE, "shock") ?: "shock"
        floatingNav = LocalDataStorage.get(context, "ThemeFloatingNav", "false") == "true"
        liquidGlass = LocalDataStorage.get(context, "ThemeLiquidGlass", "false") == "true"
        appFont = LocalDataStorage.get(context, "AppFont", "flex") ?: "flex"
        glassBlur = f(context, "GlassBlur", 8f); glassLensHeight = f(context, "GlassLensH", 20f)
        glassLensAmount = f(context, "GlassLensA", 20f)
        glassDepth = LocalDataStorage.get(context, "GlassDepth", "false") == "true"
        glassDispersion = LocalDataStorage.get(context, "GlassDisp", "false") == "true"
        glassVibrancy = LocalDataStorage.get(context, "GlassVib", "true") == "true"
        glassBrightness = f(context, "GlassBright", 0f); glassContrast = f(context, "GlassContrast", 1f)
        glassSaturation = f(context, "GlassSat", 1f); glassTint = f(context, "GlassTint", 0.45f)
        edgeWidth = f(context, "GlassEdgeW", 0.5f); edgeAlpha = f(context, "GlassEdgeA", 1f)
        edgeStyle = LocalDataStorage.get(context, "GlassEdgeS", "0")?.toIntOrNull() ?: 0
        shadowSize = f(context, "GlassShadowSz", 24f); shadowStrength = f(context, "GlassShadowSt", 0f)
        glowSize = f(context, "GlassGlowSz", 16f); glowStrength = f(context, "GlassGlowSt", 0f)
        cardCorners = f(context, "RadCard", 1f); controlCorners = f(context, "RadControl", 1f)
        buttonCorners = f(context, "RadButton", 1f); navCorners = f(context, "RadNav", 34f)
    }

    fun setAmoled(context: Context, value: Boolean) {
        amoled = value
        LocalDataStorage.put(context, KEY_AMOLED, value.toString())
    }

    fun setDynamic(context: Context, value: Boolean) {
        dynamic = value
        LocalDataStorage.put(context, KEY_DYNAMIC, value.toString())
    }

    fun setPalette(context: Context, id: String) {
        palette = id
        LocalDataStorage.put(context, KEY_PALETTE, id)
    }

    fun setFloatingNav(context: Context, value: Boolean) {
        floatingNav = value
        LocalDataStorage.put(context, "ThemeFloatingNav", value.toString())
    }

    fun setLiquidGlass(context: Context, value: Boolean) {
        liquidGlass = value
        LocalDataStorage.put(context, "ThemeLiquidGlass", value.toString())
    }
}
