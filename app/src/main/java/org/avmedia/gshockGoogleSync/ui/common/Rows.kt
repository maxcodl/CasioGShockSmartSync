package org.avmedia.gshockGoogleSync.ui.common

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.avmedia.gshockGoogleSync.theme.card
import AppSwitch as Switch

/** True inside a [SettingsGroup]: cards drop their own background, the group draws it. */
val LocalGrouped = compositionLocalOf { false }

/** A small section title with an icon and optional subtitle: sits above a [SettingsGroup]. */
@Composable
fun SectionHeader(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** One big rounded surface that holds aligned rows. */
@Composable
fun SettingsGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .touchSpotlight(MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(28.dp.card()),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        CompositionLocalProvider(LocalGrouped provides true) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) { content() }
        }
    }
}

@Composable
fun SettingsSection(icon: ImageVector, title: String, content: @Composable ColumnScope.() -> Unit) {
    SectionHeader(icon, title)
    SettingsGroup(content = content)
}

@Composable
fun GroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 74.dp, end = 18.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    )
}

@Composable
fun RowDivider() {
    Spacer(Modifier.height(2.dp))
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
            .heightIn(min = 66.dp)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        leading?.invoke()
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (info != null) InfoButton(infoText = info)
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
    SettingRow(
        title = title,
        subtitle = subtitle,
        info = info,
        leading = leading ?: rowIcon(icon),
        modifier = Modifier.pressClickable { onChange(!checked) },
    ) {
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun ValueRow(title: String, value: String, onClick: () -> Unit, info: String? = null, icon: ImageVector? = null) {
    SettingRow(title = title, info = info, leading = rowIcon(icon), modifier = Modifier.pressClickable(onClick = onClick)) {
        val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        FilledTonalButton(
            onClick = onClick,
            interactionSource = source,
            modifier = Modifier.magnetic().pressScale(source),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        ) {
            AnimatedNumber(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** A setting row: [title] (and optional [subtitle]) on the left, a [SingleChoice] pill on the right. Faded when disabled. */
@Composable
fun ChoiceRow(title: String, options: List<String>, selected: Int, enabled: Boolean = true, subtitle: String? = null, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(if (enabled) Modifier else Modifier.alpha(0.45f)) {
            SingleChoice(options, selected) { if (enabled) onSelect(it) }
        }
    }
}

@Composable
fun SingleChoice(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val bounds = remember { mutableStateMapOf<Int, Pair<Float, Int>>() }
    val slide = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.75f, stiffness = 420f)
    val x by androidx.compose.animation.core.animateFloatAsState(bounds[selected]?.first ?: 0f, slide, label = "tabX")
    val w by androidx.compose.animation.core.animateFloatAsState((bounds[selected]?.second ?: 0).toFloat(), slide, label = "tabW")
    val pill = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(4.dp)
            .drawBehind {
                if (w > 0f) {
                    drawRoundRect(
                        pill,
                        topLeft = Offset(x, 0f),
                        size = Size(w, size.height),
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                }
            },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .pressClickable(pressedScale = 0.94f) { onSelect(i) }
                    .onGloballyPositioned { bounds[i] = it.positionInParent().x to it.size.width }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    maxLines = 1,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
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
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(animatedColor(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest)),
        contentAlignment = Alignment.Center,
    ) { icon() }
}

/** A round tonal chip holding an icon, for the front of a row. */
@Composable
fun rowIcon(icon: ImageVector?): (@Composable () -> Unit)? = icon?.let {
    {
        IconChip(
            active = true,
            icon = {
                Icon(it, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
            },
        )
    }
}

/** A round-ish "cookie" badge holding an icon (Material 3 Expressive shape). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CookieBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(androidx.compose.material3.MaterialShapes.Cookie9Sided.toShape())
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = content, modifier = Modifier.size(size * 0.5f))
    }
}

/** A card that shows only its icon and title until tapped, then opens to show its content. */
@Composable
fun AccordionCard(
    icon: ImageVector,
    title: String,
    initiallyOpen: Boolean = false,
    index: Int = 0,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable(title) { mutableStateOf(initiallyOpen) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .touchSpotlight(MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(28.dp.card()),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        CompositionLocalProvider(LocalGrouped provides true) {
            Column(Modifier.animateContentSize(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 420f))) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressClickable(pressedScale = 0.985f) { open = !open }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CookieBadge(icon, size = 42.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        if (subtitle != null) {
                            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    MorphIcon(
                        if (open) Sym.KeyboardArrowUp else Sym.KeyboardArrowDown,
                        contentDescription = if (open) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = open,
                    enter = androidx.compose.animation.expandVertically(tw(360)) + androidx.compose.animation.fadeIn(tw(300, 60)),
                    exit = androidx.compose.animation.shrinkVertically(tw(300)) + androidx.compose.animation.fadeOut(tw(180)),
                ) {
                    Column(Modifier.padding(bottom = 8.dp)) { content() }
                }
            }
        }
    }
}

/**
 * Inside [SettingsGroup]: a sleek grouped navigation/action row sharing the unified M3 Expressive
 * [CookieBadge] + `titleMedium` typography and chevron/badge trailing style.
 */
@Composable
fun GroupedLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(pressedScale = 0.985f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CookieBadge(icon, size = 40.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (trailing != null) {
            Text(
                trailing,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        } else {
            Icon(Sym.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * A tappable card in the same style as [AccordionCard] (cookie badge, title, rounded surface) for a row that opens
 * another screen or runs an action. [trailing] is a short label such as "Run"; without it a chevron is shown.
 */
@Composable
fun LinkCard(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailing: String? = null,
    index: Int = 0,
    onClick: () -> Unit,
) {
    val grouped = LocalGrouped.current
    if (grouped) {
        GroupedLinkRow(icon, title, subtitle, trailing, onClick)
        return
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .touchSpotlight(MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(28.dp.card()),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        GroupedLinkRow(icon, title, subtitle, trailing, onClick)
    }
}
