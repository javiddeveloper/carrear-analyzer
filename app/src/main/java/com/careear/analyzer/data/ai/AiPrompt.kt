package com.careear.analyzer.data.ai

/** One request as it goes to the model; built by pure functions so tests can read it. */
data class AiPrompt(val system: String, val user: String, val maxTokens: Int)

suspend fun AiClient.ask(prompt: AiPrompt): AiAnswer = chatJson(prompt.system, prompt.user, prompt.maxTokens)
