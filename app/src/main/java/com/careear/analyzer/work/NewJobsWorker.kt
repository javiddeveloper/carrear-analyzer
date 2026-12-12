package com.careear.analyzer.work

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.model.JobDetail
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
        checkApplications(c)
        try {
            CompanyAlerts.check(applicationContext, c)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "companies: ${e.message}")
        }
        try {
            BidAlerts.check(applicationContext, c)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "bids: ${e.message}")
        }
        val queries = c.watchStore.watched.value
        if (queries.isEmpty()) return Result.success()
        val layout = c.tabLayout.layout.value
        val sites = JobSites.all.filter { it.id in c.accountStore.connected.value && c.jobRepository.isSupported(it.id) && layout.shows(it) }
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
                val items = newJobs.mapIndexed { i, job ->
                    // Only the ads that get their own notification need the page and the logo.
                    if (i < JobAlerts.MAX_PER_SEARCH) enrich(applicationContext, job) else JobAlerts.NewJob(job, job.postedAgo, null, null)
                }.filter {
                    // A card without a date (e-Estekhdam) gets it from the ad's page: check it again.
                    (PersianText.postedAgeDays(it.posted) ?: 0) <= MAX_AGE_DAYS
                }
                Log.d(TAG, "'$query': notifying ${items.size} of ${newJobs.size}")
                JobAlerts.notifyNewJobs(applicationContext, query, items, names)
            }
        }
        return Result.success()
    }

    /** Reads the signed-in sites' applications and notifies each status change. */
    private suspend fun checkApplications(c: com.careear.analyzer.AppContainer) {
        if (c.applications.signedIn().isEmpty()) return
        try {
            val changes = c.applications.refresh(interactive = false)
            Log.d(TAG, "applications: ${changes.size} changes")
            ApplicationAlerts.notify(applicationContext, changes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "applications: ${e.message}")
        }
    }

    /** Cards without a readable date (e-Estekhdam) count as recent: unseen is all we know. */
    private fun isRecent(job: JobPosting): Boolean =
        PersianText.postedAgeDays(job.postedAgo)?.let { it <= MAX_AGE_DAYS } ?: true

    internal companion object {
        const val TAG = "NewJobsWorker"
        /** «امروز», «دیروز» or «۲ روز پیش»; leaves room for a phone that was off for a while. */
        const val MAX_AGE_DAYS = 2
        const val SITE_TIMEOUT_MS = 120_000L
        const val DETAIL_TIMEOUT_MS = 45_000L
        const val LOGO_PX = 192
        private val REQUIREMENTS = Regex("نیازمند|الزام|مهارت|شرایط|توانایی|requirement|skill|qualification", RegexOption.IGNORE_CASE)
        private val DESCRIPTION = Regex("شرح|توضیح|وظایف|درباره|description", RegexOption.IGNORE_CASE)

        /**
         * The first lines of the requirements section, else of the description, cut to about two
         * lines of a notification.
         */
        fun requirementsSnippet(detail: JobDetail): String? {
            val section = detail.sections.firstOrNull { REQUIREMENTS.containsMatchIn(it.title) }
                ?: detail.sections.firstOrNull { DESCRIPTION.containsMatchIn(it.title) }
                ?: detail.sections.firstOrNull()
                ?: return null
            val lines = section.body.lines().map { it.trim().trimStart('-', '•', '*', '·').trim() }.filter { it.isNotEmpty() }
            // Some ads repeat the heading as their first line («مهارت‌ها و الزامات»).
            val body = if (lines.size > 1 && lines[0].length < 40 && REQUIREMENTS.containsMatchIn(lines[0])) lines.drop(1) else lines
            val text = body.joinToString("، ")
            return if (text.length <= SNIPPET_CHARS) text.ifBlank { null } else text.take(SNIPPET_CHARS).trimEnd('،', ' ') + "…"
        }

        private const val SNIPPET_CHARS = 160

        /** Reads the ad's page for its requirements (and date, if the card had none) and its logo. */
        suspend fun enrich(context: Context, job: JobPosting): JobAlerts.NewJob {
            val c = (context.applicationContext as CareearApp).container
            val detail = try {
                withTimeoutOrNull(DETAIL_TIMEOUT_MS) { c.jobRepository.fetchDetail(job) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "${job.siteId}/${job.id} detail: ${e.message}")
                null
            }
            val posted = job.postedAgo
                ?: detail?.facts?.firstOrNull { it.label.contains("انتشار") || it.label.contains("تاریخ") }?.value
            return JobAlerts.NewJob(job, posted, detail?.let(::requirementsSnippet), loadLogo(context, job.logoUrl ?: detail?.logoUrl))
        }

        private suspend fun loadLogo(context: Context, url: String?): Bitmap? {
            if (url.isNullOrBlank()) return null
            val request = ImageRequest.Builder(context)
                .data(url).size(LOGO_PX).allowHardware(false).build()
            return (context.imageLoader.execute(request) as? SuccessResult)?.drawable?.toBitmap(LOGO_PX, LOGO_PX)
        }

    }
}
