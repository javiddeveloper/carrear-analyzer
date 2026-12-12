package com.careear.analyzer.data

import android.content.Context
import com.careear.analyzer.data.adapter.sources.TelegramAdapter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Which Telegram channels are searched; edited in settings. */
class SourceSettings(context: Context) {
    private val prefs = context.getSharedPreferences("sources", Context.MODE_PRIVATE)
    private val _channels = MutableStateFlow(
        prefs.getString(KEY, null)?.split(',')?.filter { it.isNotBlank() } ?: TelegramAdapter.DEFAULT_CHANNELS,
    )
    val channels: StateFlow<List<String>> = _channels.asStateFlow()

    /** Takes «@name», «t.me/name» or «name»; null when it can't be a channel name. */
    fun add(raw: String): String? {
        val name = raw.trim().substringAfterLast("t.me/").removePrefix("s/").removePrefix("@").substringBefore('/').substringBefore('?')
        if (!Regex("[A-Za-z][A-Za-z0-9_]{3,31}").matches(name)) return null
        save((_channels.value + name).distinctBy { it.lowercase() })
        return name
    }

    fun remove(name: String) = save(_channels.value - name)

    private fun save(list: List<String>) {
        prefs.edit().putString(KEY, list.joinToString(",")).apply()
        _channels.value = list
    }

    private companion object { const val KEY = "telegram_channels" }
}
