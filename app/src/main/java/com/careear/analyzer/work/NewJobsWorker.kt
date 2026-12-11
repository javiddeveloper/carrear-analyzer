package com.careear.analyzer.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.util.PersianText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Background check: for each watched search and each connected site, read the newest page and
 * notify about new ads: ones that weren't there last time and whose posting time, when the card
 * shows one, is at most [MAX_AGE_DAYS] days ago. The date check matters for sites that don't sort
 * by date (Karboom), where an old ad can move onto the first page. A site that fails (network, security check,
 * timeout) is skipped until the next run.
 */
class NewJobsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val c = (applicationContext as CareearApp).container
        val queries = c.watchStore.watched.value
        if (queries.isEmpty()) return Result.success()
        val sites = JobSites.all.filter { it.id in c.accountStore.connected.value && c.jobRepository.isSupported(it.id) }
        val names = JobSites.all.associate { it.id to it.name }

        for (query in queries) {
            val newJobs = mutableListOf<JobPosting>()
            for (site in sites) {
                try {
                    val page = withTimeoutOrNull(SITE_TIMEOUT_MS) { c.jobRepository.fetchFirstPage(site.id, query) }
                    if (page == null) {
                        Log.w(TAG, "${site.id} '$query': timed out")
                        continue
                    }
                    val fresh = c.watchStore.diffAndRemember(site.id, query, page.jobs.map { it.id }).toSet()
                    val found = page.jobs.filter { it.id in fresh && isRecent(it) }
                    newJobs += found
                    Log.d(TAG, "${site.id} '$query': ${page.jobs.size} ads, ${fresh.size} unseen, ${found.size} new")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "${site.id} '$query': ${e.message}")
                }
            }
            if (newJobs.isNotEmpty()) {
                c.watchStore.addUnopened(newJobs.map { "${it.siteId}:${it.id}" })
                JobAlerts.notifyNewJobs(applicationContext, query, newJobs, names)
            }
        }
        return Result.success()
    }

    /** Cards without a readable date (e-Estekhdam) count as recent: unseen is all we know. */
    private fun isRecent(job: JobPosting): Boolean =
        PersianText.postedAgeDays(job.postedAgo)?.let { it <= MAX_AGE_DAYS } ?: true

    private companion object {
        const val TAG = "NewJobsWorker"
        /** «امروز», «دیروز» or «۲ روز پیش»; leaves room for a phone that was off for a while. */
        const val MAX_AGE_DAYS = 2
        const val SITE_TIMEOUT_MS = 120_000L
    }
}
