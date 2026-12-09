package org.avmedia.gshockGoogleSync.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(48.dp)
)

/** The theme shapes with every radius multiplied by [scale] (Settings > Appearance > Corners). */
fun scaledShapes(scale: Float) = Shapes(
    extraSmall = RoundedCornerShape((8 * scale).dp),
    small = RoundedCornerShape((16 * scale).dp),
    medium = RoundedCornerShape((24 * scale).dp),
    large = RoundedCornerShape((32 * scale).dp),
    extraLarge = RoundedCornerShape((48 * scale).dp),
)

/** A card radius multiplied by the user's card-corner setting. */
fun androidx.compose.ui.unit.Dp.card() = this * ThemePrefs.cardCorners

/** Button shapes (rest + pressed) from the user's button-corner setting; 1.0 = full pill. */
@androidx.compose.runtime.Composable
@androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
fun buttonShapes(): androidx.compose.material3.ButtonShapes {
    val r = (28 * ThemePrefs.buttonCorners).dp
    return androidx.compose.material3.ButtonDefaults.shapes(
        shape = RoundedCornerShape(r),
        pressedShape = RoundedCornerShape(r * 0.45f),
    )
}
