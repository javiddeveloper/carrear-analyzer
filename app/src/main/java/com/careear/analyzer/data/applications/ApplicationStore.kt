package com.careear.analyzer.data.applications

import android.content.Context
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

/** The user's applications on every signed-in site, and when each last changed. */
class ApplicationStore(private val file: File) {
    constructor(context: Context) : this(File(context.filesDir, "applications.json"))

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lock = Mutex()

    @Serializable
    private data class Saved(
        val items: List<TrackedApplication> = emptyList(),
        /** Sites checked at least once: their first check sets a baseline and notifies nothing. */
        val synced: Set<String> = emptySet(),
        val checkedAt: Map<String, Long> = emptyMap(),
    )

    private var saved = runCatching { file.takeIf { it.exists() }?.readText()?.let { json.decodeFromString(Saved.serializer(), it) } }
        .getOrNull() ?: Saved()

    private val _all = MutableStateFlow(sorted(saved.items))
    val all: StateFlow<List<TrackedApplication>> = _all.asStateFlow()

    /** Whether [siteId] was read before: its first read only sets a baseline. */
    fun isSynced(siteId: String) = siteId in saved.synced

    private val _checkedAt = MutableStateFlow(saved.checkedAt)
    /** When each site was last read successfully. */
    val checkedAt: StateFlow<Map<String, Long>> = _checkedAt.asStateFlow()

    /**
     * Replaces [siteId]'s applications with [fetched] (which holds the newest ones the site
     * returned), keeping older ones it no longer lists. Returns the status changes; none on the
     * site's first sync.
     */
    suspend fun merge(siteId: String, fetched: List<TrackedApplication>, now: Long = System.currentTimeMillis()): List<ApplicationChange> =
        lock.withLock {
            val old = saved.items.filter { it.siteId == siteId }.associateBy { it.id }
            val firstSync = siteId !in saved.synced
            val changes = mutableListOf<ApplicationChange>()
            val merged = fetched.map { f ->
                val prev = old[f.id]
                when {
                    // A new application the employer has already opened (or answered) since the last
                    // check is news too: told like a change from «sent», and marked new in the list.
                    prev == null && !firstSync && (f.stage != Stage.Sent || f.seenAt != null) -> {
                        val sent = f.copy(stage = Stage.Sent, status = Stage.Sent.label, seenAt = null, history = emptyList())
                        val next = f.copy(trackedSince = now, changedAt = now, history = listOf(StatusChange(Stage.Sent, Stage.Sent.label, now), StatusChange(f.stage, f.status, now)))
                        changes += ApplicationChange(next, sent)
                        next
                    }
                    prev == null -> f.copy(trackedSince = now, changedAt = now, history = listOf(StatusChange(f.stage, f.status, now)))
                    prev.stage != f.stage || prev.status != f.status || (prev.seenAt == null && f.seenAt != null) -> {
                        val next = f.copy(trackedSince = prev.trackedSince, changedAt = now, history = (prev.history + StatusChange(f.stage, f.status, now)).takeLast(20))
                        if (!firstSync) changes += ApplicationChange(next, prev)
                        next
                    }
                    else -> f.copy(trackedSince = prev.trackedSince, changedAt = prev.changedAt, history = prev.history)
                }
            }
            val fetchedIds = fetched.map { it.id }.toSet()
            // Older applications past the pages read keep their last known status, after the fresh ones.
            val kept = old.values.filter { it.id !in fetchedIds }.map { it.copy(order = it.order + fetched.size) }
            saved = saved.copy(
                items = saved.items.filter { it.siteId != siteId } + merged + kept,
                synced = saved.synced + siteId,
                checkedAt = saved.checkedAt + (siteId to now),
            )
            write()
            changes
        }

    /** Forgets a site's applications, e.g. when the user disconnects it. */
    suspend fun forget(siteId: String) = lock.withLock {
        saved = saved.copy(items = saved.items.filter { it.siteId != siteId }, synced = saved.synced - siteId, checkedAt = saved.checkedAt - siteId)
        write()
    }

    private suspend fun write() = withContext(Dispatchers.IO) {
        file.writeText(json.encodeToString(Saved.serializer(), saved))
        _all.value = sorted(saved.items)
        _checkedAt.value = saved.checkedAt
    }

    /** Most recently changed first, then each site's own order. */
    private fun sorted(items: List<TrackedApplication>) = items.sortedWith(compareByDescending<TrackedApplication> { it.changedAt / DAY }.thenBy { it.order })

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
    }
}
