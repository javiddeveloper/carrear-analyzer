package com.careear.analyzer.ui.applications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careear.analyzer.data.AccountStore
import com.careear.analyzer.data.JobSite
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.applications.ApplicationRepository
import com.careear.analyzer.data.applications.SiteResult
import com.careear.analyzer.data.applications.TrackedApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ApplicationsViewModel(
    private val repo: ApplicationRepository,
    private val accountStore: AccountStore,
) : ViewModel() {
    private val accounts = accountStore
    val all: StateFlow<List<TrackedApplication>> = repo.store.all
    val checkedAt: StateFlow<Map<String, Long>> = repo.store.checkedAt
    val problems: StateFlow<Map<String, SiteResult>> = repo.problems

    /** Sites with a reader, and whether each is signed in with an account. */
    val sites: StateFlow<List<Pair<JobSite, Boolean>>> = combine(accounts.connected, accounts.guests) { connected, guests ->
        JobSites.all.filter { it.id in repo.supported }.map { it to (it.id in connected && it.id !in guests) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Sites the app itself can read (signed in inside the app). */
    val tracking: StateFlow<Set<String>> = accounts.tracking

    private val _trackingLogin = MutableStateFlow<JobSite?>(null)
    /** The site whose in-app login (for tracking only) is open. */
    val trackingLogin: StateFlow<JobSite?> = _trackingLogin.asStateFlow()

    fun startTrackingLogin(site: JobSite) { _trackingLogin.value = site }
    fun cancelTrackingLogin() { _trackingLogin.value = null }

    /** After the in-app login: the site counts as signed in with an account, and is read at once. */
    fun finishTrackingLogin() {
        _trackingLogin.value?.let { accountStore.connect(it.id, asGuest = false) }
        _trackingLogin.value = null
        refresh()
    }

    /** The site's own «my applications» page, to open in Chrome where the user is signed in. */
    fun applicationsPage(siteId: String): String? = repo.pageUrl(siteId)

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    init {
        // Opening the tab shows fresh statuses unless they were read a moment ago.
        val last = repo.store.checkedAt.value.values.minOrNull() ?: 0L
        if (System.currentTimeMillis() - last > STALE_MS) refresh()
    }

    fun refresh() {
        if (_refreshing.value || repo.signedIn().isEmpty()) return
        _refreshing.value = true
        viewModelScope.launch {
            try {
                repo.refresh(interactive = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Applications", "refresh failed", e)
            } finally {
                _refreshing.value = false
            }
        }
    }

    private companion object {
        const val STALE_MS = 5 * 60 * 1000L
    }
}
