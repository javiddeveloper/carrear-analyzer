package com.careear.analyzer.data.shelf

import android.content.Context
import com.careear.analyzer.data.model.JobPosting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Narrows a site's results without another search. Empty sets mean "any". */
@Serializable
data class JobFilter(
    val cities: Set<String> = emptySet(),
    val kinds: Set<String> = emptySet(),
    val salaryOnly: Boolean = false,
) {
    val count get() = cities.size + kinds.size + (if (salaryOnly) 1 else 0)
    val isEmpty get() = count == 0

    fun matches(job: JobPosting): Boolean {
        val text = JobFacts.text(job)
        return (cities.isEmpty() || JobFacts.city(text) in cities) &&
            (kinds.isEmpty() || kinds.any { JobFacts.hasKind(text, it) }) &&
            (!salaryOnly || JobFacts.hasSalary(text))
    }
}

/** What can be read off a result card without opening the ad. */
object JobFacts {
    val CITIES = listOf(
        "تهران", "کرج", "اصفهان", "مشهد", "شیراز", "تبریز", "قم", "اهواز", "رشت", "کرمان", "یزد", "ارومیه",
        "همدان", "قزوین", "ساری", "اراک", "زنجان", "کرمانشاه", "بندرعباس", "گرگان", "سمنان", "بوشهر", "اردبیل",
        "سنندج", "خرم‌آباد", "کیش", "بابل", "آمل", "کاشان", "شهریار", "پردیس", "اسلامشهر",
    )
    /** Contract kinds and the words sites use for them. */
    val KINDS = linkedMapOf(
        "تمام‌وقت" to Regex("تمام\\s*‌?\\s*وقت|full[- ]?time", RegexOption.IGNORE_CASE),
        "پاره‌وقت" to Regex("پاره\\s*‌?\\s*وقت|part[- ]?time", RegexOption.IGNORE_CASE),
        "دورکاری" to Regex("دور\\s*‌?\\s*کار|remote", RegexOption.IGNORE_CASE),
        "پروژه‌ای" to Regex("پروژه\\s*‌?\\s*ای|قراردادی|project", RegexOption.IGNORE_CASE),
        "کارآموزی" to Regex("کارآموز|intern", RegexOption.IGNORE_CASE),
    )
    private val SALARY = Regex("""تومان|میلیون|ریال|\d{2,}\s*-\s*\d{2,}""")
    private val VAGUE_SALARY = Regex("توافقی|برای مشاهده")

    fun text(job: JobPosting) = (job.details + job.title).joinToString(" ").replace('ي', 'ی').replace('ك', 'ک')
    fun city(text: String): String? = CITIES.firstOrNull { text.contains(it) }
    fun hasKind(text: String, kind: String) = KINDS[kind]?.containsMatchIn(text) == true
    fun hasSalary(text: String) = SALARY.containsMatchIn(text) && !VAGUE_SALARY.containsMatchIn(text.substringAfter("حقوق", text).take(40))
}

/**
 * The user's own marks on ads, and the choices lists should remember after the app is closed:
 * saved ads (kept whole, so they can be listed without a search), hidden ads, the search filter,
 * each list's sort order and each screen's open tab.
 */
class JobShelf(context: Context) {
    private val prefs = context.getSharedPreferences("shelf", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val jobsSerializer = ListSerializer(JobPosting.serializer())

    private val _saved = MutableStateFlow(read("saved", jobsSerializer) ?: emptyList())
    /** Saved ads, the latest saved first. */
    val saved: StateFlow<List<JobPosting>> = _saved.asStateFlow()

    private val _hidden = MutableStateFlow(prefs.getStringSet("hidden", emptySet())!!.toSet())
    /** "siteId:jobId" of ads the user doesn't want to see again. */
    val hidden: StateFlow<Set<String>> = _hidden.asStateFlow()

    private val _hiddenJobs = MutableStateFlow(read("hidden_jobs", jobsSerializer) ?: emptyList())
    /** The hidden ads themselves, the latest hidden first, so they can be listed and brought back. */
    val hiddenJobs: StateFlow<List<JobPosting>> = _hiddenJobs.asStateFlow()

    private val _filter = MutableStateFlow(read("filter", JobFilter.serializer()) ?: JobFilter())
    val filter: StateFlow<JobFilter> = _filter.asStateFlow()

    private val _theme = MutableStateFlow(prefs.getString("theme", "System") ?: "System")
    /** The user's theme choice by name: System, Light or Dark. */
    val theme: StateFlow<String> = _theme.asStateFlow()
    fun setTheme(name: String) { _theme.value = name; prefs.edit().putString("theme", name).apply() }

    fun isSaved(job: JobPosting) = _saved.value.any { it.key == job.key }

    private val _recent = MutableStateFlow(read("recent", jobsSerializer) ?: emptyList())
    /** Ads opened lately, the latest first. */
    val recent: StateFlow<List<JobPosting>> = _recent.asStateFlow()

    fun markViewed(job: JobPosting) {
        _recent.value = (listOf(job) + _recent.value.filterNot { it.key == job.key }).take(MAX_RECENT)
        write("recent", jobsSerializer, _recent.value)
    }

    fun clearRecent() {
        _recent.value = emptyList()
        write("recent", jobsSerializer, emptyList())
    }

    fun toggleSaved(job: JobPosting) {
        _saved.value = if (isSaved(job)) _saved.value.filterNot { it.key == job.key } else listOf(job) + _saved.value
        write("saved", jobsSerializer, _saved.value)
    }

    /** Saves [job] if it isn't saved yet; never takes a mark away (a notification button can be tapped twice). */
    fun save(job: JobPosting) {
        if (!isSaved(job)) toggleSaved(job)
    }

    fun hide(job: JobPosting) {
        setHidden(_hidden.value + job.key)
        setHiddenJobs((listOf(job) + _hiddenJobs.value.filterNot { it.key == job.key }).take(MAX_HIDDEN_JOBS))
    }

    fun unhide(job: JobPosting) {
        setHidden(_hidden.value - job.key)
        setHiddenJobs(_hiddenJobs.value.filterNot { it.key == job.key })
    }

    fun unhideAll() {
        setHidden(emptySet())
        setHiddenJobs(emptyList())
    }

    private fun setHiddenJobs(jobs: List<JobPosting>) {
        _hiddenJobs.value = jobs
        write("hidden_jobs", jobsSerializer, jobs)
    }

    private fun setHidden(keys: Set<String>) {
        _hidden.value = keys
        // Only the latest few thousand: old results don't come back anyway.
        prefs.edit().putStringSet("hidden", keys.toList().takeLast(MAX_HIDDEN).toSet()).apply()
    }

    fun setFilter(filter: JobFilter) {
        _filter.value = filter
        write("filter", JobFilter.serializer(), filter)
    }

    /** A remembered choice, such as a list's sort order or a screen's open tab, by name. */
    fun choice(name: String): String? = prefs.getString("choice:$name", null)
    fun setChoice(name: String, value: String) = prefs.edit().putString("choice:$name", value).apply()

    private fun <T> read(key: String, serializer: kotlinx.serialization.KSerializer<T>): T? =
        prefs.getString(key, null)?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }

    private fun <T> write(key: String, serializer: kotlinx.serialization.KSerializer<T>, value: T) =
        prefs.edit().putString(key, json.encodeToString(serializer, value)).apply()

    private companion object {
        const val MAX_HIDDEN = 3000
        const val MAX_HIDDEN_JOBS = 500
        const val MAX_RECENT = 60
    }
}

/** "siteId:jobId", the same everywhere in the app. */
val JobPosting.key get() = "$siteId:$id"
