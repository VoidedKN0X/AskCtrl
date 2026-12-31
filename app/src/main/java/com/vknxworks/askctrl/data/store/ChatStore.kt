package com.vknxworks.askctrl.data.store

import com.vknxworks.askctrl.data.core.Conversation
import com.vknxworks.askctrl.data.crypto.DataKeyStore
import com.vknxworks.askctrl.data.crypto.KeptFile
import com.vknxworks.askctrl.data.crypto.SealedFile
import com.vknxworks.askctrl.data.crypto.openSealed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** A project: chats grouped with their own instructions (a system prompt) and, if you like, their own model. */
@Serializable
data class Project(
    val id: String = "",
    val name: String = "",
    /** The project's system prompt (custom instructions). */
    val instructions: String = "",
    /** Chats started in the project use this model ("" = the default). */
    val provider: String = "",
    val model: String = "",
    val created: Long = 0,
)

/**
 * Your chats, projects and attachments, kept on the phone and encrypted at rest: every file is sealed with
 * AES-256-GCM ([SealedFile]) under the app's data key, which is wrapped by a key in the Android Keystore.
 *
 *     files/chats/<id>.chat    one conversation (JSON, sealed)
 *     files/blobs/<id>.blob    an attachment's bytes (sealed)
 *     files/projects.sealed    projects and their instructions
 *
 * Everything is loaded once (a few hundred chats are a few MB), so the list and search are instant.
 *
 * Without the data key nothing is opened and nothing is saved ([State.LOCKED]); it is asked for again by itself and by
 * [retry]. Only [startEmpty], your own choice, makes a new key. What can't be opened is never deleted or written over:
 * chats and attachments stay where they are (each has a file of its own), projects are set aside, and all of it is
 * tried again at every start.
 */
