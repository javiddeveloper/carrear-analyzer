package com.careear.analyzer

import kotlinx.coroutines.launch
import android.app.Application
import android.webkit.CookieManager
import android.webkit.WebSettings
import androidx.room.Room
import coil.ImageLoader
import com.careear.analyzer.data.model.JobPosting
import coil.ImageLoaderFactory
import okhttp3.OkHttpClient
import com.careear.analyzer.data.AccountStore
import com.careear.analyzer.data.ai.AiClient
import com.careear.analyzer.data.ai.AiSettings
import com.careear.analyzer.data.analysis.AnalysisRepository
import com.careear.analyzer.data.analysis.AnalysisStore
import com.careear.analyzer.data.resume.ResumeStore
import com.careear.analyzer.data.SearchHistoryStore
import com.careear.analyzer.data.watch.WatchStore
import com.careear.analyzer.work.JobAlerts
import kotlinx.coroutines.flow.MutableStateFlow
import com.careear.analyzer.data.JobRepository
import com.careear.analyzer.data.adapter.eestekhdam.EEstekhdamAdapter
import com.careear.analyzer.data.adapter.irantalent.IranTalentAdapter
import com.careear.analyzer.data.adapter.karboom.KarboomAdapter
import com.careear.analyzer.data.adapter.jobinja.JobinjaAdapter
import com.careear.analyzer.data.adapter.jobvision.JobvisionAdapter
import com.careear.analyzer.data.cache.CacheDatabase
import com.careear.analyzer.data.cache.JsonCache
import com.careear.analyzer.data.remote.WebPageLoader
import com.careear.analyzer.data.reviews.HttpClient
import com.careear.analyzer.data.reviews.ReviewRepository
import com.careear.analyzer.data.reviews.tajrobegithub.TajrobeGithubAdapter
import com.careear.analyzer.data.reviews.tajrobewiki.TajrobewikiAdapter

/** Manual dependency container; one instance of each shared object for the whole app. */
class AppContainer(private val app: Application) {
    val accountStore = AccountStore(app).also {
        it.enablePublicSources(com.careear.analyzer.data.JobSites.publicSources.map { s -> s.id })
        it.enableBoardsAsGuests(com.careear.analyzer.data.JobSites.boards.map { s -> s.id })
    }
    val sourceSettings = com.careear.analyzer.data.SourceSettings(app)
    /** Each site's own search filters (the tab's filter sheet). */
    val siteFilters = com.careear.analyzer.data.filters.SiteFilterStore(app, sourceSettings)
    val tabLayout = com.careear.analyzer.data.TabLayout(app)
    val helpSettings = com.careear.analyzer.ui.common.HelpSettings(app)
    val telegram by lazy { com.careear.analyzer.data.adapter.sources.TelegramAdapter(http) { sourceSettings.active } }
    val adHistory = com.careear.analyzer.data.insights.AdHistoryStore(app)
    val searchHistory = SearchHistoryStore(app)
    val watchStore = WatchStore(app)
    val shelf = com.careear.analyzer.data.shelf.JobShelf(app)

    /** A search to open, e.g. from a new-ads notification; the search screen consumes it. */
    val openQuery = MutableStateFlow<String?>(null)
    /** Set when the user taps an application-status notification; opens the Applications tab. */
    val openApplications = MutableStateFlow(false)
    /** Ad to open, set when the user taps a new-ad notification. */
    val openJob = MutableStateFlow<JobPosting?>(null)

    /**
     * Turns new-ad alerts for a search on/off and (un)schedules the background check. Returns
     * false when [WatchStore.MAX_WATCHED] searches are already on.
     */
    fun setWatched(query: String, on: Boolean): Boolean {
        if (!watchStore.setWatched(query, on)) return false
        syncAlerts()
        return true
    }

    fun setAlertInterval(minutes: Long) {
        watchStore.setIntervalMinutes(minutes)
        syncAlerts(intervalChanged = true)
    }

    /** The background check runs while a search is watched, a company followed or a site signed in for status tracking. */
    fun syncAlerts(intervalChanged: Boolean = false): Unit = JobAlerts.sync(
        app, watchStore.watched.value.isNotEmpty() || applications.signedIn().isNotEmpty() || follows.follows.value.any { it.wantsAnything } ||
            app.filesDir.resolve("bids.json").let { it.exists() && it.length() > 4 },
        watchStore.intervalMinutes.value, intervalChanged,
    )

