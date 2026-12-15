package com.vknxworks.askctrl.data.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket

/** Ports of AskCtrl for Linux's api.rs tests: the stream parsers on the same fixtures, the request bodies, errors. */
class ApiTest {
    private fun fixture(name: String) = javaClass.getResource("/fixtures/$name")!!.readText()

    private fun feedAll(text: String, p: StreamParser): List<Ev> {
        val sp = SseParser()
        return (sp.feed(text.toByteArray()) + sp.finish()).flatMap { p.event(it) }
    }

    private fun textOf(ev: List<Ev>) = ev.filterIsInstance<Ev.Text>().joinToString("") { it.text }

    private fun JsonObject.s(vararg path: Any): String? {
        var cur: kotlinx.serialization.json.JsonElement? = this
        for (p in path) cur = if (p is Int) (cur as? JsonArray)?.getOrNull(p) else (cur as? JsonObject)?.get(p as String)
        return (cur as? JsonPrimitive)?.content
    }

    @Test
    fun claudeStream() {
        val p = AnthropicStream()
        val ev = feedAll(fixture("anthropic.sse"), p)
        assertEquals("Hello **world**.\n\nSee the source.", textOf(ev))
        assertTrue(Ev.Thinking("Let me think") in ev)
        assertTrue(Ev.Searching("rust gtk") in ev)
        assertTrue(ev.any { it is Ev.Sources && it.list[0].url == "https://example.org/a" })
        val o = p.finish()
        assertEquals("end_turn", o.stop)
        assertEquals(25L, o.usage.input)
        assertEquals(100L, o.usage.cacheRead)
        assertEquals(42L, o.usage.output)
        assertEquals(1L, o.usage.searches)
        val raw = JsonObject(mapOf("r" to o.raw!!))
        assertEquals("thinking", raw.s("r", 0, "type"))
        assertEquals("Let me think", raw.s("r", 0, "thinking"))
        assertEquals("sig123", raw.s("r", 0, "signature"))
        assertEquals("rust gtk", raw.s("r", 1, "input", "query"))
        assertEquals("Hello **world**.\n\nSee the source.", raw.s("r", 3, "text"))
        assertEquals("https://example.org/a", raw.s("r", 3, "citations", 0, "url"))
    }

    @Test
    fun responsesStream() {
        val p = ResponsesStream()
        val ev = feedAll(fixture("responses.sse"), p)
        assertEquals("Bonjour le monde", textOf(ev))
        assertTrue(Ev.Thinking("Thinking about it") in ev)
        val o = p.finish()
        assertEquals(10L, o.usage.input)
        assertEquals(2L, o.usage.cacheRead)
        assertEquals(7L, o.usage.output)
        assertEquals(3L, o.usage.reasoning)
        assertEquals("end_turn", o.stop)
    }

    @Test
    fun chatStream() {
        val p = ChatStream()
        val ev = feedAll(fixture("chat.sse"), p)
        assertEquals("Hi there!", textOf(ev))
        assertTrue(Ev.Thinking("hmm") in ev)
        val o = p.finish()
        assertEquals(9L, o.usage.input)
        assertEquals(4L, o.usage.output)
        assertEquals("max_tokens", o.stop)
    }

    @Test
    fun claudeErrors() {
        val p = AnthropicStream()
        val ev = p.event(SseEvent("error", """{"type":"error","error":{"type":"overloaded_error","message":"Overloaded"}}"""))
        assertEquals(listOf(Ev.Error(ApiError(0, "overloaded_error", "Overloaded"))), ev)
        val e = Api.parseError(401, """{"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key"}}""")
        assertEquals(401, e.status)
        assertEquals("authentication_error", e.kind)
    }

    private fun turns() = listOf(
        Turn(Role.USER, "What's in it?", listOf(ApiFile("a.png", "image/png", AttachKind.IMAGE, byteArrayOf(1, 2, 3)), ApiFile("d.pdf", "application/pdf", AttachKind.PDF, byteArrayOf(4)))),
        Turn(Role.ASSISTANT, "A cat", raw = JsonArray(listOf(obj("type" to "thinking", "thinking" to "x", "signature" to "s"), obj("type" to "text", "text" to "A cat")))),
        Turn(Role.USER, "Thanks"),
    )

