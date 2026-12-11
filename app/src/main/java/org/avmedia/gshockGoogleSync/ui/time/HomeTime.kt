package org.avmedia.gshockGoogleSync.ui.time

import AppText
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.avmedia.gshockGoogleSync.ui.common.LocalWatchFeatureManager

@Composable
fun HomeTime(
    modifier: Modifier = Modifier,
    defaultText: String = "",
    timeModel: TimeViewModel = hiltViewModel()
) {
    val state by timeModel.state.collectAsState()
    val watchFeatureManager = LocalWatchFeatureManager.current
    var text by remember { mutableStateOf(defaultText) }

    LaunchedEffect(state.homeTime) {
        text = withContext(Dispatchers.IO) {
            if (watchFeatureManager.isFeatureSupported("time.world_cities"))
                state.homeTime
            else defaultText
        }
    }

    // "New York  10:58 AM" -> the city small, the time big, as on the world clock cards.
    val match = Regex("^(.*?)\\s+(\\d{1,2}:\\d{2}.*)$").find(text.trim())
    androidx.compose.foundation.layout.Column(modifier) {
        if (match != null) {
            androidx.compose.material3.Text(cityCase(match.groupValues[1]), fontSize = 14.sp, color = androidx.compose.material3.LocalContentColor.current.copy(alpha = 0.6f))
            androidx.compose.material3.Text(match.groupValues[2], fontSize = 34.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Light, letterSpacing = (-0.5).sp)
        } else {
            androidx.compose.material3.Text(cityCase(text), fontSize = 28.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        }
    }
}

/** The watch sends city names in capitals ("DELHI", "NEW YORK"): show them as "Delhi", "New York". Short codes (LA) stay. */
fun cityCase(s: String): String = s.split(' ').joinToString(" ") { w ->
    if (w.length > 2 && w.all { it.isLetter() } && w != "AM" && w != "PM") w.lowercase().replaceFirstChar { it.uppercase() } else w
}

@Preview(showBackground = true)
@Composable
fun PreviewHomeTime() {
    HomeTime(Modifier, "America/Toronto")
}
