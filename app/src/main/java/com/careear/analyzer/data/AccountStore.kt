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

    private val _tracking = MutableStateFlow(prefs.getStringSet(KEY_TRACKING, emptySet())!!.toSet())
    /**
     * Sites whose applications the app itself could read on the last check, i.e. it is really
     * signed in (in-app), not just the user in Chrome.
     */
    val tracking: StateFlow<Set<String>> = _tracking.asStateFlow()

    fun setTracking(siteId: String, on: Boolean) {
        val next = if (on) _tracking.value + siteId else _tracking.value - siteId
        if (next == _tracking.value) return
        prefs.edit().putStringSet(KEY_TRACKING, next).apply()
        _tracking.value = next
    }

    /** Connects [siteId] with the user's account, or as a guest when [asGuest]. */
    /** Public sources need no account: switched on once, for everyone, the first time they exist. */
    fun enablePublicSources(ids: List<String>) {
        // Sources the app already offered (switched on or off by the user since) are left alone.
        val known = prefs.getStringSet(KEY_KNOWN_PUBLIC, null)?.toSet()
            ?: if (prefs.getBoolean(KEY_PUBLIC, false)) ids.toSet() - ADDED_LATER else emptySet()
        val fresh = ids.filterNot { it in known }
        prefs.edit().putStringSet(KEY_KNOWN_PUBLIC, known + ids).putBoolean(KEY_PUBLIC, true).apply()
        if (fresh.isNotEmpty()) save(_connected.value + fresh, _guests.value + fresh)
    }

    /**
     * Job boards show up from the start, as a guest: their ads are public, and a new user should not have to
     * find the accounts page before seeing them. Done once; a board the user disconnects stays off.
     */
    fun enableBoardsAsGuests(ids: List<String>) {
        if (prefs.getBoolean(KEY_BOARDS_GUEST, false)) return
        prefs.edit().putBoolean(KEY_BOARDS_GUEST, true).apply()
        val fresh = ids.filterNot { it in _connected.value }
        if (fresh.isNotEmpty()) save(_connected.value + fresh, _guests.value + fresh)
    }

    fun connect(siteId: String, asGuest: Boolean) = save(
        connected = _connected.value + siteId,
        guests = if (asGuest) _guests.value + siteId else _guests.value - siteId,
    )

    fun disconnect(siteId: String) {
        setTracking(siteId, false)
        save(_connected.value - siteId, _guests.value - siteId)
    }

    private fun save(connected: Set<String>, guests: Set<String>) {
        prefs.edit().putStringSet(KEY, connected).putStringSet(KEY_GUESTS, guests).apply()
        _connected.value = connected
        _guests.value = guests
    }

    private companion object {
        const val KEY = "connected_sites"
        const val KEY_GUESTS = "guest_sites"
        const val KEY_TRACKING = "tracking_sites"
        const val KEY_PUBLIC = "public_sources_v1"
        const val KEY_KNOWN_PUBLIC = "public_sources_known"
        const val KEY_BOARDS_GUEST = "boards_as_guests_v1"
        /** Public sources added after the first set; switched on once on phones that had the app before. */
        val ADDED_LATER = setOf("linkedin")
    }
}
