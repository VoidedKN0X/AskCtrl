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

    private class Wrapper(var failing: Int = 0) : KeyWrapper {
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

    @Test fun keysThatCanNotBeOpenedAreSetAside() {
        val before = file.readBytes()
        val keys = ApiKeys(file, Wrapper(failing = 9))
        keys.load()
        assertNull(keys.get("a"))
        assertTrue(keys.set("b", "key-two"))
        assertArrayEquals(before, File(file.path + ".unreadable").readBytes())
    }
}
