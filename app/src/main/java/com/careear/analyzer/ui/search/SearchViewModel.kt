package com.careear.analyzer.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careear.analyzer.data.AccountStore
import com.careear.analyzer.data.JobRepository
import com.careear.analyzer.data.JobSite
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.SearchHistoryStore
import com.careear.analyzer.data.watch.WatchStore
import com.careear.analyzer.data.cache.Loaded
import com.careear.analyzer.data.model.JobPage
import com.careear.analyzer.data.model.JobPosting
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TabStatus { Idle, Loading, NeedsVerification, Done, Error, Unsupported }

data class SiteTab(
    val site: JobSite,
    val status: TabStatus,
    val jobs: List<JobPosting>,
    val hasMore: Boolean,
    val error: String?,
    /** Loading the next page (not a refresh of the first). */
    val loadingMore: Boolean = false,
)

data class SearchUiState(
    val query: String = "",
    val submittedQuery: String? = null,
    /** One tab per connected site, in a fixed order. */
    val tabs: List<SiteTab> = emptyList(),
    val selectedSiteId: String? = null,
    /** Recent searches, newest first. */
    val recent: List<String> = emptyList(),
    /** New-ad alerts are on for the shown search. */
    val watching: Boolean = false,
    /** "siteId:jobId" found by the background check and not opened yet. */
    val unopened: Set<String> = emptySet(),
) {
    val selectedTab get() = tabs.firstOrNull { it.site.id == selectedSiteId } ?: tabs.firstOrNull()
    val verifyingTab get() = tabs.firstOrNull { it.status == TabStatus.NeedsVerification }
}

/** Per-site search progress kept by the ViewModel. */
private data class SiteResults(
    val query: String? = null,
    /** Loaded pages by number; a cached page is replaced when its fresh copy arrives. */
    val pages: Map<Int, JobPage> = emptyMap(),
    val loading: Boolean = false,
    val loadingPage: Int = 0,
    val error: String? = null,
) {
    val page get() = pages.keys.maxOrNull() ?: 0
    val jobs get() = pages.toSortedMap().values.flatMap { it.jobs }.distinctBy { it.id }
    val hasMore get() = pages[page]?.hasNextPage == true
}

private data class Input(val query: String = "", val submitted: String? = null, val selected: String? = null)

