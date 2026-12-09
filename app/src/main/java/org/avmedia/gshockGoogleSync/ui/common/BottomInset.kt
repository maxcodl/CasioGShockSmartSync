package org.avmedia.gshockGoogleSync.ui.common

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Room a screen leaves at its end for the floating navigation bar (0 with the normal bar). */
val LocalBottomInset = compositionLocalOf { 0.dp }

/** True when the navigation bar floats over the screens, so their content runs beneath it. */
val LocalNavFloating = compositionLocalOf { false }

@Composable
fun BottomInsetSpacer() {
    Spacer(Modifier.height(LocalBottomInset.current))
}
