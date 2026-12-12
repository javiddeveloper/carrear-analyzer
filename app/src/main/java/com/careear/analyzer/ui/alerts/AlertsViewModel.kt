package com.careear.analyzer.ui.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careear.analyzer.data.SearchHistoryStore
import com.careear.analyzer.data.watch.WatchStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class AlertsState(
    /** Watched searches first, then the rest of the search history. */
    val searches: List<String> = emptyList(),
    val watched: Set<String> = emptySet(),
    val intervalMinutes: Long = WatchStore.DEFAULT_INTERVAL_MINUTES,
) {
    val full get() = watched.size >= WatchStore.MAX_WATCHED
    fun isWatched(q: String) = watched.any { it.equals(q, ignoreCase = true) }
}

class AlertsViewModel(
    watchStore: WatchStore,
    private val history: SearchHistoryStore,
    private val setWatched: (query: String, on: Boolean) -> Boolean,
    private val setInterval: (minutes: Long) -> Unit,
) : ViewModel() {

    val state: StateFlow<AlertsState> = combine(history.recent, watchStore.watched, watchStore.intervalMinutes) { recent, watched, interval ->
        val rest = recent.filterNot { q -> watched.any { it.equals(q, ignoreCase = true) } }
        AlertsState(searches = watched + rest, watched = watched.toSet(), intervalMinutes = interval)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlertsState())

    /** False when the limit of watched searches is reached. */
    fun toggle(query: String, on: Boolean): Boolean = setWatched(query, on)

    fun setIntervalMinutes(minutes: Long) = setInterval(minutes)

    /** Removes a search from the history (and stops its alerts). */
    fun remove(query: String) {
        setWatched(query, false)
        history.remove(query)
    }

    /** Undo of [remove]: the search goes back into the history. */
    fun restore(query: String) = history.add(query)
}
