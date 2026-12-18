package com.careear.analyzer.ui.analysis

import com.careear.analyzer.ui.theme.Space
import com.careear.analyzer.ui.common.collapsingHeader
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.LinearProgressIndicator
import com.careear.analyzer.data.analysis.AnalysisRunner
import com.careear.analyzer.data.analysis.AnalysisStep
import com.careear.analyzer.ui.common.rememberChoice
import com.careear.analyzer.ui.common.PillTab
import com.careear.analyzer.ui.common.PillTabs
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.key
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.runtime.saveable.rememberSaveable
import com.careear.analyzer.ui.common.SortButton
import com.careear.analyzer.ui.common.AppCard

import androidx.compose.foundation.background
import com.careear.analyzer.ui.common.CompanyLogo
import com.careear.analyzer.data.model.overallScore
import com.careear.analyzer.data.model.companyScore
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.data.model.JobAnalysis
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.model.SavedAnalysis
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.data.analysis.AnalysisText
import com.careear.analyzer.ui.ai.AiConsentDialog
import com.careear.analyzer.ui.common.AppIcons
import com.careear.analyzer.ui.common.EmptyState

private val contentDir = TextDirection.Content

/** Analyses tab: every ad the user analysed, newest first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysesScreen(onOpen: (JobPosting) -> Unit, onOpenJob: (JobPosting) -> Unit, vm: AnalysesViewModel = viewModel(factory = AppViewModels.Factory)) {
    val all by vm.all.collectAsStateWithLifecycle()
    var sort by rememberChoice("analyses.sort", AnalysisSort.Newest)
    val context = androidx.compose.ui.platform.LocalContext.current
    val runner = remember { (context.applicationContext as com.careear.analyzer.CareearApp).container.analysisRunner }
    val batch by runner.batch.collectAsStateWithLifecycle()
    // Ads are judged against the résumé; freelance projects by the bid written for them.
    var kind by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    val bids by runner.let { (context.applicationContext as com.careear.analyzer.CareearApp).container.freelance.bids.all }.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<SavedAnalysis?>(null) }
    deleting?.let { a -> DeleteAnalysisDialog(a, onConfirm = { vm.delete(a); deleting = null }, onDismiss = { deleting = null }) }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("تحلیل‌ها", fontWeight = FontWeight.Bold) },
            actions = { com.careear.analyzer.ui.common.HelpButton(com.careear.analyzer.ui.common.HelpTopics.analyses(kind == 1)); if (kind == 0 && all.size > 1) SortButton(AnalysisSort.entries.map { it to it.label }, sort, { sort = it }) },
        )
    }) { outer ->
      Column(Modifier.padding(outer).fillMaxSize()) {
        com.careear.analyzer.ui.common.PillTabs(
            listOf(
                com.careear.analyzer.ui.common.PillTab("آگهی‌ها", count = all.size.takeIf { it > 0 }),
                com.careear.analyzer.ui.common.PillTab("پروژه‌ها", count = bids.size.takeIf { it > 0 }),
            ),
            selected = kind, onSelect = { kind = it }, modifier = Modifier.padding(vertical = Space.sm),
        )
        val padding = PaddingValues(0.dp)
        if (kind == 1) com.careear.analyzer.ui.freelance.BidsList(onOpenJob, byFit = true, modifier = Modifier.weight(1f))
        else androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
        if (all.isEmpty() && batch == null) EmptyState(
            icon = AppIcons.Analytics,
            title = "هنوز تحلیلی نکرده‌اید",
            body = "در صفحهٔ هر آگهی دکمهٔ «تحلیل» را بزنید تا تطابق رزومه‌تان با آن آگهی و تجربهٔ کارکنان آن شرکت بررسی شود.",
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) else LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
        ) {
            batch?.let { b ->
                item(key = "batch") {
                    BatchCard(
                        b,
                        onStop = runner::cancelBatch,
                        onDismiss = runner::dismissBatch,
                        onSortByScore = { sort = AnalysisSort.Score },
                    )
                }
            }
            items(sort.apply(all), key = { it.key }) { a ->
                AnalysisRow(
                    a, onOpenJob = { onOpenJob(a.job) },
                    onCopy = { copyAnalysis(context, a) }, onDelete = { deleting = a },
                ) { onOpen(a.job) }
            }
        }
        }
      }
    }
}

/** Copies [a] as plain text and says so. */
internal fun copyAnalysis(context: android.content.Context, a: SavedAnalysis) {
    val site = com.careear.analyzer.data.JobSites.all.firstOrNull { it.id == a.job.siteId }?.name
    val text = com.careear.analyzer.data.analysis.AnalysisText.of(a, site)
    context.getSystemService(android.content.ClipboardManager::class.java)
        ?.setPrimaryClip(android.content.ClipData.newPlainText("تحلیل آگهی", text))
    // Android 13+ shows its own clipboard notice.
    if (android.os.Build.VERSION.SDK_INT < 33) android.widget.Toast.makeText(context, "متن تحلیل کپی شد", android.widget.Toast.LENGTH_SHORT).show()
}

