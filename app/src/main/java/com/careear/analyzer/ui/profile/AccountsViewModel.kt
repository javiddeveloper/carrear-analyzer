package com.careear.analyzer.ui.profile

import androidx.lifecycle.ViewModel
import com.careear.analyzer.data.AccountStore
import com.careear.analyzer.data.JobSite
import com.careear.analyzer.data.JobSites
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AccountsViewModel(private val store: AccountStore) : ViewModel() {

    val sites: List<JobSite> = JobSites.all
    val connected: StateFlow<Set<String>> = store.connected
    val guests: StateFlow<Set<String>> = store.guests

    /** Site whose login Custom Tab was opened; on return the user confirms whether it worked. */
    private val _pendingLogin = MutableStateFlow<JobSite?>(null)
    val pendingLogin: StateFlow<JobSite?> = _pendingLogin.asStateFlow()

    /** Set once the app actually went to the background after opening the tab. */
    private var leftApp = false

    fun onLoginStarted(site: JobSite) {
        _pendingLogin.value = site
        leftApp = false
    }

    fun onAppPaused() { if (_pendingLogin.value != null) leftApp = true }

    /** Returns true when the confirm dialog should be shown. */
    fun onAppResumed(): Boolean = _pendingLogin.value != null && leftApp

    fun confirmLogin(success: Boolean) {
        _pendingLogin.value?.let { if (success) store.connect(it.id, asGuest = false) }
        _pendingLogin.value = null
        leftApp = false
    }

    /** Connects without signing in: the site gets a search tab right away. */
    fun connectAsGuest(site: JobSite) = store.connect(site.id, asGuest = true)

    fun disconnect(site: JobSite) = store.disconnect(site.id)
}
