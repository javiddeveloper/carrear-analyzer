package com.careear.analyzer.data.insights

import com.careear.analyzer.data.analysis.AnalysisStore
import com.careear.analyzer.data.applications.ApplicationStore
import com.careear.analyzer.data.applications.TrackedApplication
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.data.model.overallScore

/** Everything the app knows about one ad, for its card's expanded part. */
data class JobInsight(
    /** The user's own application to this ad, or to the same job at the same company. */
    val application: TrackedApplication?,
    /** Other applications the user sent to this company. */
    val otherApplications: List<TrackedApplication>,
    /** Résumé fit from a saved analysis (0..100). */
    val fit: Int?,
    val company: CompanyInsights?,
    val companyLoading: Boolean,
    val signals: AdSignals?,
)

/** Puts together the user's own records, the ad history and the employer's profile for one ad. */
class JobInsightsRepository(
    private val applications: ApplicationStore,
    private val analyses: AnalysisStore,
    private val history: AdHistoryStore,
    private val companies: InsightsRepository,
) {
    /** What is on the phone already: instant. */
    suspend fun local(job: JobPosting): JobInsight {
        val (mine, others) = applicationsFor(job)
        return JobInsight(
            application = mine,
            otherApplications = others,
            fit = analyses.get(job.siteId, job.id)?.analysis?.overallScore,
            company = job.company?.let(companies::peek),
            companyLoading = job.company != null && companies.peek(job.company) == null,
            signals = runCatching { history.signals(job) }.getOrNull(),
        )
    }

    /** Adds the employer's profile (from the network, cached for days). */
    suspend fun full(job: JobPosting): JobInsight {
        val l = local(job)
        val c = job.company?.takeIf { it.isNotBlank() }?.let { runCatching { companies.forCompanyName(it) }.getOrNull() }
        return l.copy(company = c, companyLoading = false)
    }

    fun applicationsFor(job: JobPosting): Pair<TrackedApplication?, List<TrackedApplication>> {
        val all = applications.all.value
        val company = job.company?.let(PersianText::normalizeName)
        val title = AdHistoryStore.titleKey(job.title)
        val mine = all.firstOrNull { a -> a.siteId == job.siteId && a.url?.contains(job.id) == true }
            ?: all.firstOrNull { a -> company != null && PersianText.normalizeName(a.company) == company && AdHistoryStore.titleKey(a.title) == title }
        val others = if (company == null) emptyList()
        else all.filter { it != mine && PersianText.normalizeName(it.company) == company }
        return mine to others
    }
}
