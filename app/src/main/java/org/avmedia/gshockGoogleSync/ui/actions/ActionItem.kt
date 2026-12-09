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
    AppCard(modifier = modifier.fillMaxWidth()) {
        org.avmedia.gshockGoogleSync.ui.common.SettingRow(
            modifier = Modifier.pressClickable { onEnabledChange(!isEnabled) },
            title = title,
            info = infoText,
            leading = {
                org.avmedia.gshockGoogleSync.ui.common.IconChip(active = isEnabled, icon = {
                    AppIconFromResource(
                        resourceId = resourceId,
                        size = 24.dp,
                        tint = if (isEnabled) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                })
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                onConfigure?.let {
                    IconButton(onClick = it) {
                        Icon(
                            imageVector = Sym.Settings,
                            contentDescription = stringResource(id = R.string.settings),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                AppSwitch(checked = isEnabled, onCheckedChange = onEnabledChange)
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
