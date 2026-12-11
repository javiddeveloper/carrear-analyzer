package com.careear.analyzer.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import com.careear.analyzer.data.AccountStore
import com.careear.analyzer.data.JobSite
import com.careear.analyzer.data.JobSites
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AccountsViewModel(
    private val store: AccountStore,
    /** Re-plans the background check: a signed-in site needs it even with no watched search. */
    private val onAccountsChanged: () -> Unit = {},
    private val forgetApplications: suspend (String) -> Unit = {},
) : ViewModel() {

    val sites: List<JobSite> = JobSites.all
    val connected: StateFlow<Set<String>> = store.connected
    val guests: StateFlow<Set<String>> = store.guests

    /** Site whose in-app login page is open. */
    private val _loggingIn = MutableStateFlow<JobSite?>(null)
    val loggingIn: StateFlow<JobSite?> = _loggingIn.asStateFlow()

    fun startLogin(site: JobSite) { _loggingIn.value = site }

    fun cancelLogin() { _loggingIn.value = null }

    /** The user says they signed in; the reader finds out for sure on its next visit. */
    fun finishLogin() {
        _loggingIn.value?.let { store.connect(it.id, asGuest = false) }
        _loggingIn.value = null
        onAccountsChanged()
    }

    /** Connects without signing in: the site gets a search tab right away. */
    fun connectAsGuest(site: JobSite) = store.connect(site.id, asGuest = true)

    /** Also signs the app out of an account connection, so its session doesn't linger. */
    fun disconnect(site: JobSite) {
        if (site.id !in store.guests.value) clearSiteCookies(site)
        store.disconnect(site.id)
        viewModelScope.launch { forgetApplications(site.id) }
        onAccountsChanged()
    }
}
