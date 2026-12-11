package org.avmedia.gshockGoogleSync.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.avmedia.gshockGoogleSync.log.DeveloperLogFilter
import org.avmedia.gshockGoogleSync.log.DeveloperMode
import org.avmedia.gshockGoogleSync.theme.card
import org.avmedia.gshockGoogleSync.ui.common.AppSnackbar
import org.avmedia.gshockGoogleSync.ui.common.AppSubScreen
import org.avmedia.gshockGoogleSync.ui.common.ButtonData
import org.avmedia.gshockGoogleSync.ui.common.ButtonsRow
import org.avmedia.gshockapi.WatchInfo
import org.avmedia.gshockapi.log.WatchTrafficLog

@Composable
fun DeveloperLogScreen(
    onBack: () -> Unit,
    onOpenAppLog: () -> Unit = {},
) {
    val context = LocalContext.current
    val allEntries by WatchTrafficLog.entries.collectAsState()
    var filter by remember { mutableStateOf(DeveloperLogFilter.ALL) }
    val visible = remember(allEntries, filter) { DeveloperMode.filterEntries(allEntries, filter) }
    val summary = remember(allEntries) { DeveloperMode.summarizeEntries(allEntries) }

    AppSubScreen(title = "Developer watch monitor", onBack = onBack) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            shape = RoundedCornerShape(20.dp.card()),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val watchLabel = WatchInfo.name.ifBlank { "No watch active" }
                Text(
                    text = "$watchLabel (${WatchInfo.model})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "alwaysConnected=${WatchInfo.alwaysConnected} • findButton=${WatchInfo.findButtonUserDefined}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Buttons: ${summary.buttons} • Sent: ${summary.txOk} OK / ${summary.txFail} fail • Recv: ${summary.rxOk} OK / ${summary.rxFail} fail",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DeveloperLogFilter.entries.forEach { candidate ->
                FilterChip(
                    selected = filter == candidate,
                    onClick = { filter = candidate },
                    label = { Text(candidate.label) },
                )
            }
        }

        if (visible.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                Text(
                    text = "Waiting for watch activity...\nPress a button on the watch or run any command to see TX, RX, and delivery status in real time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(visible, key = { it.id }) { entry ->
                    TrafficEntryCard(
                        entry = entry,
                        onCopy = {
                            copyText(context, "Watch frame", DeveloperMode.formatEntryLine(entry))
                            AppSnackbar("Copied entry to clipboard")
                        },
                    )
                }
            }
        }

        ButtonsRow(
            buttons = listOf(
                ButtonData(
                    text = "Copy",
                    onClick = {
                        val text = visible.joinToString("\n") { DeveloperMode.formatEntryLine(it) }
                        copyText(context, "Developer watch log", text)
                        AppSnackbar("Copied ${visible.size} entries")
                    },
                    enabled = visible.isNotEmpty(),
                ),
                ButtonData(
                    text = "Clear",
                    onClick = { WatchTrafficLog.clear() },
                    enabled = allEntries.isNotEmpty(),
                ),
                ButtonData(
                    text = "App log",
                    onClick = onOpenAppLog,
                ),
            ),
        )
    }
}

@Composable
private fun TrafficEntryCard(
    entry: WatchTrafficLog.Entry,
    onCopy: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val dirBg = when (entry.direction) {
        WatchTrafficLog.Direction.BUTTON -> c.tertiaryContainer
        WatchTrafficLog.Direction.TX -> c.primaryContainer
        WatchTrafficLog.Direction.RX -> c.secondaryContainer
        WatchTrafficLog.Direction.LINK -> c.surfaceContainerHighest
    }
    val dirFg = when (entry.direction) {
        WatchTrafficLog.Direction.BUTTON -> c.onTertiaryContainer
        WatchTrafficLog.Direction.TX -> c.onPrimaryContainer
        WatchTrafficLog.Direction.RX -> c.onSecondaryContainer
        WatchTrafficLog.Direction.LINK -> c.onSurface
    }
    val dirText = when (entry.direction) {
        WatchTrafficLog.Direction.BUTTON -> "BTN"
        WatchTrafficLog.Direction.TX -> "TX"
        WatchTrafficLog.Direction.RX -> "RX"
        WatchTrafficLog.Direction.LINK -> "LINK"
    }
    val statusText = when (entry.success) {
        true -> "OK"
        false -> "FAIL"
        null -> "INFO"
    }
    val statusBg = when (entry.success) {
        true -> Color(0xFF1B5E20).copy(alpha = 0.16f)
        false -> c.errorContainer
        null -> c.surfaceContainerHighest
    }
    val statusFg = when (entry.success) {
        true -> Color(0xFF2E7D32)
        false -> c.onErrorContainer
        null -> c.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp.card()))
            .clickable(onClick = onCopy),
        shape = RoundedCornerShape(18.dp.card()),
        color = c.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BadgePill(text = dirText, container = dirBg, content = dirFg)
                BadgePill(text = statusText, container = statusBg, content = statusFg)
                Text(
                    text = DeveloperMode.formatTimestamp(entry.timestampMs),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                entry.code?.let {
                    Text(
                        text = WatchTrafficLog.formatOpcode(it),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = c.primary,
                    )
                }
            }
            Text(
                text = entry.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = c.onSurface,
            )
            Text(
                text = entry.detail,
                style = MaterialTheme.typography.bodySmall,
                color = if (entry.success == false) c.error else c.onSurfaceVariant,
            )
            if (entry.hex.isNotEmpty()) {
                Text(
                    text = entry.hex,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontFamily = FontFamily.Monospace,
                    color = c.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surfaceContainerLow)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun BadgePill(
    text: String,
    container: Color,
    content: Color,
) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = content,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(container)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

private fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
