package com.vknxworks.askctrl.data.store

import com.vknxworks.askctrl.data.core.Endpoint
import com.vknxworks.askctrl.data.core.Kind
import com.vknxworks.askctrl.data.core.Models
import com.vknxworks.askctrl.data.settings.AppSettings

/** A provider you can talk to: Anthropic or OpenAI with your key, or an OpenAI-compatible server you added. */
data class Provider(val id: String, val name: String, val kind: Kind, val baseUrl: String)

/** The providers, from the settings and the saved keys. Each has an id ("anthropic", "openai", "ep-…"). */
object Providers {
    const val ANTHROPIC = "anthropic"
    const val OPENAI = "openai"

    fun all(s: AppSettings): List<Provider> = listOf(
        Provider(ANTHROPIC, "Anthropic", Kind.ANTHROPIC, s.anthropicUrl),
        Provider(OPENAI, "OpenAI", Kind.OPENAI, s.openaiUrl),
    ) + s.endpoints.map { Provider(it.id, it.name, Kind.COMPATIBLE, it.baseUrl) }

    fun get(s: AppSettings, id: String): Provider? = all(s).firstOrNull { it.id == id }

    fun name(s: AppSettings, id: String): String = get(s, id)?.name ?: id

    fun kind(s: AppSettings, id: String): Kind = get(s, id)?.kind ?: Kind.COMPATIBLE

    /** Ready to use: Anthropic and OpenAI need a key; your own servers may not. */
    fun ready(s: AppSettings, keys: Set<String>, id: String): Boolean {
        val p = get(s, id) ?: return false
        return p.kind == Kind.COMPATIBLE || p.id in keys
    }

    /** The endpoint to call, with its key (reads the keys: call off the main thread). */
    fun endpoint(s: AppSettings, keys: ApiKeys, id: String): Endpoint? {
        val p = get(s, id) ?: return null
        return Endpoint(p.kind, p.baseUrl, keys.get(p.id))
    }

    private val NOT_CHAT = listOf("embedding", "whisper", "tts", "dall-e", "image", "moderation", "audio", "realtime", "transcribe")

    /** The models to offer for a provider: its fetched list, or the known ones, plus the ones you typed. */
    fun models(s: AppSettings, id: String): List<Pair<String, String>> {
        val prov = get(s, id) ?: return emptyList()
        val fetched = s.modelLists[id].orEmpty()
        val v = (if (fetched.isNotEmpty()) fetched.map { it.id to it.name } else Models.suggestions(prov.kind).map { it to Models.displayName(it) }).toMutableList()
        s.endpoints.firstOrNull { it.id == id }?.models?.forEach { m -> if (v.none { it.first == m }) v += m to m }
        // OpenAI lists hundreds (embeddings, audio, images): keep the chat ones.
        if (prov.kind == Kind.OPENAI) {
            v.removeAll { (m, _) ->
                val l = m.lowercase()
                NOT_CHAT.any { l.contains(it) } || l.startsWith("babbage") || l.startsWith("davinci")
            }
        }
        return v
    }
}
