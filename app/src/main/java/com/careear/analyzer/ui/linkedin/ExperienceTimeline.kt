package com.careear.analyzer.ui.linkedin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.careear.analyzer.data.linkedin.LinkedInExperience
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.common.CompanyLogo
import com.careear.analyzer.ui.theme.Space
import java.time.YearMonth

/** Positions at one company in a row, as LinkedIn groups them; newest first. */
data class ExperienceGroup(val org: String?, val logo: String?, val roles: List<LinkedInExperience>) {
    /** From the first role's start to the last one's end (or now), in months. */
    val months: Int? get() = Career.span(roles.mapNotNull { Career.range(it.dates) })
}

object Career {
    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

    /** «Jun 2022 - Present · 4 yrs» or «2018 – 2020» → start and end months; null if unreadable. */
    fun range(dates: String?, now: YearMonth = YearMonth.now()): Pair<YearMonth, YearMonth>? {
        val head = dates?.substringBefore("·")?.trim() ?: return null
        val parts = head.split(Regex("""\s*[-–]\s*"""))
        if (parts.size != 2) return null
        fun month(s: String, end: Boolean): YearMonth? {
            if (s.equals("Present", true)) return now
            val year = Regex("""\d{4}""").find(s)?.value?.toInt() ?: return null
            val m = MONTHS.indexOf(s.take(3).lowercase()).takeIf { it >= 0 }?.plus(1) ?: if (end) 12 else 1
            return YearMonth.of(year, m)
        }
        val a = month(parts[0], false) ?: return null
        val b = month(parts[1], true) ?: return null
        return if (b < a) null else a to b
    }

    /** Months covered by [ranges], overlaps counted once. */
    fun span(ranges: List<Pair<YearMonth, YearMonth>>): Int? {
        if (ranges.isEmpty()) return null
        var total = 0L
        var cur: Pair<YearMonth, YearMonth>? = null
        ranges.sortedBy { it.first }.forEach { r ->
            val c = cur
            cur = when {
                c == null -> r
                r.first <= c.second -> c.first to maxOf(c.second, r.second)
                else -> { total += months(c); r }
            }
        }
        cur?.let { total += months(it) }
        return total.toInt()
    }

    private fun months(r: Pair<YearMonth, YearMonth>) = (r.second.year - r.first.year) * 12L + (r.second.monthValue - r.first.monthValue) + 1

    /** «۶ سال و ۵ ماه». */
    fun label(months: Int): String {
        val y = months / 12; val m = months % 12
        val parts = listOfNotNull(y.takeIf { it > 0 }?.let { "$it سال" }, m.takeIf { it > 0 }?.let { "$it ماه" })
        return PersianText.toPersianDigits(parts.joinToString(" و ").ifEmpty { "کمتر از یک ماه" })
    }

    /** Consecutive positions at the same company become one group. */
    fun groups(items: List<LinkedInExperience>): List<ExperienceGroup> {
        val out = ArrayList<ExperienceGroup>()
        items.forEach { e ->
            val last = out.lastOrNull()
            if (last != null && e.org != null && last.org != null && squash(last.org) == squash(e.org)) {
                out[out.size - 1] = last.copy(roles = last.roles + e, logo = last.logo ?: e.logo)
            } else out += ExperienceGroup(e.org, e.logo, listOf(e))
        }
        return out
    }

    private fun squash(t: String) = t.lowercase().filter { it.isLetterOrDigit() }
}

private val LOGO = 48.dp

/**
 * The work history as LinkedIn shows it: each company with its logo; several roles at one company
 * on a line from newest to oldest, so the path through the company reads at a glance. Above it,
 * the career in numbers.
 */
@Composable
fun ExperienceTimeline(items: List<LinkedInExperience>, fa: (String?) -> String?) {
    val groups = remember(items) { Career.groups(items) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.lg)) {
        CareerSummary(items, groups)
        groups.forEachIndexed { i, g ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            if (g.roles.size == 1) SingleRole(g, fa) else GroupedRoles(g, fa)
        }
    }
}

@Composable
private fun CareerSummary(items: List<LinkedInExperience>, groups: List<ExperienceGroup>) {
    val total = remember(items) { Career.span(items.mapNotNull { Career.range(it.dates) }) }
    val companies = groups.mapNotNull { it.org }.distinctBy { it.lowercase() }.size
    val promoted = groups.count { it.roles.size > 1 }
    val facts = listOfNotNull(
        total?.let { "سابقه" to Career.label(it) },
        companies.takeIf { it > 0 }?.let { "شرکت" to PersianText.toPersianDigits(it.toString()) },
        promoted.takeIf { it > 0 }?.let { "رشد در یک شرکت" to PersianText.toPersianDigits(it.toString()) + " بار" },
    )
    if (facts.isEmpty()) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        facts.forEach { (k, v) ->
            Column(
                Modifier.weight(1f).background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.medium).padding(Space.md),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                Text(v, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(k, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SingleRole(g: ExperienceGroup, fa: (String?) -> String?) {
    val e = g.roles.first()
    Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
        CompanyLogo(g.logo, g.org ?: e.title, size = LOGO)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(fa(e.title) ?: e.title, style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content), fontWeight = FontWeight.SemiBold)
            g.org?.let { Text(it, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content)) }
            RoleMeta(e, fa)
        }
    }
}

@Composable
private fun GroupedRoles(g: ExperienceGroup, fa: (String?) -> String?) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.CenterVertically) {
            CompanyLogo(g.logo, g.org ?: "", size = LOGO)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text(g.org.orEmpty(), style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content), fontWeight = FontWeight.SemiBold)
                Text(
                    PersianText.toPersianDigits("${g.roles.size} نقش") + (g.months?.let { "، " + Career.label(it) } ?: ""),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        g.roles.forEachIndexed { i, e ->
            val last = i == g.roles.lastIndex
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                // The line through the company: a dot per role, joined to the next (older) one.
                Column(Modifier.width(LOGO).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(2.dp).height(Space.md + 4.dp).background(MaterialTheme.colorScheme.outlineVariant))
                    Box(Modifier.size(10.dp).background(if (i == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape))
                    if (!last) Box(Modifier.width(2.dp).weight(1f).background(MaterialTheme.colorScheme.outlineVariant))
                }
                Column(Modifier.weight(1f).padding(top = Space.md, bottom = if (last) 0.dp else Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text(fa(e.title) ?: e.title, style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content), fontWeight = FontWeight.SemiBold)
                    RoleMeta(e, fa)
                }
            }
        }
    }
}

@Composable
private fun RoleMeta(e: LinkedInExperience, fa: (String?) -> String?) {
    e.dates?.let { Text(LiFa.dates(it) ?: it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    e.place?.let { Text(fa(it) ?: it, style = MaterialTheme.typography.labelMedium.copy(textDirection = TextDirection.Content), color = MaterialTheme.colorScheme.onSurfaceVariant) }
    e.description?.let { d ->
        var open by remember { mutableStateOf(false) }
        Text(fa(d) ?: d, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content), maxLines = if (open) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Space.xs))
        if (d.length > 160) TextButton(onClick = { open = !open }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp)) { Text(if (open) "کمتر" else "بیشتر") }
    }
}
