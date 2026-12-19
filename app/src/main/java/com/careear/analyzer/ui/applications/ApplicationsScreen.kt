package com.careear.analyzer.ui.applications

import com.careear.analyzer.ui.theme.Space
import com.careear.analyzer.ui.common.rememberChoice
import com.careear.analyzer.ui.common.siteColor
import com.careear.analyzer.ui.common.SortButton
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.careear.analyzer.ui.common.AppCard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.applications.SiteResult
import com.careear.analyzer.data.applications.Stage
import com.careear.analyzer.data.applications.TrackedApplication
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.ui.analysis.ChartColors
import com.careear.analyzer.ui.analysis.DonutWithLegend
import com.careear.analyzer.ui.analysis.Slice
import com.careear.analyzer.ui.analysis.fa
import com.careear.analyzer.ui.common.AppIcons
import com.careear.analyzer.ui.common.CompanyLogo
import com.careear.analyzer.ui.common.EmptyState
import com.careear.analyzer.ui.common.VerificationOverlay
import com.careear.analyzer.ui.openInCustomTab
import com.careear.analyzer.ui.profile.AccountsViewModel
import com.careear.analyzer.ui.profile.SiteLogin

private val contentDir = TextDirection.Content

fun Stage.color(): Color = when (this) {
    Stage.Sent -> ChartColors.neutral
    Stage.Seen -> ChartColors.info
    Stage.Interview -> ChartColors.good
    Stage.Hired -> Color(0xFF1B5E20)
    Stage.Rejected -> ChartColors.bad
    Stage.Closed -> Color(0xFF616161)
}

