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
 * Android Keystore (not exportable, see KeystoreWrapper), and only sent to their own provider.
 */
class ApiKeys(private val file: File, private val wrapper: KeyWrapper) {
    private val json = Json
    private var cache: Map<String, String>? = null

    private val _ids = MutableStateFlow<Set<String>>(emptySet())
    /** The providers that have a key (for the screens). */
    val ids: StateFlow<Set<String>> = _ids

    enum class Trouble {
        /** The phone's secure storage doesn't answer right now. */
        BUSY,
        /** The Keystore key can't be used any more: keys must be entered again. */
        LOST,
    }

    private val _trouble = MutableStateFlow<Trouble?>(null)
    /** There are saved keys that can't be opened. Never to be shown as "no key". */
    val trouble: StateFlow<Trouble?> = _trouble

    val readable: Boolean get() = _trouble.value == null

    @Synchronized
    private fun all(): Map<String, String> {
        cache?.let { return it }
        val m = if (file.exists()) {
            runCatching { open(file) }
                .getOrElse {
                    // Not remembered: the secure storage may answer the next time.
                    _trouble.value = if (wrapper.isBusy(it)) Trouble.BUSY else Trouble.LOST
                    _ids.value = emptySet()
                    return emptyMap()
                }
        } else {
            emptyMap()
        }.let(::withAsides)
        _trouble.value = null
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
        // Only for a moment, or nothing to take away from what can't be read: nothing is changed then, and the user hears it.
        if (_trouble.value == Trouble.BUSY || !readable && key.isBlank()) return false
        val plain = json.encodeToString(MapSerializer(String.serializer(), String.serializer()), m).toByteArray(Charsets.UTF_8)
        if (!write(plain)) return false
        _trouble.value = null
        cache = m
        _ids.value = m.keys
        return true
    }

    private fun open(from: File): Map<String, String> {
        val bytes = from.readBytes()
        val plain = wrapper.unwrap(bytes)
        return json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), String(plain, Charsets.UTF_8)).also {
            // Made the way an earlier version did (maybe in the phone's separate security chip): moves over once.
            if (from == file && wrapper.isOld(bytes)) write(plain)
        }
    }

    /** What was set aside and opens again joins; a key you have now stays as it is. */
    private fun withAsides(now: Map<String, String>): Map<String, String> {
        val back = file.parentFile?.listFiles().orEmpty().filter { it.name.startsWith(file.name + ".unreadable") }.sortedByDescending { it.name }
            .mapNotNull { f -> runCatching { f to open(f) }.getOrNull() }
        if (back.isEmpty()) return now
        val all = back.fold(now) { m, (_, more) -> more + m }
        if (write(json.encodeToString(MapSerializer(String.serializer(), String.serializer()), all).toByteArray(Charsets.UTF_8))) back.forEach { (f, _) -> f.delete() }
        return all
    }

    /** In one step, and only once the new copy opens. The key of the copy it takes the place of goes. */
    private fun write(plain: ByteArray): Boolean {
        val before = runCatching { file.readBytes() }.getOrNull()
        val wrapped = runCatching { wrapper.wrap(plain) }.getOrNull() ?: return false
        val ok = runCatching {
            check(wrapper.unwrap(wrapped).contentEquals(plain))
            // A file that can't be opened is set aside, with its key, rather than written over.
            if (!readable && file.exists()) check(file.renameTo(aside()))
            SealedFile.writeAtomic(file, File(file.path + ".tmp"), wrapped)
        }.isSuccess
        runCatching { if (!ok) wrapper.drop(wrapped) else if (before != null && readable) wrapper.drop(before) }
        return ok
    }

    /** A free name to keep a file under that can't be opened: never over an earlier one. */
    private fun aside(): File {
        var time = System.currentTimeMillis()
        while (File(file.path + ".unreadable-$time").exists()) time++
        return File(file.path + ".unreadable-$time")
    }

    /** Removes every key ("Forgot PIN?" doesn't, but removing a server does for its own). */
    @Synchronized
    fun clear() {
        file.delete()
        cache = emptyMap()
        _ids.value = emptySet()
        _trouble.value = null
    }
}
