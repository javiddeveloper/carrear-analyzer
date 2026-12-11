package com.careear.analyzer.ui.search

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Notifications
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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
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

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, topBar = {
        TopAppBar(
            title = { Text("کاریابی", fontWeight = FontWeight.Bold) },
            actions = {
                val selected = state.selectedTab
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
                            if (state.watching) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                            contentDescription = if (state.watching) "خاموش کردن اعلان آگهی‌های جدید" else "اعلان آگهی‌های جدید این جستجو",
                            tint = if (state.watching) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                        )
                    }
                }
                if (state.submittedQuery != null && selected != null) {
                    // Same as pull-to-refresh, for people who don't swipe.
                    IconButton(onClick = { vm.refresh(selected.site.id) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "به‌روزرسانی نتایج")
                    }
                }
            },
        )
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (state.tabs.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.AccountCircle,
                    title = "هنوز به هیچ سایتی وصل نشده‌اید",
                    body = "از پروفایل به سایت‌های کاریابی وصل شوید (با حساب یا مهمان) تا برای هر سایت یک تب جستجو ساخته شود.",
                    actionLabel = "اتصال حساب‌ها",
                    onAction = { showProfile = true },
                    modifier = Modifier.weight(1f),
                )
                return@Column
            }

            OutlinedTextField(
                value = state.query,
                onValueChange = vm::onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                label = { Text("جستجوی شغل") },
                placeholder = { Text("مثلاً اندروید، حسابدار، طراح") },
                leadingIcon = {
                    IconButton(onClick = submit, enabled = state.query.isNotBlank()) {
                        Icon(Icons.Filled.Search, contentDescription = "جستجو")
                    }
                },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { vm.onQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "پاک کردن متن")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
            )

            if (state.recent.isNotEmpty()) {
                RecentSearches(
                    recent = state.recent,
                    current = state.submittedQuery,
                    onPick = { keyboard?.hide(); vm.searchFor(it) },
                    onClear = vm::clearRecent,
                )
            }

            val selected = state.selectedTab!!
            PrimaryScrollableTabRow(
                selectedTabIndex = state.tabs.indexOf(selected),
                edgePadding = 16.dp,
                modifier = Modifier.padding(top = 4.dp),
            ) {
                state.tabs.forEach { tab ->
                    Tab(
                        selected = tab.site.id == selected.site.id,
                        onClick = { vm.selectTab(tab.site.id) },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(tab.site.name)
                                if (tab.jobs.isNotEmpty()) Badge(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) { Text("${tab.jobs.size}") }
                            }
                        },
                    )
                }
            }
            SiteTabContent(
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
    hasQuery: Boolean,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    unopened: Set<String>,
    onOpenJob: (JobPosting) -> Unit,
) {
    val loading = tab.status == TabStatus.Loading || tab.status == TabStatus.NeedsVerification
    Column(Modifier.fillMaxSize()) {
        // First load: a bar. Refreshing shown results: the pull indicator. Next page: a spinner at the end.
        if (loading && tab.jobs.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
        PullToRefreshBox(
            isRefreshing = loading && tab.jobs.isNotEmpty() && !tab.loadingMore,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    tab.status == TabStatus.Unsupported -> item(key = "state") {
                        EmptyState(Icons.Filled.Info, "به‌زودی", "جستجوی ${tab.site.name} هنوز اضافه نشده است.")
                    }
                    !hasQuery -> item(key = "state") {
                        EmptyState(Icons.Filled.Search, "دنبال چه شغلی هستید؟", "عنوان شغل را بنویسید و جستجو کنید.")
                    }
                    tab.status == TabStatus.Error && tab.jobs.isEmpty() -> item(key = "state") {
                        EmptyState(Icons.Filled.Warning, "نتایج دریافت نشد", tab.error, actionLabel = "تلاش مجدد", onAction = onRetry)
                    }
                    tab.status == TabStatus.Error -> item(key = "state") {
                        InfoBanner(Icons.Filled.Warning, "به‌روزرسانی نشد؛ نتایج ذخیره‌شدهٔ قبلی را می‌بینید.", "تلاش مجدد", onRetry)
                    }
                    tab.status == TabStatus.Done && tab.jobs.isEmpty() -> item(key = "state") {
                        EmptyState(Icons.Filled.Search, "آگهی‌ای پیدا نشد", "عبارت دیگری را امتحان کنید.")
                    }
                    loading && tab.jobs.isEmpty() -> item(key = "state") {
                        EmptyState(Icons.Filled.Search, "در حال جستجو در ${tab.site.name}…")
                    }
                }
                items(tab.jobs, key = { it.id }) { job -> JobCard(job, isNew = "${job.siteId}:${job.id}" in unopened) { onOpenJob(job) } }
                when {
                    tab.loadingMore -> item(key = "more") {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                    tab.hasMore && tab.status == TabStatus.Done -> item(key = "more") {
                        OutlinedButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text("آگهی‌های بیشتر")
                        }
                    }
                }
            }
        }
    }
}

/** Previous searches; tapping one runs it again (its saved results show first). */
@Composable
private fun RecentSearches(recent: List<String>, current: String?, onPick: (String) -> Unit, onClear: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "جستجوهای اخیر",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onClear) { Text("پاک کردن") }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(recent, key = { it }) { q ->
                FilterChip(selected = q == current, onClick = { onPick(q) }, label = { Text(q) })
            }
        }
    }
}

@Composable
private fun JobCard(job: JobPosting, isNew: Boolean, onClick: () -> Unit) {
    OutlinedCard(
        onClick = onClick,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        // New ads found in the background get a primary outline as well as the label.
        border = if (isNew) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else CardDefaults.outlinedCardBorder(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CompanyLogo(job.logoUrl, job.company)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isNew) Label("جدید", color = MaterialTheme.colorScheme.primaryContainer)
                Text(
                    job.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                job.company?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (job.details.isNotEmpty()) {
                    Text(
                        job.details.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                job.postedAgo?.let {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
                        Icon(Icons.Filled.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(14.dp))
                        Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }
}
