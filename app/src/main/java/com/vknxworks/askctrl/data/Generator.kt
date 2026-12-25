package com.vknxworks.askctrl.data

import android.content.Context
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.data.core.ApiError
import com.vknxworks.askctrl.data.core.ApiFile
import com.vknxworks.askctrl.data.core.Conversation
import com.vknxworks.askctrl.data.core.Ev
import com.vknxworks.askctrl.data.core.Http
import com.vknxworks.askctrl.data.core.HttpCall
import com.vknxworks.askctrl.data.core.Kind
import com.vknxworks.askctrl.data.core.Models
import com.vknxworks.askctrl.data.core.Node
import com.vknxworks.askctrl.data.core.Params
import com.vknxworks.askctrl.data.core.Role
import com.vknxworks.askctrl.data.core.Source
import com.vknxworks.askctrl.data.core.Turn
import com.vknxworks.askctrl.data.settings.SettingsRepository
import com.vknxworks.askctrl.data.store.ApiKeys
import com.vknxworks.askctrl.data.store.ChatStore
import com.vknxworks.askctrl.data.store.Providers
import com.vknxworks.askctrl.data.store.UsageCounter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What an answer being written has so far. */
data class Live(
    val node: String,
    val text: String = "",
    val thinking: String = "",
    /** A web search is running: its query ("" until known). */
    val searching: String? = null,
    val sources: List<Source> = emptyList(),
    val notice: String = "",
)

fun now(): Long = System.currentTimeMillis() / 1000

/**
 * Writes answers: one at a time per chat, streamed from the provider into [live] while it comes, then saved into the
 * chat. Runs in the app's scope, so an answer keeps coming while you look at other chats or AskCtrl is in the
 * background (as long as Android keeps the app running, like AskCtrl for Linux while its window is open).
 */
