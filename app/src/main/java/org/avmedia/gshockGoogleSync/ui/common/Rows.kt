package org.avmedia.gshockGoogleSync.ui.common

import androidx.compose.animation.animateContentSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.material3.toShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.width
import org.avmedia.gshockGoogleSync.theme.card
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import AppSwitch as Switch

/** True inside a [SettingsGroup]: cards drop their own background, the group draws it. */
val LocalGrouped = compositionLocalOf { false }

/** A small section title with an icon: sits above a [SettingsGroup]. */
@Composable
fun SectionHeader(icon: ImageVector, title: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** One big rounded surface that holds aligned rows. */
@Composable
fun SettingsGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    androidx.compose.material3.Surface(
        modifier = modifier
            .entrance(0)
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .touchSpotlight(MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(36.dp.card()),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        CompositionLocalProvider(LocalGrouped provides true) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) { content() }
        }
    }
}

@Composable
fun SettingsSection(icon: ImageVector, title: String, content: @Composable ColumnScope.() -> Unit) {
    SectionHeader(icon, title)
    SettingsGroup(content = content)
}

@Composable
fun RowDivider() {
    androidx.compose.foundation.layout.Spacer(Modifier.height(2.dp))
}

@Composable
fun SettingRow(
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    title: String,
    subtitle: String? = null,
    info: String? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        leading?.invoke()
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
                if (info != null) InfoButton(infoText = info)
            }
            if (subtitle != null) {
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
    }
}

@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    info: String? = null,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    icon: ImageVector? = null,
) {
    SettingRow(title = title, subtitle = subtitle, info = info, leading = leading ?: rowIcon(icon),
        modifier = Modifier.pressClickable { onChange(!checked) }) {
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun ValueRow(title: String, value: String, onClick: () -> Unit, info: String? = null, icon: ImageVector? = null) {
    SettingRow(title = title, info = info, leading = rowIcon(icon), modifier = Modifier.pressClickable(onClick = onClick)) {
        val source = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        androidx.compose.material3.FilledTonalButton(
            onClick = onClick,
            interactionSource = source,
            modifier = Modifier.magnetic().pressScale(source),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        ) { Text(value, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
fun SingleChoice(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    // 02 Tab indicator: one pill slides (and resizes) to the chosen option instead of each option lighting up.
    val bounds = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateMapOf<Int, Pair<Float, Int>>() }
    val slide = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.75f, stiffness = 420f)
    val x by androidx.compose.animation.core.animateFloatAsState(bounds[selected]?.first ?: 0f, slide, label = "tabX")
    val w by androidx.compose.animation.core.animateFloatAsState((bounds[selected]?.second ?: 0).toFloat(), slide, label = "tabW")
    val pill = MaterialTheme.colorScheme.primary
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(4.dp)
            .drawBehind {
                if (w > 0f) drawRoundRect(
                    pill,
                    topLeft = androidx.compose.ui.geometry.Offset(x, 0f),
                    size = androidx.compose.ui.geometry.Size(w, size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f),
                )
            },
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                modifier = Modifier
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .pressClickable(pressedScale = 0.92f) { onSelect(i) }
                    .onGloballyPositioned { bounds[i] = it.positionInParent().x to it.size.width }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    maxLines = 1,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = animatedColor(if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant),
                )
            }
        }
    }
}

@Composable
fun ChoiceRow(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit, info: String? = null, icon: ImageVector? = null) {
    SettingRow(title = title, info = info, leading = rowIcon(icon)) {
        SingleChoice(options, selected, onSelect)
    }
}

/** A row with a round icon chip in front, used for the Actions list. */
@Composable
fun IconChip(icon: @Composable () -> Unit, active: Boolean) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .size(44.dp)
            .androidx_clip()
            .androidx_bg(animatedColor(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest)),
        contentAlignment = Alignment.Center,
    ) { icon() }
}

private fun Modifier.androidx_clip(): Modifier = this.then(Modifier.clip(androidx.compose.foundation.shape.CircleShape))
private fun Modifier.androidx_bg(c: androidx.compose.ui.graphics.Color): Modifier = this.then(Modifier.background(c))

/** A round tonal chip holding an icon, for the front of a row. */
@Composable
fun rowIcon(icon: ImageVector?): (@Composable () -> Unit)? = icon?.let {
    {
        IconChip(active = true, icon = {
            Icon(it, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(24.dp))
        })
    }
}


/** A round-ish "cookie" badge holding an icon (Material 3 Expressive shape). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CookieBadge(icon: ImageVector, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 48.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(androidx.compose.material3.MaterialShapes.Cookie9Sided.toShape())
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(size * 0.5f))
    }
}

/** A card that shows only its icon and title until tapped, then opens to show its content. */
@Composable
fun AccordionCard(
    icon: ImageVector,
    title: String,
    initiallyOpen: Boolean = false,
    index: Int = 0,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(title) { androidx.compose.runtime.mutableStateOf(initiallyOpen) }
    androidx.compose.material3.Surface(
        modifier = Modifier.entrance(index).fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            .touchSpotlight(MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(36.dp.card()),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        CompositionLocalProvider(LocalGrouped provides true) {
            Column(Modifier.animateContentSize(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 380f))) {
                Row(
                    modifier = Modifier.fillMaxWidth().pressClickable(pressedScale = 0.98f) { open = !open }.padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CookieBadge(icon)
                    androidx.compose.foundation.layout.Spacer(Modifier.width(16.dp))
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    MorphIcon(
                        if (open) Sym.KeyboardArrowUp else Sym.KeyboardArrowDown,
                        contentDescription = if (open) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = open,
                    enter = androidx.compose.animation.expandVertically(tw(500)) + androidx.compose.animation.fadeIn(tw(450, 100)),
                    exit = androidx.compose.animation.shrinkVertically(tw(450)) + androidx.compose.animation.fadeOut(tw(250)),
                ) {
                    Column(Modifier.padding(bottom = 8.dp)) { content() }
                }
            }
        }
    }
}
