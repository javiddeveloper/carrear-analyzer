package com.careear.analyzer.ui.analysis

import com.careear.analyzer.data.analysis.AnalysisStep
import com.careear.analyzer.data.analysis.AnalysisRunner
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


class JobAnalysisViewModel(
    savedStateHandle: SavedStateHandle,
    private val runner: AnalysisRunner,
    private val resumes: ResumeStore,
    analysis: AnalysisRepository,
    private val store: AnalysisStore,
    private val ai: AiSettings,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<JobAnalysisRoute>()
    val job = route.job

    val saved: StateFlow<SavedAnalysis?> = store.all.map { all -> all.firstOrNull { it.key == "${job.siteId}:${job.id}" } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, store.get(job.siteId, job.id))
    /** The résumé this ad is analysed with (picked for it, or its category's main one). */
    val resume: StateFlow<StoredResume?> = resumes.library.map { runner.resumeFor(job)?.resume }
        .stateIn(viewModelScope, SharingStarted.Eagerly, runner.resumeFor(job)?.resume)
    val aiConfig: StateFlow<AiSettings.Config> = ai.config
    val progress: StateFlow<Int?> = analysis.progress

    private val _step = MutableStateFlow<AnalysisStep?>(null)
    val step: StateFlow<AnalysisStep?> = _step.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var running: Job? = null

    /** Deletes this ad's saved analysis, then [onDone] (to leave the screen). */
    fun delete(onDone: () -> Unit) {
        val key = saved.value?.key ?: return onDone()
        viewModelScope.launch { store.remove(key); onDone() }
    }

    private val _fullTexts = MutableStateFlow<Map<String, String>>(emptyMap())
    /** Whole review texts by link, for analyses saved when only an excerpt was kept. */
    val fullTexts: StateFlow<Map<String, String>> = _fullTexts.asStateFlow()

    init {
        // Opened from the ad's «تحلیل» button: start right away the first time; «تحلیل مجدد» asked
        // for a fresh one (only once, not again after the phone turns).
        val rerunAsked = route.rerun && savedStateHandle.get<Boolean>(RERUN_DONE) != true
        if ((saved.value == null || rerunAsked) && runner.ready(job)) { savedStateHandle[RERUN_DONE] = true; run() }
        if (saved.value?.reviews?.any { it.body.isBlank() && it.url != null } == true) viewModelScope.launch {
            _fullTexts.value = runner.readReviews(job).mapNotNull { r -> r.url?.let { it to r.body.trim() } }.toMap()
        }
    }

    fun agreeToAi() = ai.setConsented()

    fun run() {
        if (running?.isActive == true) return
        _error.value = null
        running = viewModelScope.launch {
            try {
                runner.run(job) { _step.value = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("JobAnalysis", "failed at ${_step.value}", e)
                _error.value = e.message ?: e.javaClass.simpleName
            } finally {
                _step.value = null
            }
        }
    }

    private companion object {
        const val RERUN_DONE = "rerunDone"
    }
}
