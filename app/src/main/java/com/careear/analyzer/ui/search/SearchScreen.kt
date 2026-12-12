package com.careear.analyzer.ui.search

import com.careear.analyzer.ui.common.sweepBorder
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.common.SortButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.composed
import androidx.compose.runtime.LaunchedEffect
import com.careear.analyzer.ui.common.PillTab
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material.icons.filled.NotificationsActive
import com.careear.analyzer.ui.common.PillTabs
import com.careear.analyzer.ui.common.AppCard

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.careear.analyzer.ui.common.Label
import com.careear.analyzer.work.JobAlerts
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.ui.common.CompanyLogo
import com.careear.analyzer.ui.common.EmptyState
import com.careear.analyzer.ui.common.InfoBanner
import com.careear.analyzer.ui.common.VerificationOverlay
import com.careear.analyzer.ui.profile.AccountsViewModel
import com.careear.analyzer.ui.profile.ProfileSheet
import com.careear.analyzer.data.watch.WatchStore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onOpenJob: (JobPosting) -> Unit,
    /** Opens the notifications settings (used when the watched-search limit is reached). */
    onOpenAlerts: () -> Unit,
    vm: SearchViewModel = viewModel(factory = AppViewModels.Factory),
    accountsVm: AccountsViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    var showProfile by rememberSaveable { mutableStateOf(false) }
    var jobSort by rememberSaveable { mutableStateOf(JobSort.Newest) }
    val submit = { keyboard?.hide(); vm.search() }
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun watchOn() {
        val ok = vm.setWatching(true)
        scope.launch {
            if (ok) {
                snackbar.showSnackbar(
                    "هر ${vm.intervalMinutes.value} دقیقه آگهی‌های جدید «${state.submittedQuery}» بررسی و اعلان می‌شود.",
                    withDismissAction = true,
                )
            } else {
                val r = snackbar.showSnackbar(
                    "حداکثر ${WatchStore.MAX_WATCHED} جستجو می‌تواند اعلان داشته باشد.",
                    actionLabel = "مدیریت",
                    withDismissAction = true,
                )
                if (r == SnackbarResult.ActionPerformed) onOpenAlerts()
            }
        }
    }

    // Android 13+ asks the user before an app may show notifications.
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) watchOn()
        else scope.launch {
            val r = snackbar.showSnackbar(
                "بدون اجازهٔ اعلان نمی‌توان آگهی‌های جدید را خبر داد.",
                actionLabel = "تنظیمات",
                withDismissAction = true,
            )
            if (r == SnackbarResult.ActionPerformed) {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            }
        }
    }

    val loadingAny = state.tabs.any { it.status == TabStatus.Loading || it.status == TabStatus.NeedsVerification || it.loadingMore }
    var fieldFocused by remember { mutableStateOf(false) }

    // No app bar: the search field is the header, so results start as high as possible.
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (state.tabs.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.AccountCircle,
                    title = "هنوز به هیچ سایتی وصل نشده‌اید",
                    body = "از پروفایل به سایت‌های کاریابی وصل شوید (با حساب یا مهمان) تا برای هر سایت یک تب جستجو ساخته شود.",
                    actionLabel = "اتصال حساب‌ها",
                    onAction = { showProfile = true },
                    modifier = Modifier.weight(1f),
                )
                return@Column
            }

            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.TextField(
                    value = state.query,
                    onValueChange = vm::onQueryChange,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).onFocusChanged { fieldFocused = it.isFocused }
                        .sweepBorder(loadingAny, MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.primary, periodMillis = 1400, busyLabel = "در حال جستجو"),
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    colors = androidx.compose.material3.TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                        disabledIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    ),
                    placeholder = { Text("جستجوی شغل، مثلاً اندروید") },
                    leadingIcon = {
                        IconButton(onClick = submit, enabled = state.query.isNotBlank()) {
                            Icon(Icons.Outlined.Search, contentDescription = "جستجو")
                        }
                    },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) IconButton(onClick = { vm.onQueryChange("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "پاک کردن متن")
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                )
                if (state.submittedQuery != null) {
                    IconToggleButton(
                        checked = state.watching,
                        onCheckedChange = { on ->
                            when {
                                !on -> vm.setWatching(false)
                                JobAlerts.canNotify(context) -> watchOn()
                                Build.VERSION.SDK_INT >= 33 -> notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                else -> watchOn()
                            }
                        },
                    ) {
                        Icon(
                            if (state.watching) Icons.Filled.NotificationsActive else Icons.Outlined.Notifications,
                            contentDescription = if (state.watching) "خاموش کردن اعلان آگهی‌های جدید" else "اعلان آگهی‌های جدید این جستجو",
                            tint = if (state.watching) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Recent searches only while typing or before the first search; afterwards results get the space.
            if (state.recent.isNotEmpty() && (fieldFocused || state.submittedQuery == null)) {
                RecentSearches(
                    recent = state.recent,
                    current = state.submittedQuery,
                    onPick = { keyboard?.hide(); vm.searchFor(it) },
                    onClear = vm::clearRecent,
                )
            }

            val selected = state.selectedTab!!
            Row(verticalAlignment = Alignment.CenterVertically) {
            PillTabs(
                tabs = state.tabs.map { tab ->
                    PillTab(
                        label = tab.site.name,
                        count = tab.jobs.size.takeIf { it > 0 && state.submittedQuery != null },
                        loading = tab.status == TabStatus.Loading || tab.status == TabStatus.NeedsVerification,
                        error = tab.status == TabStatus.Error,
                    )
                },
                selected = state.tabs.indexOf(selected),
                onSelect = { vm.selectTab(state.tabs[it].site.id) },
                modifier = Modifier.weight(1f).padding(vertical = 4.dp),
            )
            SortButton(JobSort.entries.map { it to it.label }, jobSort, { jobSort = it })
            }
            SiteTabContent(
                sort = jobSort,
                tab = selected,
                hasQuery = state.submittedQuery != null,
                onLoadMore = { vm.loadMore(selected.site.id) },
                onRetry = { vm.retry(selected.site.id) },
                onRefresh = { vm.refresh(selected.site.id) },
                unopened = state.unopened,
                onOpenJob = { vm.onJobOpened(it); onOpenJob(it) },
            )
        }
    }

    state.verifyingTab?.let { VerificationOverlay(it.site, onCancel = { vm.cancel(it.site.id) }) }
    if (showProfile) ProfileSheet(accountsVm, onDismiss = { showProfile = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SiteTabContent(
    tab: SiteTab,
    sort: JobSort,
    hasQuery: Boolean,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    unopened: Set<String>,
    onOpenJob: (JobPosting) -> Unit,
) {
    val loading = tab.status == TabStatus.Loading || tab.status == TabStatus.NeedsVerification
    // The pull indicator only answers the user's own pull; automatic refreshes show in the header
    // line and the tab's spinner instead of covering the first card.
    var pulled by remember(tab.site.id) { mutableStateOf(false) }
    LaunchedEffect(loading) { if (!loading) pulled = false }
    // Ads with no readable date keep their place after the dated ones; equal ages keep the site's order.
    val jobs = remember(tab.jobs, sort) {
        if (sort == JobSort.Newest) tab.jobs.sortedBy { PersianText.postedAgeDays(it.postedAgo) ?: Int.MAX_VALUE } else tab.jobs
    }
    // First load: placeholder cards where results will appear.
    PullToRefreshBox(
        isRefreshing = pulled && loading,
        onRefresh = { pulled = true; onRefresh() },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                tab.status == TabStatus.Unsupported -> item(key = "state") {
                    EmptyState(Icons.Outlined.Info, "به‌زودی", "جستجوی ${tab.site.name} هنوز اضافه نشده است.")
                }
                !hasQuery -> item(key = "state") {
                    EmptyState(Icons.Outlined.Search, "دنبال چه شغلی هستید؟", "عنوان شغل را بنویسید و جستجو کنید.")
                }
                tab.status == TabStatus.Error && tab.jobs.isEmpty() -> item(key = "state") {
                    EmptyState(Icons.Outlined.Warning, "نتایج دریافت نشد", tab.error, actionLabel = "تلاش مجدد", onAction = onRetry)
                }
                tab.status == TabStatus.Error -> item(key = "state") {
                    InfoBanner(Icons.Outlined.Warning, "به‌روزرسانی نشد؛ نتایج ذخیره‌شدهٔ قبلی را می‌بینید.", "تلاش مجدد", onRetry)
                }
                tab.status == TabStatus.Done && tab.jobs.isEmpty() -> item(key = "state") {
                    EmptyState(Icons.Outlined.Search, "آگهی‌ای پیدا نشد", "عبارت دیگری را امتحان کنید.")
                }
                loading && tab.jobs.isEmpty() -> items(6, key = { "skeleton$it" }) { JobCardPlaceholder() }
            }
            items(jobs, key = { it.id }) { job -> JobCard(job, isNew = "${job.siteId}:${job.id}" in unopened) { onOpenJob(job) } }
            when {
                tab.loadingMore -> items(2, key = { "more$it" }) { JobCardPlaceholder() }
                tab.hasMore && tab.status == TabStatus.Done -> item(key = "more") {
                    OutlinedButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("آگهی‌های بیشتر")
                    }
                }
            }
        }
    }
}

/** Previous searches as one compact row; tapping one runs it again (its saved results show first). */
@Composable
private fun RecentSearches(recent: List<String>, current: String?, onPick: (String) -> Unit, onClear: () -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(recent, key = { it }) { q ->
            FilterChip(selected = q == current, onClick = { onPick(q) }, label = { Text(q) })
        }
        item(key = "clear") {
            TextButton(onClick = onClear) { Text("پاک کردن", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/**
 * One ad, compact: logo, title, then company and date on one line, then the ad's facts.
 * New ads found in the background get a primary ring and a «جدید» tag.
 */
@Composable
private fun JobCard(job: JobPosting, isNew: Boolean, onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth(), onClick = onClick, highlight = isNew) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CompanyLogo(job.logoUrl, job.company, size = 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        job.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isNew) Label("جدید", color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        job.company.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    job.postedAgo?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                val facts = job.details.map { it.replace(LOGIN_NOTE, "").trim() }.filter { it.isNotEmpty() }
                if (facts.isNotEmpty()) {
                    Text(
                        facts.joinToString("، "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Sites' «sign in to see the salary» note, which says nothing about the ad itself. */
private val LOGIN_NOTE = Regex("""\(?\s*برای مشاهده[^)]*وارد شوید\s*\)?""")

/** A card-shaped placeholder of the same size as [JobCard], while a site's first page loads. */
@Composable
private fun JobCardPlaceholder() {
    val shade = MaterialTheme.colorScheme.surfaceContainerHigh
    AppCard(Modifier.fillMaxWidth().semantics { contentDescription = "در حال بارگذاری آگهی" }) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(shade))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth(0.7f).height(14.dp).clip(MaterialTheme.shapes.extraSmall).background(shade))
                Box(Modifier.fillMaxWidth(0.45f).height(10.dp).clip(MaterialTheme.shapes.extraSmall).background(shade))
                Box(Modifier.fillMaxWidth(0.9f).height(10.dp).clip(MaterialTheme.shapes.extraSmall).background(shade))
            }
        }
    }
}

/** Order of a site's results: newest ads first by default, or the site's own order. */
enum class JobSort(val label: String) { Newest("جدیدترین"), Site("ترتیب خود سایت") }
