package com.careear.analyzer.data.resume

import com.careear.analyzer.data.model.ResumeProfile
import com.careear.analyzer.data.model.ResumeReview
import com.careear.analyzer.data.model.ResumeSource
import com.careear.analyzer.data.model.StoredResume
import com.careear.analyzer.data.profiles.ProfileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** Every résumé the user keeps, which one is the main one per category, and per-ad choices. */
@Serializable
data class ResumeLibrary(
    /** Newest first. */
    val items: List<StoredResume> = emptyList(),
    /** The résumé used for a category's ads unless an ad has its own choice. */
    val primary: Map<ProfileCategory, String> = emptyMap(),
    /** Ad key («site:id») → résumé id the user picked for that one ad. */
    val overrides: Map<String, String> = emptyMap(),
) {
    fun get(id: String?): StoredResume? = id?.let { i -> items.firstOrNull { it.id == i } }

    fun of(category: ProfileCategory) = items.filter { it.category == category }

    /**
     * Fixes what an edit may have broken: a primary must exist and be in its category (else the
     * newest of that category takes over), every category with résumés has one, and per-ad
     * choices point at résumés that still exist.
     */
    fun normalized(): ResumeLibrary {
        val ids = items.map { it.id }.toSet()
        val primary = ProfileCategory.entries.mapNotNull { c ->
            val current = primary[c]?.takeIf { id -> items.any { it.id == id && it.category == c } }
            (current ?: of(c).firstOrNull()?.id)?.let { c to it }
        }.toMap()
        return copy(primary = primary, overrides = overrides.filterValues { it in ids })
    }
}

/** The résumé an AI task uses: [exact] is false when it comes from the other category. */
data class PickedResume(val resume: StoredResume, val exact: Boolean, val chosenForAd: Boolean = false)

/**
 * Keeps the user's résumés in the app's private files: `library.json` plus a copy of each PDF.
 * Has no Android dependency, so the rules (migration, primary, choice per ad) are unit-tested.
 */
