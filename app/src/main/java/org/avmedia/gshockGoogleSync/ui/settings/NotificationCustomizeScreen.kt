package org.avmedia.gshockGoogleSync.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.avmedia.gshockGoogleSync.notifications.AppOverride
import org.avmedia.gshockGoogleSync.notifications.EmojiMode
import org.avmedia.gshockGoogleSync.notifications.NotificationFormatter
import org.avmedia.gshockGoogleSync.notifications.NotificationStyle
import org.avmedia.gshockGoogleSync.notifications.NotificationStyleStore
import org.avmedia.gshockGoogleSync.notifications.ReplaceRule
import org.avmedia.gshockGoogleSync.notifications.WatchIcon
import org.avmedia.gshockGoogleSync.notifications.WatchLineLayout
import org.avmedia.gshockGoogleSync.services.NotificationInfo
import org.avmedia.gshockGoogleSync.services.NotificationMonitorService
import org.avmedia.gshockGoogleSync.ui.common.AppSubScreen
import org.avmedia.gshockGoogleSync.ui.common.BottomInsetSpacer
import org.avmedia.gshockGoogleSync.ui.common.ChoiceRow
import org.avmedia.gshockGoogleSync.ui.common.GroupDivider
import org.avmedia.gshockGoogleSync.ui.common.SectionHeader
import org.avmedia.gshockGoogleSync.ui.common.SettingsGroup
import org.avmedia.gshockGoogleSync.ui.common.SwitchRow
import org.avmedia.gshockGoogleSync.ui.common.Sym
import org.avmedia.gshockGoogleSync.ui.common.TonalAppButton
import org.avmedia.gshockapi.NotificationType
import kotlinx.coroutines.launch

/** The sample message the preview and the test button use. */
internal val SAMPLE_NOTIFICATION = NotificationInfo(
    packageName = "com.whatsapp", appName = "WhatsApp", title = "Alex",
    text = "Running late 😅 see you at the café at 7", shortText = "", type = NotificationType.MESSAGE,
    timestamp = 0L,
)

/** How phone notifications look on the watch and which ones are sent. Every change is saved at once. */
@Composable
fun NotificationCustomizeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var style by remember { mutableStateOf(NotificationStyleStore.load(context)) }
    val update = { s: NotificationStyle -> style = s; NotificationStyleStore.save(context, s) }
    AppSubScreen(title = "Notification style", onBack = onBack) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            NotificationCustomizeContent(style, update, onSendTest = { sendTest(style) })
            BottomInsetSpacer()
        }
    }
}

private fun sendTest(style: NotificationStyle): String {
    if (!org.avmedia.gshockapi.ble.Connection.isConnected()) return "Connect the watch first."
    NotificationMonitorService.send(SAMPLE_NOTIFICATION.copy(timestamp = System.currentTimeMillis()), style)
    return "Sent. Check the watch."
}

/**
 * Symbol samples for the icon test, sent as-is (no emoji or letter clean-up) to see what the watch font draws.
 * One symbol per row (space-separated in each group), because the watch line is short and long rows never arrived.
 */
private val SYMBOL_GROUPS = listOf(
    "Emoji" to "😀 😂 👍 🙏 🔥 🎉 ❤ ❤️ ⭐ ✅ ⚽ 👍🏽 🇮🇳",
    "Shape" to "★ ☆ ○ ● ◎ ◇ ◆ □ ■ △ ▲ ▽ ▼ ◯ ◈ ▣ ◐ ◑ ⊙",
    "Card" to "♠ ♣ ♥ ♦ ♤ ♧ ♡ ♢",
    "Music" to "♪ ♩ ♫ ♬ ♯ ♭",
    "Weather" to "☀ ☁ ☂ ☃ ☎ ☏ ✉ ⌚ ⏰ ♨ ☜ ☞",
    "Face" to "☺ ☻ ☹ ✓ ✔ ✗ ✘",
    "Arrow" to "→ ← ↑ ↓ ↔ ↕ ↗ ↘ ↙ ↖ ⇒ ⇔ » «",
    "Mark" to "※ 〒 〓 ♂ ♀ ° ℃ § ¶ † ‡ № ‰ ℡ ™ © ® • · …",
    "Math" to "∞ ∴ ∵ ≠ ≦ ≧ ≒ √ ∀ ∃ ∠ ⊥ ± × ÷ µ",
    "Number" to "① ② ③ ⑩ Ⅰ Ⅱ Ⅲ ㈱ ㎞ ㎏",
    "Line" to "─ │ ┌ ┐ └ ┘ ┼ ━ ┃",
    "Bracket" to "「 」 『 』 【 】 《 》 ・ 〜",
    "Money" to "€ £ ¥ ¢",
    "Letter" to "é ü ñ ß ç ø å Ж Я α β Σ Ω",
    "Asian" to "あ ア ｱ 日 本 한 中 ㄅ Ａ １",
    "Text" to ":) ;) :D :P :( <3 XD ^_^ -_- o_O T_T (y) \\o/ ¯\\_(ツ)_/¯ ʕ•ᴥ•ʔ (◕‿◕)",
)

