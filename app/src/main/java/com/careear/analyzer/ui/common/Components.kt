package com.careear.analyzer.ui.common

import com.careear.analyzer.ui.theme.Space
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.careear.analyzer.ui.theme.AppTheme
import com.careear.analyzer.ui.theme.forRating

/**
 * The app's card: filled, borderless and softly rounded, a step lighter than the background.
 * [highlight] draws a thin primary ring, e.g. around a new item.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlight: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    /** A long press, e.g. to start choosing several cards. */
    onLongClick: (() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = containerColor)
    val border = if (highlight) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
    if (onLongClick != null) androidx.compose.material3.Card(
        modifier.clip(MaterialTheme.shapes.large).combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLongClick),
        shape = MaterialTheme.shapes.large, colors = colors, border = border, content = content,
    )
    else if (onClick != null) androidx.compose.material3.Card(onClick, modifier, shape = MaterialTheme.shapes.large, colors = colors, border = border, content = content)
    else androidx.compose.material3.Card(modifier, shape = MaterialTheme.shapes.large, colors = colors, border = border, content = content)
}

/** One segment of [PillTabs]: its label, an optional count, and whether its content is loading or failed. */
data class PillTab(val label: String, val count: Int? = null, val loading: Boolean = false, val error: Boolean = false)

/**
 * Pill-shaped segment tabs, as in the design: the selected one filled with the primary color,
 * the rest plain gray text. Each shows its own count, a small spinner while it loads, or a dot
 * when it failed, so the state of every site is visible without opening it.
 */
@Composable
fun PillTabs(tabs: List<PillTab>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = Space.md),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        tabs.forEachIndexed { i, tab ->
            val on = i == selected
            // A tab chosen by swiping the page scrolls into view in the row.
            val inView = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
            LaunchedEffect(on) { if (on) inView.bringIntoView() }
            Surface(
                onClick = { onSelect(i) },
                shape = androidx.compose.foundation.shape.CircleShape,
                color = if (on) MaterialTheme.colorScheme.primary else Color.Transparent,
                contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.bringIntoViewRequester(inView).heightIn(min = 40.dp).semantics { this.selected = on },
            ) {
                Row(
                    Modifier.padding(horizontal = Space.lg, vertical = Space.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    Text(tab.label, style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                    when {
                        tab.loading -> androidx.compose.material3.CircularProgressIndicator(
                            Modifier.size(12.dp), strokeWidth = 1.5.dp, color = androidx.compose.material3.LocalContentColor.current,
                        )
                        tab.error -> androidx.compose.foundation.layout.Box(
                            Modifier.size(6.dp).background(MaterialTheme.colorScheme.error, androidx.compose.foundation.shape.CircleShape),
                        )
                        // The count in a small circle (a pill once it has three digits).
                        tab.count != null -> androidx.compose.foundation.layout.Box(
                            Modifier
                                .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                                .background(
                                    if (on) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    androidx.compose.foundation.shape.CircleShape,
                                )
                                .padding(horizontal = Space.xs),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                com.careear.analyzer.data.util.PersianText.toPersianDigits(tab.count.toString()),
                                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 12.sp),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Accent colors for icon tiles, as in the chosen design. */
object Accents {
    val purple = Color(0xFF9B6BFF)
    val blue = Color(0xFF2F6BFF)
    val pink = Color(0xFFFF5C8A)
    val amber = Color(0xFFFFB627)
    val green = Color(0xFF34C46A)
    val teal = Color(0xFF14B8A6)
}

/** An icon on a round tile of its accent color. */
@Composable
fun IconTile(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 40.dp) {
    Surface(color = color, contentColor = Color.White, shape = androidx.compose.foundation.shape.CircleShape, modifier = modifier.size(size)) {
        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(size * 0.5f))
        }
    }
}

/** "۴.۲ ★" on a color that follows the score; the number is always shown, so color isn't the only cue. */
@Composable
fun RatingBadge(rating: Float, modifier: Modifier = Modifier) {
    val text = com.careear.analyzer.data.util.PersianText.toPersianDigits("%.1f".format(java.util.Locale.US, rating))
    Surface(
        color = AppTheme.rating.forRating(rating),
        contentColor = AppTheme.rating.onRating,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "امتیاز $text از ۵" },
    ) {
        Row(
            Modifier.padding(horizontal = Space.sm, vertical = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(14.dp))
        }
    }
}

/** Five stars filled to the rating, for the big summary number. Decorative: the number is read instead. */
@Composable
fun StarRow(rating: Float, modifier: Modifier = Modifier) {
    Row(modifier) {
        repeat(5) { i ->
            Icon(
                Icons.Filled.Star,
                contentDescription = null,
                tint = if (rating >= i + 0.5f) AppTheme.rating.forRating(rating) else MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** A small non-interactive label (tag, source, kind). */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainerHigh) {
    Surface(color = color, shape = RoundedCornerShape(6.dp), modifier = modifier) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = Space.sm, vertical = Space.xs),
        )
    }
}

/** Centered state for empty / error / not-started screens. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = Space.xxl, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(48.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        body?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        if (actionLabel != null && onAction != null) {
            OutlinedButton(onClick = onAction, modifier = Modifier.padding(top = Space.sm)) { Text(actionLabel, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        }
    }
}

/** Inline notice above content, e.g. "showing saved results; refresh failed". */
@Composable
fun InfoBanner(
    icon: ImageVector,
    text: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    isError: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = Space.md, end = Space.xs, top = Space.xs, bottom = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = Space.sm))
            if (actionLabel != null && onAction != null) TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = androidx.compose.material3.LocalContentColor.current), onClick = onAction) { Text(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, text = actionLabel, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        }
    }
}

