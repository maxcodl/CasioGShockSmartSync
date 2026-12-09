package org.avmedia.gshockGoogleSync.ui.settings

import org.avmedia.gshockGoogleSync.ui.common.ChoiceRow
import org.avmedia.gshockGoogleSync.ui.common.RowDivider
import org.avmedia.gshockGoogleSync.ui.common.SettingRow
import org.avmedia.gshockGoogleSync.ui.common.SwitchRow
import org.avmedia.gshockGoogleSync.ui.common.ValueRow
import AppSwitch
import AppTextLarge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.avmedia.gshockGoogleSync.ui.common.AppCard
import org.avmedia.gshockGoogleSync.ui.common.WatchFeature

@Composable
fun BasicSettings(
    title: String,
    isSwitchOn: Boolean,
    featureId: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onSwitchToggle: (Boolean) -> Unit
) {
    val content = @Composable {
        SwitchRow(title = title, checked = isSwitchOn, onChange = onSwitchToggle, icon = icon)
    }

    if (featureId != null) {
        WatchFeature(id = featureId) {
            content()
        }
    } else {
        content()
    }
}


@Preview(showBackground = true)
@Composable
fun PreviewBasicSettings() {
    BasicSettings(
        title = "Basic Settings",
        isSwitchOn = true,
        onSwitchToggle = {})
}