package com.careear.analyzer

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.careear.analyzer.ui.JobDetailRoute
import com.careear.analyzer.ui.SearchRoute
import com.careear.analyzer.ui.detail.JobDetailScreen
import com.careear.analyzer.ui.search.SearchScreen
import com.careear.analyzer.ui.theme.CareearAnalyzerTheme
import com.careear.analyzer.work.JobAlerts

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** A new-ads notification carries the search to show, or a single ad to open. */
    private fun handleIntent(intent: Intent?) {
        intent ?: return
        val container = (application as CareearApp).container
        intent.getStringExtra(JobAlerts.EXTRA_JOB)?.let { json ->
            intent.removeExtra(JobAlerts.EXTRA_JOB)
            runCatching { JobDetailRoute(json).job }.getOrNull()?.let { job ->
                container.watchStore.markOpened("${job.siteId}:${job.id}")
                container.openJob.value = job
            }
        }
        val query = intent.getStringExtra(JobAlerts.EXTRA_QUERY) ?: return
        intent.removeExtra(JobAlerts.EXTRA_QUERY)
        container.openQuery.value = query
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            CareearAnalyzerTheme {
                // The app is Persian-first, so lay out right-to-left regardless of device locale.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val nav = rememberNavController()
                    val openQuery by (application as CareearApp).container.openQuery.collectAsState()
                    LaunchedEffect(openQuery) { if (openQuery != null) nav.popBackStack(SearchRoute, inclusive = false) }
                    val openJob by (application as CareearApp).container.openJob.collectAsState()
                    LaunchedEffect(openJob) {
                        val job = openJob ?: return@LaunchedEffect
                        nav.popBackStack(SearchRoute, inclusive = false)
                        nav.navigate(JobDetailRoute(job))
                        (application as CareearApp).container.openJob.value = null
                    }
                    NavHost(nav, startDestination = SearchRoute) {
                        composable<SearchRoute> {
                            SearchScreen(onOpenJob = { nav.navigate(JobDetailRoute(it)) })
                        }
                        composable<JobDetailRoute> {
                            JobDetailScreen(onBack = { nav.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}
