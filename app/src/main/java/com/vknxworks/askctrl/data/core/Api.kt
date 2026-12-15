package com.vknxworks.askctrl.data.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.util.Base64

/** Where to send a request: the API kind, its address and the key (Anthropic: without /v1; OpenAI and compatible: with it). */
data class Endpoint(val kind: Kind, val baseUrl: String, val key: String?) {
    override fun toString() = "Endpoint($kind, $baseUrl, key=${if (key.isNullOrEmpty()) "none" else "***"})"
}

/** A file sent with a message. */
class ApiFile(val name: String, val mime: String, val kind: AttachKind, val data: ByteArray)

/** One message of the history, as sent. [raw]: the provider's own content of an earlier answer, sent back as it came. */
data class Turn(val role: Role, val text: String, val files: List<ApiFile> = emptyList(), val raw: JsonElement? = null)

data class Params(
    val model: String = "",
    val system: String = "",
    val maxTokens: Int = 16000,
    /** Null: the model's own default (Claude's current models take none at all). */
    val temperature: Double? = null,
    /** "" (the model's default), "none", "low", "medium", "high", "xhigh", "max". */
    val effort: String = "",
    /** Ask for a readable summary of the model's thinking. */
    val showThinking: Boolean = false,
    /** Older Claude models (before 4.6): a thinking budget in tokens (0 = no thinking). */
    val thinkingBudget: Int = 0,
    val webSearch: Boolean = false,
    /** Claude: cache the conversation so far (cheaper long chats). */
    val caching: Boolean = false,
    /** Claude: retry a declined request on another model by itself. */
    val fallbacks: Boolean = false,
)

data class ApiError(
    /** HTTP status, 0 when the server couldn't be reached. */
    val status: Int,
    /** The provider's error type ("overloaded_error", "invalid_request_error") or "network", "connect", "timeout", "bad_response". */
    val kind: String,
    val message: String,
)

data class Outcome(
    val usage: Usage = Usage(),
    /** "end_turn", "max_tokens", "refusal", "pause_turn". */
    val stop: String = "",
    val raw: JsonElement? = null,
    /** The model that actually answered (a fallback may differ). */
    val model: String = "",
)

/** What a stream gives, in the same few kinds for every provider. */
sealed class Ev {
    data class Text(val text: String) : Ev()
    data class Thinking(val text: String) : Ev()
    /** A web search started (the query, once known). */
    data class Searching(val query: String) : Ev()
    data class Sources(val list: List<Source>) : Ev()
    /** The API's note, e.g. "fallback:<from>:<to>". */
    data class Notice(val text: String) : Ev()
    data class Done(val outcome: Outcome) : Ev()
    data class Error(val error: ApiError) : Ev()
}

// ---------------------------------------------------------------- JSON helpers

internal val ApiJson = Json { ignoreUnknownKeys = true; explicitNulls = false }

internal operator fun JsonElement?.get(key: String): JsonElement? = (this as? JsonObject)?.get(key)
internal fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
internal fun JsonElement?.num(): Long? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
internal fun JsonElement?.arr(): JsonArray? = this as? JsonArray
internal fun JsonElement?.isObj(): Boolean = this is JsonObject

internal fun obj(vararg pairs: Pair<String, Any?>): JsonObject = JsonObject(pairs.filter { it.second != null }.associate { it.first to json(it.second) })
internal fun arr(vararg items: Any?): JsonArray = JsonArray(items.map { json(it) })

internal fun json(v: Any?): JsonElement = when (v) {
    null -> JsonNull
    is JsonElement -> v
    is String -> JsonPrimitive(v)
    is Number -> JsonPrimitive(v)
    is Boolean -> JsonPrimitive(v)
    is List<*> -> JsonArray(v.map { json(it) })
    is Map<*, *> -> JsonObject(v.entries.associate { it.key.toString() to json(it.value) })
    else -> JsonPrimitive(v.toString())
}