    private val cache = JsonCache(
        Room.databaseBuilder(app, CacheDatabase::class.java, "cache.db")
            .fallbackToDestructiveMigration()
            .build()
            .cache()
    )
    val http = HttpClient()
    val companies = com.careear.analyzer.data.company.CompanyRepository(http)
    /** Followed companies; following the first one starts the background check. */
    val insights by lazy { com.careear.analyzer.data.insights.InsightsRepository(http, cache, companies) }
    val jobInsights by lazy { com.careear.analyzer.data.insights.JobInsightsRepository(applicationStore, analysisStore, adHistory, insights) }
    val follows: com.careear.analyzer.data.company.FollowStore = com.careear.analyzer.data.company.FollowStore(app) { syncAlerts() }
    /** A company to open from a notification (on its reviews). */
    val openCompany = MutableStateFlow<com.careear.analyzer.data.company.CompanyHit?>(null)

    /** One off-screen WebView per site, shared by search and the application reader. */
    private val loader = WebPageLoader(app)

    /** LinkedIn's signed-in pages: people at a company and hiring posts, only when the user asks. */
    val linkedIn = com.careear.analyzer.data.linkedin.LinkedInSession(app, loader, cache)
    val linkedInAnalyzer by lazy { com.careear.analyzer.data.linkedin.LinkedInTeamAnalyzer(linkedIn, aiClient, cache, knowledgeBlock) }
    /** LinkedIn's English into Persian, with Google Translate. */
    val translator by lazy { com.careear.analyzer.data.translate.Translator(app, http) }

    val jobRepository = JobRepository(
        loader = loader,
        cache = cache,
        // Register new job-site adapters (e-Estekhdam, IranTalent, ...) here.
        adapters = listOf(
            JobinjaAdapter(), JobvisionAdapter(), EEstekhdamAdapter(), KarboomAdapter(), IranTalentAdapter(),
            com.careear.analyzer.data.adapter.sources.QueraAdapter(),
            com.careear.analyzer.data.adapter.sources.DivarAdapter(),
            telegram,
            com.careear.analyzer.data.adapter.sources.LinkedInAdapter(http, options = { siteFilters.of(com.careear.analyzer.data.JobSites.LINKEDIN.id) }, posts = linkedIn::hiringPosts, postDetail = linkedIn::postDetail),
            com.careear.analyzer.data.adapter.sources.PonishaAdapter(),
            com.careear.analyzer.data.adapter.sources.KarlancerAdapter(http),
        ),
        onSeen = { adHistory.record(it) },
        optionsFor = { siteFilters.of(it) },
    )

    val applicationStore = com.careear.analyzer.data.applications.ApplicationStore(app)
    /** What was sent for each ad, with a copy of the résumé used. */
    val sendLog = com.careear.analyzer.data.sent.SendLog(java.io.File(app.filesDir, "sent/sends.json"))

    /** Records a send for [job] with the résumé picked for it now. */
    suspend fun recordSend(
        job: com.careear.analyzer.data.model.JobPosting, kind: com.careear.analyzer.data.sent.SendKind,
        message: String = "", amount: Long = 0, days: Int = 0,
    ) {
        val picked = analysisRunner.resumeFor(job)
        sendLog.record(
            com.careear.analyzer.data.sent.SendEntry(
                job = job, kind = kind, at = System.currentTimeMillis(), resume = picked?.resume,
                resumeChosen = picked?.chosenForAd == true, message = message, amount = amount, days = days,
            )
        )
    }

    val applications = com.careear.analyzer.data.applications.ApplicationRepository(
        loader, accountStore, applicationStore,
        onNew = { a ->
            val job = a.toJob()
            if (job != null && !sendLog.has("${job.siteId}:${job.id}", com.careear.analyzer.data.sent.SendKind.Application)) {
                recordSend(job, com.careear.analyzer.data.sent.SendKind.Application)
            }
        },
    )

