package com.careear.analyzer.data.ai

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Which OpenAI-compatible service the analysis uses. The defaults point at GapGPT; any
 * service with `/chat/completions` works by changing the address and model.
 */
class AiSettings(context: Context) {
    data class Config(val baseUrl: String, val model: String, val hasKey: Boolean, val consented: Boolean) {
        val host: String get() = baseUrl.substringAfter("://").substringBefore("/")
    }

    private val prefs = context.getSharedPreferences("ai", Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(read())
    val config: StateFlow<Config> = _config.asStateFlow()

    private fun read() = Config(
        baseUrl = prefs.getString(KEY_BASE_URL, null)?.takeIf { it !in OLD_DEFAULT_URLS } ?: DEFAULT_BASE_URL,
        model = prefs.getString(KEY_MODEL, null)?.takeIf { it !in OLD_DEFAULT_MODELS } ?: DEFAULT_MODEL,
        hasKey = prefs.contains(KEY_API_KEY),
        consented = prefs.getBoolean(KEY_CONSENT, false),
    )

    /** The API key, or null when none is saved (or it can no longer be decrypted). */
    fun apiKey(): String? = prefs.getString(KEY_API_KEY, null)?.let(SecretBox::decrypt)

    /** Saves the service; a blank [apiKey] keeps the saved key. */
    fun save(baseUrl: String, model: String, apiKey: String?) {
        prefs.edit {
            putString(KEY_BASE_URL, baseUrl.trim().trimEnd('/').ifBlank { DEFAULT_BASE_URL })
            putString(KEY_MODEL, model.trim().ifBlank { DEFAULT_MODEL })
            apiKey?.trim()?.takeIf { it.isNotEmpty() }?.let { putString(KEY_API_KEY, SecretBox.encrypt(it)) }
        }
        _config.value = read()
    }

    fun clearKey() {
        prefs.edit { remove(KEY_API_KEY) }
        _config.value = read()
    }

    /** The user agreed that résumé text and ads may be sent to the service. */
    fun setConsented() {
        prefs.edit { putBoolean(KEY_CONSENT, true) }
        _config.value = read()
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.gapgpt.app/v1"
        const val DEFAULT_MODEL = "gpt-4o"
        /** Earlier defaults: a saved value equal to one of these is read as today's default. */
        private val OLD_DEFAULT_URLS = setOf("https://api.gapgpt.ir/v1")
        private val OLD_DEFAULT_MODELS = setOf("deepseek-v4.1-flash")
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_MODEL = "model"
        private const val KEY_API_KEY = "api_key"
        private const val KEY_CONSENT = "consent"
    }
}