/**
 * Talking to the providers: Claude's Messages API, OpenAI's Responses API, and the Chat Completions API every
 * OpenAI-compatible server speaks. The request bodies and stream parsers live here (pure Kotlin, tested on the JVM);
 * [Http] sends them. Port of AskCtrl for Linux's api.rs.
 */
object Api {
    const val ANTHROPIC_URL = "https://api.anthropic.com"
    const val OPENAI_URL = "https://api.openai.com/v1"
    const val ANTHROPIC_VERSION = "2026-10-21"
    const val FALLBACK_BETA = "server-side-fallback-2026-07-01"

    private fun b64(d: ByteArray) = Base64.getEncoder().encodeToString(d)
    private fun dataUrl(f: ApiFile) = "data:${f.mime};base64,${b64(f.data)}"
    private fun textFile(f: ApiFile) = "<file name=\"${f.name.replace('"', '\'')}\">\n${String(f.data, Charsets.UTF_8)}\n</file>"

    // ------------------------------------------------------------ request bodies

    /**
     * Claude's content blocks of an earlier answer, made safe to send back: before a fallback block, thinking and
     * tool calls go (the API's rule).
     */
    fun cleanRaw(raw: JsonElement): List<JsonElement> {
        val blocks = raw.arr()?.toList() ?: emptyList()
        val lastFallback = blocks.indexOfLast { it["type"].str() == "fallback" }
        return blocks.filterIndexed { i, b ->
            val t = b["type"].str().orEmpty()
            !(lastFallback >= 0 && i < lastFallback && t in setOf("thinking", "redacted_thinking", "tool_use", "server_tool_use"))
        }
    }

    private fun pushMerged(out: MutableList<Pair<String, MutableList<JsonElement>>>, role: String, content: List<JsonElement>) {
        if (content.isEmpty()) return
        val last = out.lastOrNull()
        if (last != null && last.first == role) last.second.addAll(content) else out += role to content.toMutableList()
    }

    fun anthropicBody(p: Params, turns: List<Turn>): JsonObject {
        val messages = mutableListOf<Pair<String, MutableList<JsonElement>>>()
        for (t in turns) {
            when (t.role) {
                Role.USER -> {
                    val c = mutableListOf<JsonElement>()
                    for (f in t.files) {
                        c += when (f.kind) {
                            AttachKind.IMAGE -> obj("type" to "image", "source" to obj("type" to "base64", "media_type" to f.mime, "data" to b64(f.data)))
                            AttachKind.PDF -> obj("type" to "document", "title" to f.name, "source" to obj("type" to "base64", "media_type" to "application/pdf", "data" to b64(f.data)))
                            AttachKind.TEXT -> obj("type" to "text", "text" to textFile(f))
                        }
                    }
                    if (t.text.isNotBlank()) c += obj("type" to "text", "text" to t.text)
                    pushMerged(messages, "user", c)
                }
                Role.ASSISTANT -> {
                    val c = when {
                        t.raw != null -> cleanRaw(t.raw)
                        t.text.isNotBlank() -> listOf(obj("type" to "text", "text" to t.text))
                        else -> emptyList()
                    }
                    // The conversation must start with you.
                    if (messages.isEmpty()) continue
                    pushMerged(messages, "assistant", c)
                }
            }
        }
        val body = linkedMapOf<String, JsonElement>(
            "model" to json(p.model),
            "max_tokens" to json(maxOf(p.maxTokens, 1)),
            "stream" to json(true),
            "messages" to JsonArray(messages.map { (role, c) -> obj("role" to role, "content" to JsonArray(c)) }),
        )
        if (p.system.isNotBlank()) body["system"] = arr(obj("type" to "text", "text" to p.system))
        if (Models.claudeAdaptive(p.model)) {
            body["thinking"] = if (p.showThinking) obj("type" to "adaptive", "display" to "summarized") else obj("type" to "adaptive")
            if (p.effort.isNotEmpty() && p.effort in Models.claudeEfforts(p.model)) body["output_config"] = obj("effort" to p.effort)
        } else if (p.thinkingBudget >= 1024 && p.thinkingBudget < p.maxTokens) {
            body["thinking"] = obj("type" to "enabled", "budget_tokens" to p.thinkingBudget)
        }
        // No temperature: API version 2026-10-21 refuses sampling settings on every Claude model.
        if (p.webSearch) {
            body["tools"] = arr(obj("type" to if (Models.claudeAdaptive(p.model)) "web_search_20260318" else "web_search_20250305", "name" to "web_search", "max_uses" to 5))
        }
        if (p.caching) body["cache_control"] = obj("type" to "ephemeral")
        if (p.fallbacks && Models.claudeFallbacks(p.model)) body["fallbacks"] = json("default")
        return JsonObject(body)
    }

    /** OpenAI's reasoning models take `reasoning`; the older chat models refuse it. */
    private fun openaiReasoning(model: String): Boolean {
        val m = model.lowercase()
        return m.startsWith("gpt-5") || m.startsWith("gpt-6") || m.startsWith("gpt-7") || (m.startsWith('o') && m.getOrNull(1)?.isDigit() == true)
    }

    fun responsesBody(p: Params, turns: List<Turn>): JsonObject {
        val input = mutableListOf<JsonElement>()
        for (t in turns) {
            when (t.role) {
                Role.USER -> {
                    val c = mutableListOf<JsonElement>()
                    for (f in t.files) {
                        c += when (f.kind) {
                            AttachKind.IMAGE -> obj("type" to "input_image", "image_url" to dataUrl(f))
                            AttachKind.PDF -> obj("type" to "input_file", "filename" to f.name, "file_data" to dataUrl(f))
                            AttachKind.TEXT -> obj("type" to "input_text", "text" to textFile(f))
                        }
                    }
                    if (t.text.isNotBlank()) c += obj("type" to "input_text", "text" to t.text)
                    if (c.isNotEmpty()) input += obj("role" to "user", "content" to JsonArray(c))
                }
                Role.ASSISTANT -> {
                    if (t.text.isNotBlank() && input.isNotEmpty()) input += obj("role" to "assistant", "content" to arr(obj("type" to "output_text", "text" to t.text)))
                }
            }
        }
        val body = linkedMapOf<String, JsonElement>(
            "model" to json(p.model), "input" to JsonArray(input), "stream" to json(true), "store" to json(false),
            "max_output_tokens" to json(maxOf(p.maxTokens, 16)),
        )
        if (p.system.isNotBlank()) body["instructions"] = json(p.system)
        if (openaiReasoning(p.model)) {
            val r = linkedMapOf<String, JsonElement>()
            if (p.effort.isNotEmpty()) r["effort"] = json(p.effort)
            if (p.showThinking) r["summary"] = json("auto")
            if (r.isNotEmpty()) body["reasoning"] = JsonObject(r)
        }
        p.temperature?.let { body["temperature"] = json(it) }
        if (p.webSearch) body["tools"] = arr(obj("type" to "web_search"))
        return JsonObject(body)
    }

    fun chatBody(p: Params, turns: List<Turn>): JsonObject {
        val messages = mutableListOf<JsonElement>()
        if (p.system.isNotBlank()) messages += obj("role" to "system", "content" to p.system)
        for (t in turns) {
            when (t.role) {
                Role.USER -> {
                    if (t.files.isEmpty()) {
                        if (t.text.isNotBlank()) messages += obj("role" to "user", "content" to t.text)
                        continue
                    }
                    val c = mutableListOf<JsonElement>()
                    for (f in t.files) {
                        c += when (f.kind) {
                            AttachKind.IMAGE -> obj("type" to "image_url", "image_url" to obj("url" to dataUrl(f)))
                            AttachKind.PDF -> obj("type" to "file", "file" to obj("filename" to f.name, "file_data" to dataUrl(f)))
                            AttachKind.TEXT -> obj("type" to "text", "text" to textFile(f))
                        }
                    }
                    if (t.text.isNotBlank()) c += obj("type" to "text", "text" to t.text)
                    messages += obj("role" to "user", "content" to JsonArray(c))
                }
                Role.ASSISTANT -> if (t.text.isNotBlank()) messages += obj("role" to "assistant", "content" to t.text)
            }
        }
        val body = linkedMapOf<String, JsonElement>(
            "model" to json(p.model), "messages" to JsonArray(messages), "stream" to json(true),
            "stream_options" to obj("include_usage" to true), "max_tokens" to json(maxOf(p.maxTokens, 16)),
        )
        p.temperature?.let { body["temperature"] = json(it) }
        if (p.effort.isNotEmpty()) body["reasoning_effort"] = json(p.effort)
        return JsonObject(body)
    }

    /** The error in a failed answer's body ({"error":{"type","message"}} in both APIs). */
    fun parseError(status: Int, body: String): ApiError {
        val v = runCatching { ApiJson.parseToJsonElement(body) }.getOrNull()
        val err = if (v["error"].isObj()) v["error"] else v
        val kind = err["type"].str() ?: err["code"].str() ?: "http_error"
        val msg = err["message"].str() ?: Conversation.takeChars(body, 300)
        return ApiError(status, kind, msg)
    }

    /** A model list (GET /models) as (id, name): Claude's `data` with display names, OpenAI's and Ollama's ids. */
    fun parseModels(status: Int, text: String): List<Pair<String, String>> {
        val v = runCatching { ApiJson.parseToJsonElement(text) }.getOrNull() ?: throw ApiException(ApiError(status, "invalid_response", "Not a model list"))
        val list = v["data"].arr() ?: v["models"].arr() ?: JsonArray(emptyList())
        return list.mapNotNull { m ->
            val id = m["id"].str() ?: m["name"].str() ?: return@mapNotNull null
            id to (m["display_name"].str() ?: Models.displayName(id))
        }
    }
}