    val aiSettings = AiSettings(app)
    val resumeStore = ResumeStore(java.io.File(app.filesDir, "resume"))
    val resumeImporter by lazy { com.careear.analyzer.data.resume.ResumeImporter(app, resumeStore) }
    /** Criteria, tone and rules per category, sent with every AI request. */
    val knowledge = com.careear.analyzer.data.knowledge.KnowledgeStore(java.io.File(app.filesDir, "knowledge/knowledge.json"))
    /** The knowledge base for a category's ads, as prompt text: read fresh for every request. */
    val knowledgeBlock: (com.careear.analyzer.data.profiles.ProfileCategory) -> com.careear.analyzer.data.knowledge.KnowledgePrompt.Block =
        { com.careear.analyzer.data.knowledge.KnowledgePrompt.block(knowledge.entries.value, it) }
    val analysisStore = AnalysisStore(app)
    val aiClient = AiClient(aiSettings)
    val knowledgeInterview by lazy { com.careear.analyzer.data.knowledge.KnowledgeInterview(aiClient) }
    val analysisRepository = AnalysisRepository(aiClient, analysisStore, knowledgeBlock)

    val reviewRepository = ReviewRepository(
        cache = cache,
        adapters = listOf(TajrobewikiAdapter(http), TajrobeGithubAdapter(http)),
    )

    /** Analyses, one at a time or a background queue that outlives any screen. */
    val freelance by lazy {
        com.careear.analyzer.data.freelance.FreelanceRepository(loader, cache, jobRepository, aiClient, com.careear.analyzer.data.freelance.BidStore(app), knowledgeBlock)
    }
    val records by lazy { com.careear.analyzer.data.records.RecordsRepository(http, cache, loader, aiClient, knowledgeBlock) }
    val resumeTailor by lazy { com.careear.analyzer.data.resume.ResumeTailor(app, aiClient, knowledgeBlock) }
    val jobvisionSalary by lazy { com.careear.analyzer.data.salary.JobvisionSalaryClient(http, cache) }
    val salaryBenchmarks = com.careear.analyzer.data.salary.SalaryBenchmarkStore(app)
    val analysisRunner = com.careear.analyzer.data.analysis.AnalysisRunner(
        jobRepository, reviewRepository, resumeStore, analysisRepository, aiSettings,
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate),
        insights = { jobInsights.full(it) },
        linkedIn = { job, targetRole ->
            val li = linkedIn
            val co = job.company?.takeIf { it.isNotBlank() }?.let { name -> li.chosenCompany(name) ?: if (li.isSignedIn()) li.findFor(name, null, null) else null }
            co?.let { c -> linkedInAnalyzer.collectSnapshot(c, job.title.ifBlank { targetRole }) }
        },
        salaryBenchmark = { job, targetRole ->
            val key = "${job.siteId}:${job.id}"
            val existing = salaryBenchmarks.resolve(key, targetRole)
            val resolved = existing ?: jobvisionSalary.autoMatchAndFetch(job.title, targetRole)?.also {
                salaryBenchmarks.save(key, targetRole, it)
            }
            resolved?.toAnalysisJson()
        },
    )
}

class CareearApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Debug builds only: lets Chrome DevTools inspect the app's WebViews while building site readers.
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            android.webkit.WebView.setWebContentsDebuggingEnabled(true)
        }
        container = AppContainer(this)
        JobAlerts.createChannel(this)
        com.careear.analyzer.work.ApplicationAlerts.createChannel(this)
        com.careear.analyzer.work.CompanyAlerts.createChannel(this)
        com.careear.analyzer.work.BidAlerts.createChannel(this)
        // Re-register in case the schedule was lost (e.g. app data restored); KEEP leaves a running one alone.
        container.syncAlerts()
    }

    /**
     * Logos are loaded with the WebView's cookies and user agent, so images on sites behind a
     * security check (e.g. Jobinja) load once the user has passed it in the app.
     */
    override fun newImageLoader(): ImageLoader {
        val userAgent = runCatching { WebSettings.getDefaultUserAgent(this) }.getOrNull()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val cookies = runCatching { CookieManager.getInstance().getCookie(req.url.toString()) }.getOrNull()
                chain.proceed(
                    req.newBuilder().apply {
                        if (!cookies.isNullOrEmpty()) header("Cookie", cookies)
                        if (userAgent != null) header("User-Agent", userAgent)
                    }.build()
                )
            }
            .build()
        // Keep logos on disk even when the site says not to, so they show offline too.
        return ImageLoader.Builder(this).okHttpClient(client).respectCacheHeaders(false).crossfade(true).build()
    }
}