class SearchViewModel(
    private val repository: JobRepository,
    accountStore: AccountStore,
    tabLayout: com.careear.analyzer.data.TabLayout,
    private val history: SearchHistoryStore,
    private val watchStore: WatchStore,
    private val openQuery: MutableStateFlow<String?>,
    private val setWatched: (query: String, on: Boolean) -> Boolean,
) : ViewModel() {

    private val input = MutableStateFlow(Input())
    private val results = MutableStateFlow<Map<String, SiteResults>>(emptyMap())
    private val running = mutableMapOf<String, Job>()

    /** Search tabs: connected sites, in the user's order, without hidden tabs or switched-off sections. */
    private val connected = combine(accountStore.connected, tabLayout.layout) { c, l -> l.tabs(JobSites.all.filter { it.id in c }) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, tabLayout.layout.value.tabs(JobSites.all.filter { it.id in accountStore.connected.value }))

    private val base = combine(
        input, results, connected, repository.sitesNeedingVerification, history.recent, ::buildState,
    )

    val state: StateFlow<SearchUiState> = combine(base, watchStore.watched, watchStore.unopened) { s, watched, unopened ->
        s.copy(watching = s.submittedQuery?.let { q -> watched.any { it.equals(q, ignoreCase = true) } } == true, unopened = unopened)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        // Start from the current values so the screen doesn't flash an empty state.
        buildState(input.value, results.value, connected.value, repository.sitesNeedingVerification.value, history.recent.value),
    )

    private fun buildState(
        inp: Input,
        res: Map<String, SiteResults>,
        connected: List<com.careear.analyzer.data.JobSite>,
        verifying: Set<String>,
        recent: List<String>,
    ): SearchUiState {
        val tabs = connected.map { site ->
            val r = res[site.id] ?: SiteResults()
            SiteTab(
                site = site,
                status = when {
                    !repository.isSupported(site.id) -> TabStatus.Unsupported
                    r.loading && site.id in verifying -> TabStatus.NeedsVerification
                    r.loading -> TabStatus.Loading
                    r.error != null -> TabStatus.Error
                    r.query != null -> TabStatus.Done
                    else -> TabStatus.Idle
                },
                jobs = r.jobs,
                hasMore = r.hasMore,
                error = r.error,
                loadingMore = r.loading && r.loadingPage > 1,
            )
        }
        return SearchUiState(inp.query, inp.submitted, tabs, inp.selected?.takeIf { s -> tabs.any { it.site.id == s } }, recent)
    }

    init {
        // Reopen the last search; its cached results show right away.
        history.recent.value.firstOrNull()?.let(::searchFor)
        // Searches opened from a notification.
        viewModelScope.launch {
            openQuery.collect { q ->
                if (q != null) {
                    openQuery.value = null
                    searchFor(q)
                }
            }
        }
    }

    /**
     * Turns new-ad alerts for the shown search on or off. What is on screen now counts as seen,
     * so only ads published after this are announced.
     */
    fun setWatching(on: Boolean): Boolean {
        val q = input.value.submitted ?: return false
        if (on && !watchStore.isWatched(q) && watchStore.watched.value.size >= WatchStore.MAX_WATCHED) return false
        if (on) results.value.forEach { (siteId, r) ->
            if (r.query == q) watchStore.seed(siteId, q, r.pages[1]?.jobs.orEmpty().map { it.id })
        }
        return setWatched(q, on)
    }

    val intervalMinutes: StateFlow<Long> = watchStore.intervalMinutes

    fun onJobOpened(job: JobPosting) = watchStore.markOpened("${job.siteId}:${job.id}")

    fun onQueryChange(q: String) = input.update { it.copy(query = q) }

    /** Searches the selected tab now; other tabs search when they are opened. */
    fun search() = searchFor(input.value.query)

    fun searchFor(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        history.add(q)
        // A new query makes every tab's results stale.
        input.update { it.copy(query = q, submitted = q) }
        state.value.selectedTab?.let { load(it.site.id, q, page = 1) }
    }

    /** Clears the history; returns what was there, for undo. */
    fun clearRecent(): List<String> = history.recent.value.also { history.clear() }

    fun removeRecent(query: String) = history.remove(query)

    fun restoreRecent(list: List<String>) = history.restore(list)

    /** Pull-to-refresh: reload the first page from the site; current results stay until it arrives. */
    fun refresh(siteId: String) {
        val q = input.value.submitted ?: return
        if (repository.isSupported(siteId)) load(siteId, q, page = 1)
    }

    fun selectTab(siteId: String) {
        input.update { it.copy(selected = siteId) }
        val q = input.value.submitted ?: return
        val r = results.value[siteId]
        if (repository.isSupported(siteId) && r?.query != q && r?.loading != true) load(siteId, q, page = 1)
    }

    fun loadMore(siteId: String) {
        val r = results.value[siteId] ?: return
        if (r.hasMore && !r.loading && r.query != null) load(siteId, r.query, r.page + 1)
    }

    fun retry(siteId: String) {
        val q = input.value.submitted ?: return
        val r = results.value[siteId]
        load(siteId, q, page = if (r?.query == q) maxOf(r.page, 1) else 1)
    }

    fun cancel(siteId: String) {
        running.remove(siteId)?.cancel()
        setSite(siteId) { it.copy(loading = false, error = "جستجو لغو شد") }
    }

    private fun load(siteId: String, query: String, page: Int) {
        running.remove(siteId)?.cancel()
        setSite(siteId) {
            val base = if (it.query != query) SiteResults() else it
            base.copy(query = query, loading = true, loadingPage = page, error = null)
        }
        running[siteId] = viewModelScope.launch {
            try {
                // Cached page first (still loading), then the fresh one.
                repository.search(siteId, query, page).collect { loaded ->
                    setSite(siteId) { r ->
                        // Page 1 starts the list over (new search or refresh).
                        val pages = if (page == 1) mapOf(1 to loaded.value) else r.pages + (page to loaded.value)
                        r.copy(pages = pages, loading = loaded is Loaded.Cached)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setSite(siteId) { it.copy(loading = false, error = e.message ?: "خطای ناشناخته") }
            }
        }
    }

    private fun setSite(siteId: String, f: (SiteResults) -> SiteResults) =
        results.update { it + (siteId to f(it[siteId] ?: SiteResults())) }
}
