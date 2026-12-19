package com.careear.analyzer.ui.detail

import com.careear.analyzer.ui.theme.Space
import kotlinx.coroutines.launch
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Apartment
import com.careear.analyzer.ui.common.FollowButton
import com.careear.analyzer.ui.common.freshnessColor
import com.careear.analyzer.ui.common.CollapsedTitle
import com.careear.analyzer.ui.common.HeaderStat
import com.careear.analyzer.ui.common.EntityHeader
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.automirrored.outlined.Sort
import com.careear.analyzer.ui.common.collapsingHeader
import com.careear.analyzer.ui.common.rememberCollapsingHeader
import com.careear.analyzer.data.model.overallScore
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.IconToggleButton
import com.careear.analyzer.data.shelf.key
import com.careear.analyzer.ui.common.rememberShelf
import com.careear.analyzer.ui.common.rememberChoice
import androidx.compose.ui.unit.Velocity
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import com.careear.analyzer.ui.common.sweepBorder
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.outlined.Schedule
import com.careear.analyzer.ui.common.siteColor
import com.careear.analyzer.ui.common.MetaPill
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Factory
import androidx.compose.material.icons.outlined.Language
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import com.careear.analyzer.ui.common.SortButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.careear.analyzer.ui.theme.forRating
import com.careear.analyzer.ui.theme.AppTheme
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import com.careear.analyzer.ui.common.AppCard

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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Warning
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
    /** Opens the analysis; with `rerun` it asks for a fresh one. */
    onAnalyze: (JobPosting, Boolean) -> Unit,
    onOpenCompany: (com.careear.analyzer.data.company.CompanyHit) -> Unit = {},
    vm: JobDetailViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val detail by vm.detail.collectAsStateWithLifecycle()
    val reviews by vm.reviews.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val savedAnalysis by vm.analysis.collectAsStateWithLifecycle()
    val shelf = rememberShelf()
    val savedJobs by shelf.saved.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(vm.job.key) { shelf.markViewed(vm.job) }
    var askRerun by remember { mutableStateOf(false) }
    // The open tab is remembered by name, so it survives the analysis tab coming and going.
    var chosen by rememberChoice("detail.tab", DetailPage.Ad)
    // A freelance project is a different job: the employer is a person with a track record, the
    // other bids are the competition, and the main act is a bid written for it, not a résumé.
    val freelance = vm.site.kind == com.careear.analyzer.data.SiteKind.Freelance
    // Divar ads are mostly short jobs for a person, not a company: a bid sent in Divar's chat fits them
    // better than a résumé, and there is no company to look up.
    val divar = vm.site.id == com.careear.analyzer.data.JobSites.DIVAR.id
    val bidding = freelance || divar
    // What was sent for this ad and with which résumé; the tab shows once something was sent.
    val sends = rememberSendHistory(vm.job)
    val container = (context.applicationContext as com.careear.analyzer.CareearApp).container
    // The ad's company on LinkedIn, looked up by itself once the ad is read; until found, its tab lets the user find or link it.
    val liChanges by container.linkedIn.changes.collectAsStateWithLifecycle()
    val adDetail = detail.detail
    val liName = adDetail?.company ?: vm.job.company
    val initialLiCompany = remember(liName, adDetail?.about?.companyPage, liChanges, bidding) {
        if (bidding) null else container.linkedIn.cachedFor(liName, adDetail?.about?.companyPage)
    }
    var liLooking by remember(liName, liChanges, bidding) { mutableStateOf(initialLiCompany == null && !bidding) }
    val linkedInCompany by androidx.compose.runtime.produceState<com.careear.analyzer.data.linkedin.LinkedInCompany?>(
        initialValue = initialLiCompany,
        liName, adDetail?.about?.website, adDetail?.about?.companyPage, liChanges, bidding,
    ) {
        if (bidding || adDetail == null) {
            if (bidding) value = null
            liLooking = adDetail == null && !bidding && value == null
            return@produceState
        }
        val sync = container.linkedIn.cachedFor(liName, adDetail.about?.companyPage)
        if (sync != null) {
            value = sync
            liLooking = false
            return@produceState
        }
        liLooking = true
        value = container.linkedIn.findFor(liName, adDetail.about?.website, adDetail.about?.companyPage)
        liLooking = false
    }
    // Recent hires from the company's LinkedIn page (cached first, else silently fetched when signed in).
    val linkedInInsights by androidx.compose.runtime.produceState<com.careear.analyzer.data.linkedin.LinkedInInsights?>(null, linkedInCompany, liChanges, bidding) {
        val co = linkedInCompany
        if (bidding || co == null) { value = null; return@produceState }
        val cached = container.linkedIn.cachedInsights(co)
        value = cached
        if (cached == null && container.linkedIn.isSignedIn()) {
            value = runCatching { container.linkedIn.insights(co) }.getOrNull()
        }
    }
    val history = DetailPage.History.takeIf { sends.isNotEmpty() }
    val pages = if (freelance) listOfNotNull(DetailPage.Ad, DetailPage.Employer, DetailPage.Bid, history)
    else if (divar) listOfNotNull(DetailPage.Ad, DetailPage.Bid, history, DetailPage.Resume, DetailPage.Analysis.takeIf { savedAnalysis != null })
    else listOfNotNull(DetailPage.Ad, history, DetailPage.Resume, DetailPage.Company, DetailPage.LinkedIn, DetailPage.Analysis.takeIf { savedAnalysis != null }, DetailPage.Reviews)
    val bids by container.freelance.bids.all.collectAsStateWithLifecycle()
    val bid = bids.firstOrNull { it.key == "${vm.job.siteId}:${vm.job.id}" }
    var writeBid by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    val bidScope = androidx.compose.runtime.rememberCoroutineScope()
    val employerList = rememberLazyListState()
    val bidList = rememberLazyListState()
    val resumeList = rememberLazyListState()
    val linkedInList = rememberLazyListState()
    val page = chosen.takeIf { it in pages } ?: DetailPage.Ad
    // A job ad's tabs come in three groups (the ad, the company, the résumé and what was sent), plus the
    // analysis once there is one; a group of several pages picks between them with a row of chips.
    val groups: List<List<DetailPage>> = if (freelance || divar) pages.map { listOf(it) } else listOfNotNull(
        listOf(DetailPage.Ad),
        listOf(DetailPage.Company, DetailPage.Reviews, DetailPage.LinkedIn).filter { it in pages },
        listOf(DetailPage.Resume, DetailPage.History).filter { it in pages },
        listOf(DetailPage.Analysis).takeIf { DetailPage.Analysis in pages },
    )
    val tab = groups.indexOfFirst { page in it }.coerceAtLeast(0)
    // Each tab keeps how far it was scrolled while another tab is open.
    val adList = rememberLazyListState()
    val companyList = rememberLazyListState()
    val reviewsList = rememberLazyListState()
    val historyList = rememberLazyListState()

    // The header slides away while reading; the title then moves into the top bar, never shown twice.
    val header = rememberCollapsingHeader(resetKey = page)
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    // The ad's company as a followable company: found on Jobvision by name, else followed for its reviews.
    val companyName = detail.detail?.company ?: vm.job.company
    val companies = remember { (context.applicationContext as com.careear.analyzer.CareearApp).container.companies }
    val companyHit by androidx.compose.runtime.produceState<com.careear.analyzer.data.company.CompanyHit?>(null, companyName) {
        value = companyName?.takeIf { it.isNotBlank() }?.let { runCatching { companies.forAd(it, vm.job.siteId) }.getOrNull() }
    }
    val follow = com.careear.analyzer.ui.common.rememberFollowAction(
        companyHit, snackbar,
        seenReviews = { reviews.merged.map { "${it.sourceId}:${it.id}" }.takeIf { !reviews.loading } },
    )
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { CollapsedTitle(header.collapsed, detail.detail?.title ?: vm.job.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت") }
                },
                actions = {
                    com.careear.analyzer.ui.common.HelpButton(com.careear.analyzer.ui.common.HelpTopics.jobDetail(page.name, freelance, divar), overBar = true)
                    // Same as pull-to-refresh, for people who don't swipe.
                    val isSaved = savedJobs.any { it.key == vm.job.key }
                    IconToggleButton(checked = isSaved, onCheckedChange = { shelf.toggleSaved(vm.job) }) {
                        Icon(
                            if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (isSaved) "برداشتن نشان" else "نشان کردن",
                            tint = if (isSaved) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                        )
                    }
                    IconButton(onClick = { if (page == DetailPage.Reviews) vm.refreshReviews() else vm.loadDetail() }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "به‌روزرسانی")
                    }
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, "${vm.job.title}\n${vm.job.url}")
                        context.startActivity(Intent.createChooser(send, null))
                    }) { Icon(Icons.Outlined.Share, contentDescription = "اشتراک‌گذاری آگهی") }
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
                        .padding(horizontal = Space.md, vertical = Space.sm),
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    if (bidding) {
                        OutlinedButton(onClick = { openInCustomTab(context, vm.job.url) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("دیدن در ${vm.site.name}", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                        Button(
                            onClick = { if (bid == null) { chosen = DetailPage.Bid; writeBid = true } else sending = true },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Icon(if (bid == null) Icons.Outlined.AutoAwesome else Icons.AutoMirrored.Outlined.Send, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (bid == null) "ساخت پیشنهاد" else if (bid.status == com.careear.analyzer.data.freelance.BidStatus.Draft) "ارسال پیشنهاد" else "ارسال دوباره", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                        return@Row
                    }
                    val analysed by vm.analysed.collectAsStateWithLifecycle()
                    // Until this ad is analysed, a soft light circles the button: slow enough not to pull the eye
                    // from the text, steady enough to say there's something to try here.
                    // Until the ad is analysed, analysing it against the résumé is the main action; afterwards
                    // going to the site to apply is, and analysing again steps back to the smaller button.
                    val siteLabel = if (vm.site.needsAccount) "ارسال رزومه در ${vm.site.name}" else "دیدن در ${vm.site.name}"
                    if (analysed) {
                        OutlinedButton(onClick = { askRerun = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(AppIcons.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تحلیل مجدد", maxLines = 1)
                        }
                        Button(onClick = { openInCustomTab(context, vm.job.url) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text(siteLabel, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                    } else {
                        OutlinedButton(onClick = { openInCustomTab(context, vm.job.url) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text(siteLabel, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { onAnalyze(vm.job, false) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Icon(AppIcons.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تحلیل با رزومه", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().nestedScroll(header.connection)) {
          Column {
            // Who, where from, and the three numbers that decide whether it's worth a look: how fresh,
            // what employees say, and how well it fits the résumé. The tabs stay pinned below.
            val d = detail.detail
            val days = vm.job.postedAgo?.let { PersianText.postedAgeDays(it) }
            val rating = reviews.overallRating
            EntityHeader(
                logoUrl = d?.logoUrl ?: vm.job.logoUrl,
                title = d?.title ?: vm.job.title,
                subtitle = d?.company ?: vm.job.company,
                source = "از ${vm.site.name}",
                sourceColor = siteColor(vm.site.id),
                stats = if (freelance) {
                    val p = d?.project
                    listOf(
                        HeaderStat(p?.budget?.let(::shortBudget) ?: if (detail.loading) "…" else "توافقی", "بودجه"),
                        HeaderStat(p?.bids?.let { PersianText.toPersianDigits(it.toString()) } ?: if (detail.loading) "…" else "–", "پیشنهاد", onClick = { chosen = DetailPage.Employer }),
                        HeaderStat(
                            p?.timeLeft?.let(::shortLeft) ?: p?.status ?: vm.job.postedAgo ?: "–",
                            if (p?.timeLeft != null) "مهلت پیشنهاد" else "وضعیت",
                            when { p?.open == false -> Color(0xFFF0605D); (p?.hoursLeft ?: 999) < 24 -> Color(0xFFF5B425); else -> Color(0xFF34C46A) },
                        ),
                    )
                } else listOf<HeaderStat?>(
                    // Some sites (Quera) no longer show a date in their list; no tile beats a «–».
                    vm.job.postedAgo?.let { HeaderStat(it, "زمان انتشار", freshnessColor(days)) },
                    HeaderStat(
                        rating?.let { "★ " + PersianText.toPersianDigits("%.1f".format(java.util.Locale.US, it)) }
                            ?: if (reviews.loading) "…" else if (reviews.totalCount > 0) PersianText.toPersianDigits(reviews.totalCount.toString()) else "ندارد",
                        if (reviews.totalCount > 0) "${PersianText.toPersianDigits(reviews.totalCount.toString())} تجربه" else "تجربهٔ کارکنان",
                        rating?.let { AppTheme.rating.forRating(it) },
                        onClick = { chosen = DetailPage.Reviews },
                    ),
                    // Once analysed, the fit is a fact worth a tile; analysing itself is the button below.
                    savedAnalysis?.analysis?.overallScore?.let { score ->
                        HeaderStat(
                            "${PersianText.toPersianDigits(score.toString())}٪", "تطابق با رزومه",
                            when { score >= 70 -> Color(0xFF34C46A); score >= 50 -> MaterialTheme.colorScheme.primary; else -> Color(0xFFF5B425) },
                            onClick = { chosen = DetailPage.Analysis },
                        )
                    },
                ).filterNotNull(),
                modifier = Modifier.collapsingHeader(header),
                actions = if (bidding) null else { {
                // As on the company page, but tonal: «ارسال رزومه» below stays the one main action.
                val hit = companyHit
                FollowButton(follow.following, Modifier.weight(1f), primary = false, onClick = follow.toggle)
                if (hit != null && hit.siteId != com.careear.analyzer.data.company.CompanyRepository.NAME_ONLY) {
                    androidx.compose.material3.OutlinedIconButton(onClick = { onOpenCompany(hit) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Apartment, "صفحهٔ شرکت در برنامه")
                    }
                }
            } },
            )
            val n = reviews.totalCount
            if (!freelance && !divar) com.careear.analyzer.ui.common.PillTabs(
                tabs = groups.map { g ->
                    when (g.first()) {
                        DetailPage.Ad -> com.careear.analyzer.ui.common.PillTab("آگهی")
                        DetailPage.Company -> com.careear.analyzer.ui.common.PillTab("شرکت")
                        DetailPage.Resume -> com.careear.analyzer.ui.common.PillTab("رزومه و ارسال", count = sends.size.takeIf { it > 0 })
                        else -> com.careear.analyzer.ui.common.PillTab(g.first().label, count = savedAnalysis?.analysis?.overallScore)
                    }
                },
                selected = tab,
                // A group opens on the page last seen in it, else its first.
                onSelect = { i -> chosen = groups[i].firstOrNull { it == chosen } ?: groups[i].first() },
                modifier = Modifier.padding(vertical = Space.sm),
            ) else com.careear.analyzer.ui.common.PillTabs(
                tabs = pages.map { p ->
                    when (p) {
                        DetailPage.Analysis -> com.careear.analyzer.ui.common.PillTab(p.label, count = savedAnalysis?.analysis?.overallScore)
                        DetailPage.Reviews -> com.careear.analyzer.ui.common.PillTab(p.label, count = n.takeIf { it > 0 })
                        DetailPage.Bid -> com.careear.analyzer.ui.common.PillTab(p.label, count = bid?.draft?.fit)
                        DetailPage.History -> com.careear.analyzer.ui.common.PillTab(p.label, count = sends.size)
                        DetailPage.Ad -> com.careear.analyzer.ui.common.PillTab(if (freelance) "پروژه" else if (divar) "آگهی" else p.label)
                        else -> com.careear.analyzer.ui.common.PillTab(p.label)
                    }
                },
                selected = pages.indexOf(page),
                onSelect = { chosen = pages[it] },
                modifier = Modifier.padding(vertical = Space.sm),
            )
            groups.getOrNull(tab)?.takeIf { it.size > 1 }?.let { group ->
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = Space.gutter).padding(bottom = Space.sm),
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    group.forEach { p ->
                        val label = when (p) {
                            DetailPage.Reviews -> if (n > 0) "${p.label} (${PersianText.toPersianDigits(n.toString())})" else p.label
                            DetailPage.History -> "سابقهٔ ارسال (${PersianText.toPersianDigits(sends.size.toString())})"
                            DetailPage.Resume -> "رزومهٔ مناسب این آگهی"
                            else -> p.label
                        }
                        androidx.compose.material3.FilterChip(
                            selected = p == page,
                            onClick = { chosen = p },
                            label = { Text(label, maxLines = 1) },
                        )
                    }
                }
            }
          }
            when (page) {
                DetailPage.Ad -> DetailTab(
                    detail, title = vm.job.title, onRefresh = vm::loadDetail, listState = adList,
                    recentHires = linkedInInsights, linkedInCompany = linkedInCompany,
                    onOpenLinkedInTab = { chosen = DetailPage.LinkedIn },
                )
                DetailPage.Company -> CompanyTab(detail, vm.job, siteName = vm.site.name, onRefresh = vm::loadDetail, listState = companyList)
                DetailPage.Analysis -> savedAnalysis?.let { com.careear.analyzer.ui.analysis.ReportTabs(it, emptyMap(), Modifier.fillMaxSize()) }
                DetailPage.Reviews -> ReviewsTab(reviews, onRetry = vm::loadReviews, onRefresh = vm::refreshReviews, listState = reviewsList)
                DetailPage.Resume -> com.careear.analyzer.ui.freelance.ResumeTailorTab(vm.job, detail.detail, resumeList)
                DetailPage.History -> SendHistoryTab(sends, vm.site.name, historyList)
                DetailPage.LinkedIn -> linkedInCompany?.let { co ->
                    com.careear.analyzer.ui.linkedin.LinkedInCompanyTab(co, vm.job.title, linkedInList, onChangeCompany = {
                        container.linkedIn.choose(liName.orEmpty(), null); container.linkedIn.forget(liName.orEmpty())
                    })
                } ?: androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = 120.dp),
                ) {
                    item(key = "finder") {
                        if (liLooking) Row(Modifier.fillMaxWidth().padding(Space.xl), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("  در حال پیدا کردن شرکت در لینکدین…", style = MaterialTheme.typography.bodyMedium)
                        } else LinkedInPeopleCard(adDetail?.company ?: vm.job.company, adDetail?.about?.website, adDetail?.about?.companyPage?.takeIf { "linkedin.com/company/" in it })
                    }
                }
                DetailPage.Employer -> com.careear.analyzer.ui.freelance.EmployerTab(detail.detail?.project, detail.loading, employerList)
                DetailPage.Bid -> com.careear.analyzer.ui.freelance.BidTab(
                    vm.job, detail.detail, bidList, generate = writeBid, onGenerated = { writeBid = false }, onSend = { sending = true },
                )
            }
        }
    }

    if (askRerun) AlertDialog(
        onDismissRequest = { askRerun = false },
        title = { Text("تحلیل مجدد؟") },
        text = { Text("تحلیل قبلی این آگهی در تب «تحلیل» هست. تحلیل مجدد یک درخواست تازه به هوش مصنوعی می‌فرستد و دوباره توکن مصرف می‌کند؛ برای وقتی خوب است که رزومه یا پروفایل را عوض کرده‌اید.") },
        confirmButton = { TextButton(onClick = { askRerun = false; onAnalyze(vm.job, true) }) { Text("تحلیل مجدد", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
        dismissButton = { TextButton(onClick = { askRerun = false }) { Text("انصراف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
    )

    if (sending && bid != null) com.careear.analyzer.ui.freelance.SendBidDialog(
        vm.site, bid,
        onSent = {
            sending = false
            bidScope.launch {
                container.freelance.bids.update(bid.key) { it.copy(status = com.careear.analyzer.data.freelance.BidStatus.Sent, sentAt = System.currentTimeMillis(), projectStatus = detail.detail?.project?.status) }
                container.recordSend(vm.job, com.careear.analyzer.data.sent.SendKind.Bid, bid.draft.text, bid.draft.amount, bid.draft.days)
                container.syncAlerts()
                snackbar.showSnackbar("پیشنهاد ثبت شد؛ وضعیت پروژه را پیگیری می‌کنیم و خبر می‌دهیم.", withDismissAction = true)
            }
        },
        onClose = { sending = false },
    )

    if (detail.needsVerification) VerificationOverlay(vm.site, onCancel = vm::cancelDetail)
}

/** «۵,۰۰۰,۰۰۰ تا ۱۰,۰۰۰,۰۰۰ تومان» → «۵ تا ۱۰ م». Tiles hold a few characters, never a sentence. */
private fun shortBudget(b: String): String {
    val nums = Regex("[\\d,٬]+").findAll(PersianText.toLatinDigits(b)).mapNotNull { it.value.filter(Char::isDigit).toLongOrNull() }.filter { it >= 1000 }.distinct().toList()
    if (nums.isEmpty()) return b.take(12)
    val millions = nums.max() >= 1_000_000
    fun fmt(n: Long) = if (millions) "%.1f".format(java.util.Locale.US, n / 1_000_000.0).removeSuffix(".0") else (n / 1000).toString()
    val unit = if (millions) "م" else "هزار"
    val text = if (nums.size >= 2) "${fmt(nums[0])}–${fmt(nums[1])} $unit" else "${fmt(nums[0])} $unit"
    return PersianText.toPersianDigits(text).replace('.', '٫')
}

/** «۱۴ روز و ۱۴ ساعت» → «۱۴ روز». */
private fun shortLeft(t: String) = t.substringBefore(" و ").trim().take(12)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailTab(
    state: DetailState, title: String, onRefresh: () -> Unit, listState: LazyListState,
    recentHires: com.careear.analyzer.data.linkedin.LinkedInInsights? = null,
    linkedInCompany: com.careear.analyzer.data.linkedin.LinkedInCompany? = null,
    onOpenLinkedInTab: () -> Unit = {},
) {
    val d = state.detail
    // The pull indicator only answers the user's own pull, not automatic refreshes.
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(state.loading) { if (!state.loading) pulled = false }
    // Sections that only repeat a fact from the grid (same title and text) are left out.
    val factKeys = d?.facts.orEmpty().map { norm(it.label) to norm(it.value) }.toSet()
    val factLabels = d?.facts.orEmpty().map { norm(it.label) }.toSet()
    val sections = d?.adSections.orEmpty().filterNot { sec ->
        (norm(sec.title) to norm(sec.body)) in factKeys || (norm(sec.title) in factLabels && sec.body.length < 80)
    }
    PullToRefreshBox(isRefreshing = pulled && state.loading, onRefresh = { pulled = true; onRefresh() }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
            modifier = Modifier.fillMaxSize(),
        ) {
            // The title is in the header above; not repeated here.
            if (state.error != null) item(key = "error") {
                InfoBanner(
                    icon = Icons.Outlined.Warning,
                    text = if (d == null) "آگهی خوانده نشد: ${state.error}" else "به‌روزرسانی نشد؛ نسخهٔ ذخیره‌شده را می‌بینید.",
                    actionLabel = "تلاش مجدد",
                    onAction = onRefresh,
                    isError = d == null,
                )
            }
            if (d == null && state.loading) item(key = "loading") { LoadingBlock("در حال خواندن آگهی از سایت…") }
            if (d != null) {
                if (d.facts.isNotEmpty()) item(key = "facts") { FactsCard(d.facts) }
                if (recentHires != null && (recentHires.recentHirePeople.isNotEmpty() || !recentHires.recentHires.isNullOrBlank())) {
                    item(key = "recent_hires") {
                        com.careear.analyzer.ui.linkedin.RecentHiresAdCard(
                            insights = recentHires,
                            company = linkedInCompany,
                            jobTitle = title,
                            onOpenLinkedInTab = onOpenLinkedInTab,
                        )
                    }
                }
                items(sections, key = { "section:${it.title}" }) { s ->
                    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        SectionHeader(s.title)
                        // Sites leave runs of empty lines between paragraphs: one blank line is enough.
                        Text(s.body.replace(Regex("""\n[ \t\u200c]*(\n[ \t\u200c]*)+"""), "\n\n").trim(), style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 1.65.em))
                    }
                }
                if (d.facts.isEmpty() && sections.isEmpty()) item(key = "empty") {
                    EmptyState(Icons.Outlined.Info, "متن آگهی خوانده نشد", "متن کامل را با دکمهٔ پایین صفحه در خود سایت ببینید.")
                }
            }
        }
    }
}

/** The ad's facts in a two-column grid, label above value, so they take half the height of a list. */
@Composable
private fun FactsCard(facts: List<JobDetail.Fact>) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            facts.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    pair.forEach { f ->
                        Column(Modifier.weight(1f)) {
                            Text(f.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(f.value, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReviewsTab(state: ReviewsState, onRetry: (String) -> Unit, onRefresh: () -> Unit, listState: LazyListState) {
    val context = LocalContext.current
    // null = every site.
    var sourceFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val names = state.sources.associate { it.source.id to it.source.name }
    var sort by rememberChoice("reviews.sort", ReviewSort.Newest)
    val shown = sort.apply(state.merged.filter { sourceFilter == null || it.sourceId == sourceFilter })

    PullToRefreshBox(
        isRefreshing = state.loading && state.found.isNotEmpty(),
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
            modifier = Modifier.fillMaxSize(),
        ) {
            // 1) Company overview: one card, one overall rating, the sites it came from.
            item(key = "summary") {
                RatingSummary(state, onRetry = onRetry, onOpen = { openInCustomTab(context, it) })
            }

            // 2) The reviews themselves, under their own heading, with a source filter.
            if (state.merged.isNotEmpty()) {
                item(key = "filters") {
                    SourceFilters(state, sourceFilter, onSelect = { sourceFilter = it }, sort = sort, onSort = { sort = it })
                }
                items(shown, key = { "${it.sourceId}:${it.id}" }) { r ->
                    ReviewCard(r, sourceName = names[r.sourceId].orEmpty(), onOpen = { r.url?.let { openInCustomTab(context, it) } })
                }
            } else if (!state.loading) item(key = "empty") {
                // A site may have the company's page with nobody having written on it yet.
                val page = state.found.firstOrNull()?.let { it.source.name to it.data!!.companyUrl }
                if (page != null) EmptyState(
                    Icons.Outlined.Info, "هنوز کسی تجربه‌ای ننوشته",
                    "صفحهٔ «${state.found.first().data!!.companyName}» در ${page.first} هست، ولی هنوز تجربه‌ای از کار یا مصاحبه در آن ثبت نشده. " +
                        "تجربه‌هایی که پایین همان صفحه زیر «تجربه‌های مرتبط در …» آمده، مال شرکت‌های دیگرِ همین صنعت‌اند و نام شرکتشان روی هر کارت نوشته شده.",
                    actionLabel = "دیدن صفحه در ${page.first}",
                    onAction = { openInCustomTab(context, page.second) },
                ) else EmptyState(Icons.Outlined.Info, "این شرکت در سایت‌های تجربه نیست", "نه ویکی‌تجربه و نه تجربه‌های کاری صفحه‌ای برای این شرکت ندارند.")
            }
        }
    }
}

/**
 * The company's overall score in one row, then one compact pill per review site with its own
 * score and count (tap opens the company's page there; a failed site offers a retry).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RatingSummary(state: ReviewsState, onRetry: (String) -> Unit, onOpen: (String) -> Unit) {
    val overall = state.overallRating
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
                Text(
                    overall?.let { PersianText.toPersianDigits("%.1f".format(java.util.Locale.US, it)) } ?: "–",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = overall?.let { AppTheme.rating.forRating(it) } ?: MaterialTheme.colorScheme.onSurface,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    if (overall != null) StarRow(overall)
                    Text(
                        when {
                            state.totalCount > 0 -> "امتیاز کلی، ${PersianText.toPersianDigits(state.totalCount.toString())} تجربه از ${PersianText.toPersianDigits(state.found.size.toString())} سایت"
                            state.loading -> "در حال جستجو در سایت‌های تجربه…"
                            else -> "امتیازی ثبت نشده"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            // One full-width row per site, so nothing is cut off at the screen edge.
            Column {
                state.sources.forEachIndexed { i, s ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SourceRow(s, onRetry = { onRetry(s.source.id) }, onOpen = { s.data?.let { onOpen(it.companyUrl) } })
                }
            }
        }
    }
}

/** A review site's line: its name, a bar for its score, the score and count, and a link to the company there. */
@Composable
private fun SourceRow(s: SourceReviews, onRetry: () -> Unit, onOpen: () -> Unit) {
    val d = s.data
    val failed = s.status == ReviewStatus.Error
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.small)
            .clickable(enabled = failed || d != null, onClick = if (failed) onRetry else onOpen)
            .padding(vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Text(s.source.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium, modifier = Modifier.width(96.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        when {
            s.status == ReviewStatus.Loading -> {
                Text("در حال جستجو…", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.5.dp)
            }
            failed -> {
                Text("خوانده نشد", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                Text("تلاش دوباره", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            d == null -> Text(
                if (s.status == ReviewStatus.NoCompany) "نام شرکت در آگهی نیامده" else "این شرکت را ندارد",
                Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> {
                val r = d.rating
                Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                    if (r != null) Box(Modifier.fillMaxWidth((r / 5f).coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(AppTheme.rating.forRating(r)))
                }
                Text(
                    (r?.let { "★ " + PersianText.toPersianDigits("%.1f".format(java.util.Locale.US, it)) + " · " } ?: "") +
                        PersianText.toPersianDigits(d.reviewCount.toString()) + " تجربه",
                    style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false,
                )
                if (s.refreshing) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.5.dp)
                else Icon(Icons.AutoMirrored.Outlined.OpenInNew, "دیدن در ${s.source.name}", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** «همه» and one chip per site, wrapping onto a second line rather than running off screen, then the sort order. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceFilters(state: ReviewsState, selected: String?, onSelect: (String?) -> Unit, sort: ReviewSort, onSort: (ReviewSort) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        if (state.found.size > 1) {
            FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("همه " + PersianText.toPersianDigits(state.merged.size.toString()), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) })
            state.found.forEach { s ->
                FilterChip(
                    selected = selected == s.source.id,
                    onClick = { onSelect(s.source.id) },
                    label = { Text("${s.source.name} " + PersianText.toPersianDigits((s.data?.reviews?.size ?: 0).toString()), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                )
            }
        }
        var open by remember { mutableStateOf(false) }
        Box {
            FilterChip(
                selected = false,
                onClick = { open = true },
                label = { Text(sort.label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Sort, null, Modifier.size(18.dp)) },
                trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, "تغییر ترتیب", Modifier.size(18.dp)) },
            )
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                ReviewSort.entries.forEach { o ->
                    DropdownMenuItem(
                        text = { Text(o.label, fontWeight = if (o == sort) FontWeight.Bold else null) },
                        onClick = { open = false; onSort(o) },
                        leadingIcon = { if (o == sort) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary) else Spacer(Modifier.size(24.dp)) },
                    )
                }
            }
        }
    }
}

/**
 * One review: score, heading and meta (with its site) on top, then the text. Tapping the card
 * opens the rest; the link icon opens it on its site.
 */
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
        sourceName.ifBlank { null },
    ).joinToString("، ")
    val long = r.body.length > 280 || r.pros.isNotEmpty() || r.cons.isNotEmpty() || r.tags.isNotEmpty()
    AppCard(
        Modifier.fillMaxWidth().animateContentSize(),
        onClick = if (long) ({ expanded = !expanded }) else null,
    ) {
        Column(Modifier.padding(start = Space.lg, end = Space.xs, top = Space.sm, bottom = Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                r.rating?.let { RatingBadge(it) }
                Column(Modifier.weight(1f).padding(top = Space.sm)) {
                    Text(heading, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (r.url != null) IconButton(onClick = onOpen) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "دیدن در $sourceName", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            Column(Modifier.padding(end = Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(
                    r.body,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 1.6.em),
                    maxLines = if (expanded) Int.MAX_VALUE else 6,
                    overflow = TextOverflow.Ellipsis,
                )
                if (expanded) {
                    r.pros.forEach { Point(it, positive = true) }
                    r.cons.forEach { Point(it, positive = false) }
                    if (r.tags.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                            r.tags.forEach { Label(it) }
                        }
                    }
                }
                if (long) Text(
                    if (expanded) "بستن" else "ادامهٔ متن",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** A pro or con: icon + text, so meaning doesn't depend on color alone. */
@Composable
private fun Point(text: String, positive: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.Top) {
        Icon(
            if (positive) Icons.Outlined.Check else Icons.Outlined.Close,
            contentDescription = if (positive) "نکتهٔ مثبت" else "نکتهٔ منفی",
            tint = if (positive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp).padding(top = Space.xs),
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/** Compares a fact and a section ignoring spacing, punctuation and Arabic/Persian letter forms. */
private fun norm(text: String) = text.replace('ي', 'ی').replace('ك', 'ک').replace(Regex("[\\s،,:.\u200c]+"), "")

/** Placeholders in the shape of the ad (facts grid, then paragraphs) while it is read from the site. */
@Composable
private fun LoadingBlock(text: String) {
    val shade = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(
        Modifier.fillMaxWidth().semantics { contentDescription = text },
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                repeat(3) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                        repeat(2) { Box(Modifier.weight(1f).height(28.dp).clip(MaterialTheme.shapes.extraSmall).background(shade)) }
                    }
                }
            }
        }
        listOf(0.4f, 1f, 0.95f, 0.85f, 1f, 0.6f).forEach { w ->
            Box(Modifier.fillMaxWidth(w).height(12.dp).clip(MaterialTheme.shapes.extraSmall).background(shade))
        }
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Order of the reviews: newest first by default, or by rating. */
enum class ReviewSort(val label: String) {
    Newest("جدیدترین"), Best("بیشترین امتیاز"), Worst("کمترین امتیاز");

    fun apply(list: List<CompanyReview>): List<CompanyReview> = when (this) {
        Newest -> list.sortedByDescending { it.timestamp ?: 0L }
        // Reviews without a rating go last either way.
        Best -> list.sortedWith(compareByDescending<CompanyReview> { it.rating ?: -1f }.thenByDescending { it.timestamp ?: 0L })
        Worst -> list.sortedWith(compareBy<CompanyReview> { it.rating ?: Float.MAX_VALUE }.thenByDescending { it.timestamp ?: 0L })
    }
}

/**
 * What the ad's page says about the company. Every field is listed; one the site doesn't give says
 * so, so an empty line is never mistaken for a page that didn't load.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompanyTab(state: DetailState, job: JobPosting, siteName: String, onRefresh: () -> Unit, listState: LazyListState) {
    val context = LocalContext.current
    val d = state.detail
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(state.loading) { if (!state.loading) pulled = false }
    PullToRefreshBox(isRefreshing = pulled && state.loading, onRefresh = { pulled = true; onRefresh() }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (d == null) {
                item(key = "state") {
                    if (state.loading) LoadingBlock("در حال خواندن آگهی از سایت…")
                    else EmptyState(Icons.Outlined.Warning, "آگهی خوانده نشد", state.error.orEmpty(), actionLabel = "تلاش مجدد", onAction = onRefresh)
                }
                return@LazyColumn
            }
            val a = d.companyAbout()
            val none = "در $siteName ثبت نشده"
            item(key = "employer") {
                val name = d.company ?: job.company
                val (ins, loading) = com.careear.analyzer.ui.search.rememberCompanyInsights(name)
                com.careear.analyzer.ui.search.EmployerCard(ins, loading, name.orEmpty(), onOpenCompany = com.careear.analyzer.ui.search.LocalOpenCompany.current)
            }
            item(key = "head") {
                AppCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(Space.lg), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                        CompanyLogo(d.logoUrl ?: job.logoUrl, d.company ?: job.company, size = 52.dp)
                        Column(Modifier.weight(1f)) {
                            Text(d.company ?: job.company ?: "شرکت", style = MaterialTheme.typography.titleMedium.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content))
                            Text("از صفحهٔ آگهی در $siteName", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item(key = "facts") {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = Space.xs)) {
                        AboutRow(Icons.Outlined.Language, "وب‌سایت", a.website?.removePrefix("https://")?.removePrefix("http://")?.removePrefix("www.")?.trimEnd('/'), none,
                            onClick = a.website?.let { w -> { openInCustomTab(context, w) } })
                        AboutRow(Icons.Outlined.Factory, "صنعت", a.industry, none)
                        AboutRow(Icons.Outlined.Groups, "اندازهٔ شرکت", a.size?.let(PersianText::toPersianDigits), none)
                        AboutRow(Icons.Outlined.Event, "سال تأسیس", a.founded?.let(PersianText::toPersianDigits), none)
                        AboutRow(Icons.Outlined.Place, "نشانی", a.address, none)
                        AboutRow(Icons.Outlined.Business, "صفحهٔ شرکت", a.companyPage?.let { "دیدن در $siteName" }, none,
                            onClick = a.companyPage?.let { p -> { openInCustomTab(context, p) } })
                    }
                }
            }
            item(key = "intro") {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        SectionHeader("معرفی شرکت")
                        val text = a.description?.replace(Regex("""\n[ \t\u200c]*(\n[ \t\u200c]*)+"""), "\n\n")?.trim()
                        if (text.isNullOrBlank()) Text(none, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else Text(text, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 1.65.em))
                    }
                }
            }
        }
    }
}

/** One fact about the company; greyed with [missing] when the site doesn't give it. */
@Composable
private fun AboutRow(icon: ImageVector, label: String, value: String?, missing: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = Space.lg, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = if (value != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value ?: missing,
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content),
                color = when {
                    value == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    onClick != null -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
        }
        if (onClick != null) Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The ad screen's tabs; «تحلیل» only for an ad that has one. */
enum class DetailPage(val label: String) {
    Ad("جزئیات آگهی"), Resume("رزومه"), Company("دربارهٔ شرکت"), Analysis("تحلیل"), Reviews("تجربهٔ کارکنان"),
    Employer("کارفرما و رقبا"), Bid("متن پیشنهاد"), History("ارسال‌ها"), LinkedIn("لینکدین"),
}
