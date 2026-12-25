package com.vknxworks.askctrl

import com.vknxworks.askctrl.data.core.Usage
import com.vknxworks.askctrl.data.store.UsageCounter
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tokens and costs of every month stand in one file. */
class UsageCounterTest {
    private val dir = Files.createTempDirectory("usage").toFile()
    private val file = File(dir, "usage.json")
    private val copy = File(dir, "copy/usage.json.copy")

    @After fun clean() { dir.deleteRecursively() }

    private fun start() = UsageCounter(file, copy).also { it.load() }
    private fun requests(c: UsageCounter) = c.counters.value.months.values.sumOf { m -> m.values.sumOf { p -> p.values.sumOf { it.requests } } }
    private fun asides() = dir.list()!!.filter { it.startsWith("usage.json.") }

    @Test
    fun aDamagedFileIsNotAnEmptyCounter() {
        start().run { add("openai", "m", Usage()); add("openai", "m", Usage()) }
        file.writeText("{broken")
        assertEquals(2, requests(start()))
        start().add("openai", "m", Usage())
        assertEquals(3, requests(start()))
    }

    @Test
    fun whatCannotBeReadIsKeptAndGoesWithAReset() {
        start().add("openai", "m", Usage())
        file.writeText("{broken")
        copy.writeText("{too")
        start().add("openai", "m", Usage())
        assertEquals(1, requests(start()))
        assertEquals(2, asides().size)
        start().reset()
        assertEquals(0, requests(start()))
        assertEquals(emptyList<String>(), asides())
    }
}