class ApiException(val error: ApiError) : Exception(error.kind)

/** A stream parser for one provider's events. */
interface StreamParser {
    fun event(e: SseEvent): List<Ev>
    fun finish(): Outcome
}

/** Claude's Messages stream: message_start, content_block_start/delta/stop, message_delta, message_stop, ping, error. */
class AnthropicStream : StreamParser {
    private val blocks = mutableListOf<MutableMap<String, JsonElement>>()
    private val jsonParts = mutableListOf<StringBuilder>()
    private var usage = Usage()
    private var stop = ""
    private var model = ""

    private fun usageFrom(v: JsonElement?) {
        if (v !is JsonObject) return
        // message_delta's usage is cumulative: take the larger.
        v["input_tokens"].num()?.let { usage = usage.copy(input = maxOf(usage.input, it)) }
        v["output_tokens"].num()?.let { usage = usage.copy(output = maxOf(usage.output, it)) }
        v["cache_read_input_tokens"].num()?.let { usage = usage.copy(cacheRead = maxOf(usage.cacheRead, it)) }
        v["cache_creation_input_tokens"].num()?.let { usage = usage.copy(cacheWrite = maxOf(usage.cacheWrite, it)) }
        v["server_tool_use"]["web_search_requests"].num()?.let { usage = usage.copy(searches = maxOf(usage.searches, it)) }
    }

