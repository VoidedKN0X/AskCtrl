package com.vknxworks.askctrl.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.vknxworks.askctrl.data.core.Api
import com.vknxworks.askctrl.data.settings.SettingsRepository.Refusal
import com.vknxworks.askctrl.data.store.Providers
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRepositoryTest {
    private val dir: File = Files.createTempDirectory("ask").toFile()
    private val file = File(dir, "askctrl.preferences_pb")
    private val own = "https://gateway.example.org"

    @After fun clean() { dir.deleteRecursively() }

    private fun start(block: suspend CoroutineScope.(SettingsRepository) -> Unit) = runBlocking {
        val job = Job()
        val scope = CoroutineScope(Dispatchers.IO + job)
        try {
            withTimeout(20_000) {
                val s = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { file }, file, AddressCheck(File(dir, "check_addresses")), scope)
                s.loaded.first { it }
                scope.block(s)
            }
        } finally {
            job.cancelAndJoin()
        }
    }

    private fun mine() = start { s -> assertTrue(s.update { it.copy(aboutYou = "MINE", openaiUrl = own) }) }

    /** The page is open while the settings can't be read, and they come back. */
    @Test fun anEmptyFieldNeverTakesThePlaceOfWhatYouWrote() = repeat(20) {
        mine()
        val whole = file.readBytes()
        file.writeBytes(whole.copyOf(whole.size - 3))
        start { s ->
            assertFalse(s.real.value)
            assertEquals(Refusal.UNREADABLE, s.refusal(Providers.OPENAI))
            val field = TypedText()
            val seen = CopyOnWriteArrayList<String>()
            val watch = launch(Dispatchers.Unconfined) { s.real.collect { real -> if (real) seen += s.settings.value.aboutYou + s.settings.value.openaiUrl } }
            // What the page would save at the moment "unreadable" ends, before the settings are there.
            val early = launch(Dispatchers.Unconfined) { s.safe.unreadable.collect { if (!it) assertNull(field.toSave(s.settings.value.aboutYou)) } }
            file.writeBytes(whole)
            assertTrue(s.safe.tryAgain())
            s.real.first { it }
            assertEquals("the real ones are there first", listOf("MINE$own"), seen.toList())
            assertEquals("MINE", field.shown(s.settings.value.aboutYou))
            assertNull(field.toSave(s.settings.value.aboutYou))
            field.type("MINE too")
            assertEquals("MINE too", field.toSave(s.settings.value.aboutYou))
            assertNull(s.refusal(Providers.OPENAI))
            watch.cancel()
            early.cancel()
        }
    }

    @Test fun textThatIsNoJsonIsUnreadableToo() {
        runBlocking {
            val job = Job()
            PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
                .edit { it[stringPreferencesKey("settings")] = "{\"openaiUrl\":\"$own" }
            job.cancelAndJoin()
        }
        val bad = file.readBytes()
        start { s ->
            assertTrue(s.safe.unreadable.value && s.safe.notice.value)
            assertTrue(s.settings.value.hideScreenshots && s.settings.value.hideRecents)
            assertFalse(s.settings.value.webSearch || s.settings.value.fallbacks)
            assertEquals(Refusal.UNREADABLE, s.refusal(Providers.OPENAI))
            assertFalse(s.update { it.copy(aboutYou = "x") })
            assertArrayEquals(bad, file.readBytes())
        }
    }

    @Test fun afterStartingOverAKeyWaitsUntilTheAddressWasLookedAt() {
        mine()
        file.writeBytes(byteArrayOf(-1, -1))
        start { s ->
            s.startOver(setOf(Providers.OPENAI, "ep-gone"))
            s.real.first { it }
            assertEquals(Api.OPENAI_URL, s.settings.value.openaiUrl)
            assertEquals(Refusal.CHECK_ADDRESS, s.refusal(Providers.OPENAI))
            assertNull("no key was kept for it", s.refusal(Providers.ANTHROPIC))
        }
        start { s ->
            assertEquals("also after a restart", Refusal.CHECK_ADDRESS, s.refusal(Providers.OPENAI))
            s.addressChecked(Providers.OPENAI)
            assertNull(s.refusal(Providers.OPENAI))
        }
        start { s -> assertNull(s.refusal(Providers.OPENAI)) }
    }

    /** Without the note the key could go to the official address, so nothing starts over then. */
    @Test fun nothingStartsOverWhenThatCannotBeNoted() {
        mine()
        val bad = byteArrayOf(-1, -1).also(file::writeBytes)
        File(dir, "check_addresses.tmp/x").apply { parentFile!!.mkdirs() }.writeText("x")
        start { s ->
            assertTrue(runCatching { s.startOver(setOf(Providers.OPENAI)) }.exceptionOrNull() is IOException)
            assertArrayEquals(bad, file.readBytes())
            assertFalse(s.real.value)
        }
    }

    @Test fun aDamagedNoteCountsForBoth() {
        File(dir, "check_addresses").writeText("\u0000\u0000")
        start { s -> assertEquals(setOf(Providers.ANTHROPIC, Providers.OPENAI), s.toCheck.value) }
    }
}
