package com.careear.analyzer.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Remembers which sites the user said they are signed in to.
 *
 * Logins happen in Chrome (Custom Tab), whose cookies the app cannot read, so this is the
 * user's own confirmation, not a verified token.
 */
class AccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("accounts", Context.MODE_PRIVATE)
    private val _connected = MutableStateFlow(prefs.getStringSet(KEY, emptySet())!!.toSet())
    val connected: StateFlow<Set<String>> = _connected.asStateFlow()

    fun setConnected(siteId: String, connected: Boolean) {
        val next = if (connected) _connected.value + siteId else _connected.value - siteId
        prefs.edit().putStringSet(KEY, next).apply()
        _connected.value = next
    }

    private companion object { const val KEY = "connected_sites" }
}