    private fun index(v: JsonElement): Int = v["index"].num()?.toInt() ?: (blocks.size - 1).coerceAtLeast(0)

    override fun event(e: SseEvent): List<Ev> {
        val v = runCatching { ApiJson.parseToJsonElement(e.data) }.getOrNull() ?: return emptyList()
        val kind = v["type"].str() ?: e.event
        val out = mutableListOf<Ev>()
        when (kind) {
            "message_start" -> {
                model = v["message"]["model"].str().orEmpty()
                usageFrom(v["message"]["usage"])
            }
            "content_block_start" -> {
                val b = (v["content_block"] as? JsonObject) ?: JsonObject(emptyMap())
                when (b["type"].str()) {
                    "text" -> b["text"].str()?.takeIf { it.isNotEmpty() }?.let { out += Ev.Text(it) }
                    "thinking" -> b["thinking"].str()?.takeIf { it.isNotEmpty() }?.let { out += Ev.Thinking(it) }
                    "server_tool_use" -> out += Ev.Searching("")
                    "web_search_tool_result" -> {
                        val list = b["content"].arr()?.filter { it["type"].str() == "web_search_result" }
                            ?.map { Source(it["title"].str().orEmpty(), it["url"].str().orEmpty()) }.orEmpty()
                        if (list.isNotEmpty()) out += Ev.Sources(list)
                    }
                    "fallback" -> out += Ev.Notice("fallback:${b["from"]["model"].str().orEmpty()}:${b["to"]["model"].str().orEmpty()}")
                }
                blocks += b.toMutableMap()
                jsonParts += StringBuilder()
            }
            "content_block_delta" -> {
                val i = index(v)
                val d = v["delta"]
                val b = blocks.getOrNull(i) ?: return out
                when (d["type"].str()) {
                    "text_delta" -> {
                        val t = d["text"].str().orEmpty()
                        b["text"] = JsonPrimitive(b["text"].str().orEmpty() + t)
                        out += Ev.Text(t)
                    }
                    "thinking_delta" -> {
                        val t = d["thinking"].str().orEmpty()
                        b["thinking"] = JsonPrimitive(b["thinking"].str().orEmpty() + t)
                        out += Ev.Thinking(t)
                    }
                    "signature_delta" -> b["signature"] = JsonPrimitive(b["signature"].str().orEmpty() + d["signature"].str().orEmpty())
                    "input_json_delta" -> jsonParts.getOrNull(i)?.append(d["partial_json"].str().orEmpty())
                    "citations_delta" -> {
                        val c = d["citation"] ?: JsonNull
                        c["url"].str()?.let { url -> out += Ev.Sources(listOf(Source(c["title"].str().orEmpty(), url))) }
                        val list = b["citations"].arr()?.toMutableList() ?: mutableListOf()
                        list += c
                        b["citations"] = JsonArray(list)
                    }
                }
            }
            "content_block_stop" -> {
                val i = index(v)
                val b = blocks.getOrNull(i)
                val p = jsonParts.getOrNull(i)
                if (b != null && p != null && p.isNotEmpty()) {
                    val input = runCatching { ApiJson.parseToJsonElement(p.toString()) }.getOrNull()
                    if (input != null) {
                        if (b["type"].str() == "server_tool_use") input["query"].str()?.let { out += Ev.Searching(it) }
                        b["input"] = input
                    }
                }
            }
            "message_delta" -> {
                v["delta"]["stop_reason"].str()?.let { stop = it }
                usageFrom(v["usage"])
            }
            "error" -> {
                val err = v["error"]
                out += Ev.Error(ApiError(0, err["type"].str() ?: "error", err["message"].str() ?: "error"))
            }
        }
        return out
    }

