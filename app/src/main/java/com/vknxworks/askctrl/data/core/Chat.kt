package com.vknxworks.askctrl.data.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import java.security.SecureRandom

/*
 * A conversation as a tree, like the official apps: editing an earlier message or regenerating an answer adds
 * a sibling (a new branch) instead of throwing the old one away; the chat shows one path from the first
 * message to the selected leaf, and you can flip between branches. Port of AskCtrl for Linux's chat.rs, with
 * the same JSON field names.
 */

@Serializable
enum class Role {
    @SerialName("user") USER,
    @SerialName("assistant") ASSISTANT,
}

@Serializable
enum class AttachKind {
    @SerialName("image") IMAGE,
    @SerialName("pdf") PDF,
    @SerialName("text") TEXT,
}

/** A file sent with a message. The bytes are kept apart (sealed blobs), by [blob]. */
@Serializable
data class Attachment(
    val blob: String = "",
    val name: String = "",
    val mime: String = "",
    val size: Long = 0,
    val kind: AttachKind = AttachKind.TEXT,
)

/** A source a web search found (shown under the answer). */
@Serializable
data class Source(val title: String = "", val url: String = "")

/** What one answer cost, from the API's usage fields. */
@Serializable
data class Usage(
    /** Uncached input tokens. */
    val input: Long = 0,
    val output: Long = 0,
    @SerialName("cache_read") val cacheRead: Long = 0,
    @SerialName("cache_write") val cacheWrite: Long = 0,
    /** Of the output, thinking/reasoning (when the API says). */
    val reasoning: Long = 0,
    val searches: Long = 0,
    /** Estimated cost in US dollars (list prices). */
    val cost: Double = 0.0,
) {
    operator fun plus(o: Usage) = Usage(
        input + o.input, output + o.output, cacheRead + o.cacheRead, cacheWrite + o.cacheWrite,
        reasoning + o.reasoning, searches + o.searches, cost + o.cost,
    )

    val totalIn: Long get() = input + cacheRead + cacheWrite
}

@Serializable
data class Node(
    val id: String = "",
    val parent: String? = null,
    val role: Role = Role.USER,
    val text: String = "",
    val attachments: List<Attachment> = emptyList(),
    /** The model's (summarised) thinking, shown folded. */
    val thinking: String = "",
    /** The provider's own content blocks for this answer, sent back unchanged in later turns. */
    val raw: JsonElement? = null,
    val provider: String = "",
    val model: String = "",
    val usage: Usage? = null,
    val sources: List<Source> = emptyList(),
    /** "end_turn", "max_tokens", "refusal", "stopped" (you stopped it), "error". */
    val stop: String = "",
    val error: String = "",
    /** A note from the API, e.g. that another model answered. */
    val notice: String = "",
    val created: Long = 0,
)

