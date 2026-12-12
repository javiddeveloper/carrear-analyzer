package com.careear.analyzer.ui.search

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
    Scaffold(snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) }, topBar = {
        TopAppBar(
            title = { Text(hit.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
            actions = { IconButton(onClick = { openInCustomTab(context, hit.pageUrl) }) { Icon(Icons.Outlined.OpenInNew, "دیدن در $siteName") } },
        )
    }) { padding ->
      Column(Modifier.padding(padding).fillMaxSize()) {
        Box(Modifier.padding(horizontal = 12.dp)) {
                Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CompanyLogo(hit.logoUrl, hit.name, size = 56.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(hit.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        hit.nameEn?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MetaPill(siteName, siteColor(hit.siteId))
                            hit.score?.let { MetaPill("★ ${PersianText.toPersianDigits("%.1f".format(it))}", androidx.compose.ui.graphics.Color(0xFFF5B425)) }
                        }
                    }
                    FollowButton(following) {
                        when {
                            following -> { follows.unfollow(hit); scope.launch { snackbar.showSnackbar("دیگر ${hit.name} را دنبال نمی‌کنید") } }
                            com.careear.analyzer.work.JobAlerts.canNotify(context) -> follow()
                            android.os.Build.VERSION.SDK_INT >= 33 -> permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            else -> follow()
                        }
                    }
                }
            }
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

/** «دنبال کردن» as a filled button; once following, a quiet outlined one with a bell. */
@Composable
private fun FollowButton(following: Boolean, onClick: () -> Unit) {
    androidx.compose.animation.AnimatedContent(following, label = "follow") { on ->
        if (on) androidx.compose.material3.OutlinedButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 12.dp)) {
            Icon(Icons.Outlined.NotificationsActive, null, Modifier.size(18.dp))
            androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
            Text("دنبال می‌کنید")
        } else androidx.compose.material3.Button(onClick = onClick, contentPadding = PaddingValues(horizontal = 14.dp)) {
            Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
            androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
            Text("دنبال کردن")
        }
    }
}