    override fun finish(): Outcome {
        // Server tool calls without their input can't be sent back.
        val list = blocks.map { b ->
            if (b["type"].str() == "server_tool_use" && b["input"] !is JsonObject) b["input"] = JsonObject(emptyMap())
            JsonObject(b)
        }
        return Outcome(usage, stop.ifEmpty { "end_turn" }, JsonArray(list), model)
    }
}

/** OpenAI's Responses stream (typed events: response.output_text.delta, …, response.completed). */
class ResponsesStream : StreamParser {
    private var usage = Usage()
    private var stop = ""
    private var model = ""
    private var hadSummaryPart = false

    private fun takeUsage(r: JsonElement?) {
        val us = r["usage"]
        if (us is JsonObject) {
            val cached = us["input_tokens_details"]["cached_tokens"].num() ?: 0
            usage = usage.copy(
                input = ((us["input_tokens"].num() ?: 0) - cached).coerceAtLeast(0),
                cacheRead = cached,
                output = us["output_tokens"].num() ?: 0,
                reasoning = us["output_tokens_details"]["reasoning_tokens"].num() ?: 0,
            )
        }
        r["model"].str()?.let { model = it }
    }

    override fun event(e: SseEvent): List<Ev> {
        val v = runCatching { ApiJson.parseToJsonElement(e.data) }.getOrNull() ?: return emptyList()
        val kind = v["type"].str() ?: e.event
        val out = mutableListOf<Ev>()
        when (kind) {
            "response.created" -> v["response"]["model"].str()?.let { model = it }
            "response.output_text.delta" -> out += Ev.Text(v["delta"].str().orEmpty())
            "response.reasoning_summary_part.added" -> {
                if (hadSummaryPart) out += Ev.Thinking("\n\n")
                hadSummaryPart = true
            }
            "response.reasoning_summary_text.delta" -> out += Ev.Thinking(v["delta"].str().orEmpty())
            "response.web_search_call.in_progress", "response.web_search_call.searching" -> out += Ev.Searching("")
            "response.output_item.done" -> {
                val it = v["item"]
                if (it["type"].str() == "web_search_call") {
                    usage = usage.copy(searches = usage.searches + 1)
                    it["action"]["query"].str()?.let { q -> out += Ev.Searching(q) }
                }
            }
            "response.output_text.annotation.added" -> {
                val a = v["annotation"]
                a["url"].str()?.let { url -> out += Ev.Sources(listOf(Source(a["title"].str().orEmpty(), url))) }
            }
            "response.completed" -> {
                takeUsage(v["response"])
                stop = "end_turn"
            }
            "response.incomplete" -> {
                takeUsage(v["response"])
                stop = if (v["response"]["incomplete_details"]["reason"].str() == "content_filter") "refusal" else "max_tokens"
            }
            "response.failed" -> {
                val err = v["response"]["error"]
                out += Ev.Error(ApiError(0, err["code"].str() ?: "error", err["message"].str() ?: "The response failed"))
            }
            "error" -> out += Ev.Error(ApiError(0, v["code"].str() ?: "error", v["message"].str() ?: "error"))
        }
        return out
    }

