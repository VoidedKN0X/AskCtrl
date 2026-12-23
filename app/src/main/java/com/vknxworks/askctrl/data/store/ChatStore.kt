package com.vknxworks.askctrl.data.store

import com.vknxworks.askctrl.data.core.Conversation
import com.vknxworks.askctrl.data.crypto.DataKeyStore
import com.vknxworks.askctrl.data.crypto.SealedDataException
import com.vknxworks.askctrl.data.crypto.SealedFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
 * Everything is loaded once (a few hundred chats are a few MB), so the list and search are instant. A sealed
 * file that can't be opened is never overwritten: it's left as it is (chats) or set aside (projects).
 */
class ChatStore(private val dir: File, private val keys: DataKeyStore, private val scope: CoroutineScope) {
    enum class State { LOADING, READY, LOCKED }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false; explicitNulls = false }
    private val chatsDir = File(dir, "chats")
    private val blobsDir = File(dir, "blobs")
    private val projectsFile = File(dir, "projects.sealed")

    /** Writes go one after another, in the order they were asked for. */
    private val io = Dispatchers.IO.limitedParallelism(1)

    private val _state = MutableStateFlow(State.LOADING)
    val state: StateFlow<State> = _state

    private val _chats = MutableStateFlow<List<Conversation>>(emptyList())
    /** Every chat, in no particular order (see [sorted]). */
    val chats: StateFlow<List<Conversation>> = _chats

    private val _projects = MutableStateFlow<List<Project>>(emptyList())
    val projects: StateFlow<List<Project>> = _projects

    init {
        scope.launch(io) { load() }
    }

    private fun key(): ByteArray? = keys.get(create = true)

    private fun load() {
        val k = key()
        if (k == null) {
            _state.value = State.LOCKED
            return
        }
        val list = mutableListOf<Conversation>()
        chatsDir.listFiles { f -> f.name.endsWith(".chat") }?.forEach { f ->
            runCatching { json.decodeFromString(Conversation.serializer(), String(SealedFile.open(k, f.readBytes()), Charsets.UTF_8)) }
                .onSuccess { list += it }
        }
        val projects = if (projectsFile.exists()) {
            try {
                json.decodeFromString(ListSerializer(Project.serializer()), String(SealedFile.open(k, projectsFile.readBytes()), Charsets.UTF_8))
            } catch (e: Exception) {
                // Never overwritten: set aside, so it can still be looked at.
                if (e is SealedDataException) projectsFile.renameTo(File(dir, "projects.sealed.unreadable"))
                emptyList()
            }
        } else {
            emptyList()
        }
        _chats.value = list
        _projects.value = projects
        _state.value = State.READY
    }

    val available: Boolean get() = _state.value == State.READY

    private fun safe(id: String) = id.isNotEmpty() && id.length <= 64 && id.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' }

    private fun writeSealed(target: File, plain: ByteArray): Boolean {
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

    fun delete(id: String) {
        val blobs = chat(id)?.nodes?.flatMap { n -> n.attachments.map { it.blob } }.orEmpty()
        _chats.update { l -> l.filter { it.id != id } }
        scope.launch(io) {
            if (safe(id)) File(chatsDir, "$id.chat").delete()
            blobs.forEach { deleteBlobNow(it) }
        }
    }

    /**
     * Everything goes ("Forgot PIN?"), and it's gone from the disk when this returns. Throws when a file couldn't be
     * deleted. Runs after every write that was asked for before.
     */
    suspend fun wipe() = withContext(io) {
        chatsDir.deleteRecursively()
        blobsDir.deleteRecursively()
        dir.listFiles { f -> f.name.startsWith("projects.sealed") }?.forEach { it.delete() }
        _chats.value = emptyList()
        _projects.value = emptyList()
        if (chatsDir.exists() || blobsDir.exists() || dir.listFiles().orEmpty().any { it.name.startsWith("projects.sealed") }) {
            throw java.io.IOException("not everything could be deleted")
        }
    }

    /** Deletes every chat and attachment; projects stay unless [projectsToo] ("Forgot PIN?"). */
    fun deleteAll(projectsToo: Boolean) {
        _chats.value = emptyList()
        if (projectsToo) _projects.value = emptyList()
        scope.launch(io) {
            chatsDir.deleteRecursively()
            blobsDir.deleteRecursively()
            if (projectsToo) projectsFile.delete()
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
        val k = key() ?: return null
        return runCatching { SealedFile.open(k, File(blobsDir, "$id.blob").readBytes()) }.getOrNull()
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
        val bytes = json.encodeToString(ListSerializer(Project.serializer()), _projects.value).toByteArray(Charsets.UTF_8)
        scope.launch(io) { writeSealed(projectsFile, bytes) }
    }

    fun saveProject(p: Project): Boolean {
        if (!available) return false
        _projects.update { l -> if (l.any { it.id == p.id }) l.map { if (it.id == p.id) p else it } else l + p }
        saveProjects()
        return true
    }

    /** Deletes a project; its chats stay, outside any project. */
    fun deleteProject(id: String) {
        _projects.update { l -> l.filter { it.id != id } }
        saveProjects()
        _chats.value.filter { it.project == id }.forEach { c -> save(c.copy(project = "")) }
    }

    fun replaceProjects(list: List<Project>) {
        _projects.value = list
        saveProjects()
    }
}
