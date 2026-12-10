package org.avmedia.gshockGoogleSync.ui.common

import AppText
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tonal: Boolean = false,
) {
    val source = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val mod = modifier.magnetic().pressScale(source).heightIn(min = 56.dp)
    val shapes = org.avmedia.gshockGoogleSync.theme.buttonShapes()
    val pad = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp, vertical = 14.dp)
    val label: @Composable () -> Unit = {
        AppText(
            text = text.replace(Regex("\\s+"), " ").trim(),
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            textAlign = TextAlign.Center,
            color = androidx.compose.ui.graphics.Color.Unspecified,
        )
    }
    if (tonal) {
        androidx.compose.material3.FilledTonalButton(onClick = onClick, interactionSource = source, modifier = mod, enabled = enabled, shapes = shapes, contentPadding = pad) { label() }
    } else {
        androidx.compose.material3.Button(onClick = onClick, interactionSource = source, modifier = mod, enabled = enabled, shapes = shapes, contentPadding = pad) { label() }
    }
}

/** A quieter button for secondary actions. */
@Composable
fun TonalAppButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    AppButton(text, onClick, modifier, enabled, tonal = true)
