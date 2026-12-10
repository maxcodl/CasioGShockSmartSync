package org.avmedia.gshockGoogleSync.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.avmedia.gshockGoogleSync.ui.others.GbdScreen
import org.avmedia.gshockGoogleSync.ui.others.GbdWatch
import org.junit.Test

/** Every screen the drawn GBD-200 can show, in a grid, to check them by eye. */
class GbdWatchScreensScreenshotTest : ScreenshotTest() {
    @Test fun allScreens() = snap("gbd_screens", true) {
        Column {
            GbdScreen.values().toList().chunked(3).forEach { row ->
                Row { row.forEach { GbdWatch(Modifier.height(190.dp), connected = true, screen = it) } }
            }
        }
    }
}
