package com.vknxworks.askctrl.data.store

import com.vknxworks.askctrl.data.core.Conversation
import com.vknxworks.askctrl.data.crypto.DataKeyStore
import com.vknxworks.askctrl.data.crypto.KeyWrapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ChatStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    /** The phone's secure storage: every wrap has a key of its own, which can go dead, or not answer for a while. */
    private class Phone : KeyWrapper {
        var made = 0
        val dead = mutableSetOf<Int>()
        var busy = false
        override fun wrap(plain: ByteArray) = byteArrayOf((++made).toByte()) + plain
        override fun unwrap(wrapped: ByteArray): ByteArray {
            if (busy) throw IllegalStateException("busy")
            check(wrapped[0].toInt() !in dead) { "dead" }
            return wrapped.copyOfRange(1, wrapped.size)
        }
        override fun isBusy(error: Throwable) = busy
        fun kill() { dead += 1..made }
    }

    private val phone = Phone()

    private fun store() = runBlocking {
        ChatStore(tmp.root, DataKeyStore(tmp.root, phone) , CoroutineScope(SupervisorJob() + Dispatchers.IO), retries = emptyList())
            .also { s -> withTimeout(5_000) { s.state.first { it != ChatStore.State.LOADING } } }
    }

    private fun files() = tmp.root.walkTopDown().filter { it.isFile && !it.name.startsWith(DataKeyStore.FILE) }.associate { it.relativeTo(tmp.root).path to it.readBytes().toList() }

    private fun ChatStore.fill(n: String): String {
        save(Conversation(id = "chat-$n", title = "Chat $n"))
        saveProject(Project(id = "p$n", name = "Project $n"))
        val blob = putBlob("bytes $n".toByteArray())!!
        settled { File(tmp.root, "chats/chat-$n.chat").exists() && File(tmp.root, "projects.sealed").exists() }
        return blob
    }

    private fun settled(done: () -> Boolean) {
        repeat(200) { if (done()) return Thread.sleep(50) else Thread.sleep(25) }
        error("not written")
    }

    private fun ChatStore.titles() = chats.value.map { it.title }.sorted()

    @Test
    fun whatIsSavedComesBack() {
        val blob = store().fill("a")
        val s = store()
        assertEquals(listOf("Chat a"), s.titles())
        assertEquals(listOf("Project a"), s.projectsForBackup()!!.map { it.name })
        assertEquals(listOf("Project a"), s.projects.value.map { it.name })
        assertEquals("bytes a", String(s.blob(blob)!!))
        assertEquals(0, s.unopened.value)
    }

    @Test
    fun aDeadKeyChangesNothing() = runBlocking {
        store().fill("a")
        phone.kill()
        val before = files()
        val s = store()
        assertEquals(ChatStore.State.LOCKED, s.state.value)
        assertTrue(s.mayStartEmpty.value)
        s.save(Conversation(id = "chat-b", title = "Chat b"))
        assertFalse(s.saveProject(Project(id = "pb", name = "b")))
        assertFalse(s.replaceProjects(emptyList()))
        // Not an empty list: a backup made from that would look whole, and restoring it would remove the projects.
        assertEquals(null, s.projectsForBackup())
        assertEquals(null, s.putBlob(byteArrayOf(1)))
        Thread.sleep(200)
        assertEquals(before, files())
    }

    @Test
    fun aRestoreThatCannotBeWrittenIsNotDone() = runBlocking {
        val s = store().apply { fill("a") }
        // Nothing can be written in its place, as on a full phone.
        val tmpFile = File(tmp.root, "projects.sealed.tmp").apply { mkdir(); resolve("x").writeText("x") }
        assertFalse(s.replaceProjects(listOf(Project(id = "pb", name = "b"))))
        assertEquals(listOf("Project a"), s.projects.value.map { it.name })
        tmpFile.deleteRecursively()
        assertTrue(s.replaceProjects(listOf(Project(id = "pb", name = "b"))))
        assertEquals(listOf("b"), store().projects.value.map { it.name })
    }

    @Test
    fun keyFilesThatAreGoneAreNoFirstStart() {
        store().fill("a")
        tmp.root.listFiles()!!.filter { it.name.startsWith(DataKeyStore.FILE) }.forEach { it.delete() }
        val before = files()
        assertEquals(ChatStore.State.LOCKED, store().state.value)
        assertEquals(before, files())
        assertFalse(File(tmp.root, DataKeyStore.FILE).exists())
    }

    @Test
    fun aBusyPhoneIsAskedAgain() = runBlocking {
        store().fill("a")
        phone.busy = true
        val s = store()
        assertEquals(ChatStore.State.LOCKED, s.state.value)
        assertFalse(s.mayStartEmpty.value)
        phone.busy = false
        s.retry()
        withTimeout(5_000) { s.state.first { it == ChatStore.State.READY } }
        assertEquals(listOf("Chat a"), s.titles())
    }

    @Test
    fun startEmptyKeepsTheOldOnesAndTheyJoinLater() = runBlocking {
        val blob = store().fill("a")
        phone.kill()
        val old = files()
        var s = store()
        assertTrue(s.startEmpty())
        assertEquals(emptyList<String>(), s.titles())
        s.fill("b")
        assertEquals(old["chats/chat-a.chat"], files()["chats/chat-a.chat"])
        assertTrue(old["projects.sealed"] in files().filterKeys { it.startsWith("projects.sealed.unreadable") }.values)
        s = store()
        assertEquals(listOf("Chat b"), s.titles())
        assertEquals(2, s.unopened.value)
        phone.dead.clear()
        s = store()
        assertEquals(listOf("Chat a", "Chat b"), s.titles())
        assertEquals(listOf("Project a", "Project b"), s.projects.value.map { it.name }.sorted())
        assertEquals("bytes a", String(s.blob(blob)!!))
        assertEquals(0, s.unopened.value)
        assertTrue(files().keys.none { "unreadable" in it })
    }

    @Test
    fun aChatThatDoesNotOpenStaysBesideTheOthers() {
        store().fill("a")
        File(tmp.root, "chats/broken.chat").writeText("ASKCTRL-REST1 not really sealed at all, only damaged")
        val before = files()["chats/broken.chat"]
        val s = store()
        assertEquals(listOf("Chat a"), s.titles())
        assertEquals(1, s.unopened.value)
        s.save(Conversation(id = "chat-c", title = "Chat c"))
        settled { File(tmp.root, "chats/chat-c.chat").exists() }
        assertEquals(before, files()["chats/broken.chat"])
    }

    @Test
    fun deletingCountsWhenItIsGone() {
        val s = store()
        val blob = s.fill("a")
        s.fill("b")
        assertTrue(runBlocking { s.delete("chat-a") })
        assertEquals(listOf("Chat b"), store().titles())
        assertTrue(runBlocking { s.deleteAll() })
        assertTrue(s.titles().isEmpty() && store().titles().isEmpty())
        assertNull(s.blob(blob))
        assertEquals(2, store().projects.value.size)
    }

    @Test
    fun whatCouldNotBeDeletedIsStillListed() {
        val s = store()
        s.fill("a")
        val chats = File(tmp.root, "chats")
        assertTrue(chats.setWritable(false))
        try {
            assertFalse(runBlocking { s.delete("chat-a") })
            assertEquals(listOf("Chat a"), s.titles())
            assertFalse(runBlocking { s.deleteAll() })
            assertEquals(listOf("Chat a"), s.titles())
        } finally {
            chats.setWritable(true)
        }
        assertTrue(runBlocking { s.deleteAll() })
        assertTrue(store().titles().isEmpty())
    }
}
