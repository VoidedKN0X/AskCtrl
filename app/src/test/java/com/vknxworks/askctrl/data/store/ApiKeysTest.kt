package com.vknxworks.askctrl.data.store

import com.vknxworks.askctrl.data.crypto.KeyWrapper
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Saved API keys must survive a secure storage that fails, byte for byte. */
class ApiKeysTest {
    @get:Rule val tmp = TemporaryFolder()

    private class Wrapper(var failing: Int = 0, val busy: Boolean = false) : KeyWrapper {
        override fun isBusy(error: Throwable) = busy
        override fun wrap(plain: ByteArray) = plain.reversedArray()
        override fun unwrap(wrapped: ByteArray): ByteArray {
            if (failing > 0) { failing--; throw IllegalStateException("no answer") }
            return wrapped.reversedArray()
        }
    }

    private lateinit var file: File

    @Before fun saved() {
        file = File(tmp.root, "api_keys.bin")
        assertTrue(ApiKeys(file, Wrapper()).set("a", "key-one"))
    }

    @Test fun oneFailureAtTheStartChangesNothing() {
        val before = file.readBytes()
        val keys = ApiKeys(file, Wrapper(failing = 1))
        keys.load()
        assertFalse(keys.readable)
        assertArrayEquals(before, file.readBytes())
        assertEquals("key-one", keys.get("a"))
        assertTrue(keys.readable)
        assertTrue(keys.has("a"))
    }

    @Test fun aKeyAddedAfterAFailureKeepsTheOthers() {
        val keys = ApiKeys(file, Wrapper(failing = 2))
        keys.load()
        assertTrue(keys.set("b", "key-two"))
        assertEquals("key-one", ApiKeys(file, Wrapper()).get("a"))
        assertEquals("key-two", ApiKeys(file, Wrapper()).get("b"))
    }

    @Test fun keysThatCanNotBeOpenedAreSetAsideAndJoinLater() {
        val before = file.readBytes()
        // Fails for load, get and the two looks in set; the new copy can be made and opened.
        val keys = ApiKeys(file, Wrapper(failing = 4))
        keys.load()
        assertNull(keys.get("a"))
        assertEquals(ApiKeys.Trouble.LOST, keys.trouble.value)
        assertTrue(keys.set("b", "key-two"))
        assertEquals("key-two", keys.get("b"))
        val aside = tmp.root.listFiles()!!.single { ".unreadable" in it.name }
        assertArrayEquals(before, aside.readBytes())
        val later = ApiKeys(file, Wrapper())
        assertEquals("key-one", later.get("a"))
        assertEquals("key-two", later.get("b"))
        assertFalse(aside.exists())
    }

    @Test fun removingAKeyThatCanNotBeReadChangesNothing() {
        val before = file.readBytes()
        val keys = ApiKeys(file, Wrapper(failing = 3))
        keys.load()
        assertFalse(keys.set("a", ""))
        assertArrayEquals(before, file.readBytes())
        assertEquals(1, tmp.root.listFiles()!!.size)
        // Answers again: gone from the list of troubles, and the key is there.
        keys.load()
        assertNull(keys.trouble.value)
        assertTrue(keys.has("a"))
    }

    @Test fun aBusyPhoneChangesNothing() {
        val before = file.readBytes()
        val keys = ApiKeys(file, Wrapper(failing = 99, busy = true))
        keys.load()
        assertEquals(ApiKeys.Trouble.BUSY, keys.trouble.value)
        assertFalse(keys.set("b", "key-two"))
        assertArrayEquals(before, file.readBytes())
        assertEquals(1, tmp.root.listFiles()!!.size)
    }
}
