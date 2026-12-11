package com.careear.analyzer.data.analysis

import android.content.Context
import com.careear.analyzer.data.model.SavedAnalysis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** The analyses the user ran, newest first; one per ad. */
class AnalysisStore(context: Context) {
    private val file = File(context.filesDir, "analyses.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val serializer = ListSerializer(SavedAnalysis.serializer())

    private val _all = MutableStateFlow(
        runCatching { file.takeIf { it.exists() }?.readText()?.let { json.decodeFromString(serializer, it) } }.getOrNull().orEmpty()
    )
    val all: StateFlow<List<SavedAnalysis>> = _all.asStateFlow()

    fun get(siteId: String, id: String) = _all.value.firstOrNull { it.key == "$siteId:$id" }

    suspend fun put(a: SavedAnalysis) = save(listOf(a) + _all.value.filterNot { it.key == a.key })

    suspend fun remove(key: String) = save(_all.value.filterNot { it.key == key })

    private suspend fun save(list: List<SavedAnalysis>) = withContext(Dispatchers.IO) {
        val kept = list.take(MAX)
        file.writeText(json.encodeToString(serializer, kept))
        _all.value = kept
    }

    private companion object {
        const val MAX = 200
    }
}