/** Applications tab: every résumé sent on a signed-in site, with its status and what changed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplicationsScreen(
    /** Opens the ad in the app's own ad screen. */
    onOpenJob: (com.careear.analyzer.data.model.JobPosting) -> Unit,
    vm: ApplicationsViewModel = viewModel(factory = AppViewModels.Factory),
    accountsVm: AccountsViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val context = LocalContext.current
    val all by vm.all.collectAsStateWithLifecycle()
    val sites by vm.sites.collectAsStateWithLifecycle()
    val problems by vm.problems.collectAsStateWithLifecycle()
    val checkedAt by vm.checkedAt.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val trackingLogin by vm.trackingLogin.collectAsStateWithLifecycle()
    val jobs = (context.applicationContext as CareearApp).container.jobRepository
    val verifying by jobs.sitesNeedingVerification.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf<Stage?>(null) }
    var sort by rememberChoice("applications.sort", ApplicationSort.Newest)
    val signedIn = sites.filter { it.second }.map { it.first.id }.toSet()
    val shown = all.filter { it.siteId in signedIn }
    // Résumés sent to job boards and bids sent to freelance projects are different processes.
    var kind by rememberSaveable { mutableStateOf(0) }
    val shelf = com.careear.analyzer.ui.common.rememberShelf()
    val savedJobs by shelf.saved.collectAsStateWithLifecycle()
    val bids by (context.applicationContext as CareearApp).container.freelance.bids.all.collectAsStateWithLifecycle()

    Scaffold(topBar = {
        TopAppBar(
            title = {
                Column {
                    Text("آگهی‌ها", fontWeight = FontWeight.Bold)
                    if (kind == 0) checkedAt.values.minOrNull()?.let {
                        Text("آخرین بررسی: ${PersianText.formatJalali(it)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            actions = {
                com.careear.analyzer.ui.common.HelpButton(
                    when (kind) {
                        2 -> com.careear.analyzer.ui.common.HelpTopics.saved
                        3 -> com.careear.analyzer.ui.common.HelpTopics.recent
                        4 -> com.careear.analyzer.ui.common.HelpTopics.hidden
                        else -> com.careear.analyzer.ui.common.HelpTopics.applications(kind == 1)
                    }
                )
                if (kind == 0 && shown.isNotEmpty()) SortButton(ApplicationSort.entries.map { it to it.label }, sort, { sort = it })
                if (kind == 0) {
                    if (refreshing) CircularProgressIndicator(Modifier.padding(end = Space.lg).size(22.dp), strokeWidth = 2.dp)
                    else if (signedIn.isNotEmpty()) IconButton(onClick = vm::refresh) { Icon(Icons.Outlined.Refresh, "بررسی دوباره") }
                }
            },
        )
    }) { outer ->
      Column(Modifier.padding(outer).fillMaxSize()) {
        // Everything kept about ads, in one place: what was sent (jobs, freelance bids), then what was bookmarked,
        // opened lately or hidden.
        com.careear.analyzer.ui.common.PillTabs(
            listOf(
                com.careear.analyzer.ui.common.PillTab("ارسال‌شده", count = shown.size.takeIf { it > 0 }),
                com.careear.analyzer.ui.common.PillTab("پیشنهاد فریلنس", count = bids.count { it.status != com.careear.analyzer.data.freelance.BidStatus.Draft }.takeIf { it > 0 }),
                com.careear.analyzer.ui.common.PillTab("نشان‌شده", count = savedJobs.size.takeIf { it > 0 }),
                com.careear.analyzer.ui.common.PillTab("دیده‌شده"),
                com.careear.analyzer.ui.common.PillTab("پنهان"),
            ),
            selected = kind, onSelect = { kind = it }, modifier = Modifier.padding(vertical = Space.sm),
        )
        val padding = PaddingValues(0.dp)
        when (kind) {
            2 -> Box(Modifier.weight(1f)) { com.careear.analyzer.ui.search.SavedJobsScreen(onBack = {}, onOpenJob = onOpenJob, embedded = true) }
            3 -> Box(Modifier.weight(1f)) { com.careear.analyzer.ui.search.RecentJobsScreen(onBack = {}, onOpenJob = onOpenJob, embedded = true) }
            4 -> Box(Modifier.weight(1f)) { com.careear.analyzer.ui.search.HiddenJobsScreen(onBack = {}, onOpenJob = onOpenJob, embedded = true) }
            else -> {}
        }
        if (kind == 1) com.careear.analyzer.ui.freelance.BidsList(onOpenJob, byFit = false, modifier = Modifier.weight(1f))
        else if (kind == 0) Box(Modifier.weight(1f)) {
        if (signedIn.isEmpty()) {
            EmptyState(
                icon = AppIcons.Resume,
                title = "پیگیری رزومه‌ها را روشن کنید",
                body = "برای این‌که اپ وضعیت رزومه‌ها را بخواند و خبر بدهد، یک بار داخل خود اپ وارد سایت شوید. ورود در کروم برای اپ خوانا نیست؛ بقیهٔ کارها مثل قبل در کروم می‌ماند.",
                actionLabel = "اتصال ${sites.firstOrNull()?.first?.name ?: "سایت"} برای پیگیری",
                onAction = { sites.firstOrNull()?.first?.let(vm::startTrackingLogin) },
                modifier = Modifier.padding(padding).fillMaxSize(),
            )
        } else LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
        ) {
            items(sites.filter { !it.second }, key = { "login:" + it.first.id }) { (site, _) ->
                Banner("برای پیگیری رزومه‌های ${site.name}، یک بار داخل اپ وارد شوید.", "اتصال برای پیگیری") { vm.startTrackingLogin(site) }
            }
            items(problems.entries.toList(), key = { "problem:" + it.key }) { (siteId, result) ->
                val site = JobSites.all.first { it.id == siteId }
                // A Chrome login can't be read by the app: offer the in-app login made for tracking.
                if (result is SiteResult.NeedsLogin) Banner("پیگیری ${site.name} خاموش است: اپ به ورود شما در کروم دسترسی ندارد.", "اتصال برای پیگیری") { vm.startTrackingLogin(site) }
                else Banner("${site.name}: ${(result as? SiteResult.Failed)?.message.orEmpty()}", "تلاش دوباره", vm::refresh)
            }
            // Counts per stage double as the filter: one row instead of a chart card plus chips.
            if (shown.isNotEmpty()) item(key = "stages") {
                StageStrip(shown, filter, onSelect = { filter = it })
            }
            if (shown.isEmpty() && refreshing) item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { Text("در حال خواندن درخواست‌ها…") }
            }
            items(sort.apply(shown.filter { filter == null || it.stage == filter }), key = { it.key }) { a ->
                ApplicationCard(a) { a.toJob()?.let(onOpenJob) ?: a.url?.let { openInCustomTab(context, it) } }
            }
        }
        }
      }
    }

    trackingLogin?.let { site ->
        com.careear.analyzer.ui.profile.TrackingLoginDialog(site, onDone = vm::finishTrackingLogin, onCancel = vm::cancelTrackingLogin)
    }
    verifying.firstOrNull { it in signedIn }?.let { id ->
        VerificationOverlay(JobSites.all.first { it.id == id }, onCancel = {})
    }
}

