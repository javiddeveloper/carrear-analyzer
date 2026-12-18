package com.careear.analyzer.data.analysis

import com.careear.analyzer.data.JobRepository
import com.careear.analyzer.data.ai.AiSettings
import com.careear.analyzer.data.model.CompanyReview
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.profiles.ProfileCategory
import com.careear.analyzer.data.resume.ResumeStore
import com.careear.analyzer.data.reviews.ReviewRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

enum class AnalysisStep { ReadingAd, ReadingReviews, Thinking }

/** Why an analysis stopped, in words for the user. */
class AnalysisFailure(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Runs analyses: one at a time for an ad's own screen, or a queue of ads in the background that
 * goes on while the user browses. Either way an analysis reads the ad, then the company's reviews,
 * then asks the AI, and is kept in [AnalysisStore].
 */
class AnalysisRunner(
    private val jobs: JobRepository,
    private val reviews: ReviewRepository,
    private val resumes: ResumeStore,
    private val analysis: AnalysisRepository,
    private val ai: AiSettings,
    private val scope: CoroutineScope,
    /** Employer numbers, ad history and the user's applications for an ad; null if unavailable. */
    private val insights: suspend (JobPosting) -> com.careear.analyzer.data.insights.JobInsight? = { null },
    /** The company's LinkedIn snapshot (insights, teammates & comments), when signed in; null otherwise. */
    private val linkedIn: suspend (JobPosting, String) -> com.careear.analyzer.data.linkedin.LinkedInSnapshot? = { _, _ -> null },
    /** Current-year market salary benchmark (JobVision or user's manual range) for this ad/role. */
    private val salaryBenchmark: suspend (JobPosting, String) -> kotlinx.serialization.json.JsonObject? = { _, _ -> null },
) {
    /** The résumé an analysis of [job] uses: the one picked for it, else its category's main one. */
    fun resumeFor(job: JobPosting) = resumes.pick(ProfileCategory.forSite(job.siteId), "${job.siteId}:${job.id}")

    /** Whether analyses can start at all: some résumé has a profile, and the AI is set up. Each ad may still fail on its own. */
    val ready get() = resumes.all.any { it.profile != null } && ai.config.value.hasKey && ai.config.value.consented

    /** Whether an analysis of [job] can run now (a résumé with a profile, AI key and consent). */
    fun ready(job: JobPosting) = resumeFor(job)?.resume?.profile != null && ai.config.value.hasKey && ai.config.value.consented

    /** A queue of ads being analysed in the background. */
    data class Batch(
        val total: Int,
        val waiting: List<JobPosting>,
        val current: JobPosting? = null,
        val done: List<JobPosting> = emptyList(),
        val failed: List<Pair<JobPosting, String>> = emptyList(),
    ) {
        val finished get() = current == null && waiting.isEmpty()
        val position get() = done.size + failed.size + (if (current != null) 1 else 0)
    }

    private val _batch = MutableStateFlow<Batch?>(null)
    val batch: StateFlow<Batch?> = _batch.asStateFlow()
    private var worker: Job? = null

    /** Adds [list] to the queue (skipping ads already queued) and starts it if idle. */
    fun enqueue(list: List<JobPosting>) {
        val keyOf = { j: JobPosting -> "${j.siteId}:${j.id}" }
        _batch.update { b ->
            val running = b?.takeUnless { it.finished }
            val queued = running?.let { (it.waiting + listOfNotNull(it.current)).map(keyOf).toSet() }.orEmpty()
            val add = list.distinctBy(keyOf).filter { keyOf(it) !in queued }
            if (running == null) Batch(total = add.size, waiting = add)
            else running.copy(total = running.total + add.size, waiting = running.waiting + add)
        }
        if (worker?.isActive != true) worker = scope.launch { drain() }
    }

    fun cancelBatch() {
        worker?.cancel()
        _batch.update { b -> b?.copy(waiting = emptyList(), current = null) }
    }

    fun dismissBatch() { if (_batch.value?.finished == true) _batch.value = null }

    private suspend fun drain() {
        while (true) {
            val next = _batch.value?.waiting?.firstOrNull() ?: return
            _batch.update { it?.copy(waiting = it.waiting.drop(1), current = next) }
            val error = try {
                run(next) {}
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: e.javaClass.simpleName
            }
            _batch.update { b ->
                b?.copy(
                    current = null,
                    done = if (error == null) b.done + next else b.done,
                    failed = if (error != null) b.failed + (next to error) else b.failed,
                )
            }
        }
    }

    /** Analyses [job] now and keeps the result; [onStep] tells which part is running. */
    suspend fun run(job: JobPosting, onStep: (AnalysisStep) -> Unit) {
        val picked = resumeFor(job) ?: throw AnalysisFailure("برای تحلیل، اول یک رزومه اضافه کنید.")
        val profile = picked.resume.profile ?: throw AnalysisFailure("از روی رزومهٔ «${picked.resume.displayTitle}» هنوز پروفایل ساخته نشده.")
        if (!ai.config.value.hasKey) throw AnalysisFailure("کلید سرویس هوش مصنوعی وارد نشده.")
        onStep(AnalysisStep.ReadingAd)
        val detail = try {
            withTimeout(AD_TIMEOUT_MS) { jobs.detail(job).first().value }
        } catch (e: CancellationException) {
            if (e is kotlinx.coroutines.TimeoutCancellationException) throw AnalysisFailure(AD_FAILED, e) else throw e
        } catch (e: Exception) {
            throw AnalysisFailure(AD_FAILED, e)
        } ?: throw AnalysisFailure(AD_FAILED)
        onStep(AnalysisStep.ReadingReviews)
        val companyReviews = readReviews(job)
        val context = runCatching { withTimeoutOrNull(REVIEWS_TIMEOUT_MS) { insights(job) } }.getOrNull()
        val li = try { withTimeoutOrNull(LINKEDIN_TIMEOUT_MS) { linkedIn(job, profile.targetRole) } } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
        val sal = try { withTimeoutOrNull(SALARY_TIMEOUT_MS) { salaryBenchmark(job, profile.targetRole) } } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
        onStep(AnalysisStep.Thinking)
        analysis.analyze(profile, job, detail, companyReviews, context, picked, li?.payloadJson, sal, li)
    }

    /** Every review site's reviews of the company, cached copies first; a site that fails is skipped. */
    suspend fun readReviews(job: JobPosting): List<CompanyReview> {
        val company = job.company?.takeIf { it.isNotBlank() } ?: return emptyList()
        return coroutineScope {
            reviews.sources.map { source ->
                async {
                    runCatching {
                        withTimeoutOrNull(REVIEWS_TIMEOUT_MS) { reviews.reviews(source.id, company).first().value?.reviews }
                    }.getOrNull().orEmpty()
                }
            }.awaitAll().flatten().sortedByDescending { it.timestamp ?: 0L }
        }
    }

    private companion object {
        const val AD_TIMEOUT_MS = 60_000L
        const val REVIEWS_TIMEOUT_MS = 40_000L
        private const val LINKEDIN_TIMEOUT_MS = 90_000L
        private const val SALARY_TIMEOUT_MS = 12_000L
        const val AD_FAILED = "متن آگهی خوانده نشد. یک بار صفحهٔ آگهی را باز کنید و دوباره امتحان کنید."
    }
}