class ResumeStore(
    private val dir: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val file = File(dir, "library.json")
    /** The old single-résumé file, moved into the library on first start. */
    private val legacyData = File(dir, "resume.json")
    private val legacyPdf = File(dir, "resume.pdf")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val lock = Mutex()

    init { dir.mkdirs() }

    private val _library = MutableStateFlow(load())
    val library: StateFlow<ResumeLibrary> = _library.asStateFlow()

    val all: List<StoredResume> get() = _library.value.items

    fun get(id: String?): StoredResume? = _library.value.get(id)

    fun pdfFile(id: String) = File(dir, "$id.pdf")

    /**
     * Which résumé to use for an ad of [category]: the one picked for this ad, then the category's
     * main one, then its newest; with none in the category, the other category's main one
     * (flagged as not exact) so the AI still has the person's real background.
     */
    fun pick(category: ProfileCategory, adKey: String? = null): PickedResume? = pick(_library.value, category, adKey)

    // ---- edits ----

    /** Adds a résumé read from a PDF; [pdf] is moved into the library. */
    suspend fun addPdf(fileName: String, pages: Int, text: String, pdf: File?, category: ProfileCategory, title: String = ""): StoredResume =
        add(StoredResume(fileName, pages, ResumeText.normalize(text), clock(), category = category, title = title.trim(), source = ResumeSource.Pdf), pdf)

    /** Adds a résumé the user typed or pasted. */
    suspend fun addText(text: String, category: ProfileCategory, title: String = ""): StoredResume {
        val clean = ResumeText.normalize(text)
        require(clean.length >= MIN_TEXT) { "متن رزومه خیلی کوتاه است؛ دست‌کم چند خط از سوابق و مهارت‌هایتان بنویسید." }
        return add(StoredResume("", 0, clean.take(MAX_TEXT), clock(), category = category, title = title.trim(), source = ResumeSource.Text), null)
    }

    private suspend fun add(r: StoredResume, pdf: File?): StoredResume = edit { lib ->
        val id = newId(lib)
        val item = r.copy(id = id)
        if (pdf != null && pdf.exists()) moveFile(pdf, pdfFile(id))
        lib.copy(items = listOf(item) + lib.items) to item
    }

    /** Swaps the text (a new PDF or edited text); the old profile and review no longer fit, so they go. */
    suspend fun replaceText(id: String, text: String, fileName: String? = null, pages: Int? = null, pdf: File? = null): StoredResume? = edit { lib ->
        val old = lib.get(id) ?: return@edit lib to null
        val clean = ResumeText.normalize(text)
        require(clean.length >= MIN_TEXT) { "متن رزومه خیلی کوتاه است." }
        if (pdf != null && pdf.exists()) moveFile(pdf, pdfFile(id))
        val updated = old.copy(
            text = clean.take(MAX_TEXT), savedAt = clock(), profile = null, review = null,
            fileName = fileName ?: old.fileName, pages = pages ?: old.pages,
            source = if (pdf != null) ResumeSource.Pdf else old.source,
        )
        lib.replace(updated) to updated
    }

    suspend fun rename(id: String, title: String) = update(id) { it.copy(title = title.trim()) }

    suspend fun setCategory(id: String, category: ProfileCategory) = update(id) { it.copy(category = category) }

    suspend fun setProfile(id: String, profile: ResumeProfile) = update(id) { it.copy(profile = profile) }

    suspend fun setReview(id: String, review: ResumeReview) = update(id) { it.copy(review = review) }

    suspend fun setPrimary(id: String) = edit { lib ->
        val r = lib.get(id) ?: return@edit lib to Unit
        lib.copy(primary = lib.primary + (r.category to id)) to Unit
    }

    /** Uses résumé [id] for the ad [adKey] only; null goes back to the automatic choice. */
    suspend fun choose(adKey: String, id: String?) = edit { lib ->
        val rest = lib.overrides - adKey
        val next = if (id != null && lib.get(id) != null) (rest + (adKey to id)).entries.toList().takeLast(MAX_OVERRIDES).associate { it.toPair() } else rest
        lib.copy(overrides = next) to Unit
    }

    suspend fun delete(id: String) = edit { lib ->
        pdfFile(id).delete()
        lib.copy(items = lib.items.filterNot { it.id == id }) to Unit
    }

    private suspend fun update(id: String, change: (StoredResume) -> StoredResume): StoredResume? = edit { lib ->
        val r = lib.get(id) ?: return@edit lib to null
        val updated = change(r).copy(id = r.id)
        lib.replace(updated) to updated
    }

    private fun ResumeLibrary.replace(r: StoredResume) = copy(items = items.map { if (it.id == r.id) r else it })

    private suspend fun <T> edit(change: (ResumeLibrary) -> Pair<ResumeLibrary, T>): T = withContext(Dispatchers.IO) {
        lock.withLock {
            val (next, result) = change(_library.value)
            val fixed = next.normalized()
            if (fixed != _library.value) write(fixed)
            result
        }
    }

    private fun newId(lib: ResumeLibrary): String {
        var n = lib.items.size + 1
        while (lib.items.any { it.id == "r$n" } || pdfFile("r$n").exists()) n++
        return "r$n"
    }

    // ---- files ----

    private fun load(): ResumeLibrary {
        if (file.exists()) {
            return runCatching { json.decodeFromString(ResumeLibrary.serializer(), file.readText()).normalized() }.getOrElse {
                // Never write over a file we couldn't read: keep it aside for recovery.
                file.renameTo(File(dir, "library.broken-${clock()}.json"))
                ResumeLibrary()
            }
        }
        return migrate() ?: ResumeLibrary()
    }

    /** The old app kept one résumé in `resume.json`; it becomes the main employment résumé. */
    private fun migrate(): ResumeLibrary? {
        if (!legacyData.exists()) return null
        val old = runCatching { json.decodeFromString(StoredResume.serializer(), legacyData.readText()) }.getOrNull() ?: return null
        val id = "r1"
        val hasPdf = legacyPdf.exists()
        if (hasPdf) moveFile(legacyPdf, pdfFile(id))
        val item = old.copy(
            id = id,
            category = ProfileCategory.Employment,
            source = if (hasPdf || old.fileName.endsWith(".pdf", true)) ResumeSource.Pdf else ResumeSource.Text,
        )
        val lib = ResumeLibrary(items = listOf(item)).normalized()
        // Runs while the store is being built: save only, the state flow doesn't exist yet.
        persist(lib)
        // Kept, not deleted, in case anything above went wrong.
        legacyData.renameTo(File(dir, "resume.json.bak"))
        return lib
    }

    private fun write(lib: ResumeLibrary) {
        persist(lib)
        _library.value = lib
    }

    private fun persist(lib: ResumeLibrary) {
        val tmp = File(dir, "library.json.tmp")
        tmp.writeText(json.encodeToString(ResumeLibrary.serializer(), lib))
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }

    private fun moveFile(from: File, to: File) {
        if (from.absolutePath == to.absolutePath) return
        to.delete()
        if (!from.renameTo(to)) { from.copyTo(to, overwrite = true); from.delete() }
    }

    companion object {
        /** Shorter than this is not a résumé (a name and a title at most). */
        const val MIN_TEXT = 40
        /** Longer pasted text is cut; prompts send far less anyway. */
        const val MAX_TEXT = 30_000
        const val MAX_OVERRIDES = 300

        fun pick(lib: ResumeLibrary, category: ProfileCategory, adKey: String?): PickedResume? {
            lib.get(adKey?.let { lib.overrides[it] })?.let { return PickedResume(it, exact = it.category == category, chosenForAd = true) }
            (lib.get(lib.primary[category]) ?: lib.of(category).firstOrNull())?.let { return PickedResume(it, exact = true) }
            val other = ProfileCategory.entries.first { it != category }
            return (lib.get(lib.primary[other]) ?: lib.items.firstOrNull())?.let { PickedResume(it, exact = false) }
        }
    }
}
