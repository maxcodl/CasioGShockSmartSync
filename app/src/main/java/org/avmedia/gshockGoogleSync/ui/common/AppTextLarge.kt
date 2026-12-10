import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

@Composable
fun AppTextLarge(
    text: String,
    modifier: Modifier = Modifier,
    textStyle: TextStyle? = null,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    val base = MaterialTheme.typography.titleMedium
    val resolvedStyle = (textStyle ?: base).copy(
        fontStyle = fontStyle,
        fontWeight = fontWeight ?: base.fontWeight,
        fontFamily = fontFamily ?: base.fontFamily,
        letterSpacing = if (letterSpacing != TextUnit.Unspecified) letterSpacing else base.letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign ?: TextAlign.Start,
        lineHeight = if (lineHeight != TextUnit.Unspecified) lineHeight else base.lineHeight,
        color = textStyle?.color?.takeIf { it != androidx.compose.ui.graphics.Color.Unspecified }
            ?: MaterialTheme.colorScheme.onSurface,
    )

    Text(
        text = text,
        modifier = modifier,
        style = resolvedStyle,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
    )
}
