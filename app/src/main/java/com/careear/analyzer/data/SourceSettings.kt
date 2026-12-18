package com.careear.analyzer.data

import android.content.Context
import com.careear.analyzer.data.adapter.sources.TelegramAdapter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Which Telegram channels are searched, and where LinkedIn looks; edited in settings. */
class SourceSettings(context: Context) {
    private val prefs = context.getSharedPreferences("sources", Context.MODE_PRIVATE)
    private val _channels = MutableStateFlow(
        prefs.getString(KEY, null)?.split(',')?.filter { it.isNotBlank() } ?: TelegramAdapter.DEFAULT_CHANNELS,
    )
    val channels: StateFlow<List<String>> = _channels.asStateFlow()

    private val _off = MutableStateFlow(prefs.getStringSet(KEY_OFF, emptySet())!!.toSet())
    /** Channels kept in the list but not searched. */
    val off: StateFlow<Set<String>> = _off.asStateFlow()

    private val _linkedinLocation = MutableStateFlow(prefs.getString(KEY_LINKEDIN_LOCATION, "").orEmpty())
    /** LinkedIn place to search («Germany», «Dubai»); blank = remote jobs anywhere (LinkedIn lists none in Iran). */
    val linkedinLocation: StateFlow<String> = _linkedinLocation.asStateFlow()

    fun setLinkedinLocation(place: String) {
        _linkedinLocation.value = place.trim()
        prefs.edit().putString(KEY_LINKEDIN_LOCATION, place.trim()).apply()
    }

    /** What search uses: listed and switched on. */
    val active get() = _channels.value.filterNot { it in _off.value }

    init {
        // Once: lists saved before the channel refresh get the new defaults, and the first defaults
        // (which stopped posting job ads) are switched off, not deleted.
        if (!prefs.getBoolean(KEY_V2, false)) {
            if (prefs.contains(KEY)) {
                save((_channels.value + TelegramAdapter.DEFAULT_CHANNELS).distinctBy { it.lowercase() })
                _off.value = _off.value + TelegramAdapter.RETIRED_CHANNELS.filter { r -> _channels.value.any { it.equals(r, true) } }
                prefs.edit().putStringSet(KEY_OFF, _off.value).apply()
            }
            prefs.edit().putBoolean(KEY_V2, true).apply()
        }
    }

    fun setOn(name: String, on: Boolean) {
        _off.value = if (on) _off.value - name else _off.value + name
        prefs.edit().putStringSet(KEY_OFF, _off.value).apply()
    }

    /** Takes «@name», «t.me/name» or «name»; null when it can't be a channel name. */
    fun add(raw: String): String? {
        val name = normalize(raw) ?: return null
        save((_channels.value + name).distinctBy { it.lowercase() })
        return name
    }

    /** «@name», «t.me/name», «https://t.me/s/name» → «name»; null when it can't be a channel name. */
    fun normalize(raw: String): String? {
        val name = raw.trim().substringAfterLast("t.me/").removePrefix("s/").removePrefix("@").substringBefore('/').substringBefore('?')
        return name.takeIf { Regex("[A-Za-z][A-Za-z0-9_]{3,31}").matches(it) }
    }

    fun remove(name: String) = save(_channels.value - name)

    private fun save(list: List<String>) {
        prefs.edit().putString(KEY, list.joinToString(",")).apply()
        _channels.value = list
    }

    private companion object {
        const val KEY = "telegram_channels"
        const val KEY_OFF = "telegram_off"
        const val KEY_V2 = "channels_v2"
        const val KEY_LINKEDIN_LOCATION = "linkedin_location"
    }
}