    override fun finish() = Outcome(usage, stop.ifEmpty { "end_turn" }, null, model)
}

/** Chat Completions chunks: `data: {choices:[{delta:{content}}]}` … `data: [DONE]`. */
class ChatStream : StreamParser {
    private var usage = Usage()
    private var stop = ""
    private var model = ""

    override fun event(e: SseEvent): List<Ev> {
        if (e.data.trim() == "[DONE]") return emptyList()
        val v = runCatching { ApiJson.parseToJsonElement(e.data) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<Ev>()
        val err = v["error"]
        if (err is JsonObject) {
            out += Ev.Error(ApiError((err["code"].num() ?: 0).toInt(), err["type"].str() ?: "error", err["message"].str() ?: "error"))
            return out
        }
        v["model"].str()?.let { model = it }
        val c = v["choices"].arr()?.firstOrNull()
        if (c != null) {
            val d = c["delta"]
            for (key in listOf("reasoning_content", "reasoning")) {
                val t = d[key].str()
                if (!t.isNullOrEmpty()) {
                    out += Ev.Thinking(t)
                    break
                }
            }
            d["content"].str()?.takeIf { it.isNotEmpty() }?.let { out += Ev.Text(it) }
            c["finish_reason"].str()?.let { f ->
                stop = when (f) {
                    "length" -> "max_tokens"
                    "content_filter" -> "refusal"
                    else -> "end_turn"
                }
            }
        }
        val us = v["usage"]
        if (us is JsonObject) {
            val cached = us["prompt_tokens_details"]["cached_tokens"].num() ?: 0
            usage = usage.copy(
                input = ((us["prompt_tokens"].num() ?: 0) - cached).coerceAtLeast(0),
                cacheRead = cached,
                output = us["completion_tokens"].num() ?: 0,
                reasoning = us["completion_tokens_details"]["reasoning_tokens"].num() ?: 0,
            )
        }
        return out
    }

    override fun finish() = Outcome(usage, stop.ifEmpty { "end_turn" }, null, model)
}
