package com.careear.analyzer.ui.alerts

import com.careear.analyzer.ui.theme.Space
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.data.watch.WatchStore
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.ui.common.EmptyState
import com.careear.analyzer.work.JobAlerts
import kotlinx.coroutines.launch

/**
 * Notifications settings: how often the background check runs and which searches it checks
 * (any from the search history, at most [WatchStore.MAX_WATCHED] at a time).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(onBack: () -> Unit, onOpenCompany: (com.careear.analyzer.data.company.CompanyHit) -> Unit, vm: AlertsViewModel = viewModel(factory = AppViewModels.Factory)) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<String?>(null) }
    val follows = remember { (context.applicationContext as com.careear.analyzer.CareearApp).container.follows }
    val followed by follows.follows.collectAsStateWithLifecycle()

    fun turnOn(q: String) {
        if (!vm.toggle(q, true)) scope.launch {
            snackbar.showSnackbar("حداکثر ${fa(WatchStore.MAX_WATCHED)} جستجو می‌تواند اعلان داشته باشد؛ اول یکی را خاموش کنید.")
        }
    }

    // Android 13+ asks before an app may show notifications.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val q = pending
        pending = null
        if (granted && q != null) turnOn(q)
        else if (!granted) scope.launch { snackbar.showSnackbar("بدون اجازهٔ اعلان نمی‌توان آگهی‌های جدید را خبر داد.") }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("اعلان‌ها", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت") }
                },
                actions = { com.careear.analyzer.ui.common.HelpButton(com.careear.analyzer.ui.common.HelpTopics.alerts) },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = Space.xl)) {
            item {
                Text(
                    "هر چند دقیقه بررسی شود",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = Space.lg, end = Space.lg, top = Space.sm),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Space.lg, vertical = Space.sm),
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    items(WatchStore.INTERVAL_CHOICES) { m ->
                        FilterChip(
                            selected = m == state.intervalMinutes,
                            onClick = { vm.setIntervalMinutes(m) },
                            label = { Text(intervalLabel(m), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                        )
                    }
                }
                Text(
                    "اندروید ممکن است بررسی را چند دقیقه عقب بیندازد، مخصوصاً وقتی گوشی در حالت استراحت است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Space.lg),
                )
                HorizontalDivider(Modifier.padding(top = Space.lg))
                Text(
                    "شرکت‌های دنبال‌شده",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = Space.lg, end = Space.lg, top = Space.lg, bottom = Space.xs),
                )
                if (followed.isEmpty()) Text(
                    "نام شرکتی را جستجو کنید، از ردیف «شرکت‌ها» بازش کنید و «دنبال کردن» را بزنید تا آگهی و تجربهٔ کاری تازه‌اش خبر داده شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.xs),
                )
            }
            items(followed, key = { "company:" + it.hit.siteId + it.hit.id }) { f ->
                FollowedRow(
                    f,
                    onOpen = { onOpenCompany(f.hit) },
                    onJobs = { follows.setNotify(f.hit, jobs = it) },
                    onReviews = { follows.setNotify(f.hit, reviews = it) },
                    onUnfollow = {
                        follows.unfollow(f.hit)
                        scope.launch {
                            val r = snackbar.showSnackbar("دیگر ${f.hit.name} را دنبال نمی‌کنید", actionLabel = "برگردان", withDismissAction = true)
                            if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                follows.follow(f.hit, f.knownJobs, f.knownReviews)
                                follows.setNotify(f.hit, jobs = f.notifyJobs, reviews = f.notifyReviews)
                            }
                        }
                    },
                    modifier = Modifier.animateItem(),
                )
            }
            item {
                HorizontalDivider(Modifier.padding(top = Space.lg))
                Text(
                    "جستجوهای تحت نظر (${fa(state.watched.size)} از ${fa(WatchStore.MAX_WATCHED)})",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = Space.lg, end = Space.lg, top = Space.lg, bottom = Space.xs),
                )
            }
            if (state.searches.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.Search,
                        title = "هنوز جستجویی نکرده‌اید",
                        body = "جستجوهای شما اینجا می‌آیند تا برای حداکثر ${fa(WatchStore.MAX_WATCHED)} تا اعلان آگهی جدید روشن کنید.",
                    )
                }
            }
            items(state.searches, key = { it.lowercase() }) { q ->
                val on = state.isWatched(q)
                ListItem(
                    headlineContent = { Text(q) },
                    supportingContent = if (on) ({ Text("اعلان روشن") }) else null,
                    leadingContent = {
                        IconButton(onClick = {
                            vm.remove(q)
                            scope.launch {
                                val r = snackbar.showSnackbar("«$q» پاک شد", actionLabel = "برگردان", withDismissAction = true, duration = androidx.compose.material3.SnackbarDuration.Short)
                                if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) { vm.restore(q); if (on) vm.toggle(q, true) }
                            }
                        }) { Icon(Icons.Outlined.DeleteOutline, "پاک کردن جستجوی «$q»") }
                    },
                    trailingContent = {
                        Switch(
                            checked = on,
                            // Full: the others can't be turned on until one is turned off.
                            enabled = on || !state.full,
                            onCheckedChange = { checked ->
                                when {
                                    !checked -> vm.toggle(q, false)
                                    JobAlerts.canNotify(context) -> turnOn(q)
                                    Build.VERSION.SDK_INT >= 33 -> { pending = q; permission.launch(Manifest.permission.POST_NOTIFICATIONS) }
                                    else -> turnOn(q)
                                }
                            },
                        )
                    },
                )
            }
        }
    }
}

private fun fa(n: Int) = PersianText.toPersianDigits(n.toString())

private fun intervalLabel(minutes: Long) =
    if (minutes % 60 == 0L) "${PersianText.toPersianDigits((minutes / 60).toString())} ساعت"
    else "${PersianText.toPersianDigits(minutes.toString())} دقیقه"

/** One followed company: what to hear about it (new ads, new reviews), and unfollow. */
@Composable
internal fun FollowedRow(
    f: com.careear.analyzer.data.company.FollowedCompany,
    onOpen: () -> Unit,
    onJobs: (Boolean) -> Unit,
    onReviews: (Boolean) -> Unit,
    onUnfollow: () -> Unit,
    modifier: Modifier = Modifier,
) = com.careear.analyzer.ui.common.AppCard(modifier.fillMaxWidth().padding(horizontal = Space.md, vertical = Space.xs), onClick = onOpen) {
    Column(Modifier.padding(start = Space.md, top = Space.md, bottom = Space.md, end = Space.xs)) {
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            com.careear.analyzer.ui.common.CompanyLogo(f.hit.logoUrl, f.hit.name, size = 36.dp)
            Column(Modifier.weight(1f).padding(horizontal = Space.md)) {
                Text(f.hit.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        f.notifyJobs && f.notifyReviews -> "آگهی و تجربهٔ تازه اعلان می‌شود"
                        f.notifyJobs -> "فقط آگهی تازه اعلان می‌شود"
                        f.notifyReviews -> "فقط تجربهٔ تازه اعلان می‌شود"
                        else -> "اعلان خاموش؛ فقط دنبال می‌کنید"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            androidx.compose.material3.IconButton(onClick = onUnfollow) {
                androidx.compose.material3.Icon(Icons.Outlined.Close, "لغو دنبال کردن ${f.hit.name}")
            }
        }
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.padding(top = Space.sm)) {
            FilterChip(
                selected = f.notifyJobs, onClick = { onJobs(!f.notifyJobs) },
                label = { Text("آگهی تازه", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                leadingIcon = { androidx.compose.material3.Icon(if (f.notifyJobs) Icons.Outlined.Check else Icons.Outlined.WorkOutline, null, Modifier.size(18.dp)) },
            )
            FilterChip(
                selected = f.notifyReviews, onClick = { onReviews(!f.notifyReviews) },
                label = { Text("تجربهٔ تازه", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                leadingIcon = { androidx.compose.material3.Icon(if (f.notifyReviews) Icons.Outlined.Check else Icons.Outlined.RateReview, null, Modifier.size(18.dp)) },
            )
        }
    }
}

/** Followed companies on their own page (from the profile): open one, choose its alerts, or unfollow. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowedCompaniesScreen(onBack: () -> Unit, onOpenCompany: (com.careear.analyzer.data.company.CompanyHit) -> Unit) {
    val context = LocalContext.current
    val follows = remember { (context.applicationContext as com.careear.analyzer.CareearApp).container.follows }
    val followed by follows.follows.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("شرکت‌های دنبال‌شده", fontWeight = FontWeight.Bold) },
                navigationIcon = { androidx.compose.material3.IconButton(onClick = onBack) { androidx.compose.material3.Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
                actions = { com.careear.analyzer.ui.common.HelpButton(com.careear.analyzer.ui.common.HelpTopics.followed) },
            )
        },
    ) { padding ->
        if (followed.isEmpty()) EmptyState(
            icon = Icons.Outlined.Search,
            title = "هنوز شرکتی را دنبال نمی‌کنید",
            body = "نام شرکت را در جستجو بنویسید، از ردیف «شرکت‌ها» بازش کنید و «دنبال کردن» را بزنید تا آگهی و تجربهٔ کاری تازه‌اش خبر داده شود.",
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) else LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(top = Space.xs, bottom = Space.xl)) {
            items(followed, key = { it.hit.siteId + it.hit.id }) { f ->
                FollowedRow(
                    f,
                    onOpen = { onOpenCompany(f.hit) },
                    onJobs = { follows.setNotify(f.hit, jobs = it) },
                    onReviews = { follows.setNotify(f.hit, reviews = it) },
                    onUnfollow = {
                        follows.unfollow(f.hit)
                        scope.launch {
                            val r = snackbar.showSnackbar("دیگر ${f.hit.name} را دنبال نمی‌کنید", actionLabel = "برگردان", withDismissAction = true)
                            if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                follows.follow(f.hit, f.knownJobs, f.knownReviews)
                                follows.setNotify(f.hit, jobs = f.notifyJobs, reviews = f.notifyReviews)
                            }
                        }
                    },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}
