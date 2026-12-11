package com.careear.analyzer.ui.detail

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.OutlinedButton
import com.careear.analyzer.ui.common.AppIcons
import com.careear.analyzer.data.model.JobPosting
import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.data.model.CompanyReview
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.ui.common.CompanyLogo
import com.careear.analyzer.ui.common.EmptyState
import com.careear.analyzer.ui.common.InfoBanner
import com.careear.analyzer.ui.common.Label
import com.careear.analyzer.ui.common.RatingBadge
import com.careear.analyzer.ui.common.SectionHeader
import com.careear.analyzer.ui.common.StarRow
import com.careear.analyzer.ui.common.VerificationOverlay
import com.careear.analyzer.ui.openInCustomTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobDetailScreen(
    onBack: () -> Unit,
    onAnalyze: (JobPosting) -> Unit,
    vm: JobDetailViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val detail by vm.detail.collectAsStateWithLifecycle()
    val reviews by vm.reviews.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("جزئیات آگهی") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت") }
                },
                actions = {
                    // Same as pull-to-refresh, for people who don't swipe.
                    IconButton(onClick = { if (tab == 0) vm.loadDetail() else vm.refreshReviews() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "به‌روزرسانی")
                    }
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, "${vm.job.title}\n${vm.job.url}")
                        context.startActivity(Intent.createChooser(send, null))
                    }) { Icon(Icons.Filled.Share, contentDescription = "اشتراک‌گذاری آگهی") }
                },
            )
        },
        // The main action stays reachable on both tabs.
        bottomBar = {
            Surface(tonalElevation = 3.dp, shadowElevation = 8.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val analysed by vm.analysed.collectAsStateWithLifecycle()
                    OutlinedButton(onClick = { onAnalyze(vm.job) }, modifier = Modifier.heightIn(min = 52.dp)) {
                        Icon(AppIcons.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (analysed) "دیدن تحلیل" else "تحلیل")
                    }
                    Button(
                        onClick = { openInCustomTab(context, vm.job.url) },
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    ) { Text("ارسال رزومه در ${vm.site.name}") }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Header(vm, detail.detail)
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("جزئیات آگهی") })
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = {
                        val n = reviews.totalCount
                        Text(if (n == 0) "تجربهٔ کارکنان" else "تجربهٔ کارکنان ($n)")
                    },
                )
            }
            when (tab) {
                0 -> DetailTab(detail, onRefresh = vm::loadDetail)
                else -> ReviewsTab(reviews, onRetry = vm::loadReviews, onRefresh = vm::refreshReviews)
            }
        }
    }

    if (detail.needsVerification) VerificationOverlay(vm.site, onCancel = vm::cancelDetail)
}

@Composable
private fun Header(vm: JobDetailViewModel, detail: JobDetail?) {
    val job = vm.job
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompanyLogo(detail?.logoUrl ?: job.logoUrl, detail?.company ?: job.company, size = 56.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                detail?.title ?: job.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            (detail?.company ?: job.company)?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Label(vm.site.name, color = MaterialTheme.colorScheme.primaryContainer)
                job.postedAgo?.let { Label(it) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailTab(state: DetailState, onRefresh: () -> Unit) {
    val d = state.detail
    PullToRefreshBox(isRefreshing = state.loading && d != null, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (state.error != null) item(key = "error") {
                InfoBanner(
                    icon = Icons.Filled.Warning,
                    text = if (d == null) "آگهی خوانده نشد: ${state.error}" else "به‌روزرسانی نشد؛ نسخهٔ ذخیره‌شده را می‌بینید.",
                    actionLabel = "تلاش مجدد",
                    onAction = onRefresh,
                    isError = d == null,
                )
            }
            if (d == null && state.loading) item(key = "loading") { LoadingBlock("در حال خواندن آگهی از سایت…") }
            if (d != null) {
                if (d.facts.isNotEmpty()) item(key = "facts") { FactsCard(d.facts) }
                items(d.sections, key = { "section:${it.title}" }) { s ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(s.title)
                        Text(s.body, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 1.7.em))
                    }
                }
                if (d.facts.isEmpty() && d.sections.isEmpty()) item(key = "empty") {
                    EmptyState(Icons.Filled.Info, "متن آگهی خوانده نشد", "متن کامل را با دکمهٔ پایین صفحه در خود سایت ببینید.")
                }
            }
        }
    }
}

