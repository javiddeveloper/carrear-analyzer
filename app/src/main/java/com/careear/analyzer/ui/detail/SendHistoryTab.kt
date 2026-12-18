package com.careear.analyzer.ui.detail

import com.careear.analyzer.ui.theme.Space
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.model.ResumeSource
import com.careear.analyzer.data.model.StoredResume
import com.careear.analyzer.data.sent.SendHistory
import com.careear.analyzer.data.sent.SendKind
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.common.Label

private fun fa(n: Number) = PersianText.toPersianDigits(n.toString())

/** This ad's sends, for the tab list: also decides whether the «ارسال‌ها» tab shows at all. */
@Composable
internal fun rememberSendHistory(job: JobPosting): List<SendHistory.Item> {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val log by c.sendLog.all.collectAsStateWithLifecycle()
    val apps by c.applicationStore.all.collectAsStateWithLifecycle()
    val bids by c.freelance.bids.all.collectAsStateWithLifecycle()
    return remember(job.key(), log, apps, bids) {
        val application = c.jobInsights.applicationsFor(job).first
        SendHistory.of(job, log, application, bids.firstOrNull { it.key == job.key() })
    }
}

private fun JobPosting.key() = "$siteId:$id"

/** «ارسال‌ها»: what was sent for this ad, when, where it stands, and the résumé that went with it. */
@Composable
internal fun SendHistoryTab(items: List<SendHistory.Item>, siteName: String, listState: LazyListState) = LazyColumn(
    Modifier.fillMaxSize(), state = listState,
    contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.xl),
    verticalArrangement = Arrangement.spacedBy(Space.cardGap),
) {
    items(items) { SendCard(it, siteName) }
}

@Composable
private fun SendCard(i: SendHistory.Item, siteName: String) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (i.kind == SendKind.Application) "رزومه در $siteName" else "پیشنهاد در $siteName",
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
            )
            Text(
                i.at?.let { PersianText.formatJalali(it) } ?: PersianText.toPersianDigits(i.siteDate.orEmpty()),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        i.status?.let { Text("وضعیت: $it", style = MaterialTheme.typography.bodyMedium) }
        if (i.kind == SendKind.Bid) BidPart(i)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        val r = i.resume
        if (r == null) Text(
            if (!i.logged) "این ارسال پیش از ثبت سابقه بوده؛ رزومه‌ای که همراهش رفته معلوم نیست."
            else "رزومه‌ای برای این دسته نداشتید.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        ) else ResumePart(r, i.resumeChosen, i.kind)
    }
}

@Composable
private fun BidPart(i: SendHistory.Item) {
    val facts = listOfNotNull(
        i.amount.takeIf { it > 0 }?.let { "مبلغ ${PersianText.toPersianDigits("%,d".format(java.util.Locale.US, it)).replace(',', '٬')} تومان" },
        i.days.takeIf { it > 0 }?.let { "${fa(it)} روز" },
    )
    if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
    if (i.message.isNotBlank()) {
        var open by rememberSaveable(i.message) { mutableStateOf(false) }
        Text(
            i.message, maxLines = if (open) Int.MAX_VALUE else 4,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
        )
        TextButton(onClick = { open = !open }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(if (open) "کوتاه کردن متن پیشنهاد" else "متن کامل پیشنهاد", maxLines = 1)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResumePart(r: StoredResume, chosen: Boolean, kind: SendKind) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("رزومه: ${r.displayTitle}", style = MaterialTheme.typography.titleSmall)
            Text(
                listOf(
                    r.category.label,
                    if (r.source == ResumeSource.Pdf) "فایل PDF، ${fa(r.pages)} صفحه" else "متنی، ${fa(r.text.length)} نویسه",
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Label(if (chosen) "انتخاب برای این آگهی" else "رزومهٔ اصلی")
    }
    if (kind == SendKind.Application) Text(
        "رزومه‌ای است که برنامه برای این آگهی در نظر داشت؛ خود سایت فایلی را می‌فرستد که در حسابتان در آن سایت گذاشته‌اید.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    r.profile?.let { p ->
        val head = listOfNotNull(
            p.targetRole.takeIf { it.isNotBlank() },
            p.seniority?.takeIf { it.isNotBlank() },
            p.yearsOfExperience?.let { y -> "${PersianText.toPersianDigits(if (y % 1f == 0f) y.toInt().toString() else y.toString())} سال سابقه" },
            p.location?.takeIf { it.isNotBlank() },
        )
        if (head.isNotEmpty()) Text(head.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
        p.summary?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content), maxLines = 4, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        if (p.skills.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            p.skills.take(12).forEach { s -> SuggestionChip(onClick = {}, label = { Text(s, maxLines = 1) }) }
        }
        p.experiences.take(4).forEach { e ->
            Text(
                "• " + listOfNotNull(e.role.takeIf { it.isNotBlank() }, e.company?.takeIf { it.isNotBlank() }, e.period?.takeIf { it.isNotBlank() }).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
            )
        }
    }
    if (r.text.isNotBlank()) com.careear.analyzer.ui.resume.RawText(r.text, fromPdf = r.source == ResumeSource.Pdf)
}