private val SYMBOL_SAMPLES: List<Pair<String, String>> =
    SYMBOL_GROUPS.flatMap { (group, symbols) ->
        symbols.split(' ').filter { it.isNotEmpty() }.mapIndexed { i, s -> "$group ${i + 1}" to s }
    }

/** What each watch icon number is meant to be (the watch may draw its default icon instead). */
private val ICON_NAMES = listOf(
    "Other", "Incoming call", "Missed call", "Voicemail", "Chat", "Calendar / alarm", "Mail",
    "News", "Health", "Business", "Location", "Entertainment", "Condition", "Ads",
)

/** One test notification: [title] on line 1, [text] on line 2 and in the opened view. */
private data class IconTestItem(val type: NotificationType, val title: String, val text: String, val note: String)

private val ICON_TEST_ITEMS: List<IconTestItem> =
    NotificationType.entries.map { t -> IconTestItem(t, "Icon ${t.value}", ICON_NAMES.getOrElse(t.value) { t.name }, "Watch icon ${t.value}: ${ICON_NAMES.getOrElse(t.value) { t.name }}") } +
        SYMBOL_SAMPLES.map { (name, text) -> IconTestItem(NotificationType.MESSAGE, name, text, text) }

/** Sends [item] to the watch as-is (no style clean-up, so the watch shows what its font can draw). */
private fun sendTestItem(item: IconTestItem) {
    val n = org.avmedia.gshockapi.AppNotification(
        type = item.type, timestamp = org.avmedia.gshockapi.NotificationIds.timestamp(java.time.LocalDateTime.now()),
        // Title kept within 32 bytes like real notifications (longer rows never reached the watch); full row in the message.
        app = item.title, title = org.avmedia.gshockGoogleSync.notifications.NotificationFormatter.truncateUtf8(item.text, 32), text = item.text,
        id = org.avmedia.gshockapi.NotificationIds.next(),
    )
    org.avmedia.gshockapi.ProgressEvents.onNext("AppNotification", n)
}

/** Sends every [ICON_TEST_ITEMS] entry, [ICON_TEST_GAP_MS] apart. */
private fun sendIconTest(scope: kotlinx.coroutines.CoroutineScope, onStatus: (String) -> Unit) {
    if (!org.avmedia.gshockapi.ble.Connection.isConnected()) { onStatus("Connect the watch first."); return }
    scope.launch {
        ICON_TEST_ITEMS.forEachIndexed { i, item ->
            onStatus("Sending ${i + 1} of ${ICON_TEST_ITEMS.size}: ${item.title}")
            sendTestItem(item)
            kotlinx.coroutines.delay(ICON_TEST_GAP_MS)
        }
        onStatus("Done: ${ICON_TEST_ITEMS.size} sent.")
    }
}

private const val ICON_TEST_GAP_MS = 6_000L

