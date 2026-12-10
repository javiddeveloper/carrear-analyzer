package com.careear.analyzer.data.cache

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/** A value from the cache or from the network. */
sealed interface Loaded<out T> {
    val value: T

    data class Cached<T>(override val value: T, val savedAt: Long) : Loaded<T>
    data class Fresh<T>(override val value: T) : Loaded<T>
}

/** Typed JSON cache on top of Room. */
class JsonCache(
    private val dao: CacheDao,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    suspend fun <T> get(key: String, serializer: KSerializer<T>): Loaded.Cached<T>? {
        val entry = dao.get(key) ?: return null
        // A model change can make old JSON unreadable; treat that as a miss.
        val value = runCatching { json.decodeFromString(serializer, entry.json) }.getOrNull() ?: return null
        return Loaded.Cached(value, entry.savedAt)
    }

    suspend fun <T> put(key: String, serializer: KSerializer<T>, value: T) =
        dao.put(CacheEntry(key, json.encodeToString(serializer, value), System.currentTimeMillis()))

    /**
     * Emits the cached value right away (if any), then fetches, stores and emits the fresh one.
     * Fetch errors are thrown to the collector, which still has the cached value.
     */
    fun <T> cachedThenFresh(key: String, serializer: KSerializer<T>, fetch: suspend () -> T): Flow<Loaded<T>> = flow {
        get(key, serializer)?.let { emit(it) }
        val fresh = fetch()
        put(key, serializer, fresh)
        emit(Loaded.Fresh(fresh))
    }
}