class Generator(
    private val context: Context,
    private val scope: CoroutineScope,
    private val settings: SettingsRepository,
    private val store: ChatStore,
    private val keys: ApiKeys,
    private val usage: UsageCounter,
) {
    private val _live = MutableStateFlow<Map<String, Live>>(emptyMap())
    /** Chat id → the answer being written there. */
    val live: StateFlow<Map<String, Live>> = _live

    private val calls = java.util.concurrent.ConcurrentHashMap<String, HttpCall>()

    fun generating(conv: String): String? = _live.value[conv]?.node

    private fun systemPrompt(c: Conversation): String {
        val parts = mutableListOf<String>()
        store.project(c.project)?.instructions?.trim()?.takeIf { it.isNotEmpty() }?.let { parts += it }
        settings.settings.value.aboutYou.trim().takeIf { it.isNotEmpty() }?.let { parts += "About the user (their own words):\n$it" }
        return parts.joinToString("\n\n")
    }

    /** Writes a new answer under the message [userNode], with [provider] and [model]. */
    fun generate(convId: String, userNode: String, provider: String, model: String) {
        if (generating(convId) != null) return
        // The servers and addresses you chose are in the settings: without them a question could go somewhere else.
        val refusal = settings.refusal(provider)
        val c0 = store.chat(convId) ?: return
        val (c, nodeId) = c0.push(Node(role = Role.ASSISTANT, provider = provider, model = model, created = now()), userNode)
        store.save(c.copy(updated = now()))
        val s = settings.settings.value
        val kind = Providers.kind(s, provider)
        // The history as sent: up to and including your message.
        val path = c.path().filter { it.id != nodeId }
        val params = Params(
            model = model,
            system = systemPrompt(c),
            maxTokens = s.maxTokens,
            temperature = if (kind == Kind.ANTHROPIC) null else s.temperature,
            effort = s.effort,
            showThinking = s.showThinking,
            thinkingBudget = s.thinkingBudget,
            webSearch = c.webSearch && kind != Kind.COMPATIBLE,
            caching = s.caching,
            fallbacks = s.fallbacks,
        )
        val call = HttpCall()
        calls[convId] = call
        _live.update { it + (convId to Live(nodeId)) }
        scope.launch(Dispatchers.IO) {
            if (refusal != null) {
                finishError(convId, nodeId, model, ApiError(0, if (refusal == SettingsRepository.Refusal.UNREADABLE) "settings_unreadable" else "check_address", Providers.name(s, provider)))
                return@launch
            }
            val ep = Providers.endpoint(s, keys, provider)
            if (ep == null) {
                finishError(convId, nodeId, model, ApiError(0, "no_provider", ""))
                return@launch
            }
            // Attachments: opened (decrypted) here, off the main thread.
            val turns = path.map { n ->
                Turn(
                    n.role,
                    n.text,
                    n.attachments.mapNotNull { a -> store.blob(a.blob)?.let { ApiFile(a.name, a.mime, a.kind, it) } },
                    if (kind == Kind.ANTHROPIC && Providers.kind(s, n.provider) == Kind.ANTHROPIC && n.stop != "stopped" && n.stop != "error") n.raw else null,
                )
            }
            var lastPublish = 0L
            var cur = Live(nodeId)
            fun publish(force: Boolean) {
                val t = System.nanoTime()
                // At most every 80 ms: a long answer parsed again per token would be slow on a phone.
                if (force || t - lastPublish > 80_000_000L) {
                    lastPublish = t
                    if (calls[convId] === call) _live.update { it + (convId to cur) }
                }
            }
            Http.stream(ep, params, turns, call) { ev ->
                if (calls[convId] !== call) return@stream
                when (ev) {
                    is Ev.Text -> {
                        cur = cur.copy(text = cur.text + ev.text)
                        publish(false)
                    }
                    is Ev.Thinking -> {
                        cur = cur.copy(thinking = cur.thinking + ev.text)
                        publish(false)
                    }
                    is Ev.Searching -> {
                        cur = cur.copy(searching = ev.query)
                        publish(true)
                    }
                    is Ev.Sources -> {
                        val add = ev.list.filter { s2 -> cur.sources.none { it.url == s2.url } }
                        cur = cur.copy(searching = null, sources = cur.sources + add)
                        publish(true)
                    }
                    is Ev.Notice -> {
                        val parts = ev.text.split(':', limit = 3)
                        val note = if (parts.size == 3 && parts[0] == "fallback") {
                            context.getString(R.string.fallback_notice, Models.displayName(parts[2]), Models.displayName(parts[1]))
                        } else {
                            ev.text
                        }
                        cur = cur.copy(notice = note)
                        publish(true)
                    }
                    is Ev.Done -> {
                        val o = ev.outcome
                        val answeredBy = o.model.ifEmpty { model }
                        val u = o.usage.copy(cost = Models.cost(answeredBy, Providers.kind(s, provider), o.usage, settings.settings.value.price(answeredBy)))
                        usage.add(provider, answeredBy, u)
                        val l = cur
                        scope.launch(Dispatchers.Main) {
                            if (calls[convId] !== call) return@launch
                            calls.remove(convId)
                            store.update(convId) { x ->
                                x.updateNode(nodeId) { n ->
                                    n.copy(
                                        text = l.text, thinking = l.thinking, sources = l.sources, notice = l.notice, raw = o.raw,
                                        usage = u, stop = o.stop, model = if (o.model.isNotEmpty() && Models.known(o.model) != null) o.model else n.model,
                                    )
                                }.copy(updated = now())
                            }
                            _live.update { it - convId }
                        }
                    }
                    is Ev.Error -> {
                        val l = cur
                        scope.launch(Dispatchers.Main) { finishError(convId, nodeId, model, ev.error, l) }
                    }
                }
            }
        }
    }

    private suspend fun finishError(convId: String, nodeId: String, model: String, e: ApiError, l: Live = Live(nodeId)) = withContext(Dispatchers.Main) {
        calls.remove(convId)
        val msg = if (e.kind == "no_provider") context.getString(R.string.err_no_provider) else errorText(context, e, model)
        store.update(convId) { x ->
            x.updateNode(nodeId) { n -> n.copy(text = l.text, thinking = l.thinking, sources = l.sources, stop = "error", error = msg) }.copy(updated = now())
        }
        _live.update { it - convId }
    }

    /** Stops the answer being written in [conv]; what came so far is kept. */
    fun stop(conv: String) {
        val call = calls.remove(conv) ?: return
        call.cancel()
        val l = _live.value[conv] ?: return
        _live.update { it - conv }
        store.update(conv) { x ->
            x.updateNode(l.node) { n -> n.copy(text = l.text, thinking = l.thinking, sources = l.sources, notice = l.notice, stop = "stopped") }.copy(updated = now())
        }
    }

    /** Stops every answer being written ("Forgot PIN?", "Delete all chats"). */
    fun stopAll() {
        calls.keys.toList().forEach { stop(it) }
    }

    companion object {
        /** The text of an API error, in your language. */
        fun errorText(context: Context, e: ApiError, model: String): String {
            val detail = if (e.message.isEmpty()) "" else "\n${e.message}"
            fun s(id: Int) = context.getString(id)
            return when {
                e.status == 401 || e.status == 403 || e.kind == "authentication_error" || e.kind == "permission_error" -> s(R.string.err_key_refused) + detail
                e.status == 429 || e.kind == "rate_limit_error" -> s(R.string.err_rate_limit) + detail
                e.status == 529 || e.status == 503 || e.kind == "overloaded_error" -> s(R.string.err_overloaded)
                e.status == 404 || e.kind == "not_found_error" -> context.getString(R.string.err_model_not_found, model) + detail
                // The HTTP library's own words mean nothing to you.
                e.status == 0 && (e.kind == "connect" || e.kind == "network") -> s(R.string.err_unreachable)
                e.kind == "settings_unreadable" -> s(R.string.settings_unreadable_send)
                e.kind == "check_address" -> context.getString(R.string.check_address_send, e.message)
                e.kind == "bad_response" -> s(R.string.err_bad_response)
                e.status == 0 && e.kind == "no_answer" -> s(R.string.err_no_answer)
                e.status == 0 && e.kind == "timeout" -> s(R.string.err_timeout)
                e.status == 400 || e.status == 413 || e.kind == "invalid_request_error" -> s(R.string.err_refused) + detail
                e.status > 0 -> context.getString(R.string.err_code, e.status) + detail
                else -> s(R.string.err_generic) + detail
            }
        }
    }
}