@Composable
private fun FactsCard(facts: List<JobDetail.Fact>) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 4.dp)) {
            facts.forEachIndexed { i, f ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        f.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.4f),
                    )
                    Text(f.value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(0.6f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewsTab(state: ReviewsState, onRetry: (String) -> Unit, onRefresh: () -> Unit) {
    val context = LocalContext.current
    // null = every site.
    var sourceFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val names = state.sources.associate { it.source.id to it.source.name }
    val shown = state.merged.filter { sourceFilter == null || it.sourceId == sourceFilter }

    PullToRefreshBox(
        isRefreshing = state.loading && state.found.isNotEmpty(),
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // 1) Company overview: one card, one overall rating, the sites it came from.
            item(key = "summary") {
                RatingSummary(state, onRetry = onRetry, onOpen = { openInCustomTab(context, it) })
            }

            // 2) The reviews themselves, under their own heading, with a source filter.
            if (state.merged.isNotEmpty()) {
                item(key = "list-header") {
                    SectionHeader("نظرات کارکنان و متقاضیان", Modifier.padding(top = 12.dp)) {
                        Text("جدیدترین", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (state.found.size > 1) item(key = "filters") {
                    SourceFilters(state, sourceFilter, onSelect = { sourceFilter = it })
                }
                items(shown, key = { "${it.sourceId}:${it.id}" }) { r ->
                    ReviewCard(r, sourceName = names[r.sourceId].orEmpty(), onOpen = { r.url?.let { openInCustomTab(context, it) } })
                }
            } else if (!state.loading) item(key = "empty") {
                // A site may have the company's page with nobody having written on it yet.
                val page = state.found.firstOrNull()?.let { it.source.name to it.data!!.companyUrl }
                if (page != null) EmptyState(
                    Icons.Filled.Info, "هنوز کسی تجربه‌ای ننوشته",
                    "صفحهٔ «${state.found.first().data!!.companyName}» در ${page.first} هست، ولی هنوز تجربه‌ای از کار یا مصاحبه در آن ثبت نشده. " +
                        "تجربه‌هایی که پایین همان صفحه زیر «تجربه‌های مرتبط در …» آمده، مال شرکت‌های دیگرِ همین صنعت‌اند و نام شرکتشان روی هر کارت نوشته شده.",
                    actionLabel = "دیدن صفحه در ${page.first}",
                    onAction = { openInCustomTab(context, page.second) },
                ) else EmptyState(Icons.Filled.Info, "این شرکت در سایت‌های تجربه نیست", "نه ویکی‌تجربه و نه تجربه‌های کاری صفحه‌ای برای این شرکت ندارند.")
            }
        }
    }
}

/** Overall score for the company plus one row per review site (status, rating, link). */
@Composable
private fun RatingSummary(state: ReviewsState, onRetry: (String) -> Unit, onOpen: (String) -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            val overall = state.overallRating
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    overall?.let { "%.1f".format(it) } ?: "–",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("امتیاز کلی شرکت", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (overall != null) StarRow(overall)
                    Text(
                        when {
                            state.totalCount > 0 -> "بر اساس ${state.totalCount} تجربه از ${state.found.size} سایت"
                            state.loading -> "در حال جستجو در سایت‌های تجربه…"
                            else -> "امتیازی ثبت نشده"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            state.sources.forEach { s ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SourceRow(s, onRetry = { onRetry(s.source.id) }, onOpen = { s.data?.let { onOpen(it.companyUrl) } })
            }
        }
    }
}

@Composable
private fun SourceRow(s: SourceReviews, onRetry: () -> Unit, onOpen: () -> Unit) {
    val d = s.data
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(
                if (d != null) Modifier.clickable(role = Role.Button, onClickLabel = "باز کردن صفحهٔ شرکت در ${s.source.name}", onClick = onOpen)
                else Modifier
            )
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(s.source.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                when (s.status) {
                    ReviewStatus.Loading -> "در حال جستجو…"
                    ReviewStatus.NotFound -> "این شرکت در این سایت نیست"
                    ReviewStatus.NoCompany -> "نام شرکت در آگهی نیامده"
                    ReviewStatus.Error -> "خطا در دریافت"
                    ReviewStatus.Found -> if ((d?.reviewCount ?: 0) == 0) "صفحهٔ «${d?.companyName}» هست · هنوز تجربه‌ای ندارد"
                        else "${d?.reviewCount} تجربه · ${d?.companyName}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (s.status == ReviewStatus.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when {
            s.status == ReviewStatus.Loading || s.refreshing -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            s.status == ReviewStatus.Error -> TextButton(onClick = onRetry) { Text("تلاش مجدد") }
            d != null -> {
                d.rating?.let { RatingBadge(it) }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SourceFilters(state: ReviewsState, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "all") {
            FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("همه (${state.merged.size})") })
        }
        items(state.found, key = { it.source.id }) { s ->
            FilterChip(
                selected = selected == s.source.id,
                onClick = { onSelect(s.source.id) },
                label = { Text("${s.source.name} (${s.data?.reviews?.size ?: 0})") },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewCard(r: CompanyReview, sourceName: String, onOpen: () -> Unit) {
    var expanded by rememberSaveable(r.sourceId, r.id) { mutableStateOf(false) }
    val date = r.timestamp?.let(PersianText::formatJalali) ?: r.dateText
    val heading = r.title ?: r.position ?: r.kind ?: "تجربه"
    val meta = listOfNotNull(
        r.position.takeIf { it != heading },
        r.kind.takeIf { it != heading },
        date,
    ).joinToString(" · ")
    OutlinedCard(
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Score and context first, then the text.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                r.rating?.let { RatingBadge(it) }
                Column(Modifier.weight(1f)) {
                    Text(heading, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (meta.isNotEmpty()) {
                        Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text(
                r.body,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 1.7.em),
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (expanded) {
                r.pros.forEach { Point(it, positive = true) }
                r.cons.forEach { Point(it, positive = false) }
                if (r.tags.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        r.tags.forEach { Label(it) }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "از $sourceName",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (r.url != null) TextButton(onClick = onOpen) { Text("در سایت") }
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "بستن" else "ادامهٔ متن") }
            }
        }
    }
}

/** A pro or con: icon + text, so meaning doesn't depend on color alone. */
@Composable
private fun Point(text: String, positive: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Icon(
            if (positive) Icons.Filled.Check else Icons.Filled.Close,
            contentDescription = if (positive) "نکتهٔ مثبت" else "نکتهٔ منفی",
            tint = if (positive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp).padding(top = 2.dp),
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun LoadingBlock(text: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CircularProgressIndicator()
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