class ChatStore(
    private val dir: File,
    private val keys: DataKeyStore,
    private val scope: CoroutineScope,
    private val retries: List<Long> = listOf(300L, 1_000L, 4_000L, 15_000L, 60_000L, 300_000L),
) {
    enum class State { LOADING, READY, LOCKED }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false; explicitNulls = false }
    private val chatsDir = File(dir, "chats")
    private val blobsDir = File(dir, "blobs")
    private val projectsFile = KeptFile(
        dir, "projects.sealed", keys, emptyList(),
        decode = { json.decodeFromString(ListSerializer(Project.serializer()), it) },
        encode = { json.encodeToString(ListSerializer(Project.serializer()), it) },
        // What you have now stays as it is; older ones only join it.
        merge = { now, older -> now + older.filter { o -> now.none { it.id == o.id } } },
    )

    /** Writes go one after another, in the order they were asked for. */
    private val io = Dispatchers.IO.limitedParallelism(1)

    private val _state = MutableStateFlow(State.LOADING)
    val state: StateFlow<State> = _state

    private val _mayStartEmpty = MutableStateFlow(false)
    /** [State.LOCKED], and not only because the phone's secure storage is busy; or it still was after "Try again". */
    val mayStartEmpty: StateFlow<Boolean> = _mayStartEmpty

    private val _unopened = MutableStateFlow(0)
    /** Chats (and set-aside projects) that can't be opened with any key there is; they are kept. */
    val unopened: StateFlow<Int> = _unopened

    private val _chats = MutableStateFlow<List<Conversation>>(emptyList())
    /** Every chat, in no particular order (see [sorted]). */
    val chats: StateFlow<List<Conversation>> = _chats

    private val _projects = MutableStateFlow<List<Project>>(emptyList())
    val projects: StateFlow<List<Project>> = _projects

    /** Never makes a key where something sealed is waiting for the one it was sealed with. */
    private fun key(): ByteArray? = keys.get(create = !anythingKept())

    private fun anythingKept(): Boolean =
        listOf(chatsDir, blobsDir).any { !it.list().isNullOrEmpty() } || dir.list().orEmpty().any { it.startsWith("projects.sealed") }

    /** "Try again". */
    fun retry() {
        scope.launch(io) {
            keys.reset()
            load()
            if (_state.value == State.LOCKED) _mayStartEmpty.value = true
        }
    }

    /** The user's choice: a new key, and an empty list. What can't be opened stays on the phone. False: nothing changed. */
    suspend fun startEmpty(): Boolean = withContext(io) {
        if (_state.value != State.LOCKED) return@withContext true
        if (keys.startNew() == null) return@withContext false
        load()
        _state.value == State.READY
    }

    private fun load() {
        if (_state.value == State.READY) return
        val k = key()
        if (k == null) {
            if (keys.state != DataKeyStore.State.BUSY) _mayStartEmpty.value = true
            _state.value = State.LOCKED
            return
        }
        var (list, shut) = readChats(k)
        var projects = projectsFile.load()
        // The key works and this file doesn't open: damaged, or from another key. Set aside, never written over.
        if (projects == null && projectsFile.startEmpty()) projects = projectsFile.load()
        if (projectsFile.hasAside || projects == null) shut++
        _chats.value = list
        _projects.value = projects.orEmpty()
        _unopened.value = shut
        _mayStartEmpty.value = false
        _state.value = State.READY
    }

    /** The chats on the phone, and how many of them can't be opened. */
    private fun readChats(k: ByteArray): Pair<List<Conversation>, Int> {
        val list = mutableListOf<Conversation>()
        var shut = 0
        chatsDir.listFiles { f -> f.name.endsWith(".chat") }?.forEach { f ->
            runCatching { json.decodeFromString(Conversation.serializer(), String(open(k, f)!!, Charsets.UTF_8)) }
                .onSuccess { list += it }
                .onFailure { shut++ }
        }
        return list to shut
    }

    /** What [file] holds. Sealed with a key from before a [startEmpty] that works again: sealed again with the one of now. */
    private fun open(k: ByteArray, file: File): ByteArray? {
        val sealed = file.readBytes()
        runCatching { SealedFile.open(k, sealed) }.onSuccess { return it }
        val plain = keys.openSealed(sealed) ?: return null
        SealedFile.sealChecked(k, plain)?.let { runCatching { SealedFile.writeAtomic(file, File(file.path + ".tmp"), it) } }
        return plain
    }

    val available: Boolean get() = _state.value == State.READY

    init {
        scope.launch(io) {
            load()
            for (pause in retries) {
                if (_state.value != State.LOCKED) break
                delay(pause)
                keys.reset()
                load()
            }
        }
    }

    private fun safe(id: String) = id.isNotEmpty() && id.length <= 64 && id.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' }

    private fun writeSealed(target: File, plain: ByteArray): Boolean {
        if (!available) return false
        val k = key() ?: return false
        return runCatching {
            target.parentFile?.mkdirs()
            SealedFile.writeAtomic(target, File(target.path + ".tmp"), SealedFile.seal(k, plain))
        }.isSuccess
    }

    /** Every chat, pinned first, then the most recent. */
    fun sorted(list: List<Conversation> = chats.value): List<Conversation> =
        list.sortedWith(compareByDescending<Conversation> { it.pinned }.thenByDescending { it.updated })

    fun chat(id: String): Conversation? = _chats.value.firstOrNull { it.id == id }

    /** Keeps [c] in memory (and tells the screens), without writing it yet (while an answer streams). */
    fun put(c: Conversation) {
        _chats.update { l -> if (l.any { it.id == c.id }) l.map { if (it.id == c.id) c else it } else l + c }
    }

    /** Saves [c] (sealed) and tells the screens. */
    fun save(c: Conversation) {
        if (!available) return
        put(c)
        if (!safe(c.id)) return
        val bytes = json.encodeToString(Conversation.serializer(), c).toByteArray(Charsets.UTF_8)
        scope.launch(io) { writeSealed(File(chatsDir, "${c.id}.chat"), bytes) }
    }

    /** Changes chat [id] with [f] and saves it. */
    fun update(id: String, f: (Conversation) -> Conversation): Conversation? {
        val c = chat(id)?.let(f) ?: return null
        save(c)
        return c
    }

    /** Deletes a chat and its attachments. False when it is still on the phone: then it is still in the list too. */
    suspend fun delete(id: String): Boolean {
        val was = chat(id)
        _chats.update { l -> l.filter { it.id != id } }
        return withContext(NonCancellable + io) {
            val file = File(chatsDir, "$id.chat")
            if (safe(id) && !file.delete() && file.exists()) {
                was?.let(::put)
                return@withContext false
            }
            was?.nodes?.flatMap { n -> n.attachments.map { it.blob } }.orEmpty().forEach { deleteBlobNow(it) }
            true
        }
    }

    /** Deletes every chat and attachment; projects stay. False when something is left: the chats among it are listed again. */
    suspend fun deleteAll(): Boolean {
        _chats.value = emptyList()
        return withContext(NonCancellable + io) {
            chatsDir.deleteRecursively()
            blobsDir.deleteRecursively()
            _unopened.value = if (projectsFile.hasAside) 1 else 0
            val left = listOf(chatsDir, blobsDir).any { !it.list().isNullOrEmpty() }
            if (left) key()?.let { k ->
                val (list, shut) = readChats(k)
                list.forEach(::put)
                _unopened.update { it + shut }
            }
            !left
        }
    }

    // ------------------------------------------------------------ attachments

    /** Stores an attachment's bytes, sealed. Returns its id, or null when it can't be saved. Call off the main thread. */
    fun putBlob(bytes: ByteArray): String? {
        val id = Conversation.newId()
        return if (writeSealed(File(blobsDir, "$id.blob"), bytes)) id else null
    }

    /** An attachment's bytes. Call off the main thread. */
    fun blob(id: String): ByteArray? {
        if (!safe(id)) return null
        if (!available) return null
        val k = key() ?: return null
        return runCatching { open(k, File(blobsDir, "$id.blob")) }.getOrNull()
    }

    fun deleteBlob(id: String) {
        scope.launch(io) { deleteBlobNow(id) }
    }

    private fun deleteBlobNow(id: String) {
        if (safe(id)) File(blobsDir, "$id.blob").delete()
    }

    /** Space used by chats and attachments, in bytes. */
    fun diskUsage(): Long = listOf(chatsDir, blobsDir).sumOf { d -> d.listFiles()?.sumOf { it.length() } ?: 0L }

    // ------------------------------------------------------------ projects

    fun sortedProjects(list: List<Project> = projects.value) = list.sortedBy { it.name.lowercase() }

    fun project(id: String): Project? = if (id.isEmpty()) null else _projects.value.firstOrNull { it.id == id }

    private fun saveProjects() {
        val list = _projects.value
        scope.launch(io) { if (available) projectsFile.save(list) }
    }

    /** The projects for a backup; null while they can't be opened, so that no backup is made without them. */
    fun projectsForBackup(): List<Project>? = _projects.value.takeIf { available }

    fun saveProject(p: Project): Boolean {
        if (!available) return false
        _projects.update { l -> if (l.any { it.id == p.id }) l.map { if (it.id == p.id) p else it } else l + p }
        saveProjects()
        return true
    }

    /** Deletes a project; its chats stay, outside any project. */
    fun deleteProject(id: String) {
        if (!available) return
        _projects.update { l -> l.filter { it.id != id } }
        saveProjects()
        _chats.value.filter { it.project == id }.forEach { c -> save(c.copy(project = "")) }
    }

    /** On the disk first. False: they can't be saved now, and nothing changed. */
    suspend fun replaceProjects(list: List<Project>): Boolean = withContext(io) {
        if (!available || !projectsFile.save(list)) return@withContext false
        _projects.value = list
        true
    }
}
