package com.careear.analyzer.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careear.analyzer.data.ai.AiClient
import com.careear.analyzer.data.ai.AiSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface TestState {
    data object Idle : TestState
    data object Running : TestState
    data object Ok : TestState
    data class Failed(val message: String) : TestState
}

class AiSettingsViewModel(private val settings: AiSettings, private val client: AiClient) : ViewModel() {
    val config: StateFlow<AiSettings.Config> = settings.config

    private val _test = MutableStateFlow<TestState>(TestState.Idle)
    val test: StateFlow<TestState> = _test.asStateFlow()

    fun save(baseUrl: String, model: String, apiKey: String) {
        settings.save(baseUrl, model, apiKey)
        _test.value = TestState.Idle
    }

    fun clearKey() {
        settings.clearKey()
        _test.value = TestState.Idle
    }

    /** Sends a tiny request with the saved settings. */
    fun testConnection() {
        _test.value = TestState.Running
        viewModelScope.launch {
            _test.value = runCatching {
                client.chatJson("Reply with the JSON object {\"ok\": true} and nothing else.", "ping", maxTokens = 20)
            }.fold({ TestState.Ok }, { TestState.Failed(it.message ?: it.javaClass.simpleName) })
        }
    }
}