@Composable
private fun Banner(text: String, action: String, onAction: () -> Unit) = Card(
    Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
) {
    Row(Modifier.padding(start = Space.lg, end = Space.xs, top = Space.sm, bottom = Space.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = androidx.compose.material3.LocalContentColor.current), onClick = onAction) { Text(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, text = action, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
    }
}

/** «همه ۸۴، دیده‌شده ۱۲، …»: each stage's count in its color; tapping one shows only that stage. */
@Composable
private fun StageStrip(items: List<TrackedApplication>, selected: Stage?, onSelect: (Stage?) -> Unit) {
    val stages = listOf<Stage?>(null) + Stage.entries.filter { s -> items.any { it.stage == s } }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        stages.forEach { stage ->
            val on = selected == stage
            val color = stage?.color() ?: MaterialTheme.colorScheme.onSurface
            Surface(
                onClick = { onSelect(if (on) null else stage) },
                shape = MaterialTheme.shapes.medium,
                color = if (on) color.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainer,
                border = if (on) androidx.compose.foundation.BorderStroke(1.dp, color) else null,
                modifier = Modifier.semantics { this.selected = on },
            ) {
                Column(Modifier.padding(horizontal = Space.lg, vertical = Space.sm)) {
                    Text(fa(items.count { stage == null || it.stage == stage }), style = MaterialTheme.typography.titleMedium, color = color)
                    Text(stage?.label ?: "همه", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * One application: title with its status, company and site, then the dates on one line.
 */
@Composable
private fun ApplicationCard(a: TrackedApplication, onClick: () -> Unit) {
    val isNew = a.history.size > 1 && System.currentTimeMillis() - a.changedAt < DAY
    AppCard(Modifier.fillMaxWidth(), onClick = onClick, highlight = isNew) {
        Row(Modifier.padding(Space.md), horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.Top) {
            CompanyLogo(a.logoUrl, a.company, size = 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.Top) {
                    Text(a.title, style = MaterialTheme.typography.titleSmall.copy(textDirection = contentDir), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    StatusChip(a.status.ifBlank { a.stage.label }, a.stage.color())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text(a.company, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    SiteChip(a.siteId)
                    if (isNew) StatusChip("تازه", MaterialTheme.colorScheme.primary)
                }
                val dates = listOfNotNull(
                    a.appliedAt?.let { "ارسال " + PersianText.toPersianDigits(it) },
                    a.seenAt?.let { "دیده شد " + PersianText.toPersianDigits(it) },
                ).joinToString("، ")
                if (dates.isNotEmpty()) Text(dates, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}


@Composable
private fun SiteChip(siteId: String) {
    val name = JobSites.all.firstOrNull { it.id == siteId }?.name ?: siteId
    val color = siteColor(siteId)
    Row(
        Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = Space.sm, vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Box(Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(color))
        Text(name, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatusChip(text: String, color: Color) = Text(
    text,
    color = color,
    style = MaterialTheme.typography.labelMedium,
    fontWeight = FontWeight.Bold,
    modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f)).padding(horizontal = Space.md, vertical = Space.xs),
)

private const val DAY = 24 * 60 * 60 * 1000L

/** Order of the applications: the last one sent first by default, or the last to change status. */
enum class ApplicationSort(val label: String) {
    Newest("جدیدترین ارسال"), Changed("آخرین تغییر وضعیت");

    fun apply(list: List<TrackedApplication>): List<TrackedApplication> = when (this) {
        // The store already keeps them by last change.
        Changed -> list
        Newest -> {
            val now = System.currentTimeMillis()
            list.sortedWith(
                compareBy<TrackedApplication> { PersianText.postedAgeDays(it.appliedAt, now) ?: ((now - it.trackedSince) / 86_400_000L).toInt() }
                    .thenBy { it.order },
            )
        }
    }
}
