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

    val balance: StateFlow<com.careear.analyzer.data.ai.AiBalance?> = client.balance

    private val _balanceError = MutableStateFlow<String?>(null)
    val balanceError: StateFlow<String?> = _balanceError.asStateFlow()
    private val _balanceLoading = MutableStateFlow(false)
    val balanceLoading: StateFlow<Boolean> = _balanceLoading.asStateFlow()

    init { if (settings.config.value.hasKey) refreshBalance() }

    fun refreshBalance() {
        if (_balanceLoading.value) return
        _balanceLoading.value = true
        viewModelScope.launch {
            _balanceError.value = runCatching { client.refreshBalance() }.exceptionOrNull()?.let { it.message ?: it.javaClass.simpleName }
            _balanceLoading.value = false
        }
    }

    private val _test = MutableStateFlow<TestState>(TestState.Idle)
    val test: StateFlow<TestState> = _test.asStateFlow()

    fun save(baseUrl: String, model: String, apiKey: String) {
        settings.save(baseUrl, model, apiKey)
        _test.value = TestState.Idle
        if (settings.config.value.hasKey) refreshBalance()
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
