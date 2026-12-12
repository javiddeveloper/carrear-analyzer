package com.careear.analyzer.data.company

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * A company the user follows: what to be told about, and the ads and reviews already seen, so
 * only new ones are announced. [primed] is false until the first look recorded what was already
 * there; that look notifies nothing.
 */
@Serializable
data class FollowedCompany(
    val hit: CompanyHit,
    val notifyJobs: Boolean = true,
    val notifyReviews: Boolean = true,
    val knownJobs: Set<String> = emptySet(),
    val knownReviews: Set<String> = emptySet(),
    val primed: Boolean = false,
    val followedAt: Long = System.currentTimeMillis(),
    /** Fingerprint of the company's «همکاری با ما» page when last looked at; null until then. */
    val careersHash: String? = null,
) {
    val wantsAnything get() = notifyJobs || notifyReviews
}

val CompanyHit.key get() = "$siteId:$id"

/** Followed companies, kept in a file; [onChange] lets the background check start or stop. */
class FollowStore(private val file: File, private val onChange: () -> Unit = {}) {
    constructor(context: Context, onChange: () -> Unit) : this(File(context.filesDir, "followed_companies.json"), onChange)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val serializer = ListSerializer(FollowedCompany.serializer())

    private val _follows = MutableStateFlow(read())
    /** The latest followed first. */
    val follows: StateFlow<List<FollowedCompany>> = _follows.asStateFlow()

    fun isFollowing(hit: CompanyHit) = _follows.value.any { it.hit.key == hit.key }

    /** Starts following; ads and reviews passed in count as already seen. */
    fun follow(hit: CompanyHit, jobIds: Collection<String>?, reviewIds: Collection<String>?) {
        if (isFollowing(hit)) return
        val f = FollowedCompany(
            hit = hit,
            knownJobs = jobIds.orEmpty().toSet(),
            knownReviews = reviewIds.orEmpty().toSet(),
            primed = jobIds != null && reviewIds != null,
        )
        save(listOf(f) + _follows.value)
    }

    /** Stores the careers page's fingerprint; true when it differs from a previous one (not the first look). */
    fun careersChanged(hit: CompanyHit, hash: String): Boolean {
        val before = _follows.value.firstOrNull { it.hit.key == hit.key }?.careersHash
        if (before != hash) update(hit.key) { it.copy(careersHash = hash) }
        return before != null && before != hash
    }

    fun unfollow(hit: CompanyHit) = save(_follows.value.filterNot { it.hit.key == hit.key })

    fun setNotify(hit: CompanyHit, jobs: Boolean? = null, reviews: Boolean? = null) =
        update(hit.key) { it.copy(notifyJobs = jobs ?: it.notifyJobs, notifyReviews = reviews ?: it.notifyReviews) }

    /**
     * Records what is on the site now and returns what wasn't seen before: (new ad ids, new review
     * ids). A null list means that part couldn't be read and is left as it was.
     */
    fun remember(hit: CompanyHit, jobIds: List<String>?, reviewIds: List<String>?): Pair<List<String>, List<String>> {
        val f = _follows.value.firstOrNull { it.hit.key == hit.key } ?: return emptyList<String>() to emptyList()
        val newJobs = newIds(f.knownJobs, jobIds, f.primed)
        val newReviews = newIds(f.knownReviews, reviewIds, f.primed)
        update(hit.key) {
            it.copy(
                // Ads leave and come back; keep what was seen so a returning ad isn't news.
                knownJobs = (it.knownJobs + jobIds.orEmpty()).toList().takeLast(MAX_KNOWN).toSet(),
                knownReviews = (it.knownReviews + reviewIds.orEmpty()).toList().takeLast(MAX_KNOWN).toSet(),
                primed = it.primed || (jobIds != null && reviewIds != null),
            )
        }
        return newJobs to newReviews
    }

    private fun update(key: String, f: (FollowedCompany) -> FollowedCompany) =
        save(_follows.value.map { if (it.hit.key == key) f(it) else it })

    private fun save(list: List<FollowedCompany>) {
        val wanted = { l: List<FollowedCompany> -> l.any { it.wantsAnything } }
        val changed = wanted(list) != wanted(_follows.value)
        _follows.value = list
        runCatching { file.writeText(json.encodeToString(serializer, list)) }
        if (changed) onChange()
    }

    private fun read(): List<FollowedCompany> =
        runCatching { json.decodeFromString(serializer, file.readText()) }.getOrDefault(emptyList())

    companion object {
        private const val MAX_KNOWN = 400

        /** Ids in [current] not in [known]; nothing until the first look has been recorded. */
        fun newIds(known: Set<String>, current: List<String>?, primed: Boolean): List<String> =
            if (!primed || current == null) emptyList() else current.filter { it !in known }
    }
}
