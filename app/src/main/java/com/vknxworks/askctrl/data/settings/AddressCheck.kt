package com.vknxworks.askctrl.data.settings

import com.vknxworks.askctrl.data.crypto.SealedFile
import com.vknxworks.askctrl.data.store.Providers
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The providers whose address you have to look at before anything is sent there. Not among the settings: it has to be on the
 * disk before those start over. A [file] that can't be read counts for all of them.
 */
class AddressCheck(private val file: File) {
    private val waiting = MutableStateFlow(read())
    val ids: StateFlow<Set<String>> = waiting

    private fun read(): Set<String> = when {
        !file.exists() -> emptySet()
        else -> runCatching { file.readLines().filter { it in ALL }.toSet() }.getOrDefault(emptySet()).ifEmpty { ALL }
    }

    /** Throws an IOException when it can't be noted. */
    @Synchronized
    fun ask(providers: Set<String>) {
        val all = waiting.value + providers.intersect(ALL)
        if (all.isNotEmpty()) write(all)
        waiting.value = all
    }

    /** You looked at the address of [id]. When that can't be noted, it is asked once more at the next start. */
    @Synchronized
    fun done(id: String) {
        val left = waiting.value - id
        waiting.value = left
        try {
            if (left.isEmpty()) file.delete() else write(left)
        } catch (_: IOException) {
        }
    }

    private fun write(ids: Set<String>) = SealedFile.writeAtomic(file, File(file.path + ".tmp"), ids.joinToString("\n").toByteArray())

    private companion object {
        /** Your own servers aren't here: they are gone with the settings, and nothing goes to them. */
        val ALL = setOf(Providers.ANTHROPIC, Providers.OPENAI)
    }
}