/** Every test item as the app sends it, each with its own Send, to compare one by one with the watch. */
@Composable
private fun IconTestList(onStatus: (String) -> Unit) {
    SectionHeader(Sym.Notifications, "Icon and symbol test", subtitle = "Tap Send, then compare with the watch")
    SettingsGroup {
        ICON_TEST_ITEMS.forEachIndexed { i, item ->
            if (i > 0) GroupDivider()
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall)
                    Text(item.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = {
                    if (!org.avmedia.gshockapi.ble.Connection.isConnected()) onStatus("Connect the watch first.")
                    else { sendTestItem(item); onStatus("Sent ${item.title}. Check the watch.") }
                }) { Text("Send") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NotificationCustomizeContent(style: NotificationStyle, onChange: (NotificationStyle) -> Unit, onSendTest: () -> String) {
    var testResult by remember { mutableStateOf<String?>(null) }

    SectionHeader(Sym.Vibration, "Preview", subtitle = "How a message shows on a two-line watch")
    WatchPreview(style)
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        TonalAppButton("Send test notification", { testResult = onSendTest() }, Modifier.fillMaxWidth())
        testResult?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        TonalAppButton("Send all icon and symbol tests", { sendIconTest(scope) { testResult = it } }, Modifier.fillMaxWidth().padding(top = 8.dp))
        Text(
            "Sends all ${ICON_TEST_ITEMS.size} tests, 6 seconds apart. To send them one by one, see the list at the bottom.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    SectionHeader(Sym.Tune, "Watch lines")
    SettingsGroup {
        WatchLineLayout.entries.forEach { l ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .selectable(selected = l == style.layout, onClick = { onChange(style.copy(layout = l)) }, role = Role.RadioButton)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = l == style.layout, onClick = null)
                Text(l.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
            }
        }
        GroupDivider()
        Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
            Text("Message length on line 2: ${style.previewBytes} letters", style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = style.previewBytes.toFloat(),
                onValueChange = { onChange(style.copy(previewBytes = it.toInt())) },
                valueRange = NotificationStyle.MIN_PREVIEW.toFloat()..NotificationStyle.MAX_PREVIEW.toFloat(),
                steps = NotificationStyle.MAX_PREVIEW - NotificationStyle.MIN_PREVIEW - 1,
            )
        }
    }

    SectionHeader(Sym.Edit, "Text")
    SettingsGroup {
        ChoiceRow("Emoji", EmojiMode.entries.map { it.label }, style.emoji.ordinal, { onChange(style.copy(emoji = EmojiMode.entries[it])) },
            info = "Smileys turns common emoji into :) <3 (y). Remove drops them all. The watch cannot draw emoji.")
        GroupDivider()
        SwitchRow("Plain letters", style.transliterate, { onChange(style.copy(transliterate = it)) }, subtitle = "é → e, ß → ss, “quotes” → \"quotes\"")
        GroupDivider()
        LinesField(
            "Replace (one per line: find => replace)",
            style.replaceRules.joinToString("\n") { "${it.find} => ${it.replace}" },
        ) { text -> onChange(style.copy(replaceRules = parseRules(text))) }
        LinesField("Skip messages that start with (one per line)", style.skipPhrases.joinToString("\n")) { text ->
            onChange(style.copy(skipPhrases = text.lines().map { it.trim() }.filter { it.isNotEmpty() }))
        }
    }

    SectionHeader(Sym.Schedule, "Rules")
    SettingsGroup {
        SwitchRow("Quiet hours", style.quietHours, { onChange(style.copy(quietHours = it)) }, subtitle = "Nothing is sent in these hours. Calls still ring.")
        if (style.quietHours) {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TimeField("From", style.quietStartMin, Modifier.weight(1f)) { onChange(style.copy(quietStartMin = it)) }
                TimeField("To", style.quietEndMin, Modifier.weight(1f)) { onChange(style.copy(quietEndMin = it)) }
            }
        }
        GroupDivider()
        LinesField("Only send if it has one of these words (comma separated, empty = all)", style.allowWords.joinToString(", "), singleLine = true) {
            onChange(style.copy(allowWords = words(it)))
        }
        LinesField("Never send if it has one of these words (comma separated)", style.blockWords.joinToString(", "), singleLine = true) {
            onChange(style.copy(blockWords = words(it)))
        }
        GroupDivider()
        SwitchRow("Codes on top", style.codeOnTop, { onChange(style.copy(codeOnTop = it)) }, subtitle = "Login codes (4 to 8 digits) go on line 1")
        GroupDivider()
        SwitchRow("Remove from watch when cleared", style.deleteOnDismiss, { onChange(style.copy(deleteOnDismiss = it)) },
            subtitle = "Clearing a notification on the phone also removes it from the watch")
    }

    SectionHeader(Sym.Tune, "Per app", subtitle = "Pick the watch icon or a short name for one app")
    SettingsGroup {
        SwitchRow("Short app names", style.shortAppNames, { onChange(style.copy(shortAppNames = it)) },
            subtitle = "WhatsApp → WA, Instagram → IG, others shortened. An app's own \"Show as\" comes first.")
        GroupDivider()
        val context = LocalContext.current
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        TextButton(onClick = {
            scope.launch {
                val picked = org.avmedia.gshockGoogleSync.watch.AppStores.phoneNotifications(context)
                    .allowed(org.avmedia.gshockGoogleSync.watch.CurrentWatch.key())
                if (picked.isEmpty()) { testResult = "No apps are picked. Choose \"Only selected apps\" under Phone notifications first."; return@launch }
                val labels = org.avmedia.gshockGoogleSync.notifications.InstalledAppsCache.get(context).associate { it.packageName to it.label }
                val have = style.overrides.map { it.app.lowercase() }.toSet()
                val added = picked.mapNotNull { pkg ->
                    val label = labels[pkg] ?: pkg
                    if (label.lowercase() in have || pkg.lowercase() in have) null
                    else AppOverride(app = label, tag = org.avmedia.gshockGoogleSync.notifications.ShortAppNames.of(pkg, label))
                }.sortedBy { it.app.lowercase() }
                onChange(style.copy(overrides = style.overrides + added))
                testResult = "Added ${added.size} apps. Edit \"Show as\" to change a name."
            }
        }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Add all picked apps") }
        GroupDivider()
        style.overrides.forEachIndexed { i, o ->
            if (i > 0) GroupDivider()
            OverrideRow(
                o,
                onChange = { new -> onChange(style.copy(overrides = style.overrides.toMutableList().also { it[i] = new })) },
                onRemove = { onChange(style.copy(overrides = style.overrides.toMutableList().also { it.removeAt(i) })) },
            )
        }
        TextButton(onClick = { onChange(style.copy(overrides = style.overrides + AppOverride(app = "App name"))) }, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text("Add app")
        }
    }

    IconTestList { testResult = it }
}

/** Two lines in the watch's style, built by the same code that sends them. */
@Composable
private fun WatchPreview(style: NotificationStyle) {
    val n = remember(style) { NotificationFormatter.format(SAMPLE_NOTIFICATION, style, isMove = true) }
    Surface(
        shape = RoundedCornerShape(20.dp), color = Color(0xFF101114),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(n.app, color = Color(0xFFE8E8EC), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(n.title, color = Color(0xFFE8E8EC), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(n.text, color = Color(0xFF8A8A92), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A text box that keeps what is typed and reports every change. */
@Composable
private fun LinesField(label: String, initial: String, singleLine: Boolean = false, onText: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it; onText(it) },
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        textStyle = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

/** "22:00" style entry; only a valid time is kept. */
@Composable
private fun TimeField(label: String, minutes: Int, modifier: Modifier, onMinutes: (Int) -> Unit) {
    var text by remember { mutableStateOf("%02d:%02d".format(minutes / 60, minutes % 60)) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it; parseTime(it)?.let(onMinutes) },
        label = { Text(label) },
        singleLine = true,
        isError = parseTime(text) == null,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverrideRow(o: AppOverride, onChange: (AppOverride) -> Unit, onRemove: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            var app by remember { mutableStateOf(o.app) }
            var tag by remember { mutableStateOf(o.tag) }
            OutlinedTextField(app, { app = it; onChange(o.copy(app = it.trim())) }, label = { Text("App") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(tag, { tag = it; onChange(o.copy(tag = it)) }, label = { Text("Show as") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WatchIcon.entries.forEach { icon ->
                FilterChip(selected = o.icon == icon, onClick = { onChange(o.copy(icon = icon)) }, label = { Text(icon.label) })
            }
        }
        TextButton(onClick = onRemove) { Text("Remove", color = MaterialTheme.colorScheme.error) }
    }
}

internal fun parseRules(text: String): List<ReplaceRule> = text.lines().mapNotNull { line ->
    val parts = line.split("=>", limit = 2)
    if (parts.size == 2 && parts[0].trim().isNotEmpty()) ReplaceRule(parts[0].trim(), parts[1].trim()) else null
}

internal fun words(text: String): List<String> = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }

internal fun parseTime(text: String): Int? {
    val m = Regex("^(\\d{1,2}):(\\d{2})$").find(text.trim()) ?: return null
    val h = m.groupValues[1].toInt()
    val min = m.groupValues[2].toInt()
    return if (h in 0..23 && min in 0..59) h * 60 + min else null
}
