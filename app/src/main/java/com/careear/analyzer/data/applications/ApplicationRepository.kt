package com.careear.analyzer.data.applications

import android.util.Log
import com.careear.analyzer.data.AccountStore
import com.careear.analyzer.data.remote.ChallengeRequiredException
import com.careear.analyzer.data.remote.WebPageLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull

/** Reads every signed-in site's applications and records what changed. */
class ApplicationRepository(
    private val loader: WebPageLoader,
    private val accounts: AccountStore,
    val store: ApplicationStore,
    private val sources: List<ApplicationSource> = listOf(JobinjaApplications(), JobvisionApplications()),
    /** Told of each application that appeared since the last read (not on a site's first read). */
    private val onNew: suspend (TrackedApplication) -> Unit = {},
) {
    /** Sites whose status can be tracked at all. */
    val supported: Set<String> = sources.map { it.site.id }.toSet()

    fun pageUrl(siteId: String): String? = sources.firstOrNull { it.site.id == siteId }?.pageUrl

    /** Sites signed in with an account (not as guests) that have a reader. */
    fun signedIn(): List<ApplicationSource> =
        sources.filter { it.site.id in accounts.connected.value && it.site.id !in accounts.guests.value }

    private val _problems = MutableStateFlow<Map<String, SiteResult>>(emptyMap())
    /** The last check's failure per site (needs login, or an error); a site that worked is absent. */
    val problems: StateFlow<Map<String, SiteResult>> = _problems.asStateFlow()

    /**
     * Checks every signed-in site. [interactive] lets a security check wait for the user (in the
     * app); in the background such a site is skipped. Returns all status changes.
     */
    suspend fun refresh(interactive: Boolean): List<ApplicationChange> {
        val changes = mutableListOf<ApplicationChange>()
        for (source in signedIn()) {
            val result = try {
                withTimeoutOrNull(TIMEOUT_MS) {
                    parseScriptResult(loader.extract(source.site, source.pageUrl, source.script, interactive), source)
                } ?: SiteResult.Failed("${source.site.name} پاسخ نداد")
            } catch (e: CancellationException) {
                throw e
            } catch (e: ChallengeRequiredException) {
                SiteResult.Failed(e.message ?: "بررسی امنیتی")
            } catch (e: Exception) {
                SiteResult.Failed(e.message ?: e.javaClass.simpleName)
            }
            Log.d(TAG, "${source.site.id}: ${if (result is SiteResult.Ok) "${result.items.size} applications" else result}")
            if (result is SiteResult.Ok) {
                val baseline = !store.isSynced(source.site.id)
                val known = store.all.value.filter { it.siteId == source.site.id }.map { it.id }.toSet()
                changes += store.merge(source.site.id, result.items)
                if (!baseline) result.items.filter { it.id !in known }.forEach { runCatching { onNew(it) } }
                _problems.update { it - source.site.id }
                accounts.setTracking(source.site.id, true)
            } else {
                if (result is SiteResult.NeedsLogin) accounts.setTracking(source.site.id, false)
                _problems.update { it + (source.site.id to result) }
            }
        }
        return changes
    }

    private companion object {
        const val TAG = "Applications"
        const val TIMEOUT_MS = 90_000L
    }
}
