package com.careear.analyzer.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.careear.analyzer.data.JobRepository
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.cache.Loaded
import com.careear.analyzer.data.model.CompanyReview
import com.careear.analyzer.data.model.CompanyReviews
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.model.ReviewSource
import com.careear.analyzer.data.reviews.ReviewRepository
import com.careear.analyzer.ui.JobDetailRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailState(
    val detail: JobDetail? = null,
    val loading: Boolean = true,
    val error: String? = null,
    /** True while the ad's site waits for the user to pass a security check. */
    val needsVerification: Boolean = false,
)

enum class ReviewStatus { Loading, Found, NotFound, Error, NoCompany }

data class SourceReviews(
    val source: ReviewSource,
    val status: ReviewStatus,
    val data: CompanyReviews? = null,
    val error: String? = null,
    /** Showing the cached copy while refreshing. */
    val refreshing: Boolean = false,
)

data class ReviewsState(val sources: List<SourceReviews>) {
    /** Reviews from every site together, newest first. */
    val merged: List<CompanyReview> get() =
        sources.flatMap { it.data?.reviews.orEmpty() }.sortedByDescending { it.timestamp ?: 0L }
    val loading get() = sources.any { it.status == ReviewStatus.Loading || it.refreshing }

    /** Sites that have this company. */
    val found get() = sources.filter { it.data != null }

    /** All sites' ratings together, weighted by how many reviews each has. */
    val overallRating: Float? get() {
        val rated = found.mapNotNull { s -> s.data?.rating?.let { it to s.data.reviewCount.coerceAtLeast(1) } }
        if (rated.isEmpty()) return null
        return rated.sumOf { (r, n) -> (r * n).toDouble() }.toFloat() / rated.sumOf { it.second }
    }

    val totalCount get() = found.sumOf { it.data?.reviewCount ?: 0 }
}

class JobDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val jobs: JobRepository,
    private val reviewRepo: ReviewRepository,
    analyses: com.careear.analyzer.data.analysis.AnalysisStore,
) : ViewModel() {

    val job: JobPosting = savedStateHandle.toRoute<JobDetailRoute>().job

    /** Whether this ad was analysed before; its report then opens without a new request. */
    val analysed: StateFlow<Boolean> = analyses.all.map { all -> all.any { it.key == "${job.siteId}:${job.id}" } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, analyses.get(job.siteId, job.id) != null)
    /** This ad's saved analysis, shown in its own tab. */
    val analysis: StateFlow<com.careear.analyzer.data.model.SavedAnalysis?> = analyses.all.map { all -> all.firstOrNull { it.key == "${job.siteId}:${job.id}" } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, analyses.get(job.siteId, job.id))
    val site = JobSites.all.first { it.id == job.siteId }

    private val _detail = MutableStateFlow(DetailState())
    val detail: StateFlow<DetailState> = combine(_detail, jobs.sitesNeedingVerification) { d, verifying ->
        d.copy(needsVerification = d.loading && job.siteId in verifying)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailState())

    private val reviewsLoader = CompanyReviewsLoader(reviewRepo, job.company, viewModelScope)
    val reviews: StateFlow<ReviewsState> = reviewsLoader.reviews

    private var detailJob: Job? = null

    init {
        loadDetail()
    }

    fun loadDetail() {
        detailJob?.cancel()
        _detail.update { it.copy(loading = true, error = null) }
        detailJob = viewModelScope.launch {
            try {
                jobs.detail(job).collect { loaded ->
                    _detail.update { it.copy(detail = loaded.value, loading = loaded is Loaded.Cached) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _detail.update { it.copy(loading = false, error = e.message ?: "خطای ناشناخته") }
            }
        }
    }

    fun refreshReviews() = reviewsLoader.refresh()

    fun cancelDetail() {
        detailJob?.cancel()
        _detail.update { it.copy(loading = false, error = "بارگذاری لغو شد") }
    }

    fun loadReviews(sourceId: String) = reviewsLoader.load(sourceId)
}

/**
 * Employee reviews of one company from every review site, loaded side by side: the ad page and
 * the company page show the same thing. [company] may be "نام فارسی | English Name"; each part is tried.
 */
class CompanyReviewsLoader(
    private val reviewRepo: ReviewRepository,
    private val company: String?,
    private val scope: kotlinx.coroutines.CoroutineScope,
) {
    private val _reviews = MutableStateFlow(
        ReviewsState(reviewRepo.sources.map { SourceReviews(it, ReviewStatus.Loading) })
    )
    val reviews: StateFlow<ReviewsState> = _reviews
    private val jobs = mutableMapOf<String, Job>()

    init { refresh() }

    fun refresh() = reviewRepo.sources.forEach { load(it.id) }

    fun load(sourceId: String) {
        val company = company?.takeIf { it.isNotBlank() }
        if (company == null) {
            setSource(sourceId) { it.copy(status = ReviewStatus.NoCompany) }
            return
        }
        jobs.remove(sourceId)?.cancel()
        setSource(sourceId) { it.copy(status = if (it.data != null) it.status else ReviewStatus.Loading, error = null, refreshing = it.data != null) }
        jobs[sourceId] = scope.launch {
            try {
                reviewRepo.reviews(sourceId, company).collect { loaded ->
                    setSource(sourceId) {
                        it.copy(
                            status = if (loaded.value == null) ReviewStatus.NotFound else ReviewStatus.Found,
                            data = loaded.value,
                            refreshing = loaded is Loaded.Cached,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setSource(sourceId) {
                    // Keep showing cached reviews if there are any.
                    it.copy(status = if (it.data != null) it.status else ReviewStatus.Error, refreshing = false, error = e.message ?: "خطا")
                }
            }
        }
    }

    private fun setSource(sourceId: String, f: (SourceReviews) -> SourceReviews) = _reviews.update { st ->
        st.copy(sources = st.sources.map { if (it.source.id == sourceId) f(it) else it })
    }
}
