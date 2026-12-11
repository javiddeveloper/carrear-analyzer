package com.careear.analyzer.data.ai

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class AiException(message: String) : IOException(message)

/** The model's JSON answer and the tokens it cost (0 when the service doesn't report usage). */
data class AiAnswer(val json: String, val promptTokens: Int, val completionTokens: Int)

/** Remaining credit on the AI service's account, in its unit (USD/USDT on GapGPT). */
data class AiBalance(val remaining: Double, val unlimited: Boolean, val used: Double = 0.0, val checkedAt: Long = System.currentTimeMillis())

/** Calls an OpenAI-compatible `/chat/completions` endpoint and returns the model's JSON answer. */
class AiClient(
    private val settings: AiSettings,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        // Between streamed chunks; a model may think for a while before its first token.
        .readTimeout(90, TimeUnit.SECONDS)
        .build(),
) {
    private val _received = MutableStateFlow<Int?>(null)
    /** Characters of the answer received so far, while a request runs; null otherwise. */
    val received: StateFlow<Int?> = _received.asStateFlow()

    private val _balance = MutableStateFlow<AiBalance?>(null)
    /** The last balance read; refreshed after each request. Null until read or if the service has none. */
    val balance: StateFlow<AiBalance?> = _balance.asStateFlow()

    /**
     * Reads the credit left, from the OpenAI-style billing endpoints that one-api/new-api gateways
     * (GapGPT among them) keep: the limit is everything ever charged, usage is spent (in cents).
     */
    suspend fun refreshBalance(): AiBalance = withContext(Dispatchers.IO) {
        val key = settings.apiKey() ?: throw AiException("کلید API ذخیره نشده.")
        val base = settings.config.value.baseUrl.trimEnd('/')
        fun get(path: String): JsonObject {
            val request = Request.Builder().url(base + path).header("Authorization", "Bearer $key").build()
            http.newCall(request).execute().use { r ->
                val body = r.body?.string().orEmpty()
                if (!r.isSuccessful) throw AiException(if (r.code == 404) "این سرویس موجودی را گزارش نمی‌کند." else describeError(r.code, body))
                return Json.parseToJsonElement(body).jsonObject
            }
        }
        val limit = get("/dashboard/billing/subscription")["hard_limit_usd"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
            ?: throw AiException("پاسخ موجودی قابل‌خواندن نبود.")
        val today = java.time.LocalDate.now()
        val used = get("/dashboard/billing/usage?start_date=${today.minusDays(99)}&end_date=${today.plusDays(1)}")["total_usage"]
            ?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: 0.0
        // A key without its own cap reports a huge limit: there's no balance to show for it.
        val balance = AiBalance(remaining = (limit - used / 100).coerceAtLeast(0.0), unlimited = limit >= UNLIMITED, used = used / 100)
        Log.d(TAG, "balance: ${if (balance.unlimited) "unlimited" else "%.3f".format(balance.remaining)}, used %.3f".format(balance.used))
        _balance.value = balance
        balance
    }

    /** Asks for a JSON object; returns its text, without any code fence around it. */
    suspend fun chatJson(system: String, user: String, maxTokens: Int = 1_500): AiAnswer = withContext(Dispatchers.IO) {
        val key = settings.apiKey() ?: throw AiException("کلید API ذخیره نشده؛ از «پروفایل ← هوش مصنوعی» واردش کنید.")
        val config = settings.config.value
        _received.value = 0
        val reply = try {
            post(config, key, system, user, maxTokens, jsonMode = true)
        } catch (e: AiException) {
            // A gateway may refuse a parameter it doesn't know; the prompt asks for JSON anyway.
            if (e.message?.contains("HTTP 400") == true) post(config, key, system, user, maxTokens, jsonMode = false, noThinking = false) else throw e
        } finally {
            _received.value = null
        }
        // The request cost credit: update the balance shown, quietly.
        runCatching { refreshBalance() }
        Log.i(TAG, "${config.model}: sent ${system.length + user.length} chars, ${reply.promptTokens} prompt + ${reply.completionTokens} completion tokens")
        reply.copy(json = extractJson(reply.json) ?: throw AiException("پاسخ مدل قابل‌خواندن نبود."))
    }

    /**
     * Streams the answer (server-sent events), so a slow model that thinks first doesn't hit the
     * read timeout: the timeout only applies between chunks.
     */
    private fun post(
        config: AiSettings.Config, key: String, system: String, user: String, maxTokens: Int,
        jsonMode: Boolean, noThinking: Boolean = true,
    ): AiAnswer {
        val body = buildJsonObject {
            put("model", config.model)
            put("temperature", 0.2)
            // Caps the answer, the costly part; prompts also ask for short lists.
            put("max_tokens", maxTokens)
            put("stream", true)
            put("stream_options", buildJsonObject { put("include_usage", true) })
            put("messages", buildJsonArray {
                add(buildJsonObject { put("role", "system"); put("content", system) })
                add(buildJsonObject { put("role", "user"); put("content", user) })
            })
            if (jsonMode) put("response_format", buildJsonObject { put("type", "json_object") })
            if (noThinking) {
                // Extraction and comparison need no long reasoning; thinking only adds minutes and tokens.
                // Gateways read one of these: DeepSeek's own, or the vLLM/SGLang chat-template switch.
                put("thinking", buildJsonObject { put("type", "disabled") })
                put("chat_template_kwargs", buildJsonObject { put("thinking", false); put("enable_thinking", false) })
            }
        }.toString()
        val request = Request.Builder()
            .url(config.baseUrl.trimEnd('/') + "/chat/completions")
            .header("Authorization", "Bearer $key")
            .header("Accept", "text/event-stream")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        val started = System.currentTimeMillis()
        try {
            http.newCall(request).execute().use { res ->
                if (!res.isSuccessful) throw AiException(describeError(res.code, res.body?.string().orEmpty()))
                val source = res.body?.source() ?: throw AiException("پاسخ خالی از سرویس")
                val stream = StreamReader()
                // A gateway may ignore "stream" and send one JSON body instead.
                val first = source.readUtf8Line() ?: throw AiException("پاسخ خالی از سرویس")
                if (!first.startsWith("data:") && first.isNotBlank() && !first.startsWith(":")) {
                    return parseWhole(first + "\n" + source.readUtf8())
                }
                stream.line(first)
                var lastLog = started
                while (!stream.done) {
                    val now = System.currentTimeMillis()
                    if (now - lastLog > 10_000) {
                        lastLog = now
                        Log.i(TAG, "streaming ${(now - started) / 1000}s: ${stream.lines} lines, answer ${stream.content.length} chars, thinking ${stream.reasoningChars} chars, tail=${stream.content.toString().takeLast(40).replace("\n", "⏎")}")
                    }
                    if (now - started > MAX_TOTAL_MS) throw AiException("پاسخ مدل بیش از حد طول کشید.")
                    stream.line(source.readUtf8Line() ?: break)
                    _received.value = stream.content.length
                }
                Log.i(TAG, "first token after ${stream.firstTokenAt?.minus(started)} ms, done after ${System.currentTimeMillis() - started} ms, thinking ${stream.reasoningChars} chars")
                if (stream.content.isEmpty()) throw AiException("مدل پاسخی نداد" + (stream.finishReason?.let { " ($it)" } ?: ""))
                return AiAnswer(stream.content.toString(), stream.promptTokens, stream.completionTokens)
            }
        } catch (e: AiException) {
            throw e
        } catch (e: IOException) {
            throw AiException("اتصال به ${config.host} برقرار نشد: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun parseWhole(text: String): AiAnswer = runCatching {
        val root = Json.parseToJsonElement(text).jsonObject
        val content = root["choices"]!!.jsonArray[0].jsonObject["message"]!!.jsonObject["content"]!!.jsonPrimitive.content
        val usage = root["usage"] as? JsonObject
        AiAnswer(content, usage.int("prompt_tokens"), usage.int("completion_tokens"))
    }.getOrElse { throw AiException("پاسخ سرویس قالب OpenAI نداشت.") }

    /** Collects an OpenAI-style event stream: `data: {chunk}` lines, ending with `data: [DONE]`. */
    internal class StreamReader {
        val content = StringBuilder()
        var reasoningChars = 0
        var promptTokens = 0
        var completionTokens = 0
        var finishReason: String? = null
        var firstTokenAt: Long? = null
        var done = false

        var lines = 0

        fun line(raw: String) {
            lines++
            val line = raw.trim()
            if (!line.startsWith("data:")) return
            val data = line.removePrefix("data:").trim()
            if (data == "[DONE]") { done = true; return }
            val chunk = runCatching { Json.parseToJsonElement(data).jsonObject }.getOrNull() ?: return
            (chunk["usage"] as? JsonObject)?.let {
                promptTokens = it.int("prompt_tokens")
                completionTokens = it.int("completion_tokens")
            }
            val choice = (chunk["choices"] as? JsonArray)?.firstOrNull()?.jsonObject ?: return
            choice["finish_reason"]?.jsonPrimitive?.contentOrNull?.let { finishReason = it }
            val delta = choice["delta"] as? JsonObject ?: return
            // Thinking models stream their thoughts first, under either name.
            (delta["reasoning_content"] ?: delta["reasoning"])?.jsonPrimitive?.contentOrNull?.let { reasoningChars += it.length }
            delta["content"]?.jsonPrimitive?.contentOrNull?.let {
                if (firstTokenAt == null && it.isNotEmpty()) firstTokenAt = System.currentTimeMillis()
                content.append(it)
            }
        }
    }

    companion object {
        private const val TAG = "AiClient"
        private const val UNLIMITED = 1_000_000.0
        /** Longest a whole answer may take. */
        private const val MAX_TOTAL_MS = 600_000L

        private fun JsonObject?.int(name: String) = this?.get(name)?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
        private val LENIENT = Json { ignoreUnknownKeys = true }

        internal fun describeError(code: Int, body: String): String {
            val detail = runCatching {
                val e = LENIENT.parseToJsonElement(body).jsonObject["error"]
                (e as? JsonPrimitive)?.contentOrNull ?: e?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
            }.getOrNull()?.take(200)
            val reason = when (code) {
                401 -> "کلید API نامعتبر است"
                402 -> "اعتبار حساب کافی نیست"
                403 -> "دسترسی رد شد"
                404 -> "آدرس سرویس یا نام مدل درست نیست"
                429 -> "درخواست‌ها زیاد شده؛ کمی بعد دوباره امتحان کنید"
                in 500..599 -> "سرویس موقتاً در دسترس نیست"
                else -> "خطای سرویس"
            }
            return "$reason (HTTP $code)" + (detail?.let { ": $it" } ?: "")
        }

        /** The JSON object in a model answer, dropping ```json fences or text around it. */
        internal fun extractJson(content: String): String? {
            val start = content.indexOf('{')
            val end = content.lastIndexOf('}')
            return if (start in 0 until end) content.substring(start, end + 1) else null
        }
    }
}
