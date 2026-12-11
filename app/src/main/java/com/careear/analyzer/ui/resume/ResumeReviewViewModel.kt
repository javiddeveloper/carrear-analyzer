package com.careear.analyzer.ui.resume

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careear.analyzer.data.ai.AiSettings
import com.careear.analyzer.data.analysis.AnalysisRepository
import com.careear.analyzer.data.analysis.AnalysisStore
import com.careear.analyzer.data.model.SavedAnalysis
import com.careear.analyzer.data.model.StoredResume
import com.careear.analyzer.data.resume.ResumeStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ResumeReviewViewModel(
    private val store: ResumeStore,
    private val analysis: AnalysisRepository,
    private val analyses: AnalysisStore,
    private val ai: AiSettings,
) : ViewModel() {
    val resume: StateFlow<StoredResume?> = store.resume
    val aiConfig: StateFlow<AiSettings.Config> = ai.config
    val progress: StateFlow<Int?> = analysis.progress

    /** Analyses saved for the target role since the review was made; worth a fresh review when above zero. */
    val newAnalyses: StateFlow<Int> = combine(store.resume, analyses.all) { r, all ->
        val review = r?.review ?: return@combine 0
        (relevant(r, all).count { it.analysis.score >= 35 } - review.analysesUsed).coerceAtLeast(0)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    val ready get() = store.resume.value != null && ai.config.value.hasKey && ai.config.value.consented

    init {
        // The first visit starts the review; later visits show the saved one.
        if (store.resume.value?.review == null && ready) run()
    }

    fun agreeToAi() = ai.setConsented()

    fun run() {
        val r = store.resume.value ?: return
        if (_running.value) return
        _running.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                val targetRole = r.profile?.targetRole.orEmpty()
                store.setReview(analysis.reviewResume(r.text, targetRole, relevant(r, analyses.all.value)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("ResumeReview", "failed", e)
                _error.value = e.message ?: e.javaClass.simpleName
            } finally {
                _running.value = false
            }
        }
    }

    /** Analyses made for the résumé's current target role; others measured a different goal. */
    private fun relevant(r: StoredResume, all: List<SavedAnalysis>): List<SavedAnalysis> {
        val role = r.profile?.targetRole?.trim().orEmpty()
        return if (role.isEmpty()) all else all.filter { it.targetRole.trim().equals(role, ignoreCase = true) }
    }
}
