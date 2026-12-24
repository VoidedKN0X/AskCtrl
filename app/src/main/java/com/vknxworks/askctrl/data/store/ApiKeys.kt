package com.vknxworks.askctrl.data.store

import com.vknxworks.askctrl.data.crypto.KeyWrapper
import com.vknxworks.askctrl.data.crypto.SealedFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Your API keys (Anthropic, OpenAI, your own servers), by provider id. Never in a settings file or backup, never
 * logged, never shown again in full: they're kept in `api_keys.bin`, encrypted by their own AES-256-GCM key in the
 * Android Keystore (not exportable, see KeystoreAes), and only sent to their own provider.
 */
class ApiKeys(private val file: File, private val wrapper: KeyWrapper) {
    private val json = Json
    private var cache: Map<String, String>? = null

    private val _ids = MutableStateFlow<Set<String>>(emptySet())
    /** The providers that have a key (for the screens). */
    val ids: StateFlow<Set<String>> = _ids

    /** False when the file exists but can't be opened (the Keystore key is gone): keys must be entered again. */
    var readable = true
        private set

    @Synchronized
    private fun all(): Map<String, String> {
        cache?.let { return it }
        val m = if (file.exists()) {
            runCatching { json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), String(wrapper.unwrap(file.readBytes()), Charsets.UTF_8)) }
                .getOrElse {
                    // Not remembered: the secure storage may answer the next time.
                    readable = false
                    _ids.value = emptySet()
                    return emptyMap()
                }
        } else {
            emptyMap()
        }
        readable = true
        cache = m
        _ids.value = m.keys
        return m
    }

    /** Reads the keys once (slow the first time: call off the main thread). */
    fun load() {
        all()
    }

    fun get(id: String): String? = all()[id]?.takeIf { it.isNotEmpty() }

    fun has(id: String): Boolean = id in _ids.value

    /** Saves (or with an empty [key], removes) the key of [id]. Call off the main thread. */
    @Synchronized
    fun set(id: String, key: String): Boolean {
        var now = all()
        if (!readable) { Thread.sleep(400); now = all() }
        val m = now.toMutableMap()
        if (key.isBlank()) m.remove(id) else m[id] = key.trim()
        // An unreadable file is set aside rather than overwritten.
        if (!readable && file.exists()) file.renameTo(File(file.path + ".unreadable"))
        val plain = json.encodeToString(MapSerializer(String.serializer(), String.serializer()), m).toByteArray(Charsets.UTF_8)
        val ok = runCatching { SealedFile.writeAtomic(file, File(file.path + ".tmp"), wrapper.wrap(plain)) }.isSuccess
        if (!ok) return false
        readable = true
        cache = m
        _ids.value = m.keys
        return true
    }

    /** Removes every key ("Forgot PIN?" doesn't, but removing a server does for its own). */
    @Synchronized
    fun clear() {
        file.delete()
        cache = emptyMap()
        _ids.value = emptySet()
        readable = true
    }
}
