package com.careear.analyzer

import androidx.navigation.toRoute
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.careear.analyzer.ui.AboutRoute
import com.careear.analyzer.ui.AlertsRoute
import com.careear.analyzer.ui.AnalysisRoute
import com.careear.analyzer.ui.ApplicationsRoute
import com.careear.analyzer.ui.JobAnalysisRoute
import com.careear.analyzer.ui.JobDetailRoute
import com.careear.analyzer.ui.ProfileRoute
import com.careear.analyzer.ui.ResumeRoute
import com.careear.analyzer.ui.SearchRoute
import com.careear.analyzer.ui.alerts.AlertsScreen
import com.careear.analyzer.ui.common.AppIcons
import com.careear.analyzer.ui.detail.JobDetailScreen
import com.careear.analyzer.ui.more.AboutScreen
import com.careear.analyzer.ui.AiSettingsRoute
import com.careear.analyzer.ui.ai.AiSettingsScreen
import com.careear.analyzer.ui.analysis.AnalysesScreen
import com.careear.analyzer.ui.analysis.JobAnalysisScreen
import com.careear.analyzer.ui.resume.ResumeScreen
import com.careear.analyzer.ui.profile.ProfileScreen
import com.careear.analyzer.ui.search.SearchScreen
import com.careear.analyzer.ui.theme.CareearAnalyzerTheme
import com.careear.analyzer.work.JobAlerts

/** A bottom-bar tab. */
private data class TopLevel(val route: Any, val label: String, val icon: ImageVector)

