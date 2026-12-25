package com.vknxworks.askctrl.data.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.io.InputStream
import java.net.ConnectException
import java.net.HttpRetryException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** A request in flight; [cancel] stops it from another thread (the Stop button). */
class HttpCall {
    @Volatile
    private var conn: HttpURLConnection? = null

    @Volatile
    var cancelled = false
        private set

    internal fun attach(c: HttpURLConnection) {
        conn = c
        if (cancelled) c.disconnect()
    }

    fun cancel() {
        cancelled = true
        runCatching { conn?.disconnect() }
    }
}

/**
 * Sends the requests [Api] builds, with the platform's HttpURLConnection (no extra library). The API key only
 * ever goes in the request header; nothing here logs, and redirects are never followed, so a key can't be sent
 * on to another host. Each request streams (Server-Sent Events) through a [StreamParser].
 */
object Http {
    var userAgent = "AskCtrl"
    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 300_000

    private fun open(ep: Endpoint, path: String, body: JsonObject?, beta: String?, call: HttpCall?): HttpURLConnection {
        val base = ep.baseUrl.trim().trimEnd('/')
        val url = if (ep.kind == Kind.ANTHROPIC) "$base/v1/$path" else "$base/$path"
        val u = URL(url)
        if (u.protocol != "https" && u.protocol != "http") throw IOException("unsupported address")
        val c = u.openConnection() as HttpURLConnection
        call?.attach(c)
        c.instanceFollowRedirects = false
        c.connectTimeout = CONNECT_TIMEOUT_MS
        c.readTimeout = READ_TIMEOUT_MS
        c.useCaches = false
        c.setRequestProperty("User-Agent", userAgent)
        when (ep.kind) {
            Kind.ANTHROPIC -> {
                c.setRequestProperty("anthropic-version", Api.ANTHROPIC_VERSION)
                ep.key?.takeIf { it.isNotEmpty() }?.let { c.setRequestProperty("x-api-key", it) }
                beta?.let { c.setRequestProperty("anthropic-beta", it) }
            }
            else -> ep.key?.takeIf { it.isNotEmpty() }?.let { c.setRequestProperty("Authorization", "Bearer $it") }
        }
        if (body != null) {
            val bytes = body.toString().toByteArray(Charsets.UTF_8)
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            // Streamed, so it goes out once: a request kept in memory is sent again by the phone itself when the
            // connection ends before the answer, and each one is paid for.
            c.setFixedLengthStreamingMode(bytes.size)
            c.outputStream.use { it.write(bytes) }
        } else {
            c.requestMethod = "GET"
        }
        return c
    }

    /** What went wrong on the network, without the address (it can carry a query) or the headers. */
    fun netError(e: Throwable): ApiError {
        val what = when (e) {
            is SocketTimeoutException -> "timeout"
            is ConnectException, is UnknownHostException, is NoRouteToHostException -> "connect"
            else -> "network"
        }
        return ApiError(0, what, e.javaClass.simpleName)
    }

