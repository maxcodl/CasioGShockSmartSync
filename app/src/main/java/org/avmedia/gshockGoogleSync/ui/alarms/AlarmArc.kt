package org.avmedia.gshockGoogleSync.ui.alarms

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import org.avmedia.gshockGoogleSync.theme.card
import kotlin.math.PI
import kotlin.math.sin

/** The day as a curve (bright by day, dim at night) with a dot at the time of every alarm that is on. */
@Composable
fun AlarmArc(modifier: Modifier = Modifier, alarmViewModel: AlarmViewModel = hiltViewModel()) {
    val alarms by alarmViewModel.alarms.collectAsState()
    val on = alarms.filter { it.enabled }
    val c = MaterialTheme.colorScheme
    val amber = Color(0xFFFFB300)
    val now = java.time.LocalTime.now()
    val nowMin = now.hour * 60 + now.minute
    // The next alarm: the earliest one after now, or the first one tomorrow.
    val next = on.map { it.hour * 60 + it.minute }.sorted().let { m -> m.firstOrNull { it > nowMin } ?: m.firstOrNull() }

    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp.card()))
            .background(c.surfaceContainer)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Your day", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
            if (next != null) {
                Text(
                    "Next · %d:%02d %s".format(if (next / 60 % 12 == 0) 12 else next / 60 % 12, next % 60, if (next / 60 < 12) "AM" else "PM"),
                    fontSize = 11.sp, fontWeight = FontWeight.Bold, color = amber,
                    modifier = Modifier.clip(CircleShape).background(amber.copy(alpha = 0.15f)).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        // y(t): high at 06:00, low at 18:00.
        fun y(min: Float) = sin(min / 1440f * 2f * PI.toFloat())
        Canvas(Modifier.fillMaxWidth().height(86.dp).padding(top = 8.dp)) {
            val h = size.height
            val mid = h / 2f
            val amp = h * 0.36f
            fun px(min: Float) = Offset(min / 1440f * size.width, mid - amp * y(min))
            drawLine(c.onSurface.copy(alpha = 0.12f), Offset(0f, mid), Offset(size.width, mid), strokeWidth = 1.dp.toPx())
            val path = Path().apply {
                moveTo(0f, px(0f).y)
                for (m in 1..1440 step 8) lineTo(px(m.toFloat()).x, px(m.toFloat()).y)
            }
            drawPath(path, c.onSurface.copy(alpha = 0.35f), style = Stroke(1.5.dp.toPx()))
            for (a in on) {
                val p = px((a.hour * 60 + a.minute).toFloat())
                drawCircle(amber.copy(alpha = 0.25f), 9.dp.toPx(), p)
                drawCircle(amber, 4.5.dp.toPx(), p)
            }
            // Now, as a small marker on the curve.
            drawCircle(c.onSurface.copy(alpha = 0.7f), 3.dp.toPx(), px(nowMin.toFloat()))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (l in listOf("00:00", "06:00", "12:00", "18:00", "24:00"))
                Text(l, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = c.onSurfaceVariant.copy(alpha = 0.7f))
        }
    }
}
