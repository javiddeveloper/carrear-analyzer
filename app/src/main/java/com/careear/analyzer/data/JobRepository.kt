package com.careear.analyzer.data

import com.careear.analyzer.data.adapter.withCompanyAbout
import android.view.View
import com.careear.analyzer.data.adapter.JobSiteAdapter
import com.careear.analyzer.data.cache.JsonCache
import com.careear.analyzer.data.cache.Loaded
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPage
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.remote.WebPageLoader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow

/**
 * Single entry point for job search and ad details. It talks to sites only through their
 * [JobSiteAdapter]s, always returns the shared models, and serves the cached copy first.
 */
class JobRepository(
    private val loader: WebPageLoader,
    private val cache: JsonCache,
    adapters: List<JobSiteAdapter>,
    /** Told about every fresh results page, for the ad history. */
    private val onSeen: suspend (List<JobPosting>) -> Unit = {},
    /** The site's own filters, part of what a cached page is kept under. */
    private val optionsFor: (String) -> Map<String, String> = { emptyMap() },
) {
    private val adapters = adapters.associateBy { it.site.id }

    /** Site ids waiting for the user to pass a security check. */
    val sitesNeedingVerification: StateFlow<Set<String>> = loader.sitesNeedingVerification

    fun isSupported(siteId: String) = siteId in adapters

    fun search(siteId: String, query: String, page: Int): Flow<Loaded<JobPage>> {
        val adapter = adapters[siteId] ?: error("No adapter for $siteId")
        return cache.cachedThenFresh(searchKey(siteId, query, page), JobPage.serializer()) {
            (if (adapter is com.careear.analyzer.data.adapter.InteractiveSiteAdapter) adapter.searchInteractive(query, page)
            else if (adapter is com.careear.analyzer.data.adapter.DirectSiteAdapter) adapter.searchDirect(query, page)
            else adapter.adapt(loader.extract(adapter.site, adapter.searchUrl(query, page), adapter.extractionScript(page))))
                .also { runCatching { onSeen(it.jobs) } }
        }.map { loaded ->
            when (loaded) {
                is com.careear.analyzer.data.cache.Loaded.Cached -> loaded.copy(value = relevant(siteId, query, loaded.value))
                is com.careear.analyzer.data.cache.Loaded.Fresh -> loaded.copy(value = relevant(siteId, query, loaded.value))
            }
        }
    }

    /** On sites whose search is loose, only ads whose title is about the searched words; paging goes on as the site says. */
    private fun relevant(siteId: String, query: String, page: JobPage): JobPage =
        if (siteId !in com.careear.analyzer.data.util.TitleRelevance.LOOSE_SEARCH) page
        else page.copy(jobs = page.jobs.filter { com.careear.analyzer.data.util.TitleRelevance.matches(it.title, query) })

    /**
     * First page straight from the site (no cached copy), also stored in the cache so the app
     * shows it next time. For background checks: a security check fails instead of waiting.
     */
    suspend fun fetchFirstPage(siteId: String, query: String): JobPage {
        val adapter = adapters[siteId] ?: error("No adapter for $siteId")
        val page = if (adapter is com.careear.analyzer.data.adapter.DirectSiteAdapter) adapter.searchDirect(query, 1)
        else adapter.adapt(loader.extract(adapter.site, adapter.searchUrl(query, 1), adapter.extractionScript(1), interactive = false))
        return relevant(siteId, query, page.also { cache.put(searchKey(siteId, query, 1), JobPage.serializer(), it); runCatching { onSeen(it.jobs) } })
    }

    /** First results page as last cached, without going to the site. */
    suspend fun cachedFirstPage(siteId: String, query: String): JobPage? =
        cache.get(searchKey(siteId, query, 1), JobPage.serializer())?.value?.let { relevant(siteId, query, it) }

    private fun searchKey(siteId: String, query: String, page: Int): String {
        val o = optionsFor(siteId).toSortedMap().entries.joinToString("&") { "${it.key}=${it.value}" }
        return "search:$siteId:${query.trim().lowercase()}:$page" + if (o.isEmpty()) "" else ":$o"
    }

    fun detail(job: JobPosting): Flow<Loaded<JobDetail>> {
        val adapter = adapters[job.siteId] ?: error("No adapter for ${job.siteId}")
        return cache.cachedThenFresh("detail:${job.siteId}:${job.id}", JobDetail.serializer()) {
            if (adapter is com.careear.analyzer.data.adapter.DirectDetailAdapter) adapter.detailDirect(job) else adapter.adaptDetail(loader.extract(adapter.site, job.url, withCompanyAbout(adapter.detailScript)), job)
        }
    }

    /**
     * Reads an ad's page for a background check (no security check can be passed then) and
     * caches it, so opening the ad from the notification shows it at once.
     */
    suspend fun fetchDetail(job: JobPosting): JobDetail {
        val adapter = adapters[job.siteId] ?: error("No adapter for ${job.siteId}")
        val detail = if (adapter is com.careear.analyzer.data.adapter.DirectDetailAdapter) adapter.detailDirect(job)
        else adapter.adaptDetail(loader.extract(adapter.site, job.url, withCompanyAbout(adapter.detailScript), interactive = false), job)
        return detail.also { cache.put("detail:${job.siteId}:${job.id}", JobDetail.serializer(), it) }
    }

    /** View the user interacts with to pass a site's security check. Main thread only. */
    fun verificationView(siteId: String): View = loader.viewFor(adapters.getValue(siteId).site)
}
