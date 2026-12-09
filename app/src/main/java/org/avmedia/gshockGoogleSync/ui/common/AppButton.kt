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
    enabled: Boolean = true
) {
    val source = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    androidx.compose.material3.Button(
        onClick = onClick,
        interactionSource = source,
        modifier = modifier.magnetic().pressScale(source).heightIn(min = 56.dp),
        enabled = enabled,
        shapes = org.avmedia.gshockGoogleSync.theme.buttonShapes(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp, vertical = 14.dp),
    ) {
        AppText(
            text = text.replace(Regex("\\s+"), " ").trim(),
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            textAlign = TextAlign.Center,
            color = androidx.compose.ui.graphics.Color.Unspecified,
        )
    }
}
