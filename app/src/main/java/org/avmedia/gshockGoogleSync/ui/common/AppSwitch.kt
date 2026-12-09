import org.avmedia.gshockGoogleSync.ui.common.Sym
import androidx.compose.material3.Switch
import org.avmedia.gshockGoogleSync.ui.common.pressScale
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    thumbContent: (@Composable () -> Unit)? = null,
) {
    val handleChange = { newValue: Boolean ->
        if (enabled) {
            onCheckedChange(newValue)
        }
    }

    val source = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Switch(
        checked = checked,
        onCheckedChange = handleChange,
        interactionSource = source,
        modifier = modifier.pressScale(source, 0.9f),
        enabled = enabled,
        colors = colors,
        thumbContent = thumbContent ?: {
            org.avmedia.gshockGoogleSync.ui.common.MorphIcon(
                if (checked) Sym.Check else Sym.Remove,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
            )
        }
    )
}
