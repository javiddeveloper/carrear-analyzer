package com.careear.analyzer.ui.analysis

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.careear.analyzer.data.JobRepository
import com.careear.analyzer.data.ai.AiSettings
import com.careear.analyzer.data.analysis.AnalysisRepository
import com.careear.analyzer.data.analysis.AnalysisStore
import com.careear.analyzer.data.model.CompanyReview
import com.careear.analyzer.data.model.SavedAnalysis
import com.careear.analyzer.data.model.StoredResume
import com.careear.analyzer.data.resume.ResumeStore
import com.careear.analyzer.data.reviews.ReviewRepository
import com.careear.analyzer.ui.JobAnalysisRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

enum class AnalysisStep { ReadingAd, ReadingReviews, Thinking }

class JobAnalysisViewModel(
    savedStateHandle: SavedStateHandle,
    private val jobs: JobRepository,
    private val reviews: ReviewRepository,
    private val resumes: ResumeStore,
    private val analysis: AnalysisRepository,
    store: AnalysisStore,
    private val ai: AiSettings,
) : ViewModel() {
    val job = savedStateHandle.toRoute<JobAnalysisRoute>().job

    val saved: StateFlow<SavedAnalysis?> = store.all.map { all -> all.firstOrNull { it.key == "${job.siteId}:${job.id}" } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, store.get(job.siteId, job.id))
    val resume: StateFlow<StoredResume?> = resumes.resume
    val aiConfig: StateFlow<AiSettings.Config> = ai.config
    val progress: StateFlow<Int?> = analysis.progress

    private val _step = MutableStateFlow<AnalysisStep?>(null)
    val step: StateFlow<AnalysisStep?> = _step.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var running: Job? = null

    /** Whether the analysis can run now; else the screen says what is missing. */
    val ready get() = resumes.resume.value?.profile != null && ai.config.value.hasKey && ai.config.value.consented

    private val _fullTexts = MutableStateFlow<Map<String, String>>(emptyMap())
    /** Whole review texts by link, for analyses saved when only an excerpt was kept. */
    val fullTexts: StateFlow<Map<String, String>> = _fullTexts.asStateFlow()

    init {
        // Opened from the ad's «تحلیل» button: start right away the first time.
        if (saved.value == null && ready) run()
        if (saved.value?.reviews?.any { it.body.isBlank() && it.url != null } == true) viewModelScope.launch {
            _fullTexts.value = readReviews().mapNotNull { r -> r.url?.let { it to r.body.trim() } }.toMap()
        }
    }

    fun agreeToAi() = ai.setConsented()

    fun run() {
        val profile = resumes.resume.value?.profile ?: return
        if (running?.isActive == true) return
        _error.value = null
        running = viewModelScope.launch {
            try {
                _step.value = AnalysisStep.ReadingAd
                val detail = withTimeout(AD_TIMEOUT_MS) { jobs.detail(job).first().value }
                _step.value = AnalysisStep.ReadingReviews
                val companyReviews = readReviews()
                _step.value = AnalysisStep.Thinking
                analysis.analyze(profile, job, detail, companyReviews)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("JobAnalysis", "failed at ${_step.value}", e)
                _error.value = when (_step.value) {
                    AnalysisStep.ReadingAd -> "متن آگهی خوانده نشد. یک بار صفحهٔ آگهی را باز کنید و دوباره امتحان کنید."
                    else -> e.message ?: e.javaClass.simpleName
                }
            } finally {
                _step.value = null
            }
        }
    }

    /** Every review site's reviews of the company, cached copies first; a site that fails is skipped. */
    private suspend fun readReviews(): List<CompanyReview> {
        val company = job.company?.takeIf { it.isNotBlank() } ?: return emptyList()
        return kotlinx.coroutines.coroutineScope {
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
    }
}
