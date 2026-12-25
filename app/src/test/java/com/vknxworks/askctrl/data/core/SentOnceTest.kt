package com.vknxworks.askctrl.data.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** Every request is paid for: one that got no answer must have gone out once, and say so. */
class SentOnceTest {
    @Test fun aRequestWithoutAnAnswerGoesOutOnce() {
        val taken = AtomicInteger()
        ServerSocket(0, 20, InetAddress.getLoopbackAddress()).use { server ->
            thread(isDaemon = true) {
                runCatching {
                    while (true) server.accept().use { s ->
                        val input = s.getInputStream()
                        val head = StringBuilder()
                        while (!head.endsWith("\r\n\r\n")) head.append(input.read().toChar())
                        input.readNBytes(Regex("(?i)content-length: (\\d+)").find(head)!!.groupValues[1].toInt())
                        taken.incrementAndGet()
                    }
                }
            }
            val out = mutableListOf<Ev>()
            Http.stream(Endpoint(Kind.COMPATIBLE, "http://127.0.0.1:${server.localPort}", "made-up"), Params(model = "m", maxTokens = 10), listOf(Turn(Role.USER, "Hello", emptyList()))) { out += it }
            assertEquals("no_answer", (out.single() as Ev.Error).error.kind)
        }
        assertEquals(1, taken.get())
    }
}
