package com.careear.analyzer.ui.search

import com.careear.analyzer.ui.theme.Space
import androidx.compose.foundation.verticalScroll
import com.careear.analyzer.data.shelf.JobShelf
import androidx.compose.material.icons.outlined.History
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.careear.analyzer.ui.common.collapsingHeader
import com.careear.analyzer.ui.common.rememberCollapsingHeader
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import com.careear.analyzer.ui.common.AppIcons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.Switch
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SnackbarDuration
import com.careear.analyzer.data.shelf.key
import com.careear.analyzer.data.shelf.JobFacts
import com.careear.analyzer.data.shelf.JobFilter
import com.careear.analyzer.ui.common.rememberShelf
import com.careear.analyzer.ui.common.rememberChoice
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
    onOpenCompany: (com.careear.analyzer.data.company.CompanyHit) -> Unit,
    onOpenResume: () -> Unit = {},
    onOpenAi: () -> Unit = {},
    vm: SearchViewModel = viewModel(factory = AppViewModels.Factory),
    accountsVm: AccountsViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    var showProfile by rememberSaveable { mutableStateOf(false) }
    var jobSort by rememberChoice("search.sort", JobSort.Newest)
    val shelf = rememberShelf()
    val saved by shelf.saved.collectAsStateWithLifecycle()
    val hidden by shelf.hidden.collectAsStateWithLifecycle()
    val filter by shelf.filter.collectAsStateWithLifecycle()
    var showFilter by remember { mutableStateOf(false) }
    val siteFilters = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.careear.analyzer.CareearApp).container.siteFilters
    val filterVersion by siteFilters.version.collectAsStateWithLifecycle()
    // The tab open when the app was last closed comes back, saved ads included.
    LaunchedEffect(Unit) {
        when (val last = shelf.choice("search.tab")) {
            null, "saved" -> {}
            else -> if (state.tabs.any { it.site.id == last }) vm.selectTab(last)
        }
    }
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

    fun hideJob(job: JobPosting) {
        shelf.hide(job)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar("آگهی پنهان شد؛ فهرست پنهان‌ها در تب «آگهی‌ها» است", actionLabel = "برگردان", withDismissAction = true, duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) shelf.unhide(job)
        }
    }
    val visible = { jobs: List<JobPosting> -> jobs.filter { it.key !in hidden && filter.matches(it) } }
    // Choosing several ads to analyse together: a long press starts it, the bar at the bottom sends them.
    val runner = remember { (context.applicationContext as com.careear.analyzer.CareearApp).container.analysisRunner }
    val selection = remember { Selection() }
    androidx.activity.compose.BackHandler(enabled = selection.active) { selection.clear() }

    val loadingAny = state.tabs.any { it.status == TabStatus.Loading || it.status == TabStatus.NeedsVerification || it.loadingMore }
    var fieldFocused by remember { mutableStateOf(false) }

    // No app bar: the search field is the header, so results start as high as possible.
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (selection.active) SelectionBar(
                count = selection.jobs.size,
                onCancel = selection::clear,
                onAnalyze = {
                    if (!runner.ready) scope.launch {
                        snackbar.showSnackbar("برای تحلیل، رزومه و کلید هوش مصنوعی لازم است؛ یک بار یک آگهی را تنها تحلیل کنید تا همه آماده شود.", withDismissAction = true)
                    } else {
                        val n = selection.jobs.size
                        runner.enqueue(selection.jobs.toList())
                        selection.clear()
                        scope.launch {
                            snackbar.showSnackbar("${PersianText.toPersianDigits(n.toString())} آگهی در صف تحلیل است؛ نتیجه‌ها در تب «تحلیل‌ها» می‌آیند.", withDismissAction = true)
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (state.tabs.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.AccountCircle,
                    title = "هنوز به هیچ سایتی وصل نشده‌اید",
                    body = "از «حساب کاربری» به سایت‌های کاریابی وصل شوید (با حساب یا مهمان) تا برای هر سایت یک تب جستجو ساخته شود.",
                    actionLabel = "اتصال حساب‌ها",
                    onAction = { showProfile = true },
                    modifier = Modifier.weight(1f),
                )
                return@Column
            }

            Row(
                Modifier.fillMaxWidth().padding(start = Space.md, end = Space.xs, top = Space.sm),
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
                com.careear.analyzer.ui.common.HelpButton(com.careear.analyzer.ui.common.HelpTopics.search(state.submittedQuery != null))
            }

            Spacer(Modifier.height(6.dp))

            // Recent searches only while typing or before the first search; afterwards results get the space.
            if (state.recent.isNotEmpty() && (fieldFocused || state.submittedQuery == null)) {
                RecentSearches(
                    recent = state.recent,
                    current = state.submittedQuery,
                    onPick = { keyboard?.hide(); vm.searchFor(it) },
                    onRemove = { q ->
                        val before = state.recent
                        vm.removeRecent(q)
                        scope.launch {
                            val r = snackbar.showSnackbar("«$q» از جستجوهای اخیر پاک شد", actionLabel = "برگردان", withDismissAction = true, duration = androidx.compose.material3.SnackbarDuration.Short)
                            if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) vm.restoreRecent(before)
                        }
                    },
                    onClear = {
                        val before = vm.clearRecent()
                        scope.launch {
                            val r = snackbar.showSnackbar("جستجوهای اخیر پاک شد", actionLabel = "برگردان", withDismissAction = true, duration = androidx.compose.material3.SnackbarDuration.Short)
                            if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) vm.restoreRecent(before)
                        }
                    },
                )
            }

            val selected = state.selectedTab!!
            // Tabs and chips slide away while scrolling the results down, back on the first move up.
            val header = rememberCollapsingHeader(resetKey = selected.site.id to state.submittedQuery)
            Column(Modifier.fillMaxSize().nestedScroll(header.connection)) {
            Column(Modifier.collapsingHeader(header)) {
            // Until the résumé, the AI service and a site account are set up, the way to each is right here;
            // it slides away with the tabs while reading results.
            if (!fieldFocused) StartChecklist(
                onOpenResume = onOpenResume,
                onOpenAi = onOpenAi,
                onOpenAccounts = { showProfile = true },
                modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.xs),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
            // One tab per site; counts are what the filter leaves.
            PillTabs(
                tabs = state.tabs.map { tab ->
                    PillTab(
                        label = tab.site.name,
                        count = visible(tab.jobs).size.takeIf { it > 0 && state.submittedQuery != null },
                        loading = tab.status == TabStatus.Loading || tab.status == TabStatus.NeedsVerification,
                        error = tab.status == TabStatus.Error,
                    )
                },
                selected = state.tabs.indexOf(selected),
                onSelect = { i ->
                    vm.selectTab(state.tabs[i].site.id)
                    shelf.setChoice("search.tab", state.tabs[i].site.id)
                },
                modifier = Modifier.weight(1f).padding(vertical = Space.xs),
            )
            }
            // Filter and sort as labelled chips, with each active filter removable in one tap.
            if (state.submittedQuery != null) ListControls(
                filter = filter,
                siteCount = remember(filterVersion, selected.site.id) { siteFilters.of(selected.site.id).size },
                sort = jobSort,
                onOpenFilter = { showFilter = true },
                onSort = { jobSort = it },
                onFilter = shelf::setFilter,
                watching = state.watching,
                onWatch = { on ->
                    when {
                        !on -> vm.setWatching(false)
                        JobAlerts.canNotify(context) -> watchOn()
                        Build.VERSION.SDK_INT >= 33 -> notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else -> watchOn()
                    }
                },
            )
            state.submittedQuery?.let { CompaniesRow(it, onOpenCompany) }
            }
            SiteTabContent(
                filter = filter,
                hidden = hidden,
                saved = saved.map { it.key }.toSet(),
                onToggleSave = shelf::toggleSaved,
                onHide = ::hideJob,
                onClearFilter = { shelf.setFilter(JobFilter()) },
                selection = selection,
                sort = jobSort,
                tab = selected,
                hasQuery = state.submittedQuery != null,
                onLoadMore = { vm.loadMore(selected.site.id) },
                onRetry = { vm.retry(selected.site.id) },
                onRefresh = { vm.refresh(selected.site.id) },
                unopened = state.unopened,
                onOpenJob = { vm.onJobOpened(it); onOpenJob(it) },
                verifying = if (selected.site.id == ALL_SITES.id) state.tabs.filter { it.site.id != ALL_SITES.id && it.status == TabStatus.NeedsVerification }.map { it.site } else emptyList(),
                onVerify = { site -> vm.selectTab(site.id) },
            )
            }
        }
    }

    // A site's security check covers the screen only on that site's own tab; «همه» names it in a banner instead,
    // so one site's check doesn't stop the user from reading the others' ads.
    state.verifyingTab?.takeIf { it.site.id == state.selectedTab?.site?.id }?.let { VerificationOverlay(it.site, onCancel = { vm.cancel(it.site.id) }) }
    if (showProfile) ProfileSheet(accountsVm, onDismiss = { showProfile = false })
    val filterSite = state.selectedTab?.site
    if (showFilter && filterSite != null) FilterSheet(
        site = filterSite,
        siteValues = remember(filterSite.id) { siteFilters.of(filterSite.id) },
        onSiteOption = { key, value -> siteFilters.set(filterSite.id, key, value); vm.refresh(filterSite.id) },
        filter = filter,
        cities = state.tabs.flatMap { it.jobs }.mapNotNull { JobFacts.city(JobFacts.text(it)) }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key },
        onChange = shelf::setFilter,
        onDismiss = { showFilter = false },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SiteTabContent(
    tab: SiteTab,
    sort: JobSort,
    filter: JobFilter,
    hidden: Set<String>,
    saved: Set<String>,
    onToggleSave: (JobPosting) -> Unit,
    onHide: (JobPosting) -> Unit,
    onClearFilter: () -> Unit,
    selection: Selection,
    hasQuery: Boolean,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    unopened: Set<String>,
    onOpenJob: (JobPosting) -> Unit,
    /** Sites waiting on a security check, named at the top of the «همه» tab. */
    verifying: List<com.careear.analyzer.data.JobSite> = emptyList(),
    onVerify: (com.careear.analyzer.data.JobSite) -> Unit = {},
) {
    val loading = tab.status == TabStatus.Loading || tab.status == TabStatus.NeedsVerification
    // The pull indicator only answers the user's own pull; automatic refreshes show in the header
    // line and the tab's spinner instead of covering the first card.
    var pulled by remember(tab.site.id) { mutableStateOf(false) }
    LaunchedEffect(loading) { if (!loading) pulled = false }
    // Ads with no readable date keep their place after the dated ones; equal ages keep the site's order.
    val sorted = remember(tab.jobs, sort) {
        if (sort == JobSort.Newest) tab.jobs.sortedBy { PersianText.postedAgeDays(it.postedAgo) ?: Int.MAX_VALUE } else tab.jobs
    }
    val jobs = remember(sorted, filter, hidden) { sorted.filter { it.key !in hidden && filter.matches(it) } }
    val filteredOut = sorted.count { it.key !in hidden } - jobs.size
    // First load: placeholder cards where results will appear.
    PullToRefreshBox(
        isRefreshing = pulled && loading,
        onRefresh = { pulled = true; onRefresh() },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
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
            verifying.forEach { site ->
                item(key = "verify:${site.id}") {
                    InfoBanner(Icons.Outlined.Info, "${site.name} برای نمایش آگهی‌ها بررسی امنیتی می‌خواهد.", "انجام بررسی", onAction = { onVerify(site) })
                }
            }
            if (filteredOut > 0) item(key = "filtered") {
                InfoBanner(Icons.Outlined.FilterList, "${PersianText.toPersianDigits(filteredOut.toString())} آگهی با فیلتر کنار رفت", "پاک کردن فیلتر", onClearFilter)
            }
            items(jobs, key = { it.key }) { job ->
                // Swiping a card away hides that ad from now on (with an undo in the snackbar).
                // Plain remember, not the saveable default: the list keeps saveable state by key, and a
                // card brought back with «برگردان» would come back already dismissed and vanish again.
                val dismiss = remember { androidx.compose.material3.SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.35f }) }
                // settledValue, not currentValue: the latter flips mid-drag, which snapped the card back half-swiped.
                LaunchedEffect(dismiss.settledValue) { if (dismiss.settledValue != SwipeToDismissBoxValue.Settled) onHide(job) }
                SwipeToDismissBox(
                    state = dismiss,
                    // Hidden cards fade away and the rest slide up; brought back, they fade in and make room.
                    modifier = Modifier.animateItem(fadeInSpec = ListMotion.fadeIn, placementSpec = ListMotion.place, fadeOutSpec = ListMotion.fadeOut),
                    backgroundContent = {
                        Box(
                            Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 20.dp),
                            contentAlignment = if (dismiss.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                Icon(Icons.Outlined.VisibilityOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("پنهان کردن", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    },
                ) {
                    JobCard(job, isNew = job.key in unopened, saved = job.key in saved, onToggleSave = { onToggleSave(job) }, selection = selection, showSource = tab.site.id == ALL_SITES.id) { onOpenJob(job) }
                }
            }
            when {
                tab.loadingMore -> items(2, key = { "more$it" }) { JobCardPlaceholder() }
                tab.hasMore && tab.status == TabStatus.Done -> item(key = "more") {
                    OutlinedButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("آگهی‌های بیشتر", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** Previous searches as one compact row; tapping one runs it again (its saved results show first). */
@Composable
private fun RecentSearches(recent: List<String>, current: String?, onPick: (String) -> Unit, onRemove: (String) -> Unit, onClear: () -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = Space.md),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Clearing all comes first, where it's seen without scrolling; each chip has its own ×.
        item(key = "clear") {
            TextButton(onClick = onClear, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("پاک کردن همه", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
        }
        items(recent, key = { it }) { q ->
            androidx.compose.material3.InputChip(
                selected = q == current,
                onClick = { onPick(q) },
                label = { Text(q, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp)) },
                trailingIcon = {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).clickable(onClickLabel = "پاک کردن $q") { onRemove(q) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Outlined.Clear, "پاک کردن «$q» از جستجوهای اخیر", Modifier.size(18.dp)) }
                },
            )
        }
    }
}

/**
 * One ad, compact: logo, title, then company and date on one line, then the ad's facts.
 * New ads found in the background get a primary ring and a «جدید» tag.
 */
@Composable
internal fun JobCard(
    job: JobPosting,
    isNew: Boolean,
    saved: Boolean,
    onToggleSave: () -> Unit,
    selection: Selection? = null,
    /** Names the ad's site, for lists that mix sites (the «همه» tab). */
    showSource: Boolean = false,
    onClick: () -> Unit,
) {
    val chosen = selection?.let { job.key in it.keys } == true
    AppCard(
        Modifier.fillMaxWidth(),
        onClick = { if (selection != null && selection.active) selection.toggle(job) else onClick() },
        highlight = isNew || chosen,
        containerColor = if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        onLongClick = selection?.let { s -> { s.toggle(job) } },
    ) {
        Row(Modifier.padding(start = Space.md, end = Space.md, top = Space.md, bottom = if (selection?.active == true) 12.dp else 2.dp), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            CompanyLogo(job.logoUrl, job.company, size = 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text(
                        job.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isNew) Label("جدید", color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                    if (selection?.active == true) Icon(
                        if (chosen) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (chosen) "انتخاب‌شده" else "انتخاب‌نشده",
                        tint = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    ) else SaveToggle(saved, onToggleSave)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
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
                    if (showSource) com.careear.analyzer.data.JobSites.all.firstOrNull { it.id == job.siteId }?.let { site ->
                        Text(site.name, style = MaterialTheme.typography.labelSmall, color = com.careear.analyzer.ui.common.siteColor(site.id), maxLines = 1)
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
        // Tapping the card opens the ad; this line alone opens what's known around it.
        if (selection?.active != true) {
            var expanded by androidx.compose.runtime.saveable.rememberSaveable(job.key) { mutableStateOf(false) }
            JobInsightStrip(job, expanded) { expanded = !expanded }
            JobInsightPanel(job, expanded)
        }
    }
}

/** Sites' «sign in to see the salary» note, which says nothing about the ad itself. */
private val LOGIN_NOTE = Regex("""\(?\s*برای مشاهده[^)]*وارد شوید\s*\)?""")

/** A card-shaped placeholder of the same size as [JobCard], while a site's first page loads. */
@Composable
internal fun JobCardPlaceholder() {
    val shade = MaterialTheme.colorScheme.surfaceContainerHigh
    AppCard(Modifier.fillMaxWidth().semantics { contentDescription = "در حال بارگذاری آگهی" }) {
        Row(Modifier.padding(Space.md), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            Box(Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(shade))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Box(Modifier.fillMaxWidth(0.7f).height(14.dp).clip(MaterialTheme.shapes.extraSmall).background(shade))
                Box(Modifier.fillMaxWidth(0.45f).height(10.dp).clip(MaterialTheme.shapes.extraSmall).background(shade))
                Box(Modifier.fillMaxWidth(0.9f).height(10.dp).clip(MaterialTheme.shapes.extraSmall).background(shade))
            }
        }
    }
}

/** Order of a site's results: newest ads first by default, or the site's own order. */
enum class JobSort(val label: String) { Newest("جدیدترین"), Site("ترتیب خود سایت") }

/** Bookmark on a card: small to look at, a full touch target to tap. */
@Composable
private fun SaveToggle(saved: Boolean, onToggle: () -> Unit) {
    IconToggleButton(checked = saved, onCheckedChange = { onToggle() }, modifier = Modifier.size(32.dp).offset(y = (-4).dp)) {
        Icon(
            if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = if (saved) "برداشتن نشان" else "نشان کردن",
            tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}


/** Saved ads from every site, the latest saved first; they stay until unsaved. Several can be analysed together. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedJobsScreen(onBack: () -> Unit, onOpenJob: (JobPosting) -> Unit, embedded: Boolean = false) {
    val shelf = rememberShelf()
    val jobs by shelf.saved.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val runner = remember { (context.applicationContext as com.careear.analyzer.CareearApp).container.analysisRunner }
    val selection = remember { Selection() }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    androidx.activity.compose.BackHandler(enabled = selection.active) { selection.clear() }
    Scaffold(
        topBar = {
            if (!embedded) TopAppBar(
                title = { Text("آگهی‌های نشان‌شده", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
                actions = { com.careear.analyzer.ui.common.HelpButton(com.careear.analyzer.ui.common.HelpTopics.saved) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (selection.active) SelectionBar(selection.jobs.size, onCancel = selection::clear, onAnalyze = {
                if (!runner.ready) scope.launch { snackbar.showSnackbar("برای تحلیل، رزومه و کلید هوش مصنوعی لازم است.", withDismissAction = true) }
                else {
                    val n = selection.jobs.size
                    runner.enqueue(selection.jobs.toList()); selection.clear()
                    scope.launch { snackbar.showSnackbar("${PersianText.toPersianDigits(n.toString())} آگهی در صف تحلیل است؛ نتیجه‌ها در تب «تحلیل‌ها» می‌آیند.", withDismissAction = true) }
                }
            })
        },
    ) { padding ->
        if (jobs.isEmpty()) EmptyState(
            Icons.Outlined.BookmarkBorder, "هنوز آگهی‌ای نشان نکرده‌اید",
            "روی نشانک هر آگهی بزنید تا این‌جا بماند، حتی بعد از جستجوی دیگر.",
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) else LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
        ) {
            items(jobs, key = { it.key }) { job ->
                Box(Modifier.animateItem(fadeInSpec = ListMotion.fadeIn, placementSpec = ListMotion.place, fadeOutSpec = ListMotion.fadeOut)) {
                JobCard(job, isNew = false, saved = true, onToggleSave = { shelf.toggleSaved(job) }, selection = selection) { onOpenJob(job) }
                }
            }
        }
    }
}

/** Ads opened lately, the latest first, so one seen yesterday is easy to find again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentJobsScreen(onBack: () -> Unit, onOpenJob: (JobPosting) -> Unit, embedded: Boolean = false) {
    val shelf = rememberShelf()
    val jobs by shelf.recent.collectAsStateWithLifecycle()
    val saved by shelf.saved.collectAsStateWithLifecycle()
    var askClear by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            if (embedded) EmbeddedActions { if (jobs.isNotEmpty()) androidx.compose.material3.TextButton(onClick = { askClear = true }) { Text("پاک کردن فهرست", maxLines = 1) } }
            else TopAppBar(
                title = { Text("اخیراً دیده‌شده", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
                actions = { com.careear.analyzer.ui.common.HelpButton(com.careear.analyzer.ui.common.HelpTopics.recent); if (jobs.isNotEmpty()) androidx.compose.material3.TextButton(onClick = { askClear = true }) { Text("پاک کردن", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
            )
        },
    ) { padding ->
        if (jobs.isEmpty()) EmptyState(
            Icons.Outlined.History, "هنوز آگهی‌ای باز نکرده‌اید",
            "هر آگهی یا پروژه‌ای که باز کنید این‌جا می‌آید؛ ${PersianText.toPersianDigits("60")} تای آخر می‌مانند.",
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) else LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
        ) {
            items(jobs, key = { it.key }) { job ->
                Box(Modifier.animateItem(fadeInSpec = ListMotion.fadeIn, placementSpec = ListMotion.place, fadeOutSpec = ListMotion.fadeOut)) {
                    JobCard(job, isNew = false, saved = saved.any { it.key == job.key }, onToggleSave = { shelf.toggleSaved(job) }) { onOpenJob(job) }
                }
            }
        }
    }
    if (askClear) androidx.compose.material3.AlertDialog(
        onDismissRequest = { askClear = false },
        title = { Text("فهرست پاک شود؟") },
        text = { Text("فقط این فهرست پاک می‌شود؛ نشان‌شده‌ها و تحلیل‌ها می‌مانند.") },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { askClear = false; shelf.clearRecent() }) { Text("پاک شود", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { askClear = false }) { Text("انصراف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
    )
}

/** Ads hidden with a swipe, the latest first: each can be brought back, or all at once. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiddenJobsScreen(onBack: () -> Unit, onOpenJob: (JobPosting) -> Unit, embedded: Boolean = false) {
    val shelf = rememberShelf()
    val jobs by shelf.hiddenJobs.collectAsStateWithLifecycle()
    val keys by shelf.hidden.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var askAll by remember { mutableStateOf(false) }
    // Hidden before this list existed: only their ids were kept, so they can be counted but not shown.
    val unlisted = (keys - jobs.map { it.key }.toSet()).size
    Scaffold(
        topBar = {
            if (embedded) EmbeddedActions { if (keys.isNotEmpty()) androidx.compose.material3.TextButton(onClick = { askAll = true }) { Text("برگرداندن همه", maxLines = 1) } }
            else TopAppBar(
                title = { Text("آگهی‌های پنهان", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
                actions = { com.careear.analyzer.ui.common.HelpButton(com.careear.analyzer.ui.common.HelpTopics.hidden); if (keys.isNotEmpty()) androidx.compose.material3.TextButton(onClick = { askAll = true }) { Text("برگرداندن همه", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (keys.isEmpty()) EmptyState(
            Icons.Outlined.VisibilityOff, "آگهی پنهانی ندارید",
            "در نتایج جستجو، کارت آگهی را به کنار بکشید تا دیگر نیاید؛ از این‌جا برمی‌گردد.",
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) else LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
        ) {
            if (unlisted > 0) item(key = "unlisted") {
                InfoBanner(Icons.Outlined.VisibilityOff, "${PersianText.toPersianDigits(unlisted.toString())} آگهی قدیمی‌تر هم پنهان است که جزئیاتش نگه داشته نشده", "برگرداندن همه", onAction = { askAll = true })
            }
            items(jobs, key = { it.key }) { job ->
                Column(Modifier.animateItem(fadeInSpec = ListMotion.fadeIn, placementSpec = ListMotion.place, fadeOutSpec = ListMotion.fadeOut)) {
                    JobCard(job, isNew = false, saved = shelf.isSaved(job), onToggleSave = { shelf.toggleSaved(job) }) { onOpenJob(job) }
                    androidx.compose.material3.FilledTonalButton(
                        onClick = {
                            shelf.unhide(job)
                            scope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                val r = snackbar.showSnackbar("آگهی به نتایج برگشت", actionLabel = "دوباره پنهان", withDismissAction = true)
                                if (r == SnackbarResult.ActionPerformed) shelf.hide(job)
                            }
                        },
                        modifier = Modifier.align(Alignment.End).padding(top = Space.xs),
                    ) {
                        Icon(Icons.Outlined.Visibility, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("برگرداندن به نتایج", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    if (askAll) androidx.compose.material3.AlertDialog(
        onDismissRequest = { askAll = false },
        title = { Text("همهٔ آگهی‌های پنهان برگردند؟") },
        text = { Text("${PersianText.toPersianDigits(keys.size.toString())} آگهی دوباره در نتایج جستجو دیده می‌شوند.") },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { askAll = false; shelf.unhideAll() }) { Text("برگرداندن همه", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { askAll = false }) { Text("انصراف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
    )
}

/**
 * The row under the site tabs: «فیلتر» (with how many are on) and the sort order as labelled chips
 * anyone can find, then each active filter as its own chip that removes it.
 */
@Composable
private fun ListControls(
    filter: JobFilter, siteCount: Int, sort: JobSort, onOpenFilter: () -> Unit, onSort: (JobSort) -> Unit, onFilter: (JobFilter) -> Unit,
    watching: Boolean = false,
    onWatch: ((Boolean) -> Unit)? = null,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = Space.md),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(bottom = Space.xs),
    ) {
        item(key = "filter") {
            val n = filter.count + siteCount
            FilterChip(
                selected = n > 0,
                onClick = onOpenFilter,
                label = { Text(if (n == 0) "فیلتر" else "فیلتر ${PersianText.toPersianDigits(n.toString())}", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Outlined.FilterList, null, Modifier.size(18.dp)) },
            )
        }
        item(key = "sort") {
            var open by remember { mutableStateOf(false) }
            Box {
                FilterChip(
                    selected = sort != JobSort.Newest,
                    onClick = { open = true },
                    label = { Text(sort.label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Sort, null, Modifier.size(18.dp)) },
                    trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, "تغییر ترتیب", Modifier.size(18.dp)) },
                )
                androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    JobSort.entries.forEach { s ->
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(s.label, fontWeight = if (s == sort) FontWeight.Bold else null) },
                            onClick = { open = false; onSort(s) },
                            leadingIcon = { if (s == sort) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary) else Spacer(Modifier.size(24.dp)) },
                        )
                    }
                }
            }
        }
        // New-ad alerts for this search, named in words rather than a bare bell.
        if (onWatch != null) item(key = "watch") {
            FilterChip(
                selected = watching,
                onClick = { onWatch(!watching) },
                label = { Text(if (watching) "اطلاع‌رسانی روشن است" else "اطلاع‌رسانی آگهی جدید", maxLines = 1) },
                leadingIcon = {
                    Icon(if (watching) Icons.Filled.NotificationsActive else Icons.Outlined.Notifications, null, Modifier.size(18.dp))
                },
            )
        }
        filter.cities.forEach { c -> item(key = "city:$c") { RemovableChip(c) { onFilter(filter.copy(cities = filter.cities - c)) } } }
        filter.kinds.forEach { k -> item(key = "kind:$k") { RemovableChip(k) { onFilter(filter.copy(kinds = filter.kinds - k)) } } }
        if (filter.salaryOnly) item(key = "salary") { RemovableChip("حقوق مشخص") { onFilter(filter.copy(salaryOnly = false)) } }
    }
}