@Composable
internal fun DeleteAnalysisDialog(a: SavedAnalysis, onConfirm: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("تحلیل حذف شود؟") },
    text = { Text("تحلیل «${a.job.title}» از گوشی پاک می‌شود. خود آگهی می‌ماند و هر وقت خواستید دوباره تحلیلش کنید.") },
    confirmButton = { TextButton(onClick = onConfirm) { Text("حذف", color = MaterialTheme.colorScheme.error, maxLines = 1) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف", maxLines = 1) } },
)

/** Long press: copy or delete. */
@Composable
private fun AnalysisRow(a: SavedAnalysis, onOpenJob: () -> Unit, onCopy: () -> Unit, onDelete: () -> Unit, onClick: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        AnalysisCard(a, onOpenJob, onClick, onLongClick = { menu = true })
        androidx.compose.material3.DropdownMenu(menu, { menu = false }) {
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("کپی متن تحلیل") }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                onClick = { menu = false; onCopy() },
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("حذف تحلیل", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                onClick = { menu = false; onDelete() },
            )
        }
    }
}

@Composable
private fun AnalysisCard(a: SavedAnalysis, onOpenJob: () -> Unit, onClick: () -> Unit, onLongClick: () -> Unit) = AppCard(Modifier.fillMaxWidth(), onClick = onClick, onLongClick = onLongClick) {
    val b = a.analysis.breakdown
    val parts = b?.let {
        listOf(
            Slice("مهارت", it.skills, PartColors.skills),
            Slice("تجربه", it.experience, PartColors.experience),
            Slice("سطح", it.seniority, PartColors.seniority),
            Slice("حوزه", it.domain, PartColors.domain),
        ) + listOfNotNull(a.analysis.companyScore?.let { c -> Slice("شرکت", c, PartColors.company) })
    }
    val overall = a.analysis.overallScore
    // In RTL: logo at the start (right), details, then the chart at the end (left).
    Row(Modifier.padding(Space.md), verticalAlignment = Alignment.CenterVertically) {
        CompanyLogo(a.job.logoUrl, a.job.company, size = 44.dp)
        Column(Modifier.weight(1f).padding(horizontal = Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            // The title and company open the ad itself; the rest of the card opens the analysis.
            Column(Modifier.clickable(onClickLabel = "باز کردن آگهی", onClick = onOpenJob)) {
                Text(a.job.title, style = MaterialTheme.typography.titleSmall.copy(textDirection = contentDir), maxLines = 2)
                a.job.company?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Text(
                "برای «\u2068${a.targetRole}\u2069»، ${PersianText.formatJalali(a.createdAt)}",
                style = MaterialTheme.typography.labelSmall.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Rtl),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            parts?.let { PartsLegend(it) }
            a.analysis.decision?.let { d ->
                val col = decisionColor(d.action)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.padding(top = Space.xs)) {
                    androidx.compose.material3.Surface(color = col.copy(alpha = 0.16f), shape = MaterialTheme.shapes.small) {
                        Text(d.label, color = col, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(horizontal = Space.sm, vertical = Space.xs))
                    }
                    a.analysis.chance?.let { Text("شانس پاسخ ${fa(it.score)}٪", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
                }
            }
        }
        if (parts != null) SegmentRing(parts, 64.dp, 7.dp) {
            Text("${fa(overall)}٪", color = ChartColors.forScore(overall), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
        } else ScoreRing(overall, 64.dp, 7.dp)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
/** «● مهارت ۸۰  ● تجربه ۶۰ …» in the parts' colors. */
@Composable
private fun PartsLegend(parts: List<Slice>) = androidx.compose.foundation.layout.FlowRow(
    Modifier.padding(top = Space.xs),
    horizontalArrangement = Arrangement.spacedBy(Space.md),
    verticalArrangement = Arrangement.spacedBy(Space.xs),
) {
    parts.forEach { p ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            Box(Modifier.size(7.dp).background(p.color, androidx.compose.foundation.shape.CircleShape))
            Text("${p.label} ${fa(p.value)}", style = MaterialTheme.typography.labelSmall, color = p.color, fontWeight = FontWeight.Bold)
        }
    }
}

/** One ad's analysis: run it, or show the saved report. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobAnalysisScreen(
    onBack: () -> Unit,
    onOpenResume: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenJob: (JobPosting) -> Unit,
    vm: JobAnalysisViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val saved by vm.saved.collectAsStateWithLifecycle()
    val step by vm.step.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val resume by vm.resume.collectAsStateWithLifecycle()
    val ai by vm.aiConfig.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val fullTexts by vm.fullTexts.collectAsStateWithLifecycle()
    var askConsent by remember { mutableStateOf(false) }
    var askRerun by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val start = { if (ai.consented) vm.run() else askConsent = true }

    // The report's header slides away while reading; the ad's title then shows in the top bar.
    val header = com.careear.analyzer.ui.common.rememberCollapsingHeader()
    val inReport = saved != null && step == null
    Scaffold(topBar = {
        TopAppBar(
            title = {
                if (inReport) com.careear.analyzer.ui.common.CollapsedTitle(header.collapsed, vm.job.title)
                else Text("تحلیل آگهی", fontWeight = FontWeight.Bold)
            },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
            actions = {
                com.careear.analyzer.ui.common.HelpButton(com.careear.analyzer.ui.common.HelpTopics.analysisReport)
                if (saved != null && step == null && resume?.profile != null) IconButton(onClick = { askRerun = true }) { Icon(Icons.Outlined.Refresh, "تحلیل دوباره") }
                if (inReport) {
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    IconButton(onClick = { saved?.let { copyAnalysis(ctx, it) } }) { Icon(Icons.Outlined.ContentCopy, "کپی متن تحلیل") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "بیشتر") }
                        androidx.compose.material3.DropdownMenu(menu, { menu = false }) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("حذف تحلیل", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { menu = false; askDelete = true },
                            )
                        }
                    }
                }
            },
        )
    }) { padding ->
        val report = saved?.takeIf { step == null }
        // A finished report gets tabs, each scrolling on its own; everything else is one short page.
        if (report != null) Column(Modifier.padding(padding).fillMaxSize().nestedScroll(header.connection)) {
            val score = report.analysis.overallScore
            val site = com.careear.analyzer.data.JobSites.all.firstOrNull { it.id == vm.job.siteId }
            com.careear.analyzer.ui.common.EntityHeader(
                logoUrl = vm.job.logoUrl,
                title = vm.job.title,
                subtitle = vm.job.company,
                source = "از ${site?.name ?: vm.job.siteId}",
                sourceColor = com.careear.analyzer.ui.common.siteColor(vm.job.siteId),
                stats = listOfNotNull(
                    com.careear.analyzer.ui.common.HeaderStat("${fa(score)}٪", "امتیاز کلی", ChartColors.forScore(score)),
                    report.analysis.companyScore?.let { com.careear.analyzer.ui.common.HeaderStat("${fa(it)}٪", "اعتبار شرکت", ChartColors.forScore(it)) },
                    com.careear.analyzer.ui.common.HeaderStat(PersianText.formatJalali(report.createdAt), "تاریخ تحلیل"),
                ),
                // Title and company open the ad itself.
                onTitleClick = { onOpenJob(vm.job) },
                modifier = Modifier.collapsingHeader(header),
            )
            error?.let { Text(it, Modifier.padding(horizontal = Space.lg), color = MaterialTheme.colorScheme.error) }
            ReportTabs(report, fullTexts, Modifier.weight(1f))
        } else Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                CompanyLogo(vm.job.logoUrl, vm.job.company, size = 44.dp)
                Column(Modifier.weight(1f).clickable(onClickLabel = "باز کردن آگهی") { onOpenJob(vm.job) }) {
                    Text(vm.job.title, style = MaterialTheme.typography.titleMedium.copy(textDirection = contentDir))
                    vm.job.company?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            val s = step
            // Which résumé this ad is analysed with; another can be picked for this ad only.
            if (s == null && resume != null) com.careear.analyzer.ui.resume.ResumePickerChip(vm.job)
            when {
                s != null -> Progress(s, progress)
                resume == null -> Need("برای تحلیل، اول رزومه‌تان را اضافه کنید.", "رزومه‌های من", onOpenResume)
                resume?.profile == null -> Need("از روی رزومهٔ «${resume?.displayTitle.orEmpty()}» هنوز پروفایل ساخته نشده.", "ساخت پروفایل", onOpenResume)
                !ai.hasKey -> Need("کلید سرویس هوش مصنوعی وارد نشده.", "تنظیمات هوش مصنوعی", onOpenAiSettings)
                saved == null -> Need(
                    "تطابق رزومه با این آگهی و تجربهٔ کارکنان این شرکت برای «${resume?.profile?.targetRole.orEmpty()}» بررسی می‌شود.",
                    "شروع تحلیل", start,
                )
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }

    if (askRerun) AlertDialog(
        onDismissRequest = { askRerun = false },
        title = { Text("تحلیل دوباره؟") },
        text = { Text("این تحلیل روی گوشی ذخیره است. تحلیل دوباره یک درخواست تازه به هوش مصنوعی می‌فرستد و دوباره توکن مصرف می‌کند؛ برای وقتی خوب است که رزومه یا پروفایل را عوض کرده‌اید.") },
        confirmButton = { TextButton(onClick = { askRerun = false; start() }) { Text("تحلیل دوباره", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
        dismissButton = { TextButton(onClick = { askRerun = false }) { Text("انصراف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
    )

    if (askDelete) saved?.let { a -> DeleteAnalysisDialog(a, onConfirm = { askDelete = false; vm.delete(onBack) }, onDismiss = { askDelete = false }) }

    if (askConsent) AiConsentDialog(ai.host, onAgree = { askConsent = false; vm.agreeToAi(); vm.run() }, onDismiss = { askConsent = false })
}

@Composable
private fun Need(text: String, action: String, onAction: () -> Unit) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        Text(text)
        Button(onClick = onAction) { Text(action, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
    }
}

@Composable
private fun Progress(step: AnalysisStep, received: Int?) = Column(Modifier.fillMaxWidth().padding(vertical = Space.xxl), horizontalAlignment = Alignment.CenterHorizontally) {
    CircularProgressIndicator()
    Spacer(Modifier.height(12.dp))
    Text(
        when (step) {
            AnalysisStep.ReadingAd -> "در حال خواندن آگهی…"
            AnalysisStep.ReadingReviews -> "در حال خواندن تجربهٔ کارکنان…"
            AnalysisStep.Thinking -> received?.takeIf { it > 0 }?.let { "در حال دریافت تحلیل… ${fa(it)} نویسه" }
                ?: "در انتظار پاسخ هوش مصنوعی…"
        },
    )
}

/** The report's parts, one tab each; a part with nothing in it gets no tab. */
private enum class ReportTab(val label: String) {
    Summary("خلاصه"), Requirements("نیازمندی‌ها"), Fit("قوت و کمبود"), Company("شرکت"), LinkedIn("لینکدین"), Reviews("تجربه‌ها"), Interview("مصاحبه")
}

/**
 * The report in tabs, swiped or tapped. The open tab and how far each tab is scrolled survive
 * leaving the screen and turning the phone.
 */
@Composable
internal fun ReportTabs(saved: SavedAnalysis, fullTexts: Map<String, String>, modifier: Modifier = Modifier) {
    val a = saved.analysis
    val c = a.company
    val tabs = remember(saved) {
        buildList {
            add(ReportTab.Summary to null)
            if (a.requirements.isNotEmpty()) add(ReportTab.Requirements to a.requirements.size)
            if (a.strengths.isNotEmpty() || a.gaps.isNotEmpty() || a.resumeTips.isNotEmpty()) add(ReportTab.Fit to null)
            add(ReportTab.Company to c.totalReviews.takeIf { it > 0 })
            a.linkedInReport?.let { lr -> add(ReportTab.LinkedIn to lr.professionalismScore.takeIf { it > 0 }) }
            if (saved.reviews.isNotEmpty()) add(ReportTab.Reviews to saved.reviews.size)
            if (a.interviewQuestions.isNotEmpty()) add(ReportTab.Interview to a.interviewQuestions.size)
        }
    }
    val pager = rememberPagerState { tabs.size }
    val scope = rememberCoroutineScope()
    // One scroll position per tab, kept by name so it outlives the pager dropping the page.
    val scrolls = tabs.associate { (t, _) -> t to key(t) { rememberSaveable(t.name, saver = ScrollState.Saver) { ScrollState(0) } } }

    Column(modifier) {
        PillTabs(
            tabs = tabs.map { (t, n) -> PillTab(t.label, n) },
            selected = pager.currentPage,
            onSelect = { scope.launch { pager.animateScrollToPage(it) } },
            modifier = Modifier.padding(vertical = Space.sm),
        )
        HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, verticalAlignment = Alignment.Top) { page ->
            val tab = tabs[page].first
            Column(
                Modifier.fillMaxSize().verticalScroll(scrolls.getValue(tab)).padding(start = Space.md, end = Space.md, top = Space.xs, bottom = Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                ShareTabButton(saved, AnalysisText.Part.valueOf(tab.name), tab.label, fullTexts)
                when (tab) {
                    ReportTab.Summary -> SummaryTab(saved)
                    ReportTab.Requirements -> RequirementsTab(a)
                    ReportTab.Fit -> FitTab(a)
                    ReportTab.Company -> Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                        // Jobvision's view of the employer next to the AI's: how it answers applicants.
                        val (ins, loading) = com.careear.analyzer.ui.search.rememberCompanyInsights(saved.job.company)
                        if (!saved.job.company.isNullOrBlank()) com.careear.analyzer.ui.search.EmployerCard(
                            ins, loading, saved.job.company, onOpenCompany = com.careear.analyzer.ui.search.LocalOpenCompany.current,
                        )
                        CompanyTab(saved)
                    }
                    ReportTab.LinkedIn -> a.linkedInReport?.let { lr ->
                        com.careear.analyzer.ui.linkedin.LinkedInReportTabContent(lr, saved.job.title)
                    }
                    ReportTab.Reviews -> Panel {
                        saved.reviews.forEachIndexed { i, r ->
                            if (i > 0) Divider()
                            ReviewRefRow(r, r.body.ifBlank { r.url?.let(fullTexts::get) ?: r.snippet })
                        }
                    }
                    ReportTab.Interview -> Panel("سؤال‌های احتمالی مصاحبه") { BulletList(null, a.interviewQuestions, ChartColors.info) }
                }
            }
        }
    }
}

/** «اشتراک خلاصه» and so on: this tab as plain text, through the share sheet (which also copies). */
@Composable
private fun ShareTabButton(saved: SavedAnalysis, part: AnalysisText.Part, label: String, fullTexts: Map<String, String>) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(
            onClick = {
                val site = com.careear.analyzer.data.JobSites.all.firstOrNull { it.id == saved.job.siteId }?.name
                val text = AnalysisText.part(saved, part, site, fullTexts)
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_SUBJECT, "$label · ${saved.job.title}")
                    .putExtra(android.content.Intent.EXTRA_TEXT, text)
                context.startActivity(android.content.Intent.createChooser(send, "اشتراک «$label»"))
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("اشتراک «$label»", maxLines = 1)
        }
    }
}

@Composable
private fun SummaryTab(saved: SavedAnalysis) {
    val a = saved.analysis
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
            ScoreRing(a.overallScore, 104.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text("امتیاز کلی", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                a.companyScore?.let { cs ->
                    Text(
                        "تطابق رزومه ${fa(a.score)}٪، اعتبار شرکت ${fa(cs)}٪ از روی تجربه‌های کارکنان",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (cs < 40) ChartColors.bad else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "برای «\u2068${saved.targetRole}\u2069»، ${PersianText.formatJalali(saved.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(a.verdict, style = MaterialTheme.typography.bodyLarge.copy(textDirection = contentDir))
    }
    // The call to make, first: fit alone doesn't say whether sending is worth it.
    if (a.decision != null || a.chance != null) DecisionPanel(a)
    // Suggested monthly salary range right up top, with JobVision live sync & manual fallback.
    SalaryAdvicePanel(saved)
    a.breakdown?.let { b ->
        Panel("ریز امتیاز") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Aspect("مهارت‌ها", b.skills)
                Aspect("سابقه", b.experience)
                Aspect("سطح", b.seniority)
                Aspect("حوزهٔ کاری", b.domain)
                a.companyScore?.let { Aspect("شرکت", it) }
            }
        }
    }
    if (a.signals.isNotEmpty()) Panel("نشانه‌های این آگهی و شرکت") {
        a.signals.forEach { SignalRow(it) }
    }
    // The one warning worth seeing without opening the company tab.
    if (a.company.redFlags.isNotEmpty()) Panel("هشدارها") { BulletList(null, a.company.redFlags, ChartColors.bad) }
    if (saved.promptTokens + saved.completionTokens > 0) Text(
        "ذخیره‌شده روی گوشی؛ باز کردن دوباره هزینه ندارد. مصرف: ${fa(saved.promptTokens)} توکن ورودی + ${fa(saved.completionTokens)} توکن خروجی",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        if (a.usedSignals) "این تحلیل را مدل هوش مصنوعی از روی رزومه، آگهی، تجربه‌های کارکنان، امتیازهای پاسخ‌گویی شرکت${if (a.usedLinkedIn) "، صفحهٔ لینکدین شرکت (اندازه، رشد و استخدام‌های اخیر)" else ""} و تاریخچهٔ آگهی‌ها نوشته و ممکن است خطا داشته باشد."
        else "این تحلیل را مدل هوش مصنوعی از روی رزومه، آگهی و تجربه‌های کارکنان نوشته و ممکن است خطا داشته باشد. تحلیل دوباره، پاسخ‌گویی شرکت و تاریخچهٔ آگهی را هم در نظر می‌گیرد.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun toneColor(tone: String) = when (tone.lowercase()) { "good" -> ChartColors.good; "bad" -> ChartColors.bad; else -> ChartColors.mid }

private fun decisionColor(action: String) = when (action) {
    "apply_now", "apply" -> ChartColors.good
    "apply_carefully" -> ChartColors.mid
    else -> ChartColors.bad
}

/** «بفرستید / با احتیاط / بگذرید», why, and the chance of hearing back as a bar. */
@Composable
private fun DecisionPanel(a: JobAnalysis) = Panel {
    a.decision?.let { d ->
        val col = decisionColor(d.action)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            androidx.compose.material3.Surface(color = col.copy(alpha = 0.16f), shape = MaterialTheme.shapes.small) {
                Text(d.label, color = col, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(horizontal = Space.md, vertical = Space.xs))
            }
            Text("پیشنهاد نهایی", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (d.reason.isNotBlank()) Text(d.reason, style = MaterialTheme.typography.bodyMedium.copy(textDirection = contentDir))
    }
    a.chance?.let { c ->
        if (a.decision != null) Divider()
        val col = ChartColors.forScore(c.score)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            Text("شانس پاسخ", style = MaterialTheme.typography.bodyMedium)
            androidx.compose.foundation.layout.Box(
                Modifier.weight(1f).height(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(c.score / 100f).height(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(col))
            }
            Text("${fa(c.score)}٪", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = col)
        }
        if (c.reason.isNotBlank()) Text(c.reason, style = MaterialTheme.typography.bodySmall.copy(textDirection = contentDir), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SignalRow(sig: JobAnalysis.Signal) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.Top) {
        androidx.compose.foundation.layout.Box(Modifier.padding(top = Space.sm).size(10.dp).background(toneColor(sig.tone), androidx.compose.foundation.shape.CircleShape))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            if (sig.label.isNotBlank()) Text(sig.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(sig.text, style = MaterialTheme.typography.bodySmall.copy(textDirection = contentDir))
        }
    }
}

@Composable
private fun RequirementsTab(a: JobAnalysis) = Panel {
    val met = a.requirements.count { it.status.equals("met", true) }
    val partial = a.requirements.count { it.status.equals("partial", true) }
    val missing = a.requirements.size - met - partial
    DonutWithLegend(
        listOf(
            Slice("دارید", met, ChartColors.good),
            Slice("تا حدی", partial, ChartColors.mid),
            Slice("ندارید", missing, ChartColors.bad),
        ),
        centerValue = "${fa(met)} از ${fa(a.requirements.size)}",
        centerLabel = "برآورده",
    )
    Divider()
    a.requirements.forEach { RequirementRow(it) }
}

@Composable
private fun FitTab(a: JobAnalysis) {
    if (a.strengths.isNotEmpty() || a.gaps.isNotEmpty()) Panel {
        DonutWithLegend(
            listOf(Slice("نقطهٔ قوت", a.strengths.size, ChartColors.good), Slice("کمبود", a.gaps.size, ChartColors.bad)),
            centerValue = fa(a.strengths.size + a.gaps.size),
            centerLabel = "مورد",
        )
        Divider()
        BulletList("نقاط قوت", a.strengths, ChartColors.good)
        BulletList("کمبودها", a.gaps, ChartColors.bad)
    }
    if (a.resumeTips.isNotEmpty()) Panel("پیشنهاد برای رزومه") { BulletList(null, a.resumeTips, ChartColors.info) }
}

@Composable
private fun CompanyTab(saved: SavedAnalysis) {
    val c = saved.analysis.company
    Panel {
        if (c.totalReviews == 0) {
            Text("تجربه‌ای از کارکنان این شرکت پیدا نشد.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val sentiment = c.sentiment?.takeIf { it.total > 0 }
            if (sentiment != null) DonutWithLegend(
                listOf(
                    Slice("مثبت", sentiment.positive, ChartColors.good),
                    Slice("بینابین", sentiment.neutral, ChartColors.neutral),
                    Slice("منفی", sentiment.negative, ChartColors.bad),
                ),
                centerValue = fa(sentiment.total),
                centerLabel = "تجربه",
            )
            DonutWithLegend(
                listOf(
                    Slice("دربارهٔ «${saved.targetRole}»", c.relevantReviews, ChartColors.info),
                    Slice("بخش‌های دیگر", c.totalReviews - c.relevantReviews, ChartColors.neutral),
                ),
                centerValue = fa(c.totalReviews),
                centerLabel = "خوانده‌شده",
            )
            Divider()
        }
        // With no reviews the model only restates that none were found.
        if (c.totalReviews > 0) Para(null, c.summary)
        Para("برای «${saved.targetRole}»", c.forTargetRole)
        Para("حقوق", c.salary)
        Para("مصاحبه", c.interview)
    }
    if (c.redFlags.isNotEmpty()) Panel("هشدارها") { BulletList(null, c.redFlags, ChartColors.bad) }
}

/** One review the analysis read: where it's from, its gist, and a link to it. */
@Composable
private fun ReviewRefRow(r: com.careear.analyzer.data.model.ReviewRef, text: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val source = when (r.sourceId) { "tajrobewiki" -> "ویکی‌تجربه"; "tajrobe-github" -> "تجربه‌های کاری"; else -> r.sourceId }
    // Long reviews start folded to a few lines; a tap opens or folds the text, the link goes to the source.
    var expanded by rememberSaveable(r.url, text) { mutableStateOf(false) }
    var overflows by remember(text) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().animateContentSize().clickable(enabled = overflows || expanded) { expanded = !expanded },
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            Text(
                source, color = ChartColors.info, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.background(ChartColors.info.copy(alpha = 0.12f), androidx.compose.foundation.shape.RoundedCornerShape(6.dp)).padding(horizontal = Space.sm, vertical = Space.xs),
            )
            r.rating?.let {
                val color = if (it >= 4) ChartColors.good else if (it >= 3) ChartColors.mid else ChartColors.bad
                Text("★ ${fa(it.toInt())}", color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            if (r.aboutTarget) Text("مرتبط با نقش شما", color = ChartColors.good, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.weight(1f))
            r.dateText?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        (r.title ?: r.position)?.let { Text(it, style = MaterialTheme.typography.titleSmall.copy(textDirection = contentDir), maxLines = 1) }
        Text(
            text, style = MaterialTheme.typography.bodySmall.copy(textDirection = contentDir), color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (overflows || expanded) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (expanded) "کمتر" else "ادامهٔ متن", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Icon(if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.weight(1f))
            if (r.url != null) Text(
                "دیدن در $source ←", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp)).clickable { com.careear.analyzer.ui.openInCustomTab(context, r.url) }.padding(horizontal = Space.xs, vertical = Space.sm),
            )
        }
    }
}

@Composable
private fun Panel(title: String? = null, content: @Composable () -> Unit) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        title?.let { Text(it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        content()
    }
}

@Composable
private fun Aspect(label: String, score: Int) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    ScoreRing(score, 64.dp, 7.dp)
    Spacer(Modifier.height(6.dp))
    Text(label, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun BulletList(title: String?, items: List<String>, color: Color) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        title?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = color) }
        items.forEach {
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = Space.sm, end = Space.md).size(6.dp).background(color, CircleShape))
                Text(it, style = MaterialTheme.typography.bodyMedium.copy(textDirection = contentDir))
            }
        }
    }
}

@Composable
private fun Para(label: String?, text: String) {
    if (text.isBlank()) return
    Column {
        label?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
        Text(text, style = MaterialTheme.typography.bodyMedium.copy(textDirection = contentDir))
    }
}

@Composable
private fun RequirementRow(r: JobAnalysis.Requirement) {
    val (mark, color) = when (r.status.lowercase()) {
        "met" -> "✓" to MaterialTheme.colorScheme.primary
        "partial" -> "~" to Color(0xFFB26A00)
        else -> "✗" to MaterialTheme.colorScheme.error
    }
    Row(verticalAlignment = Alignment.Top) {
        Text(mark, color = color, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = Space.md, top = 1.dp))
        Column {
            Text(r.item, style = MaterialTheme.typography.bodyMedium.copy(textDirection = contentDir), fontWeight = FontWeight.Medium)
            if (r.evidence.isNotBlank()) Text(
                r.evidence,
                style = MaterialTheme.typography.bodySmall.copy(textDirection = contentDir),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

internal fun fa(n: Int) = PersianText.toPersianDigits(n.toString())

/** Order of the analyses: the newest first by default, or the best match first. */
enum class AnalysisSort(val label: String) {
    Newest("جدیدترین"), Score("بیشترین تطابق"), Chance("بیشترین شانس پاسخ"), Oldest("قدیمی‌ترین");

    fun apply(list: List<SavedAnalysis>): List<SavedAnalysis> = when (this) {
        Newest -> list.sortedByDescending { it.createdAt }
        Score -> list.sortedWith(compareByDescending<SavedAnalysis> { it.analysis.score }.thenByDescending { it.createdAt })
        Chance -> list.sortedWith(compareByDescending<SavedAnalysis> { it.analysis.chance?.score ?: -1 }.thenByDescending { it.analysis.score })
        Oldest -> list.sortedBy { it.createdAt }
    }
}

/** The background queue: what is being analysed now, how far along, and what failed. */
@Composable
private fun BatchCard(b: AnalysisRunner.Batch, onStop: () -> Unit, onDismiss: () -> Unit, onSortByScore: () -> Unit) = AppCard(Modifier.fillMaxWidth(), highlight = !b.finished) {
    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        if (!b.finished) {
            Text("تحلیل گروهی: ${fa(b.position)} از ${fa(b.total)}", style = MaterialTheme.typography.titleSmall)
            b.current?.let {
                Text("${it.title}${it.company?.let { c -> "، $c" }.orEmpty()}", style = MaterialTheme.typography.bodySmall.copy(textDirection = contentDir), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            LinearProgressIndicator(
                progress = { if (b.total == 0) 0f else (b.done.size + b.failed.size).toFloat() / b.total },
                modifier = Modifier.fillMaxWidth(),
            )
            Text("می‌توانید در این مدت جستجو کنید؛ تحلیل‌ها پشت سر هم انجام و این‌جا اضافه می‌شوند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onStop) { Text("توقف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        } else {
            Text(
                "تحلیل گروهی تمام شد: ${fa(b.done.size)} آگهی" + if (b.failed.isNotEmpty()) "، ${fa(b.failed.size)} ناموفق" else "",
                style = MaterialTheme.typography.titleSmall,
            )
            b.failed.forEach { (job, why) ->
                Text("${job.title}: $why", style = MaterialTheme.typography.bodySmall.copy(textDirection = contentDir), color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                if (b.done.size > 1) Button(onClick = { onSortByScore(); onDismiss() }) { Text("مرتب بر اساس تطابق", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                TextButton(onClick = onDismiss) { Text("بستن", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
            }
        }
    }
}