    private fun readAll(s: InputStream?, limit: Int = 64 * 1024): String {
        if (s == null) return ""
        return s.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (out.size() < limit) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
            }
            out.toString(Charsets.UTF_8.name())
        }
    }

    /**
     * Streams one answer for [turns]; every event goes to [send]. Claude's `pause_turn` (a long web search) is
     * continued by itself, up to 4 times. Ends with exactly one Done or Error (nothing after a cancel).
     */
    fun stream(ep: Endpoint, params: Params, turns: List<Turn>, call: HttpCall = HttpCall(), send: (Ev) -> Unit) {
        val history = turns.toMutableList()
        var p = params
        var retriedSummary = false
        var total = Outcome()
        val rawAll = mutableListOf<JsonElement>()
        var round = 0
        while (round < 5) {
            if (call.cancelled) return
            val (path, body, beta) = when (ep.kind) {
                Kind.ANTHROPIC -> {
                    val b = Api.anthropicBody(p, history)
                    Triple("messages", b, if (b.containsKey("fallbacks")) Api.FALLBACK_BETA else null)
                }
                Kind.OPENAI -> Triple("responses", Api.responsesBody(p, history), null)
                Kind.COMPATIBLE -> Triple("chat/completions", Api.chatBody(p, history), null)
            }
            val conn: HttpURLConnection
            val status: Int
            var sent = false
            try {
                conn = open(ep, path, body, beta, call)
                sent = true
                status = try { conn.responseCode } catch (e: HttpRetryException) { e.responseCode() }
            } catch (e: Exception) {
                // Gone out without an answer: it may have been carried out, and counted.
                if (!call.cancelled) send(Ev.Error(if (sent) ApiError(0, "no_answer", e.javaClass.simpleName) else netError(e)))
                return
            }
            if (status !in 200..299) {
                val text = runCatching { readAll(conn.errorStream) }.getOrDefault("")
                conn.disconnect()
                val err = Api.parseError(status, text)
                // OpenAI only gives reasoning summaries to verified organisations: ask again without one.
                if (ep.kind == Kind.OPENAI && status == 400 && p.showThinking && !retriedSummary &&
                    (err.message.contains("summary") || err.message.contains("verif"))
                ) {
                    retriedSummary = true
                    p = p.copy(showThinking = false)
                    continue
                }
                if (!call.cancelled) send(Ev.Error(err))
                return
            }
            val parser: StreamParser = when (ep.kind) {
                Kind.ANTHROPIC -> AnthropicStream()
                Kind.OPENAI -> ResponsesStream()
                Kind.COMPATIBLE -> ChatStream()
            }
            val sse = SseParser()
            // An answer that isn't a stream of events (an HTML page, a JSON object, nothing) is an error, not an empty answer.
            var events = 0
            var failed = false
            fun handle(list: List<SseEvent>) {
                for (e in list) {
                    events++
                    for (ev in parser.event(e)) {
                        if (ev is Ev.Error) failed = true
                        send(ev)
                    }
                }
            }
            try {
                conn.inputStream.use { input ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        handle(sse.feed(buf, n))
                        if (failed) return
                    }
                }
            } catch (e: Exception) {
                if (!call.cancelled) send(Ev.Error(netError(e)))
                return
            } finally {
                conn.disconnect()
            }
            if (call.cancelled) return
            handle(sse.finish())
            if (failed) return
            if (events == 0) {
                send(Ev.Error(ApiError(status, "bad_response", "")))
                return
            }
            val out = parser.finish()
            total = total.copy(usage = total.usage + out.usage, model = out.model, stop = out.stop)
            (out.raw as? JsonArray)?.let { rawAll.addAll(it) }
            if (out.stop == "pause_turn" && ep.kind == Kind.ANTHROPIC && round < 4) {
                history += Turn(Role.ASSISTANT, "", emptyList(), out.raw)
                round++
                continue
            }
            break
        }
        if (ep.kind == Kind.ANTHROPIC) total = total.copy(raw = JsonArray(rawAll))
        send(Ev.Done(total))
    }

    /** The provider's models (GET /models), newest first as the provider lists them. */
    fun listModels(ep: Endpoint): List<Pair<String, String>> {
        val path = if (ep.kind == Kind.ANTHROPIC) "models?limit=100" else "models"
        val conn = try {
            open(ep, path, null, null, null)
        } catch (e: Exception) {
            throw ApiException(netError(e))
        }
        try {
            val status = try {
                conn.responseCode
            } catch (e: Exception) {
                throw ApiException(netError(e))
            }
            val text = try {
                readAll(if (status in 200..299) conn.inputStream else conn.errorStream, 4 * 1024 * 1024)
            } catch (e: Exception) {
                throw ApiException(netError(e))
            }
            if (status !in 200..299) throw ApiException(Api.parseError(status, text))
            return Api.parseModels(status, text)
        } finally {
            conn.disconnect()
        }
    }
}
