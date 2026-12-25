package com.vknxworks.askctrl.data.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.net.Socket

/**
 * The whole request/stream path against the local mock server (scripts/mock-server.py, bound to 127.0.0.1), for all
 * three APIs: answers, thinking, web search with pause_turn, errors, attachments, model lists, and what was sent.
 * Port of AskCtrl for Linux's tests/mock.rs. No real API keys, accounts or servers. Skipped without python3.
 */
class MockServerTest {
    companion object {
        private const val PORT = 18871
        private var proc: Process? = null
        private val log = File.createTempFile("askctrl-mock", ".jsonl")

        @BeforeClass
        @JvmStatic
        fun start() {
            val script = listOf(File("../scripts/mock-server.py"), File("scripts/mock-server.py")).firstOrNull { it.exists() } ?: return
            proc = runCatching {
                ProcessBuilder("python3", "-I", script.absolutePath, "--port", "$PORT", "--delay", "0", "--log", log.absolutePath).redirectErrorStream(true).start()
            }.getOrNull()
            repeat(50) {
                if (runCatching { Socket("127.0.0.1", PORT).close() }.isSuccess) return
                Thread.sleep(100)
            }
        }

        @AfterClass
        @JvmStatic
        fun stop() {
            proc?.destroy()
            log.delete()
        }
    }

    private fun run(ep: Endpoint, p: Params, turns: List<Turn>): List<Ev> {
        val out = mutableListOf<Ev>()
        Http.stream(ep, p, turns) { out += it }
        return out
    }

    private fun text(ev: List<Ev>) = ev.filterIsInstance<Ev.Text>().joinToString("") { it.text }
    private fun done(ev: List<Ev>) = (ev.last() as? Ev.Done)?.outcome ?: error("no Done: ${ev.lastOrNull()}")
    private fun user(t: String, files: List<ApiFile> = emptyList()) = Turn(Role.USER, t, files)

    @Test
    fun allProvidersAgainstTheMock() {
        assumeTrue("python3 mock server", proc?.isAlive == true)
        val claude = Endpoint(Kind.ANTHROPIC, "http://127.0.0.1:$PORT", "sk-test")
        val p = Params(model = "claude-opus-5-5", maxTokens = 4000, showThinking = true, caching = true, fallbacks = true, effort = "high")

        // A plain answer with thinking and an image.
        var ev = run(claude, p, listOf(user("Hello there", listOf(ApiFile("a.png", "image/png", AttachKind.IMAGE, byteArrayOf(0x89.toByte(), 0x50))))))
        assertTrue(ev.toString(), text(ev).contains("You said: “Hello there”. I got 1 attachment."))
        assertTrue(ev.any { it is Ev.Thinking })
        var o = done(ev)
        assertEquals("end_turn", o.stop)
        assertEquals(30L, o.usage.input)
        assertEquals(40L, o.usage.cacheWrite)
        assertEquals("mocksig", (o.raw as JsonArray)[0].jsonObject["signature"]!!.jsonPrimitive.content)

        // Web search: pause_turn, continued by itself, then the answer with a citation.
        ev = run(claude, p.copy(webSearch = true), listOf(user("search for it")))
        assertTrue(Ev.Searching("askctrl mock") in ev)
        assertTrue(ev.any { it is Ev.Sources && it.list[0].url == "https://example.com/" })
        o = done(ev)
        assertEquals(1L, o.usage.searches)
        assertTrue((o.raw as JsonArray).any { it.jsonObject["type"]!!.jsonPrimitive.content == "web_search_tool_result" })

        // Errors: HTTP and mid-stream.
        ev = run(claude, p, listOf(user("fail 401")))
        assertTrue(ev.toString(), (ev.last() as Ev.Error).error.let { it.status == 401 }) // Java on a computer hides the text of this answer; a phone doesn't.
        ev = run(claude, p, listOf(user("overload please")))
        assertEquals("overloaded_error", (ev.last() as Ev.Error).error.kind)

        // OpenAI Responses.
        val openai = Endpoint(Kind.OPENAI, "http://127.0.0.1:$PORT/v1", "sk-test")
        val po = Params(model = "gpt-6.2-sol", maxTokens = 4000, showThinking = true, webSearch = true)
        ev = run(openai, po, listOf(user("search the web", listOf(ApiFile("d.pdf", "application/pdf", AttachKind.PDF, "%PDF-1.4".toByteArray())))))
        assertTrue(text(ev).contains("I got 1 attachment"))
        assertTrue(Ev.Thinking("**Planning** ") in ev)
        assertTrue(Ev.Searching("askctrl mock") in ev)
        o = done(ev)
        assertEquals(Triple(40L, 10L, 1L), Triple(o.usage.input, o.usage.cacheRead, o.usage.searches))
        // An unverified organisation gets no reasoning summary: asked again without one.
        ev = run(openai, po, listOf(user("unverified")))
        assertTrue(ev.toString(), text(ev).contains("unverified"))
        assertFalse(ev.any { it is Ev.Thinking })
        ev = run(openai, po, listOf(user("fail 429")))
        assertEquals(429, (ev.last() as Ev.Error).error.status)

        // An OpenAI-compatible server (no key).
        val local = Endpoint(Kind.COMPATIBLE, "http://127.0.0.1:$PORT/v1/", null)
        val pl = Params(model = "llama3.2", maxTokens = 500, temperature = 0.7)
        ev = run(local, pl, listOf(user("hi"), Turn(Role.ASSISTANT, "hello"), user("again")))
        assertTrue(text(ev).contains("You said: “again”"))
        assertEquals(40L, done(ev).usage.input)
        ev = run(local, pl, listOf(user("overload")))
        assertTrue(ev.last() is Ev.Error)

        // Stop: cancelling mid-answer ends the stream with nothing after it.
        val call = HttpCall()
        val got = mutableListOf<Ev>()
        Thread { Thread.sleep(400); call.cancel() }.start()
        Http.stream(local, pl, listOf(user("slow please")), call) { got += it }
        assertFalse(got.any { it is Ev.Done || it is Ev.Error })

        // Model lists.
        assertEquals("claude-opus-5-5" to "Claude Opus 5.5", Http.listModels(claude)[0])
        assertTrue(Http.listModels(local).any { it.first == "llama3.2" })

        // What was sent: headers and bodies.
        val lines = log.readLines()
        val first = Json.parseToJsonElement(lines[0]).jsonObject
        assertEquals("present", first["key"]!!.jsonPrimitive.content)
        assertEquals("2026-10-21", first["anthropic-version"]!!.jsonPrimitive.content)
        assertEquals("server-side-fallback-2026-07-01", first["anthropic-beta"]!!.jsonPrimitive.content)
        val body = first["body"] as JsonObject
        assertEquals("image", body["messages"]!!.jsonArray[0].jsonObject["content"]!!.jsonArray[0].jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals("high", body["output_config"]!!.jsonObject["effort"]!!.jsonPrimitive.content)
        // The pause_turn continuation sent the paused content back as an assistant turn.
        val cont = Json.parseToJsonElement(lines[2]).jsonObject["body"]!!.jsonObject
        assertEquals("assistant", cont["messages"]!!.jsonArray[1].jsonObject["role"]!!.jsonPrimitive.content)
        assertFalse("the key must never be written anywhere", log.readText().contains("sk-test"))
    }
}
