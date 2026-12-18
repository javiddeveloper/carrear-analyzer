package com.careear.analyzer.data.translate

import android.content.Context
import android.net.Uri
import com.careear.analyzer.data.reviews.HttpClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray

/**
 * Turns LinkedIn's English (or German, …) text into Persian with Google Translate's public web
 * endpoint, the one the translate widget uses. Results are kept, so a text is sent only once;
 * Persian text and failures come back unchanged.
 */
class Translator(context: Context, private val http: HttpClient) {
    private val prefs = context.getSharedPreferences("translations", Context.MODE_PRIVATE)
    private val memory = HashMap<String, String>()
    private val lock = Mutex()
    private val _known = MutableStateFlow<Map<String, String>>(emptyMap())
    /** Every text translated so far (this run), for screens that show a text in Persian once it's ready. */
    val known: StateFlow<Map<String, String>> = _known.asStateFlow()

    /** Already translated, without asking Google. */
    fun cached(text: String): String? = if (!needs(text)) text else memory[text.trim()] ?: prefs.getString(key(text), null)

    suspend fun toPersian(text: String): String = toPersian(listOf(text)).first()

    /** Each text in Persian, in the same order; a few requests for many short texts. */
    suspend fun toPersian(texts: List<String>): List<String> = lock.withLock {
        val todo = texts.map { it.trim() }.filter { needs(it) && cached(it) == null }.distinct()
        chunks(todo).forEach { chunk ->
            runCatching {
                val joined = chunk.joinToString(SEP)
                val parts = request(joined).split(SEP.trim()).map { it.trim() }
                if (parts.size == chunk.size) chunk.zip(parts).forEach { (src, fa) -> remember(src, fa) }
                else chunk.forEach { remember(it, request(it)) }
            }.onFailure { android.util.Log.w("Translator", "chunk of ${chunk.size} failed: ${it.message}") }
        }
        val out = texts.map { t -> cached(t.trim()) ?: t }
        val add = texts.zip(out).filter { (a, b) -> a != b }.associate { (a, b) -> a.trim() to b }
        if (add.isNotEmpty()) _known.value = _known.value + add
        out
    }

    /** A Persian (or other) text in English, for searching LinkedIn; the text itself when that fails. */
    suspend fun toEnglish(text: String): String {
        if (!PERSIAN.containsMatchIn(text)) return text
        prefs.getString("en:" + key(text), null)?.let { return it }
        return runCatching { request(text.trim(), "en") }.getOrNull()?.takeIf { it.isNotBlank() }
            ?.also { prefs.edit().putString("en:" + key(text), it).apply() } ?: text
    }

    private suspend fun request(text: String, to: String = "fa"): String {
        // To Persian the source is English: «auto» takes a mixed text for Persian and gives it back untouched.
        val from = if (to == "fa") "en" else "auto"
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$from&tl=$to&dt=t&q=" + Uri.encode(text)
        val arr = JSONArray(http.get(url, mapOf("Accept-Language" to "fa,en")))
        val segs = arr.getJSONArray(0)
        return (0 until segs.length()).joinToString("") { segs.getJSONArray(it).optString(0) }
    }

    private fun remember(src: String, fa: String) {
        if (fa.isBlank()) return
        memory[src] = fa
        prefs.edit().putString(key(src), fa).apply()
    }

    private fun chunks(list: List<String>): List<List<String>> {
        val out = mutableListOf<MutableList<String>>()
        var size = 0
        list.forEach { t ->
            if (out.isEmpty() || size + t.length > MAX_CHARS) { out += mutableListOf<String>(); size = 0 }
            out.last() += t; size += t.length + SEP.length
        }
        return out
    }

    companion object {
        /** A line of its own that Google leaves as it is. */
        private const val SEP = "\n§\n"
        private const val MAX_CHARS = 1500
        private val LATIN = Regex("[A-Za-zÀ-ÿ]{2,}")
        private val PERSIAN = Regex("[\\u0600-\\u06FF]")

        /** Worth translating: has an English word, even inside Persian text (links and e-mail addresses aside). */
        fun needs(text: String): Boolean {
            val t = text.trim().replace(Regex("""\S+@\S+|https?://\S+|www\.\S+"""), "")
            return t.length >= 2 && LATIN.containsMatchIn(t)
        }

        private fun key(text: String) = "t:" + text.trim().hashCode().toString() + ":" + text.trim().length
    }
}