    @Test
    fun claudeBody() {
        val p = Params(model = "claude-opus-5-5", system = "Be brief", maxTokens = 64000, effort = "high", showThinking = true, webSearch = true, caching = true, fallbacks = true, temperature = 0.5)
        val b = Api.anthropicBody(p, turns())
        assertEquals(obj("type" to "adaptive", "display" to "summarized"), b["thinking"])
        assertEquals("high", b.s("output_config", "effort"))
        assertNull(b["temperature"])
        assertEquals("Be brief", b.s("system", 0, "text"))
        assertEquals("image", b.s("messages", 0, "content", 0, "type"))
        assertEquals("AQID", b.s("messages", 0, "content", 0, "source", "data"))
        assertEquals("document", b.s("messages", 0, "content", 1, "type"))
        assertEquals("What's in it?", b.s("messages", 0, "content", 2, "text"))
        assertEquals("s", b.s("messages", 1, "content", 0, "signature"))
        assertEquals("web_search_20260318", b.s("tools", 0, "type"))
        assertEquals("ephemeral", b.s("cache_control", "type"))
        assertEquals("default", b.s("fallbacks"))
        // Older models: a budget instead.
        val b2 = Api.anthropicBody(Params(model = "claude-haiku-4-5", maxTokens = 8000, thinkingBudget = 2048), turns())
        assertEquals("2048", b2.s("thinking", "budget_tokens"))
        assertNull(b2["fallbacks"])
    }

    @Test
    fun fallbackCleanup() {
        val raw = JsonArray(listOf(obj("type" to "thinking", "thinking" to "a"), obj("type" to "text", "text" to "par"), obj("type" to "fallback"), obj("type" to "thinking", "thinking" to "b"), obj("type" to "text", "text" to "tial")))
        assertEquals(listOf("text", "fallback", "thinking", "text"), Api.cleanRaw(raw).map { it.jsonObject["type"]!!.jsonPrimitive.content })
    }

    @Test
    fun openaiBodies() {
        val p = Params(model = "gpt-6.2-sol", system = "Sys", maxTokens = 1000, effort = "low", showThinking = true, webSearch = true)
        val b = Api.responsesBody(p, turns())
        assertEquals("Sys", b.s("instructions"))
        assertEquals("input_image", b.s("input", 0, "content", 0, "type"))
        assertTrue(b.s("input", 0, "content", 0, "image_url")!!.startsWith("data:image/png;base64,"))
        assertEquals("input_file", b.s("input", 0, "content", 1, "type"))
        assertEquals("output_text", b.s("input", 1, "content", 0, "type"))
        assertEquals(obj("effort" to "low", "summary" to "auto"), b["reasoning"])
        assertEquals("false", b.s("store"))
        val c = Api.chatBody(Params(model = "llama3.2", maxTokens = 500, temperature = 0.2), turns())
        assertEquals("image_url", c.s("messages", 0, "content", 0, "type"))
        assertEquals(obj("role" to "assistant", "content" to "A cat"), c["messages"]!!.jsonArray[1])
        assertEquals(obj("role" to "user", "content" to "Thanks"), c["messages"]!!.jsonArray[2])
        assertEquals("0.2", c.s("temperature"))
        assertNull(c["reasoning_effort"])
    }

    /** A server that answers 200 with something that isn't a stream: an error, not an empty answer. */
    @Test
    fun notAStreamIsAnError() {
        for (body in listOf("<html><body>Bad gateway</body></html>", "{\"data\": [1, 2", "")) {
            val server = ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())
            val t = Thread {
                server.accept().use { s ->
                    val buf = ByteArray(65536)
                    s.getInputStream().read(buf)
                    s.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Type: text/html\r\nContent-Length: ${body.toByteArray().size}\r\nConnection: close\r\n\r\n$body".toByteArray())
                }
                server.close()
            }
            t.start()
            val got = mutableListOf<Ev>()
            Http.stream(Endpoint(Kind.ANTHROPIC, "http://127.0.0.1:${server.localPort}", "k"), Params(model = "m", maxTokens = 10), listOf(Turn(Role.USER, "hi"))) { got += it }
            t.join(5000)
            val last = got.last()
            assertTrue("$body: $got", last is Ev.Error && last.error.kind == "bad_response")
        }
    }

    @Test
    fun unreachableIsAConnectError() {
        val port = ServerSocket(0).use { it.localPort }
        val got = mutableListOf<Ev>()
        Http.stream(Endpoint(Kind.COMPATIBLE, "http://127.0.0.1:$port/v1", null), Params(model = "m"), listOf(Turn(Role.USER, "hi"))) { got += it }
        val e = got.single() as Ev.Error
        assertEquals("connect", e.error.kind)
        assertFalse(e.error.message.contains("127.0.0.1"))
    }
}
