package com.careear.analyzer.ui.alerts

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
fun AlertsScreen(onBack: () -> Unit, vm: AlertsViewModel = viewModel(factory = AppViewModels.Factory)) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<String?>(null) }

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
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Text(
                    "هر چند دقیقه بررسی شود",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(WatchStore.INTERVAL_CHOICES) { m ->
                        FilterChip(
                            selected = m == state.intervalMinutes,
                            onClick = { vm.setIntervalMinutes(m) },
                            label = { Text(intervalLabel(m)) },
                        )
                    }
                }
                Text(
                    "اندروید ممکن است بررسی را چند دقیقه عقب بیندازد، مخصوصاً وقتی گوشی در حالت استراحت است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                HorizontalDivider(Modifier.padding(top = 16.dp))
                Text(
                    "جستجوهای تحت نظر (${fa(state.watched.size)} از ${fa(WatchStore.MAX_WATCHED)})",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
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