private val TABS = listOf(
    TopLevel(SearchRoute, "جستجو", Icons.Outlined.Search),
    TopLevel(ApplicationsRoute, "آگهی‌ها", AppIcons.Resume),
    TopLevel(AnalysisRoute, "تحلیل‌ها", AppIcons.Analytics),
    TopLevel(ProfileRoute, "حساب کاربری", Icons.Outlined.AccountCircle),
)

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** A new-ads notification carries the search to show, or a single ad to open. */
    private fun handleIntent(intent: Intent?) {
        intent ?: return
        val container = (application as CareearApp).container
        if (intent.getBooleanExtra(com.careear.analyzer.work.ApplicationAlerts.EXTRA_OPEN, false)) {
            intent.removeExtra(com.careear.analyzer.work.ApplicationAlerts.EXTRA_OPEN)
            container.openApplications.value = true
        }
        intent.getStringExtra(com.careear.analyzer.work.CompanyAlerts.EXTRA_COMPANY)?.let { json ->
            intent.removeExtra(com.careear.analyzer.work.CompanyAlerts.EXTRA_COMPANY)
            runCatching { com.careear.analyzer.ui.CompanyRoute(json).hit }.getOrNull()?.let { hit ->
                // A review notification opens the company on its reviews.
                container.shelf.setChoice("company.tab", com.careear.analyzer.ui.search.CompanyPage.Reviews.name)
                container.openCompany.value = hit
            }
        }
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
        val container = (application as CareearApp).container
        setContent {
            val themeName by container.shelf.theme.collectAsStateWithLifecycle()
            val mode = com.careear.analyzer.ui.theme.ThemeMode.entries.firstOrNull { it.name == themeName } ?: com.careear.analyzer.ui.theme.ThemeMode.System
            CareearAnalyzerTheme(mode) {
                // Status and navigation bar icons follow the app's theme, not only the phone's.
                val dark = com.careear.analyzer.ui.theme.LocalDarkTheme.current
                androidx.compose.runtime.LaunchedEffect(dark) {
                    val style = if (dark) androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                // The app is Persian-first, so lay out right-to-left regardless of device locale.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val nav = rememberNavController()
                    // Never pops the last screen: an empty back stack is a blank white page.
                    // The intro shows until it is finished once; then the app starts at the search screen.
                    var introDone by remember { mutableStateOf(container.shelf.choice(com.careear.analyzer.ui.intro.INTRO_DONE) == "1") }
                    val entry by nav.currentBackStackEntryAsState()
                    val destination = entry?.destination
                    // The bar shows only on the three top-level screens.
                    val currentTab = TABS.firstOrNull { tab -> destination?.hasRoute(tab.route::class) == true }

                    fun goTo(route: Any) = nav.navigate(route) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }

                    val openQuery by container.openQuery.collectAsState()
                    LaunchedEffect(openQuery) { if (openQuery != null) nav.popBackStack(SearchRoute, inclusive = false) }
                    val openApplications by container.openApplications.collectAsState()
                    LaunchedEffect(openApplications) {
                        if (!openApplications) return@LaunchedEffect
                        goTo(ApplicationsRoute)
                        container.openApplications.value = false
                    }
                    val openCompany by container.openCompany.collectAsState()
                    LaunchedEffect(openCompany) {
                        val hit = openCompany ?: return@LaunchedEffect
                        nav.navigate(com.careear.analyzer.ui.CompanyRoute(hit))
                        container.openCompany.value = null
                    }
                    val openJob by container.openJob.collectAsState()
                    LaunchedEffect(openJob) {
                        val job = openJob ?: return@LaunchedEffect
                        nav.popBackStack(SearchRoute, inclusive = false)
                        nav.navigate(JobDetailRoute(job))
                        container.openJob.value = null
                    }

                    // No insets of its own: the bar pads itself for the gesture area, and each
                    // screen's own Scaffold handles the status bar.
                    Scaffold(contentWindowInsets = WindowInsets(0), bottomBar = {
                        if (currentTab != null) NavigationBar {
                            TABS.forEach { tab ->
                                NavigationBarItem(
                                    selected = tab == currentTab,
                                    onClick = { goTo(tab.route) },
                                    icon = { Icon(tab.icon, contentDescription = null) },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                    }) { padding ->
                        // One help FAB over every screen; it steps aside while a list scrolls down.
                        val showHelp by container.helpSettings.show.collectAsStateWithLifecycle()
                        var helpAway by remember { mutableStateOf(false) }
                        val helpScroll = remember {
                            object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                                override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                                    if (available.y < -4f) helpAway = true else if (available.y > 4f) helpAway = false
                                    return androidx.compose.ui.geometry.Offset.Zero
                                }
                            }
                        }
                        androidx.compose.foundation.layout.Box(Modifier.padding(padding).consumeWindowInsets(padding).nestedScroll(helpScroll)) {
                        androidx.compose.runtime.CompositionLocalProvider(
                            com.careear.analyzer.ui.search.LocalOpenCompany provides { hit -> nav.navigate(com.careear.analyzer.ui.CompanyRoute(hit)) },
                            com.careear.analyzer.ui.search.LocalOpenResume provides { nav.navigate(ResumeRoute) },
                            com.careear.analyzer.ui.search.LocalOpenAi provides { nav.navigate(com.careear.analyzer.ui.AiHubRoute) },
                            com.careear.analyzer.ui.linkedin.LocalOpenLinkedInPerson provides { p, ctx -> nav.navigate(com.careear.analyzer.ui.LinkedInPersonRoute(p.url, p.name, p.photo, p.headline, ctx?.jobTitle, ctx?.company, ctx?.kind)) },
                        ) {
                        NavHost(
                            nav,
                            startDestination = if (introDone) SearchRoute else com.careear.analyzer.ui.IntroRoute,
                            // Inner screens have their own top bars; give them only the bar's space.
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            composable<com.careear.analyzer.ui.IntroRoute> {
                                com.careear.analyzer.ui.intro.IntroScreen(
                                    onOpenResume = { nav.navigate(ResumeRoute) },
                                    onOpenAi = { nav.navigate(AiSettingsRoute) },
                                    onFinish = { container.shelf.setChoice(com.careear.analyzer.ui.intro.INTRO_DONE, "1"); introDone = true },
                                )
                            }
                            composable<SearchRoute> {
                                SearchScreen(
                                    onOpenJob = { nav.navigate(JobDetailRoute(it)) },
                                    onOpenAlerts = { nav.navigate(AlertsRoute) },
                                    onOpenCompany = { nav.navigate(com.careear.analyzer.ui.CompanyRoute(it)) },
                                    onOpenResume = { nav.navigate(ResumeRoute) },
                                    onOpenAi = { nav.navigate(com.careear.analyzer.ui.AiHubRoute) },
                                )
                            }
                            composable<com.careear.analyzer.ui.LinkedInPersonRoute> { entry ->
                                val r = entry.toRoute<com.careear.analyzer.ui.LinkedInPersonRoute>()
                                com.careear.analyzer.ui.linkedin.LinkedInPersonScreen(
                                    r.url, r.name, r.photo, r.headline, onBack = { nav.back() },
                                    connectContext = com.careear.analyzer.data.linkedin.ConnectContext(r.jobTitle, r.company, r.kind),
                                )
                            }
                            composable<com.careear.analyzer.ui.CompanyRoute> { entry ->
                                val route = entry.toRoute<com.careear.analyzer.ui.CompanyRoute>()
                                com.careear.analyzer.ui.search.CompanyScreen(route.hit, onBack = { nav.back() }, onOpenJob = { nav.navigate(JobDetailRoute(it)) })
                            }
                            composable<ApplicationsRoute> { com.careear.analyzer.ui.applications.ApplicationsScreen(onOpenJob = { nav.navigate(JobDetailRoute(it)) }) }
                            composable<AnalysisRoute> { AnalysesScreen(onOpen = { nav.navigate(JobAnalysisRoute(it)) }, onOpenJob = { nav.navigate(JobDetailRoute(it)) }) }
                            composable<ProfileRoute> {
                                ProfileScreen(
                                    onOpenAlerts = { nav.navigate(AlertsRoute) },
                                    onOpenResume = { nav.navigate(ResumeRoute) },
                                    onOpenAbout = { nav.navigate(AboutRoute) },
                                    onOpenAi = { nav.navigate(com.careear.analyzer.ui.AiHubRoute) },
                                    onOpenSaved = { nav.navigate(com.careear.analyzer.ui.SavedJobsRoute) },
                                    onOpenHidden = { nav.navigate(com.careear.analyzer.ui.HiddenJobsRoute) },
                                    onOpenFollowed = { nav.navigate(com.careear.analyzer.ui.FollowedCompaniesRoute) },
                                    onOpenSources = { nav.navigate(com.careear.analyzer.ui.SourcesRoute) },
                                    onOpenRecent = { nav.navigate(com.careear.analyzer.ui.RecentJobsRoute) },
                                    onOpenSettings = { nav.navigate(com.careear.analyzer.ui.SettingsRoute) },
                                )
                            }
                            composable<com.careear.analyzer.ui.FollowedCompaniesRoute> {
                                com.careear.analyzer.ui.alerts.FollowedCompaniesScreen(onBack = { nav.back() }, onOpenCompany = { nav.navigate(com.careear.analyzer.ui.CompanyRoute(it)) })
                            }
                            composable<com.careear.analyzer.ui.HiddenJobsRoute> {
                                com.careear.analyzer.ui.search.HiddenJobsScreen(onBack = { nav.back() }, onOpenJob = { nav.navigate(JobDetailRoute(it)) })
                            }
                            composable<com.careear.analyzer.ui.SavedJobsRoute> {
                                com.careear.analyzer.ui.search.SavedJobsScreen(onBack = { nav.back() }, onOpenJob = { nav.navigate(JobDetailRoute(it)) })
                            }
                            composable<JobDetailRoute> {
                                JobDetailScreen(
                                    onBack = { nav.back() },
                                    onAnalyze = { job, rerun -> nav.navigate(JobAnalysisRoute(job, rerun)) },
                                    onOpenCompany = { nav.navigate(com.careear.analyzer.ui.CompanyRoute(it)) },
                                )
                            }
                            composable<JobAnalysisRoute> {
                                JobAnalysisScreen(
                                    onBack = { nav.back() },
                                    onOpenResume = { nav.navigate(ResumeRoute) },
                                    onOpenAiSettings = { nav.navigate(AiSettingsRoute) },
                                    // Came from the ad: go back to it instead of stacking a second copy.
                                    onOpenJob = { job ->
                                        if (nav.previousBackStackEntry?.destination?.hasRoute(JobDetailRoute::class) == true) nav.back()
                                        else nav.navigate(JobDetailRoute(job))
                                    },
                                )
                            }
                            composable<AiSettingsRoute> { AiSettingsScreen(onBack = { nav.back() }) }
                            composable<AlertsRoute> { AlertsScreen(onBack = { nav.back() }, onOpenCompany = { nav.navigate(com.careear.analyzer.ui.CompanyRoute(it)) }) }
                            composable<ResumeRoute> {
                                com.careear.analyzer.ui.resume.ResumesScreen(
                                    onBack = { nav.back() },
                                    onOpen = { nav.navigate(com.careear.analyzer.ui.ResumeDetailRoute(it)) },
                                    onWriteText = { c, t -> nav.navigate(com.careear.analyzer.ui.ResumeTextRoute(category = c.name, title = t)) },
                                )
                            }
                            composable<com.careear.analyzer.ui.ResumeDetailRoute> { entry ->
                                ResumeScreen(
                                    id = entry.toRoute<com.careear.analyzer.ui.ResumeDetailRoute>().id,
                                    onBack = { nav.back() },
                                    onOpenAiSettings = { nav.navigate(AiSettingsRoute) },
                                    onEditText = { nav.navigate(com.careear.analyzer.ui.ResumeTextRoute(id = it)) },
                                )
                            }
                            composable<com.careear.analyzer.ui.ResumeTextRoute> { entry ->
                                val route = entry.toRoute<com.careear.analyzer.ui.ResumeTextRoute>()
                                com.careear.analyzer.ui.resume.ResumeTextScreen(
                                    id = route.id,
                                    initialTitle = route.title,
                                    category = runCatching { com.careear.analyzer.data.profiles.ProfileCategory.valueOf(route.category) }.getOrDefault(com.careear.analyzer.data.profiles.ProfileCategory.Employment),
                                    onBack = { nav.back() },
                                    onSaved = { id ->
                                        nav.back()
                                        // A new résumé opens on its own page, where its profile is built.
                                        if (route.id == null) nav.navigate(com.careear.analyzer.ui.ResumeDetailRoute(id))
                                    },
                                )
                            }
                            composable<com.careear.analyzer.ui.AiHubRoute> {
                                com.careear.analyzer.ui.ai.AiHubScreen(
                                    onBack = { nav.back() },
                                    onOpenConnection = { nav.navigate(AiSettingsRoute) },
                                    onOpenKnowledge = { nav.navigate(com.careear.analyzer.ui.KnowledgeRoute(it.name)) },
                                )
                            }
                            composable<com.careear.analyzer.ui.KnowledgeRoute> { entry ->
                                val scope = com.careear.analyzer.data.knowledge.KnowledgeScope.valueOf(entry.toRoute<com.careear.analyzer.ui.KnowledgeRoute>().scope)
                                com.careear.analyzer.ui.ai.KnowledgeScreen(
                                    scope, onBack = { nav.back() },
                                    onInterview = { nav.navigate(com.careear.analyzer.ui.KnowledgeInterviewRoute(scope.name)) },
                                )
                            }
                            composable<com.careear.analyzer.ui.KnowledgeInterviewRoute> { entry ->
                                val scope = com.careear.analyzer.data.knowledge.KnowledgeScope.valueOf(entry.toRoute<com.careear.analyzer.ui.KnowledgeInterviewRoute>().scope)
                                com.careear.analyzer.ui.ai.KnowledgeInterviewScreen(
                                    scope, onBack = { nav.back() },
                                    onOpenConnection = { nav.navigate(AiSettingsRoute) },
                                )
                            }
                            composable<AboutRoute> { AboutScreen(onBack = { nav.back() }) }
                            composable<com.careear.analyzer.ui.RecentJobsRoute> {
                                com.careear.analyzer.ui.search.RecentJobsScreen(onBack = { nav.back() }, onOpenJob = { nav.navigate(JobDetailRoute(it)) })
                            }
                            composable<com.careear.analyzer.ui.SettingsRoute> { com.careear.analyzer.ui.settings.SettingsScreen(onBack = { nav.back() }) }
                            composable<com.careear.analyzer.ui.SourcesRoute> { com.careear.analyzer.ui.settings.SourcesScreen(onBack = { nav.back() }) }
                        }
                        }
                        // Help is a «?» in each screen's top bar now; nothing floats over the content.
                        }
                    }
                }
            }
        }
    }
}

/** Back one screen, unless it is the only one left (popping that leaves a blank page). */
private fun androidx.navigation.NavController.back() {
    if (previousBackStackEntry != null) popBackStack()
}
