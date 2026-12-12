package com.careear.analyzer.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/** Recent search queries, newest first. */
class SearchHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("search_history", Context.MODE_PRIVATE)
    private val _recent = MutableStateFlow(read())
    val recent: StateFlow<List<String>> = _recent.asStateFlow()

    fun add(query: String) = save(listOf(query) + _recent.value.filterNot { it.equals(query, ignoreCase = true) })

    fun clear() = save(emptyList())

    /** Puts back a list taken away by [clear] (undo). */
    fun restore(list: List<String>) = save(list)

    fun remove(query: String) = save(_recent.value.filterNot { it.equals(query, ignoreCase = true) })

    private fun save(list: List<String>) {
        val next = list.take(MAX)
        prefs.edit().putString(KEY, JSONArray(next).toString()).apply()
        _recent.value = next
    }

    private fun read(): List<String> {
        val arr = runCatching { JSONArray(prefs.getString(KEY, "[]")) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).map { arr.getString(it) }
    }

    private companion object {
        const val KEY = "queries"
        const val MAX = 50
    }
}
