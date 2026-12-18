package com.careear.analyzer.ui.resume

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careear.analyzer.data.ai.AiSettings
import com.careear.analyzer.data.analysis.AnalysisRepository
import com.careear.analyzer.data.model.ResumeProfile
import com.careear.analyzer.data.profiles.ProfileCategory
import com.careear.analyzer.data.resume.ResumeImporter
import com.careear.analyzer.data.resume.ResumeLibrary
import com.careear.analyzer.data.resume.ResumeStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ResumeWork { Importing, Saving, Profiling }

/** The résumé library: add (PDF or text), edit, choose the main one, and build profiles. */
class ResumeViewModel(
    private val store: ResumeStore,
    private val importer: ResumeImporter,
    private val analysis: AnalysisRepository,
    private val ai: AiSettings,
    private val linkedIn: com.careear.analyzer.data.linkedin.LinkedInSession? = null,
) : ViewModel() {
    val library: StateFlow<ResumeLibrary> = store.library
    val aiConfig: StateFlow<AiSettings.Config> = ai.config
    /** Characters the model has written so far. */
    val progress: StateFlow<Int?> = analysis.progress

    private val _work = MutableStateFlow<Pair<ResumeWork, String?>?>(null)
    /** What is running, and for which résumé id (null for a new one). */
    val work: StateFlow<Pair<ResumeWork, String?>?> = _work.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** Reads a PDF into a new résumé; [onDone] gets its id. */
    fun importPdf(uri: Uri, category: ProfileCategory, title: String, onDone: (String) -> Unit = {}) = run(ResumeWork.Importing, null) {
        onDone(importer.add(uri, category, title).id)
    }

    /** Reads the user's own LinkedIn profile into a new résumé; [onDone] gets its id. */
    fun importLinkedIn(category: ProfileCategory, title: String, onDone: (String) -> Unit = {}) = run(ResumeWork.Importing, null) {
        val li = linkedIn ?: error("لینکدین در دسترس نیست.")
        if (!li.isSignedIn()) throw com.careear.analyzer.data.linkedin.LinkedInLoginRequired()
        val p = li.myProfile()
        if (p.experience.isEmpty() && p.about.isNullOrBlank()) error("در پروفایل لینکدین‌تان سابقه یا «درباره» پیدا نشد.")
        onDone(store.addText(com.careear.analyzer.data.linkedin.LinkedInResume.text(p), category, title.ifBlank { "از لینکدین" }).id)
    }

    fun replacePdf(id: String, uri: Uri) = run(ResumeWork.Importing, id) { importer.replace(id, uri) }

    /** Saves pasted text as a new résumé, or as the new text of [id]; [onDone] gets the id. */
    fun saveText(id: String?, text: String, category: ProfileCategory, title: String, onDone: (String) -> Unit) = run(ResumeWork.Saving, id) {
        val saved = if (id == null) store.addText(text, category, title) else store.replaceText(id, text) ?: error("این رزومه دیگر وجود ندارد.")
        onDone(saved.id)
    }

    fun rename(id: String, title: String) = run(null, id) { store.rename(id, title) }
    fun setCategory(id: String, category: ProfileCategory) = run(null, id) { store.setCategory(id, category) }
    fun setPrimary(id: String) = run(null, id) { store.setPrimary(id) }
    fun delete(id: String) = run(null, id) { store.delete(id) }
    fun saveProfile(id: String, profile: ResumeProfile) = run(null, id) { store.setProfile(id, profile) }

    fun buildProfile(id: String) = run(ResumeWork.Profiling, id) {
        val r = store.get(id) ?: return@run
        val built = analysis.buildProfile(r.text, r.category)
        // Keep a target role the user already chose.
        val keep = r.profile?.targetRole?.takeIf { it.isNotBlank() }
        store.setProfile(id, if (keep != null) built.copy(targetRole = keep) else built)
    }

    fun agreeToAi() = ai.setConsented()

    fun dismissError() { _error.value = null }

    private fun run(work: ResumeWork?, id: String?, block: suspend () -> Unit) {
        _work.value = work?.let { it to id }
        _error.value = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("ResumeViewModel", "$work failed", e)
                _error.value = e.message ?: e.javaClass.simpleName
            } finally {
                _work.value = null
            }
        }
    }
}
