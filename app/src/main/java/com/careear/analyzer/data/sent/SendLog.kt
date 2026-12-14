package com.careear.analyzer.data.sent

import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.model.StoredResume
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

/** What was sent for an ad. */
@Serializable
enum class SendKind(val label: String) {
    /** A résumé sent on the job site (seen in the site's own list of applications). */
    Application("ارسال رزومه"),
    /** A bid sent on a freelance site or in Divar's chat. */
    Bid("ارسال پیشنهاد"),
}

/**
 * One send, with a copy of the résumé as it was then: the résumé may be edited or deleted later,
 * and the history should still say what went out.
 */
@Serializable
data class SendEntry(
    val job: JobPosting,
    val kind: SendKind,
    val at: Long,
    /** The résumé used for this ad then (its review left out); null when unknown. */
    val resume: StoredResume? = null,
    /** Whether [resume] was picked for this ad by hand (otherwise its category's main one). */
    val resumeChosen: Boolean = false,
    /** The bid's text, for a bid. */
    val message: String = "",
    /** The bid's price in toman and days, for a bid; 0 when not set. */
    val amount: Long = 0,
    val days: Int = 0,
) {
    val adKey get() = "${job.siteId}:${job.id}"
}

/** Every send, newest first, in one file. */
class SendLog(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val ser = ListSerializer(SendEntry.serializer())
    private val lock = Mutex()

    private val _all = MutableStateFlow(
        runCatching { file.takeIf { it.exists() }?.readText()?.let { json.decodeFromString(ser, it) } }.getOrNull().orEmpty()
    )
    val all: StateFlow<List<SendEntry>> = _all.asStateFlow()

    /** The sends for one ad, newest first. */
    fun of(adKey: String) = _all.value.filter { it.adKey == adKey }

    /** Whether [adKey] already has a send of [kind]. */
    fun has(adKey: String, kind: SendKind) = _all.value.any { it.adKey == adKey && it.kind == kind }

    suspend fun record(entry: SendEntry) = lock.withLock {
        val e = entry.copy(resume = entry.resume?.copy(review = null))
        write((listOf(e) + _all.value).sortedByDescending { it.at }.take(MAX))
    }

    private suspend fun write(list: List<SendEntry>) = withContext(Dispatchers.IO) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(json.encodeToString(ser, list))
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        _all.value = list
    }

    companion object {
        /** A résumé copy is a few KB; this keeps the file small. */
        const val MAX = 300
    }
}