/** Heading that starts a group in a list. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing?.invoke()
    }
}

/**
 * A list's sort order, behind one icon. [options] pairs each order with its label; the first is
 * the default. The icon is filled while an order other than the default is on.
 */
@Composable
fun <T> SortButton(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val label = options.firstOrNull { it.first == selected }?.second.orEmpty()
    Box(modifier) {
        IconButton(onClick = { open = true }) {
            Icon(
                Icons.AutoMirrored.Outlined.Sort,
                contentDescription = "مرتب‌سازی: $label",
                tint = if (selected == options.first().first) LocalContentColor.current else MaterialTheme.colorScheme.primary,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Text("مرتب‌سازی", Modifier.padding(horizontal = Space.lg, vertical = Space.sm), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            options.forEach { (key, text) ->
                DropdownMenuItem(
                    text = { Text(text, fontWeight = if (key == selected) FontWeight.Bold else null, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                    onClick = { open = false; onSelect(key) },
                    leadingIcon = { if (key == selected) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary) else Spacer(Modifier.size(24.dp)) },
                )
            }
        }
    }
}

/** Each site in its own color, so a long list can be scanned by site. */
fun siteColor(siteId: String): Color = when (siteId) {
    "jobinja" -> Color(0xFF26A69A)
    "jobvision" -> Color(0xFF7C8CFF)
    "e-estekhdam" -> Color(0xFFFF8A50)
    "karboom" -> Color(0xFFC77DFF)
    "irantalent" -> Color(0xFFFF6B6B)
    else -> Color(0xFF90A4AE)
}

/** A short, important fact (the ad's site, how old it is) as a tinted pill that reads at a glance. */
@Composable
fun MetaPill(text: String, tone: Color, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, modifier: Modifier = Modifier) {
    // Bright tones read well on the dark theme; on the light one the text is darkened to keep its contrast.
    val color = if (com.careear.analyzer.ui.theme.LocalDarkTheme.current) tone else androidx.compose.ui.graphics.lerp(tone, Color.Black, 0.4f)
    Row(
        modifier
            .heightIn(min = 32.dp)
            .background(color.copy(alpha = 0.15f), androidx.compose.foundation.shape.CircleShape)
            .padding(horizontal = Space.md, vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = color)
        else androidx.compose.foundation.layout.Box(Modifier.size(8.dp).background(color, androidx.compose.foundation.shape.CircleShape))
        Text(text, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}
