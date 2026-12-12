package com.careear.analyzer.ui.search

import androidx.compose.foundation.layout.heightIn
import com.careear.analyzer.ui.theme.forRating
import com.careear.analyzer.ui.common.collapsingHeader
import androidx.compose.ui.input.nestedscroll.nestedScroll
import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.company.CompanyHit
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.shelf.key
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.common.CompanyLogo
import com.careear.analyzer.ui.common.EmptyState
import com.careear.analyzer.ui.common.MetaPill
import com.careear.analyzer.ui.common.rememberShelf
import com.careear.analyzer.ui.common.siteColor
import com.careear.analyzer.ui.openInCustomTab

/**
 * Companies whose name matches the search, above the ads: a company is found by name even when
 * none of its ad titles contains it. Nothing is drawn when no company matches.
 */
@Composable
internal fun CompaniesRow(query: String, onOpen: (CompanyHit) -> Unit) {
    val repo = (LocalContext.current.applicationContext as CareearApp).container.companies
    val hits by produceState(emptyList<CompanyHit>(), query) {
        value = emptyList()
        value = runCatching { repo.search(query) }.getOrDefault(emptyList()).take(8)
    }
    if (hits.isEmpty()) return
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
    ) {
        items(hits, key = { it.siteId + it.id }) { h ->
            AppCard(Modifier.widthIn(max = 240.dp), onClick = { onOpen(h) }) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompanyLogo(h.logoUrl, h.name, size = 32.dp)
                    Column {
                        Text(h.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (h.openJobs > 0) "${PersianText.toPersianDigits(h.openJobs.toString())} آگهی باز" else "بدون آگهی باز",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (h.openJobs > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** One company: who it is, its score on the site, and every ad it has open there now. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanyScreen(hit: CompanyHit, onBack: () -> Unit, onOpenJob: (JobPosting) -> Unit) {
    val context = LocalContext.current
    val repo = remember { (context.applicationContext as CareearApp).container.companies }
    val shelf = rememberShelf()
    val saved by shelf.saved.collectAsStateWithLifecycle()
    var failed by remember { mutableStateOf(false) }
    val jobs by produceState<List<JobPosting>?>(null, hit) {
        value = runCatching { repo.jobs(hit) }.onFailure { failed = true }.getOrDefault(emptyList())
    }
    val siteName = com.careear.analyzer.data.JobSites.all.firstOrNull { it.id == hit.siteId }?.name ?: hit.siteId
    // Reviews are looked up by both names: review sites often know a company by its English one.
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val reviewsLoader = remember(hit) {
        val app = context.applicationContext as CareearApp
        com.careear.analyzer.ui.detail.CompanyReviewsLoader(app.container.reviewRepository, listOfNotNull(hit.name, hit.nameEn).joinToString(" | "), scope)
    }
    val reviews by reviewsLoader.reviews.collectAsStateWithLifecycle()
    var page by com.careear.analyzer.ui.common.rememberChoice("company.tab", CompanyPage.Jobs)
    val follows = remember { (context.applicationContext as CareearApp).container.follows }
    val followed by follows.follows.collectAsStateWithLifecycle()
    val following = followed.any { it.hit.siteId == hit.siteId && it.hit.id == hit.id }
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    // What is on screen now counts as seen: only what comes after is announced.
    val follow = {
        follows.follow(
            hit,
            jobIds = jobs?.map { it.id },
            reviewIds = reviews.merged.map { "${it.sourceId}:${it.id}" }.takeIf { !reviews.loading },
        )
        scope.launch { snackbar.showSnackbar("${hit.name} را دنبال می‌کنید؛ آگهی و تجربهٔ تازه اعلان می‌شود. تنظیم در پروفایل ← اعلان‌ها.", withDismissAction = true) }
        Unit
    }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) follow() else scope.launch { snackbar.showSnackbar("بدون اجازهٔ اعلان، خبر آگهی و تجربهٔ تازه نمی‌رسد.", withDismissAction = true) }
    }
    val reviewsList = androidx.compose.foundation.lazy.rememberLazyListState()
    // The header slides away while reading; the name then moves into the top bar, so it's never shown twice.
    val header = com.careear.analyzer.ui.common.rememberCollapsingHeader()
    val toggleFollow = {
        when {
            following -> { follows.unfollow(hit); scope.launch { snackbar.showSnackbar("دیگر ${hit.name} را دنبال نمی‌کنید") }; Unit }
            com.careear.analyzer.work.JobAlerts.canNotify(context) -> follow()
            android.os.Build.VERSION.SDK_INT >= 33 -> permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            else -> follow()
        }
    }
    Scaffold(snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) }, topBar = {
        TopAppBar(
            title = {
                androidx.compose.animation.AnimatedVisibility(
                    header.collapsed,
                    enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { it / 2 },
                    exit = androidx.compose.animation.fadeOut(),
                ) { Text(hit.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
            actions = {
                // Collapsed: following stays one tap away.
                androidx.compose.animation.AnimatedVisibility(header.collapsed, enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut()) {
                    IconButton(onClick = toggleFollow) {
                        Icon(
                            if (following) Icons.Outlined.NotificationsActive else Icons.Outlined.Add,
                            if (following) "لغو دنبال کردن" else "دنبال کردن",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            },
        )
    }) { padding ->
      Column(Modifier.padding(padding).fillMaxSize().nestedScroll(header.connection)) {
        CompanyHeader(
            hit = hit,
            siteName = siteName,
            openJobs = jobs?.size,
            reviewCount = reviews.totalCount.takeIf { it > 0 } ?: if (reviews.loading) null else 0,
            reviewRating = reviews.overallRating,
            following = following,
            onFollow = toggleFollow,
            onOpenSite = { openInCustomTab(context, hit.pageUrl) },
            onShowJobs = { page = CompanyPage.Jobs },
            onShowReviews = { page = CompanyPage.Reviews },
            modifier = Modifier.collapsingHeader(header),
        )
        com.careear.analyzer.ui.common.PillTabs(
            tabs = CompanyPage.entries.map { p ->
                when (p) {
                    CompanyPage.Jobs -> com.careear.analyzer.ui.common.PillTab(p.label, count = jobs?.size?.takeIf { it > 0 }, loading = jobs == null)
                    CompanyPage.Reviews -> com.careear.analyzer.ui.common.PillTab(p.label, count = reviews.totalCount.takeIf { it > 0 }, loading = reviews.loading && reviews.found.isEmpty())
                }
            },
            selected = page.ordinal,
            onSelect = { page = CompanyPage.entries[it] },
            modifier = Modifier.padding(vertical = 8.dp),
        )
        if (page == CompanyPage.Reviews) com.careear.analyzer.ui.detail.ReviewsTab(
            reviews, onRetry = reviewsLoader::load, onRefresh = reviewsLoader::refresh, listState = reviewsList,
        ) else LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val list = jobs
            when {
                list == null -> items(4, key = { "skeleton$it" }) { JobCardPlaceholder() }
                list.isEmpty() -> item(key = "empty") {
                    EmptyState(
                        Icons.Outlined.Apartment,
                        if (failed) "آگهی‌های شرکت خوانده نشد" else "این شرکت الان آگهی باز ندارد",
                        if (failed) "اینترنت را بررسی کنید و دوباره باز کنید." else "صفحهٔ شرکت در $siteName از دکمهٔ بالا باز می‌شود.",
                        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                    )
                }
                else -> {
                    items(list, key = { it.key }) { job ->
                        Box(Modifier.animateItem(fadeInSpec = ListMotion.fadeIn, placementSpec = ListMotion.place, fadeOutSpec = ListMotion.fadeOut)) {
                            JobCard(job, isNew = false, saved = saved.any { it.key == job.key }, onToggleSave = { shelf.toggleSaved(job) }) { onOpenJob(job) }
                        }
                    }
                }
            }
        }
      }
    }
}

/** The company page's tabs. */
enum class CompanyPage(val label: String) { Jobs("آگهی‌های باز"), Reviews("تجربهٔ کارکنان") }

/**
 * Who the company is and the three numbers that matter, then one clear action:
 * logo and both names; score, open ads and reviews as equal tiles (the last two switch tabs);
 * a full-width «دنبال کردن» with the site link beside it.
 */
@Composable
private fun CompanyHeader(
    hit: CompanyHit,
    siteName: String,
    openJobs: Int?,
    reviewCount: Int?,
    reviewRating: Float?,
    following: Boolean,
    onFollow: () -> Unit,
    onOpenSite: () -> Unit,
    onShowJobs: () -> Unit,
    onShowReviews: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CompanyLogo(hit.logoUrl, hit.name, size = 64.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(hit.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                hit.nameEn?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
                    Box(Modifier.size(8.dp).background(siteColor(hit.siteId), CircleShape))
                    Text("از $siteName", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            val score = hit.score
            StatTile(
                value = score?.let { "★ " + PersianText.toPersianDigits("%.1f".format(java.util.Locale.US, it)) } ?: "–",
                label = "امتیاز در $siteName",
                color = score?.let { com.careear.analyzer.ui.theme.AppTheme.rating.forRating(it) },
                modifier = Modifier.weight(1f),
            )
            StatTile(
                value = openJobs?.let { PersianText.toPersianDigits(it.toString()) } ?: "…",
                label = "آگهی باز",
                modifier = Modifier.weight(1f),
                onClick = onShowJobs,
            )
            StatTile(
                value = reviewCount?.let { PersianText.toPersianDigits(it.toString()) } ?: "…",
                label = reviewRating?.let { "تجربه · ★ " + PersianText.toPersianDigits("%.1f".format(java.util.Locale.US, it)) } ?: "تجربهٔ کارکنان",
                modifier = Modifier.weight(1f),
                onClick = onShowReviews,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FollowButton(following, Modifier.weight(1f), onFollow)
            androidx.compose.material3.OutlinedIconButton(onClick = onOpenSite, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.OpenInNew, "صفحهٔ شرکت در $siteName")
            }
        }
    }
}

/** One number over its label, kept on one line each; tappable tiles take you to their tab. */
@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color? = null, onClick: (() -> Unit)? = null) {
    androidx.compose.material3.Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.heightIn(min = 64.dp),
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color ?: MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** «دنبال کردن» filled, as the page's main action; once following, a quiet outlined «دنبال می‌کنید». */
@Composable
private fun FollowButton(following: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    androidx.compose.animation.AnimatedContent(following, modifier = modifier, label = "follow") { on ->
        val m = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        if (on) androidx.compose.material3.OutlinedButton(onClick = onClick, modifier = m) {
            Icon(Icons.Outlined.NotificationsActive, null, Modifier.size(18.dp))
            androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
            Text("دنبال می‌کنید")
        } else androidx.compose.material3.Button(onClick = onClick, modifier = m) {
            Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
            androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
            Text("دنبال کردن")
        }
    }
}
