package com.careear.analyzer.data.knowledge

import com.careear.analyzer.data.profiles.ProfileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** Which ads an entry applies to: all of them, or one category's. */
@Serializable
enum class KnowledgeScope(val label: String) {
    All("همه"), Employment("استخدام"), Freelance("فریلنسی");

    fun covers(category: ProfileCategory) = this == All || name == category.name

    companion object {
        fun of(category: ProfileCategory) = if (category == ProfileCategory.Freelance) Freelance else Employment
    }
}

/** What an entry tells the AI. The order is the priority when the prompt runs out of room. */
@Serializable
enum class KnowledgeKind(val label: String, val hint: String, val english: String) {
    Rule("قانون", "کاری که هوش مصنوعی همیشه باید بکند یا هرگز نکند", "RULES (always follow)"),
    Criterion("معیار", "چیزی که برای انتخاب کار برایتان مهم است", "MY CRITERIA (weigh fit, chance and the decision by these)"),
    Tone("لحن", "متن‌هایی که برایتان نوشته می‌شود چطور باشد", "TONE OF VOICE (for any text written for me)"),
    Fact("دانستنی", "چیزی دربارهٔ شما که در رزومه نیست", "FACTS ABOUT ME (true, use where relevant; not in the résumé)"),
}

@Serializable
enum class KnowledgeOrigin { Manual, Interview }

@Serializable
data class KnowledgeEntry(
    val id: String,
    val scope: KnowledgeScope,
    val kind: KnowledgeKind,
    val text: String,
    val enabled: Boolean = true,
    val origin: KnowledgeOrigin = KnowledgeOrigin.Manual,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
)

/** Why an add or edit was refused, in words for the user. */
class KnowledgeException(message: String) : IllegalArgumentException(message)

/**
 * The user's knowledge base: criteria, tone and rules per category, sent with every AI request
 * (see [KnowledgePrompt]). Kept in one JSON file; no Android dependency, so it is unit-tested.
 */
class KnowledgeStore(
    private val file: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val ser = ListSerializer(KnowledgeEntry.serializer())
    private val lock = Mutex()

    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<KnowledgeEntry>> = _entries.asStateFlow()

    fun forScope(scope: KnowledgeScope) = _entries.value.filter { it.scope == scope }

    /** Adds one entry; refuses empty, too long, a duplicate in the same scope, or a full scope. */
    suspend fun add(scope: KnowledgeScope, kind: KnowledgeKind, text: String, origin: KnowledgeOrigin = KnowledgeOrigin.Manual): KnowledgeEntry =
        addAll(listOf(Draft(scope, kind, text)), origin).added.firstOrNull()
            ?: throw KnowledgeException("این مورد همین حالا در پایگاه دانش هست.")

    data class Draft(val scope: KnowledgeScope, val kind: KnowledgeKind, val text: String)
    data class AddResult(val added: List<KnowledgeEntry>, val skipped: Int)

    /**
     * Adds several at once (the interview's confirmed suggestions): duplicates of each other or
     * of saved entries are skipped, not errors. Too-long text is refused before anything is saved.
     */
    suspend fun addAll(drafts: List<Draft>, origin: KnowledgeOrigin): AddResult = edit { list ->
        val now = clock()
        val added = mutableListOf<KnowledgeEntry>()
        var skipped = 0
        var next = list
        drafts.forEach { d ->
            val text = clean(d.text)
            if (key(text).isEmpty()) { skipped++; return@forEach }
            if (text.length > MAX_CHARS) throw KnowledgeException("هر مورد حداکثر ${MAX_CHARS} نویسه است؛ کوتاه‌ترش کنید.")
            if (next.any { it.scope == d.scope && same(it.text, text) }) { skipped++; return@forEach }
            if (next.count { it.scope == d.scope } >= MAX_PER_SCOPE) throw KnowledgeException("در «${d.scope.label}» حداکثر $MAX_PER_SCOPE مورد جا می‌شود؛ چند مورد قدیمی را پاک کنید.")
            val e = KnowledgeEntry(newId(next, now), d.scope, d.kind, text, true, origin, now, now)
            next = next + e
            added += e
        }
        next to AddResult(added, skipped)
    }

    suspend fun update(id: String, kind: KnowledgeKind, text: String, scope: KnowledgeScope? = null): KnowledgeEntry = edit { list ->
        val old = list.firstOrNull { it.id == id } ?: throw KnowledgeException("این مورد دیگر وجود ندارد.")
        val clean = clean(text)
        if (key(clean).isEmpty()) throw KnowledgeException("متن خالی است.")
        if (clean.length > MAX_CHARS) throw KnowledgeException("هر مورد حداکثر ${MAX_CHARS} نویسه است؛ کوتاه‌ترش کنید.")
        val target = scope ?: old.scope
        if (list.any { it.id != id && it.scope == target && same(it.text, clean) }) throw KnowledgeException("این مورد همین حالا در پایگاه دانش هست.")
        if (target != old.scope && list.count { it.scope == target } >= MAX_PER_SCOPE) throw KnowledgeException("در «${target.label}» جای خالی نیست.")
        val e = old.copy(kind = kind, text = clean, scope = target, updatedAt = clock())
        list.map { if (it.id == id) e else it } to e
    }

    suspend fun setEnabled(id: String, enabled: Boolean) = edit { list ->
        list.map { if (it.id == id) it.copy(enabled = enabled, updatedAt = clock()) else it } to Unit
    }

    suspend fun delete(id: String) = edit { list -> list.filterNot { it.id == id } to Unit }

    private suspend fun <T> edit(change: (List<KnowledgeEntry>) -> Pair<List<KnowledgeEntry>, T>): T = withContext(Dispatchers.IO) {
        lock.withLock {
            val (next, result) = change(_entries.value)
            if (next != _entries.value) write(next)
            result
        }
    }

    private fun newId(list: List<KnowledgeEntry>, now: Long): String {
        var n = 0
        while (list.any { it.id == "k$now-$n" }) n++
        return "k$now-$n"
    }

    private fun load(): List<KnowledgeEntry> {
        if (!file.exists()) return emptyList()
        return runCatching { json.decodeFromString(ser, file.readText()) }.getOrElse {
            file.renameTo(File(file.parentFile, "knowledge.broken-${clock()}.json"))
            emptyList()
        }.filter { key(it.text).isNotEmpty() }.distinctBy { it.id }
    }

    private fun write(list: List<KnowledgeEntry>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json.encodeToString(ser, list))
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        _entries.value = list
    }

    companion object {
        /** One entry is a sentence or two; the prompt has a budget for all of them. */
        const val MAX_CHARS = 300
        const val MAX_PER_SCOPE = 60

        private val SPACES = Regex("\\s+")

        /** One line, trimmed, with Arabic letters and digits made Persian-standard. */
        fun clean(text: String): String = text
            .replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک')
            .replace(SPACES, " ").trim()

        /** Whether two texts say the same thing, ignoring spacing, half-spaces, punctuation and case. */
        fun same(a: String, b: String) = key(a) == key(b)

        internal fun key(text: String) = clean(text).lowercase()
            .replace("‌", "").replace(Regex("[\\s\\p{P}]"), "")
            .map { c -> if (c in '۰'..'۹') '0' + (c - '۰') else if (c in '٠'..'٩') '0' + (c - '٠') else c }
            .joinToString("")
    }
}
