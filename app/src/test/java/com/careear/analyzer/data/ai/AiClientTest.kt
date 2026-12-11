package com.careear.analyzer.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiClientTest {
    @Test fun extractsJsonFromCodeFence() =
        assertEquals("{\"a\": 1}", AiClient.extractJson("```json\n{\"a\": 1}\n```"))

    @Test fun extractsJsonFromSurroundingText() =
        assertEquals("{\"a\": {\"b\": 2}}", AiClient.extractJson("Here: {\"a\": {\"b\": 2}} done"))

    @Test fun noJson() = assertNull(AiClient.extractJson("sorry"))

    @Test fun describesOpenAiStyleError() {
        val m = AiClient.describeError(401, """{"error":{"message":"Invalid API key"}}""")
        assertTrue(m, m.startsWith("کلید API نامعتبر است (HTTP 401)") && m.endsWith("Invalid API key"))
    }

    @Test fun describesErrorWithoutBody() = assertEquals("اعتبار حساب کافی نیست (HTTP 402)", AiClient.describeError(402, "<html>"))

    @Test fun readsEventStream() {
        val r = AiClient.StreamReader()
        listOf(
            """data: {"choices":[{"delta":{"reasoning_content":"thinking…"}}]}""",
            "",
            """data: {"choices":[{"delta":{"content":"{\"a\""}}]}""",
            """data: {"choices":[{"delta":{"content":": 1}"},"finish_reason":"stop"}]}""",
            """data: {"choices":[],"usage":{"prompt_tokens":12,"completion_tokens":5}}""",
            "data: [DONE]",
        ).forEach(r::line)
        assertEquals("{\"a\": 1}", r.content.toString())
        assertEquals(12, r.promptTokens)
        assertEquals(5, r.completionTokens)
        assertEquals("stop", r.finishReason)
        assertTrue(r.done && r.reasoningChars > 0)
    }
}
