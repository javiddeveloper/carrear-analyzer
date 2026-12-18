package com.careear.analyzer.ui.common

import com.careear.analyzer.ui.theme.Space
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Add
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** One number in a header: the value big, what it is below; a tappable one leads to more. */
data class HeaderStat(
    val value: String,
    val label: String,
    val color: Color? = null,
    val onClick: (() -> Unit)? = null,
)

/**
 * The one header style of the app's detail pages (company, ad, analysis): logo with the name and
 * a second line, where it's from, up to three equal one-line [stats], then optional [actions].
 * Put it in a [collapsingHeader] and show [CollapsedTitle] in the top bar, so the name is never
 * on screen twice.
 */
@Composable
fun EntityHeader(
    logoUrl: String?,
    title: String,
    subtitle: String?,
    source: String,
    sourceColor: Color,
    stats: List<HeaderStat>,
    modifier: Modifier = Modifier,
    logoName: String? = subtitle,
    onTitleClick: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = Space.lg).padding(top = Space.xs, bottom = Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
            CompanyLogo(logoUrl, logoName ?: title, size = 64.dp)
            Column(
                Modifier.weight(1f).clip(MaterialTheme.shapes.small)
                    .then(if (onTitleClick != null) Modifier.clickable(onClickLabel = "باز کردن", onClick = onTitleClick) else Modifier),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.padding(top = Space.xs)) {
                    Box(Modifier.size(8.dp).background(sourceColor, CircleShape))
                    Text(source, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (stats.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.fillMaxWidth()) {
            stats.forEach { StatTile(it, Modifier.weight(1f)) }
        }
        actions?.let { Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically, content = it) }
    }
}

/** One number over its label, each kept on one line. */
@Composable
fun StatTile(stat: HeaderStat, modifier: Modifier = Modifier) {
    Surface(
        onClick = stat.onClick ?: {},
        enabled = stat.onClick != null,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.heightIn(min = 64.dp),
    ) {
        Column(Modifier.padding(horizontal = Space.sm, vertical = Space.md), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(stat.value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = stat.color ?: MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            Text(stat.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The page's name in the top bar, only once the header holding it has slid away. */
@Composable
fun CollapsedTitle(visible: Boolean, text: String) {
    AnimatedVisibility(visible, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
        Text(text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Green for fresh (a day), blue within a week, amber for older; grey when unknown. */
@Composable
fun freshnessColor(days: Int?): Color = when {
    days == null -> MaterialTheme.colorScheme.onSurfaceVariant
    days <= 1 -> Color(0xFF34C46A)
    days <= 7 -> MaterialTheme.colorScheme.primary
    else -> Color(0xFFF5B425)
}

/** «دنبال کردن» filled, as the page's main action; once following, a quiet outlined «دنبال می‌کنید». */
@Composable
/**
 * Same shape everywhere. [primary] fills it, for a page whose main action it is (the company);
 * where another button is the main one (the ad's «ارسال رزومه»), it's tonal so only one stands out.
 */
fun FollowButton(following: Boolean, modifier: Modifier = Modifier, primary: Boolean = true, onClick: () -> Unit) {
    AnimatedContent(following, modifier = modifier, label = "follow") { on ->
        val m = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        if (on) OutlinedButton(onClick = onClick, modifier = m) {
            Icon(androidx.compose.material.icons.Icons.Outlined.NotificationsActive, null, Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("دنبال می‌کنید", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        } else if (!primary) FilledTonalButton(onClick = onClick, modifier = m) {
            Icon(androidx.compose.material.icons.Icons.Outlined.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("دنبال کردن شرکت", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        } else Button(onClick = onClick, modifier = m) {
            Icon(androidx.compose.material.icons.Icons.Outlined.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("دنبال کردن", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}
