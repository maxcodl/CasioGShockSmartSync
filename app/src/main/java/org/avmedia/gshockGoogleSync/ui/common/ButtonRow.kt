package org.avmedia.gshockGoogleSync.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.avmedia.gshockGoogleSync.R

data class ButtonData(val text: String, val onClick: () -> Unit, val enabled: Boolean = true)

@Composable
fun ButtonsRow(
    buttons: List<ButtonData>,
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.SpaceEvenly,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    buttonSpacing: Int = 5,
    rowPadding: Int = 5
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = rowPadding.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = verticalAlignment
    ) {
        // The last button of a pair is the main action; a lone button is a quiet one.
        buttons.forEachIndexed { i, buttonData ->
            AppButton(
                text = buttonData.text,
                onClick = buttonData.onClick,
                enabled = buttonData.enabled,
                tonal = i < buttons.lastIndex || buttons.size == 1,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = buttonSpacing.dp)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewButtonRow() {
    val buttons = listOf(
        ButtonData(
            text = stringResource(
                id = R.string.send_alarms_to_phone
            ),
            onClick = { /* handle click */ }),
        ButtonData(
            text = stringResource(
                id = R.string.send_alarms_to_watch
            ),
            onClick = { /* handle click */ })
    )

    ButtonsRow(buttons = buttons)
}
