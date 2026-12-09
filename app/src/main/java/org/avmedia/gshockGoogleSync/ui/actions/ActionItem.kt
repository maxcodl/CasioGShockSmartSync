package org.avmedia.gshockGoogleSync.ui.actions

import org.avmedia.gshockGoogleSync.ui.common.pressClickable
import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.foundation.clickable
import AppSwitch
import AppTextLarge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import org.avmedia.gshockGoogleSync.ui.common.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.avmedia.gshockGoogleSync.theme.card
import org.avmedia.gshockGoogleSync.ActionContainer
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.AppIconFromResource
import org.avmedia.gshockGoogleSync.ui.common.HorizontalSeparator
import org.avmedia.gshockGoogleSync.ui.common.InfoButton

@Composable
fun ActionItem(
    modifier: Modifier = Modifier,
    title: String,
    isEnabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    infoText: String? = null,
    resourceId: Int = R.drawable.generic_action_item,
    /** When set, a small configure button sits next to the switch. */
    onConfigure: (() -> Unit)? = null,
) {
    // A pad: icon chip on top, title and a status dot at the bottom. Tap to arm or disarm.
    val c = MaterialTheme.colorScheme
    val bg = org.avmedia.gshockGoogleSync.ui.common.animatedColor(if (isEnabled) c.inverseSurface else c.surfaceContainerHigh)
    val fg = org.avmedia.gshockGoogleSync.ui.common.animatedColor(if (isEnabled) c.inverseOnSurface else c.onSurface)
    androidx.compose.foundation.layout.Box(modifier.fillMaxWidth(0.5f).padding(4.dp)) {
        androidx.compose.foundation.layout.Column(
            Modifier
                .fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp.card()))
                .background(bg)
                .pressClickable { onEnabledChange(!isEnabled) }
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(44.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp.card()))
                        .background(if (isEnabled) c.inverseOnSurface else c.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIconFromResource(resourceId = resourceId, size = 22.dp, tint = if (isEnabled) c.inverseSurface else c.onSurface)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    infoText?.let { InfoButton(infoText = it) }
                    onConfigure?.let {
                        IconButton(onClick = it, modifier = Modifier.size(36.dp)) {
                            Icon(Sym.Settings, stringResource(id = R.string.settings), tint = fg, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                androidx.compose.material3.Text(title, color = fg, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 15.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
                androidx.compose.foundation.layout.Box(
                    Modifier.padding(start = 6.dp, bottom = 3.dp).size(10.dp).clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if (isEnabled) androidx.compose.ui.graphics.Color(0xFF34C759) else fg.copy(alpha = 0.25f)),
                )
            }
        }
    }
}

/**
 * An [ActionItem] bound to the enabled flag of the action registered under [actionClass].
 * Toggling the switch only records a pending change; it is applied by [ActionsViewModel.save].
 */
@Composable
fun <T : ActionContainer.Action> ToggleActionView(
    actionClass: Class<T>,
    titleRes: Int,
    iconRes: Int,
    actionsViewModel: ActionsViewModel,
    infoRes: Int? = null,
) {
    var isEnabled by remember { mutableStateOf(actionsViewModel.isEnabled(actionClass)) }

    ActionItem(
        title = stringResource(id = titleRes),
        resourceId = iconRes,
        infoText = infoRes?.let { stringResource(id = it) },
        isEnabled = isEnabled,
        onEnabledChange = { newValue ->
            isEnabled = newValue
            actionsViewModel.setEnabled(actionClass, newValue)
        }
    )
}