@Composable
private fun RemovableChip(label: String, onRemove: () -> Unit) {
    androidx.compose.material3.InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
        trailingIcon = { Icon(Icons.Outlined.Close, "حذف فیلتر $label", Modifier.size(16.dp)) },
    )
}

/**
 * The open tab's filters: first the site's own (sent with its search, so changing one searches
 * again), then city, contract kind and "salary given", read off the result cards of every tab.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(
    site: com.careear.analyzer.data.JobSite,
    siteValues: Map<String, String>,
    onSiteOption: (String, String) -> Unit,
    filter: JobFilter, cities: List<String>, onChange: (JobFilter) -> Unit, onDismiss: () -> Unit,
) {
    val groups = com.careear.analyzer.data.filters.SiteFilterSpecs.of(site.id)
    var values by remember(siteValues) { mutableStateOf(siteValues) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = Space.lg).padding(bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (site.id == ALL_SITES.id) "فیلتر آگهی‌ها" else "فیلتر ${site.name}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (!filter.isEmpty || values.isNotEmpty()) TextButton(onClick = {
                    onChange(JobFilter())
                    groups.filter { values[it.key] != null }.forEach { onSiteOption(it.key, "") }
                    values = emptyMap()
                }) { Text("پاک کردن همه", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
            }
            groups.forEach { g ->
                Text(g.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    g.options.forEach { o ->
                        val on = (values[g.key] ?: "").equals(o.value, ignoreCase = true)
                        FilterChip(selected = on, onClick = {
                            if (!on) { values = if (o.value.isEmpty()) values - g.key else values + (g.key to o.value); onSiteOption(g.key, o.value) }
                        }, label = { Text(o.label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) })
                    }
                }
                g.note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (groups.isNotEmpty()) {
                androidx.compose.material3.HorizontalDivider()
                Text("فیلترهای مشترک همهٔ تب‌ها", style = MaterialTheme.typography.titleSmall)
            }
            val shownCities = (filter.cities + cities).distinct().ifEmpty { JobFacts.CITIES.take(8) }
            Text("شهر", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                shownCities.forEach { c ->
                    FilterChip(selected = c in filter.cities, onClick = { onChange(filter.copy(cities = filter.cities.toggle(c))) }, label = { Text(c, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) })
                }
            }
            Text("نوع همکاری", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                JobFacts.KINDS.keys.forEach { k ->
                    FilterChip(selected = k in filter.kinds, onClick = { onChange(filter.copy(kinds = filter.kinds.toggle(k))) }, label = { Text(k, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) })
                }
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("فقط با حقوق مشخص", style = MaterialTheme.typography.bodyLarge)
                    Text("آگهی‌های «توافقی» کنار می‌روند", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = filter.salaryOnly, onCheckedChange = { onChange(filter.copy(salaryOnly = it)) })
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("دیدن نتایج", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        }
    }
}

private fun <T> Set<T>.toggle(item: T) = if (item in this) this - item else this + item

/** Ads chosen for a batch analysis; empty means not choosing. */
@androidx.compose.runtime.Stable
class Selection {
    private val chosen = androidx.compose.runtime.mutableStateListOf<JobPosting>()
    val jobs: List<JobPosting> get() = chosen
    val keys: Set<String> get() = chosen.map { it.key }.toSet()
    val active get() = chosen.isNotEmpty()
    fun toggle(job: JobPosting) { if (chosen.any { it.key == job.key }) chosen.removeAll { it.key == job.key } else chosen += job }
    fun clear() = chosen.clear()
}

/** Shown while choosing ads: how many, and the one action that sends them to be analysed. */
@Composable
internal fun SelectionBar(count: Int, onAnalyze: () -> Unit, onCancel: () -> Unit) {
    androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, tonalElevation = 3.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.md, vertical = Space.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            IconButton(onClick = onCancel) { Icon(Icons.Outlined.Close, contentDescription = "لغو انتخاب") }
            Text("${PersianText.toPersianDigits(count.toString())} آگهی انتخاب شد", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Button(onClick = onAnalyze, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(AppIcons.Analytics, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("تحلیل همه", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
}

/** One motion for cards leaving and returning to a list, so it's clear what moved where. */
internal object ListMotion {
    val fadeIn = androidx.compose.animation.core.tween<Float>(320, delayMillis = 60)
    val fadeOut = androidx.compose.animation.core.tween<Float>(220)
    val place = androidx.compose.animation.core.spring(
        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
        visibilityThreshold = androidx.compose.ui.unit.IntOffset.VisibilityThreshold,
    )
}

/** A list shown inside another screen's tab keeps only its own actions, in a slim row at the end. */
@Composable
private fun EmbeddedActions(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.sm), horizontalArrangement = Arrangement.End) { content() }
}
