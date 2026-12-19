package com.careear.analyzer.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careear.analyzer.data.ai.AiSettings
import com.careear.analyzer.data.knowledge.KnowledgeEntry
import com.careear.analyzer.data.knowledge.KnowledgeInterview
import com.careear.analyzer.data.knowledge.KnowledgeKind
import com.careear.analyzer.data.knowledge.KnowledgeOrigin
import com.careear.analyzer.data.knowledge.KnowledgeScope
import com.careear.analyzer.data.knowledge.KnowledgeStore
import com.careear.analyzer.data.profiles.ProfileCategory
import com.careear.analyzer.data.resume.ResumeStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Where «پرسش و پاسخ» is: questions → answers → suggestions to tick → saved. */
data class InterviewUi(
    val step: Step = Step.Start,
    val questions: List<KnowledgeInterview.Question> = emptyList(),
    val answers: List<String> = emptyList(),
    val proposals: List<KnowledgeInterview.Proposal> = emptyList(),
    val selected: Set<Int> = emptySet(),
    val edits: Map<Int, String> = emptyMap(),
    val added: Int = 0,
    val skipped: Int = 0,
    val error: String? = null,
) {
    enum class Step { Start, LoadingQuestions, Answering, LoadingProposals, Reviewing, Done }

    val answeredCount get() = answers.count { KnowledgeStore.key(it).isNotEmpty() }
}

class KnowledgeViewModel(
    private val store: KnowledgeStore,
    private val interview: KnowledgeInterview,
    private val resumes: ResumeStore,
    private val ai: AiSettings,
) : ViewModel() {
    val entries: StateFlow<List<KnowledgeEntry>> = store.entries
    val aiConfig: StateFlow<AiSettings.Config> = ai.config

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    fun dismissError() { _error.value = null }

    /** Runs an edit; [onDone] only when it was saved (a dialog closes then, and stays open on an error). */
    private fun edit(onDone: () -> Unit = {}, block: suspend () -> Unit) = viewModelScope.launch {
        try { block(); onDone() } catch (e: CancellationException) { throw e } catch (e: Exception) { _error.value = e.message ?: "ذخیره نشد" }
    }

    fun add(scope: KnowledgeScope, kind: KnowledgeKind, text: String, onDone: () -> Unit) = edit(onDone) { store.add(scope, kind, text) }
    fun update(id: String, kind: KnowledgeKind, text: String, onDone: () -> Unit) = edit(onDone) { store.update(id, kind, text) }
    fun setEnabled(id: String, on: Boolean) = edit { store.setEnabled(id, on) }
    fun delete(id: String) = edit { store.delete(id) }

    // ---- interview ----

    private val _interview = MutableStateFlow(InterviewUi())
    val interviewState: StateFlow<InterviewUi> = _interview.asStateFlow()
    private var running: Job? = null

    fun agreeToAi() = ai.setConsented()

    fun askQuestions(scope: KnowledgeScope) {
        if (running?.isActive == true) return
        _interview.value = InterviewUi(step = InterviewUi.Step.LoadingQuestions)
        running = viewModelScope.launch {
            try {
                val category = if (scope == KnowledgeScope.Freelance) ProfileCategory.Freelance else ProfileCategory.Employment
                val about = KnowledgeInterview.about(resumes.pick(category)?.resume?.profile)
                val qs = interview.questions(scope, store.entries.value.filter { it.scope == scope || it.scope == KnowledgeScope.All }, about)
                _interview.value = InterviewUi(step = InterviewUi.Step.Answering, questions = qs, answers = qs.map { "" })
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                _interview.value = InterviewUi(step = InterviewUi.Step.Start, error = e.message ?: "سؤال‌ها ساخته نشد")
            }
        }
    }

    fun answer(index: Int, text: String) = _interview.update { s ->
        if (index !in s.answers.indices) s else s.copy(answers = s.answers.toMutableList().also { it[index] = text })
    }

    fun makeProposals(scope: KnowledgeScope) {
        val s = _interview.value
        if (running?.isActive == true || s.step != InterviewUi.Step.Answering) return
        _interview.value = s.copy(step = InterviewUi.Step.LoadingProposals, error = null)
        running = viewModelScope.launch {
            try {
                val ps = interview.proposals(scope, s.questions.zip(s.answers), store.entries.value)
                _interview.update { it.copy(step = InterviewUi.Step.Reviewing, proposals = ps, selected = ps.indices.toSet(), edits = emptyMap()) }
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                // Back to the answers, which are kept.
                _interview.update { it.copy(step = InterviewUi.Step.Answering, error = e.message ?: "پیشنهادی ساخته نشد") }
            }
        }
    }

    fun toggle(index: Int) = _interview.update { s -> s.copy(selected = if (index in s.selected) s.selected - index else s.selected + index) }

    fun editProposal(index: Int, text: String) = _interview.update { s -> s.copy(edits = s.edits + (index to text)) }

    fun backToAnswers() = _interview.update { it.copy(step = InterviewUi.Step.Answering, error = null) }

    /** Saves only what the user ticked, with their edits. */
    fun confirm() {
        val s = _interview.value
        if (s.step != InterviewUi.Step.Reviewing) return
        val drafts = KnowledgeInterview.drafts(s.proposals, s.selected, s.edits)
        viewModelScope.launch {
            try {
                val r = store.addAll(drafts, KnowledgeOrigin.Interview)
                _interview.update { it.copy(step = InterviewUi.Step.Done, added = r.added.size, skipped = r.skipped, error = null) }
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                _interview.update { it.copy(error = e.message ?: "ذخیره نشد") }
            }
        }
    }

    fun resetInterview() { running?.cancel(); _interview.value = InterviewUi() }

    fun dismissInterviewError() = _interview.update { it.copy(error = null) }
}
