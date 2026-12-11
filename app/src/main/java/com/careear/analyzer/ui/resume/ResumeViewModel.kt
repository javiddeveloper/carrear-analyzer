package com.careear.analyzer.ui.resume

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careear.analyzer.data.ai.AiSettings
import com.careear.analyzer.data.analysis.AnalysisRepository
import com.careear.analyzer.data.model.ResumeProfile
import com.careear.analyzer.data.model.StoredResume
import com.careear.analyzer.data.resume.ResumeStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ResumeWork { Importing, Profiling }

class ResumeViewModel(
    private val app: Application,
    private val store: ResumeStore,
    private val analysis: AnalysisRepository,
    private val ai: AiSettings,
) : ViewModel() {
    val resume: StateFlow<StoredResume?> = store.resume
    val aiConfig: StateFlow<AiSettings.Config> = ai.config
    /** Characters the model has written so far. */
    val progress: StateFlow<Int?> = analysis.progress

    private val _work = MutableStateFlow<ResumeWork?>(null)
    val work: StateFlow<ResumeWork?> = _work.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun import(uri: Uri) = run(ResumeWork.Importing) {
        store.import(uri, displayName(uri))
    }

    fun buildProfile() = run(ResumeWork.Profiling) {
        val r = store.resume.value ?: return@run
        val built = analysis.buildProfile(r.text)
        // Keep a target role the user already chose.
        val keep = r.profile?.targetRole?.takeIf { it.isNotBlank() }
        store.setProfile(if (keep != null) built.copy(targetRole = keep) else built)
    }

    fun saveProfile(profile: ResumeProfile) = run(null) { store.setProfile(profile) }

    fun delete() = run(null) { store.delete() }

    fun agreeToAi() = ai.setConsented()

    fun dismissError() { _error.value = null }

    private fun run(work: ResumeWork?, block: suspend () -> Unit) {
        _work.value = work
        _error.value = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("ResumeViewModel", "$work failed", e)
                _error.value = e.message ?: e.javaClass.simpleName
            } finally {
                _work.value = null
            }
        }
    }

    private fun displayName(uri: Uri): String = runCatching {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: "resume.pdf"
}
