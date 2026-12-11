package com.careear.analyzer.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Remembers which sites the user connected, and how.
 *
 * A site is connected either with the user's account or as a guest. Account logins happen in
 * Chrome (Custom Tab), whose cookies the app cannot read, so an account connection is the user's
 * own confirmation, not a verified token. Guest mode skips the login: the site still gets a
 * search tab, its ads are public anyway, and applying is done on the site itself.
 */
class AccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("accounts", Context.MODE_PRIVATE)

    private val _connected = MutableStateFlow(prefs.getStringSet(KEY, emptySet())!!.toSet())
    /** Every connected site (account or guest): each gets a search tab. */
    val connected: StateFlow<Set<String>> = _connected.asStateFlow()

    private val _guests = MutableStateFlow(prefs.getStringSet(KEY_GUESTS, emptySet())!!.toSet())
    /** Connected sites that use guest mode (a subset of [connected]). */
    val guests: StateFlow<Set<String>> = _guests.asStateFlow()

    /** Connects [siteId] with the user's account, or as a guest when [asGuest]. */
    fun connect(siteId: String, asGuest: Boolean) = save(
        connected = _connected.value + siteId,
        guests = if (asGuest) _guests.value + siteId else _guests.value - siteId,
    )

    fun disconnect(siteId: String) = save(_connected.value - siteId, _guests.value - siteId)

    private fun save(connected: Set<String>, guests: Set<String>) {
        prefs.edit().putStringSet(KEY, connected).putStringSet(KEY_GUESTS, guests).apply()
        _connected.value = connected
        _guests.value = guests
    }

    private companion object {
        const val KEY = "connected_sites"
        const val KEY_GUESTS = "guest_sites"
    }
}