@Serializable
data class Conversation(
    val id: String = "",
    val title: String = "",
    /** The title was set by you (not guessed from the first message). */
    val titled: Boolean = false,
    val project: String = "",
    val pinned: Boolean = false,
    val created: Long = 0,
    val updated: Long = 0,
    /** The provider and model of this chat ("anthropic", "claude-opus-5-5"). */
    val provider: String = "",
    val model: String = "",
    @SerialName("web_search") val webSearch: Boolean = false,
    val nodes: List<Node> = emptyList(),
    val leaf: String? = null,
) {
    fun node(id: String): Node? = nodes.firstOrNull { it.id == id }

    /** The messages on screen: from the first to the selected leaf. */
    fun path(): List<Node> {
        val out = mutableListOf<Node>()
        var cur = leaf
        var guard = 0
        while (cur != null) {
            val n = node(cur) ?: break
            out += n
            cur = n.parent
            if (++guard > nodes.size) break
        }
        return out.asReversed()
    }

    fun children(parent: String?): List<Node> = nodes.filter { it.parent == parent }

    /** (position from 1, how many) among the messages with the same parent. */
    fun siblingPos(id: String): Pair<Int, Int> {
        val n = node(id) ?: return 1 to 1
        val sibs = children(n.parent)
        val i = sibs.indexOfFirst { it.id == id }.coerceAtLeast(0)
        return (i + 1) to sibs.size
    }

    /** Adds a message under [parent] and makes it the leaf. Returns the new chat and the message's id. */
    fun push(n: Node, parent: String?): Pair<Conversation, String> {
        val id = n.id.ifEmpty { newId() }
        return copy(nodes = nodes + n.copy(id = id, parent = parent), leaf = id) to id
    }

    /** The chat with message [id] changed by [f]. */
    fun updateNode(id: String, f: (Node) -> Node): Conversation = copy(nodes = nodes.map { if (it.id == id) f(it) else it })

    /** The deepest message under [id], following the newest child each time. */
    fun deepest(id: String): String {
        var cur = id
        while (true) {
            val kids = children(cur)
            cur = kids.lastOrNull()?.id ?: return cur
        }
    }

    /** Shows the sibling [delta] steps from [id] (the branch arrows); null when there is none. */
    fun switchSibling(id: String, delta: Int): Conversation? {
        val n = node(id) ?: return null
        val sibs = children(n.parent).map { it.id }
        val i = sibs.indexOf(id).coerceAtLeast(0) + delta
        if (i < 0 || i >= sibs.size) return null
        return copy(leaf = deepest(sibs[i]))
    }

    /** The first user message's text, for a title until you give one. */
    fun guessTitle(): String {
        val first = path().firstOrNull { it.role == Role.USER }?.text.orEmpty()
        val oneLine = Txt.words(first).joinToString(" ")
        return if (oneLine.codePointCount(0, oneLine.length) > 60) takeChars(oneLine, 58).trimEnd() + "…" else oneLine
    }

    /** The title to show: yours, or a guess. */
    fun displayTitle(): String = title.ifEmpty { guessTitle() }

    /** All of the chat as Markdown (the path on screen). */
    fun toMarkdown(you: String, assistant: String): String {
        val s = StringBuilder("# ${displayTitle()}\n\n")
        for (n in path()) {
            when (n.role) {
                Role.USER -> s.append("## $you\n\n")
                Role.ASSISTANT -> s.append("## $assistant (${n.model})\n\n")
            }
            for (a in n.attachments) s.append("> 📎 ${a.name}\n\n")
            s.append(n.text.trimEnd())
            s.append("\n\n")
            if (n.sources.isNotEmpty()) {
                for (src in n.sources) s.append("- [${src.title.ifEmpty { src.url }}](${src.url})\n")
                s.append('\n')
            }
        }
        return s.toString()
    }

    /** Words to search in: title and every message. */
    fun matches(q: String): Boolean {
        val ql = q.lowercase()
        return title.lowercase().contains(ql) || nodes.any { it.text.lowercase().contains(ql) }
    }

    /** The last message's text in one line, without Markdown (the list's second line). */
    fun snippet(): String {
        val t = path().lastOrNull()?.text.orEmpty()
        val lines = mutableListOf<String>()
        var inCode = false
        for (l in t.lines().take(40)) {
            val s = l.trim()
            if (s.startsWith("```") || s.startsWith("~~~")) {
                inCode = !inCode
                continue
            }
            if (s.isEmpty() || s == "$$" || s.all { it in "-|: =*_" }) continue
            val st = s.trimStart('#', '>', ' ').removePrefix("- ").removePrefix("* ")
            val p = if (inCode) st else Markdown.plain(st)
            lines += p.replace('|', ' ').replace("$$", "")
        }
        val one = Txt.words(lines.joinToString(" ")).joinToString(" ")
        return takeChars(one, 140)
    }

    companion object {
        private val random = SecureRandom()
        private const val ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"

        /** A short random id. */
        fun newId(): String = String(CharArray(12) { ALPHABET[random.nextInt(ALPHABET.length)] })

        /** The first [n] characters (code points) of [s]. */
        fun takeChars(s: String, n: Int): String {
            if (s.codePointCount(0, s.length) <= n) return s
            return s.substring(0, s.offsetByCodePoints(0, n))
        }
    }
}
