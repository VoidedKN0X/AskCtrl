package com.vknxworks.askctrl.data.core

import java.io.ByteArrayOutputStream

/** One Server-Sent Event: the `event:` name (empty when the server sends none) and the joined `data:` lines. */
data class SseEvent(val event: String, val data: String)

/**
 * Server-Sent Events, the stream format both the Claude and the OpenAI APIs answer in. Bytes go in as they
 * arrive (split anywhere, even inside a UTF-8 character); whole events come out. Port of AskCtrl for Linux's sse.rs.
 */
class SseParser {
    private val buf = ByteArrayOutputStream()
    private var pending = ByteArray(0)
    private var event = ""
    private val data = mutableListOf<String>()

    /** Feeds bytes; returns the events completed by them. */
    fun feed(bytes: ByteArray, len: Int = bytes.size): List<SseEvent> {
        val all = if (pending.isEmpty()) bytes.copyOf(len) else pending + bytes.copyOf(len)
        val out = mutableListOf<SseEvent>()
        var start = 0
        var i = 0
        while (i < all.size) {
            val b = all[i]
            if (b == '\n'.code.toByte() || b == '\r'.code.toByte()) {
                val crlf = b == '\r'.code.toByte()
                // "\r\n" is one line end; a lone "\r" at the end of the buffer may be the start of one.
                if (crlf && i + 1 >= all.size) break
                val skip = if (crlf && all[i + 1] == '\n'.code.toByte()) 2 else 1
                val line = String(all, start, i - start, Charsets.UTF_8)
                line(line)?.let { out += it }
                i += skip
                start = i
                continue
            }
            i++
        }
        pending = all.copyOfRange(start, all.size)
        return out
    }

    /** The stream ended: a last event without its blank line still counts. */
    fun finish(): List<SseEvent> {
        val out = mutableListOf<SseEvent>()
        if (pending.isNotEmpty()) {
            val rest = String(pending, Charsets.UTF_8).trimEnd('\r', '\n')
            pending = ByteArray(0)
            line(rest)?.let { out += it }
        }
        line("")?.let { out += it }
        return out
    }

    private fun line(line: String): SseEvent? {
        if (line.isEmpty()) {
            if (data.isEmpty() && event.isEmpty()) return null
            val e = SseEvent(event, data.joinToString("\n"))
            event = ""
            data.clear()
            return if (e.data.isEmpty()) null else e
        }
        if (line.startsWith(':')) return null // a comment (keep-alive)
        val i = line.indexOf(':')
        val field = if (i >= 0) line.substring(0, i) else line
        val value = if (i >= 0) line.substring(i + 1).removePrefix(" ") else ""
        when (field) {
            "event" -> event = value
            "data" -> data += value
        }
        return null
    }
}
