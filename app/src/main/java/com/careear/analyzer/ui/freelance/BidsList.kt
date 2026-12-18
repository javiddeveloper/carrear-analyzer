package com.careear.analyzer.ui.freelance

import com.careear.analyzer.ui.theme.Space
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.freelance.BidRecord
import com.careear.analyzer.data.freelance.BidStatus
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.analysis.ChartColors
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.common.EmptyState
import com.careear.analyzer.ui.common.siteColor

fun BidStatus.color(): Color = when (this) {
    BidStatus.Draft -> Color(0xFF8A93A6)
    BidStatus.Sent -> ChartColors.info
    BidStatus.Won -> ChartColors.good
    BidStatus.Lost -> ChartColors.bad
    BidStatus.Closed -> ChartColors.mid
}

/**
 * Bids in one list. [byFit] lists them as assessments (the «پروژه‌ها» side of analyses, best
 * fit first); otherwise as applications, newest first with a status filter.
 */
@Composable
fun BidsList(onOpenJob: (JobPosting) -> Unit, byFit: Boolean, modifier: Modifier = Modifier) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val all by c.freelance.bids.all.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf<BidStatus?>(null) }
    if (all.isEmpty()) {
        EmptyState(
            if (byFit) Icons.Outlined.AutoAwesome else Icons.Outlined.WorkOutline,
            if (byFit) "هنوز پروژه‌ای بررسی نشده" else "هنوز پیشنهادی نداده‌اید",
            "پروژه‌های پونیشا و کارلنسر را از جستجو باز کنید و «ساخت پیشنهاد» را بزنید: تطابق با رزومه، قیمت و متن پیشنهاد مخصوص همان پروژه ساخته می‌شود و این‌جا می‌ماند.",
            modifier = modifier.fillMaxSize(),
        )
        return
    }
    val shown = if (byFit) all.sortedByDescending { it.draft.fit } else all.filter { filter == null || it.status == filter }
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.cardGap),
    ) {
        if (!byFit) item(key = "filter") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("همه ${PersianText.toPersianDigits(all.size.toString())}", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) })
                BidStatus.entries.forEach { s ->
                    val n = all.count { it.status == s }
                    if (n > 0) FilterChip(selected = filter == s, onClick = { filter = if (filter == s) null else s }, label = { Text("${s.label} ${PersianText.toPersianDigits(n.toString())}", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) })
                }
            }
        }
        items(shown, key = { it.key }) { r -> BidRow(r) { onOpenJob(r.job) } }
    }
}

@Composable
private fun BidRow(r: BidRecord, onClick: () -> Unit) = AppCard(Modifier.fillMaxWidth(), onClick = onClick) {
    val site = JobSites.all.firstOrNull { it.id == r.job.siteId }
    Row(Modifier.padding(Space.md), verticalAlignment = Alignment.CenterVertically) {
        com.careear.analyzer.ui.analysis.ScoreRing(r.draft.fit, 48.dp, 5.dp)
        Column(Modifier.weight(1f).padding(start = Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(r.job.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(site?.name, price(r.draft.amount), r.draft.days.takeIf { it > 0 }?.let { "${PersianText.toPersianDigits(it.toString())} روز" }).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium, color = site?.let { siteColor(it.id) } ?: MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                (r.sentAt ?: r.createdAt).let { (if (r.sentAt != null) "ارسال " else "ساخته ") + PersianText.formatJalali(it) } + (r.projectStatus?.let { " · پروژه: $it" } ?: ""),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(color = r.status.color().copy(alpha = 0.16f), shape = MaterialTheme.shapes.small) {
            Text(r.status.label, color = r.status.color(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(horizontal = Space.sm, vertical = Space.xs))
        }
    }
}
