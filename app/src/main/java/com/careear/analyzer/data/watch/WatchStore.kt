package com.careear.analyzer.data.watch

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

/**
 * Searches the user wants new-ad alerts for, the ads already seen for each (site, query),
 * and ads found by the background check that the user hasn't opened yet.
 */
class WatchStore(context: Context) {
    private val prefs = context.getSharedPreferences("watch", Context.MODE_PRIVATE)

    private val _watched = MutableStateFlow(readList(KEY_WATCHED))
    val watched: StateFlow<List<String>> = _watched.asStateFlow()

    /** "siteId:jobId" of ads found in the background and not opened yet. */
    private val _unopened = MutableStateFlow(readList(KEY_UNOPENED).toSet())
    val unopened: StateFlow<Set<String>> = _unopened.asStateFlow()

    fun isWatched(query: String) = _watched.value.any { it.equals(query, ignoreCase = true) }

    @Synchronized
    fun setWatched(query: String, on: Boolean) {
        val next = _watched.value.filterNot { it.equals(query, ignoreCase = true) } + listOfNotNull(query.takeIf { on })
        writeList(KEY_WATCHED, next)
        _watched.value = next
    }

    /**
     * Records the ids on the site's first page and returns the ones never seen before.
     * The first time a (site, query) is checked it only records, so turning alerts on doesn't
     * announce every ad that is already there.
     */
    @Synchronized
    fun diffAndRemember(siteId: String, query: String, ids: List<String>): List<String> {
        val seen = readSeen()
        val key = "$siteId|${query.lowercase()}"
        val old = seen.optJSONArray(key)?.let { arr -> (0 until arr.length()).map(arr::getString) }
        val fresh = if (old == null) emptyList() else ids.filter { it !in old }
        // Newest first, capped so it doesn't grow forever.
        val merged = (ids + old.orEmpty()).distinct().take(MAX_SEEN)
        seen.put(key, JSONArray(merged))
        prefs.edit().putString(KEY_SEEN, seen.toString()).apply()
        return fresh
    }

    /** Remembers what is on screen now as seen (used when alerts are turned on). */
    fun seed(siteId: String, query: String, ids: List<String>) {
        if (ids.isNotEmpty()) diffAndRemember(siteId, query, ids)
    }

    @Synchronized
    fun addUnopened(keys: Collection<String>) {
        _unopened.update { it + keys }
        writeList(KEY_UNOPENED, _unopened.value.toList())
    }

    @Synchronized
    fun markOpened(key: String) {
        if (key !in _unopened.value) return
        _unopened.update { it - key }
        writeList(KEY_UNOPENED, _unopened.value.toList())
    }

    private fun readSeen() = runCatching { JSONObject(prefs.getString(KEY_SEEN, "{}")!!) }.getOrDefault(JSONObject())

    private fun readList(key: String): List<String> {
        val arr = runCatching { JSONArray(prefs.getString(key, "[]")) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).map { arr.getString(it) }
    }

    private fun writeList(key: String, list: List<String>) = prefs.edit().putString(key, JSONArray(list).toString()).apply()

    private companion object {
        const val KEY_WATCHED = "watched"
        const val KEY_SEEN = "seen"
        const val KEY_UNOPENED = "unopened"
        const val MAX_SEEN = 300
    }
}
