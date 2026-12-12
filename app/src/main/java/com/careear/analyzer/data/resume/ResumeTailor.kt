package com.careear.analyzer.data.resume

import android.content.Context
import com.careear.analyzer.data.ai.AiClient
import com.careear.analyzer.data.ai.AiException
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPosting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** One change to the résumé for one ad: where, what, and why the ad wants it. */
@Serializable
data class TailorItem(
    /** «خلاصه», «سوابق کاری», «مهارت‌ها», «پروژه‌ها», «تحصیلات», «عنوان». */
    val section: String,
    /** add, edit, move, remove */
    val action: String,
    /** The text to put there, ready to paste. */
    val text: String,
    /** The line of the ad this answers. */
    val why: String = "",
    /** For edit/move: the résumé line it replaces or moves. */
    val current: String? = null,
)

@Serializable
data class TailoredResume(
    val key: String,
    val job: JobPosting,
    /** A title line for the top of the résumé, fitted to the ad. */
    val headline: String = "",
    val items: List<TailorItem> = emptyList(),
    /** Ad keywords missing from the résumé, worth using where true. */
    val keywords: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
)

/** «رزومه برای این آگهی»: what to put where in the résumé for one ad. Kept per ad. */
class ResumeTailor(context: Context, private val ai: AiClient) {
    private val file = File(context.filesDir, "tailored.json")
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false; encodeDefaults = true }
    private val ser = ListSerializer(TailoredResume.serializer())
    private val _all = MutableStateFlow(runCatching { json.decodeFromString(ser, file.readText()) }.getOrDefault(emptyList()))
    val all: StateFlow<List<TailoredResume>> = _all.asStateFlow()

    fun get(job: JobPosting) = _all.value.firstOrNull { it.key == "${job.siteId}:${job.id}" }

    suspend fun tailor(resumeText: String, job: JobPosting, detail: JobDetail): TailoredResume {
        val user = buildString {
            appendLine("RÉSUMÉ:"); appendLine(resumeText.take(9_000)); appendLine()
            appendLine("AD: ${detail.title} — ${detail.company ?: job.company.orEmpty()}")
            detail.facts.forEach { appendLine("${it.label}: ${it.value}") }
            detail.adSections.forEach { appendLine("${it.title}:\n${it.body.take(3_000)}") }
        }
        val answer = ai.chatJson(SYSTEM, user, maxTokens = 1_800)
        val parsed = runCatching { json.decodeFromString(Answer.serializer(), answer.json) }
            .getOrElse { throw AiException("پاسخ مدل با قالب خواسته‌شده جور نبود.") }
        val r = TailoredResume("${job.siteId}:${job.id}", job, parsed.headline, parsed.items.take(12), parsed.keywords.take(12))
        withContext(Dispatchers.IO) {
            _all.value = (listOf(r) + _all.value.filterNot { it.key == r.key }).take(100)
            file.writeText(json.encodeToString(ser, _all.value))
        }
        return r
    }

    @Serializable
    private data class Answer(val headline: String = "", val items: List<TailorItem> = emptyList(), val keywords: List<String> = emptyList())

    private companion object {
        val SYSTEM = """
            You tailor a Persian résumé to one job ad. Never invent experience: only reword, reorder,
            surface or drop what the résumé already shows, and point out true gaps as things to add
            only if the candidate really has them. Answer ONLY with JSON:
            {"headline": one Persian title line for the top of the résumé matching the ad,
             "items": [ up to 10, most important first:
               {"section": one of «عنوان»، «خلاصه»، «سوابق کاری»، «مهارت‌ها»، «پروژه‌ها»، «تحصیلات»، «دوره‌ها»,
                "action": "add" | "edit" | "move" | "remove",
                "text": the exact Persian text to put there (ready to paste; for remove, what to drop),
                "current": for edit/move, the résumé text it changes, else null,
                "why": short Persian reason quoting the ad's requirement} ],
             "keywords": ad keywords (skills/tools) missing from the résumé}
        """.trimIndent()
    }
}
