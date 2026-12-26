package com.vknxworks.askctrl.data.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.data.core.Api
import com.vknxworks.askctrl.data.core.Models
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "askctrl")

/** How long AskCtrl can be in the background before the app lock asks again (-1: only after a restart). */
enum class LockTimeout(@StringRes val label: Int, val millis: Long) {
    IMMEDIATELY(R.string.lock_again_immediately, 0L),
    MINUTE_1(R.string.lock_again_1m, 60_000L),
    MINUTES_5(R.string.lock_again_5m, 5 * 60_000L),
    MINUTES_15(R.string.lock_again_15m, 15 * 60_000L),
    HOUR_1(R.string.lock_again_1h, 60 * 60_000L),
    RESTART(R.string.lock_again_restart, -1L),
}

/** An OpenAI-compatible server you added (Ollama, OpenRouter, llama.cpp, vLLM, LM Studio…). Its key, if any, is in [ApiKeys]. */
@Serializable
data class CustomEndpoint(
    /** "ep-…", also the key's name. */
    val id: String = "",
    val name: String = "",
    /** With /v1 ("http://127.0.0.1:11434/v1"). */
    @SerialName("base_url") val baseUrl: String = "",
    /** Models you typed in (the server's own list is fetched too). */
    val models: List<String> = emptyList(),
)

/** Your own price for a model, US dollars per million tokens. */
@Serializable
data class Price(val model: String = "", val input: Double = 0.0, val output: Double = 0.0)

/** One entry of a fetched model list. */
@Serializable
data class ModelEntry(val id: String = "", val name: String = "")

/** The settings: the same as AskCtrl for Linux's, plus Android's privacy switches. Nothing secret (keys are in [ApiKeys]). */
@Serializable
data class AppSettings(
    /** Kept for backups made on Linux and restored there; AskCtrl on Android follows the phone's dark theme. */
    val theme: String = "system",
    /** New chats: "anthropic", "openai" or a custom server's id, and the model. */
    val defaultProvider: String = "anthropic",
    val defaultModel: String = Models.ANTHROPIC_DEFAULT,
    /** The answer's length limit, in tokens. */
    val maxTokens: Int = 16000,
    /** Null: the model's own. Only OpenAI and compatible servers take it. */
    val temperature: Double? = null,
    /** Thinking effort: "" (the model's default), "none", "low", "medium", "high", "xhigh", "max". */
    val effort: String = "",
    val showThinking: Boolean = true,
    /** Older Claude models (before 4.6): thinking budget in tokens, 0 = off. */
    val thinkingBudget: Int = 0,
    /** New chats search the web. */
    val webSearch: Boolean = false,
    /** Claude: prompt caching. */
    val caching: Boolean = true,
    /** Claude: a declined request is retried on another model. */
    val fallbacks: Boolean = true,
    /** Custom instructions for every chat ("About you"). */
    val aboutYou: String = "",
    /** The keyboard's Enter key sends. */
    val enterSends: Boolean = false,
    val anthropicUrl: String = Api.ANTHROPIC_URL,
    val openaiUrl: String = Api.OPENAI_URL,
    val endpoints: List<CustomEndpoint> = emptyList(),
    val prices: List<Price> = emptyList(),
    /** The last model list fetched per provider. */
    val modelLists: Map<String, List<ModelEntry>> = emptyMap(),
    /** App lock: when it asks again after AskCtrl was in the background. */
    val lockTimeout: LockTimeout = LockTimeout.IMMEDIATELY,
    /** "Hide in screenshots": FLAG_SECURE on the app's windows. */
    val hideScreenshots: Boolean = false,
    /** "Hide in recent apps": the Recents view shows a blank card. */
    val hideRecents: Boolean = false,
) {
    fun price(model: String): Pair<Double, Double>? = prices.firstOrNull { it.model == model }?.let { it.input to it.output }
}

/** The [SettingsRepository] on the phone. */
fun SettingsRepository(context: Context, scope: CoroutineScope) = SettingsRepository(
    context.appDataStore,
    File(context.filesDir, "datastore/askctrl.preferences_pb"),
    AddressCheck(File(context.filesDir, "check_addresses")),
    scope,
)

class SettingsRepository(store: DataStore<Preferences>, file: File, private val addresses: AddressCheck, scope: CoroutineScope) {
    private val key = stringPreferencesKey("settings")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

    /**
     * The settings file. While it, or the text in it, can't be read: hidden in screenshots and recent apps, no web search,
     * no other model instead, and nothing is sent at all ([refusal]), because your own servers are in it too.
     */
    val safe = SafePrefs(store, file, usable = { p -> p[key].let { it == null || decodeOrNull(it) != null } }) {
        it[key] = json.encodeToString(AppSettings.serializer(), AppSettings(hideScreenshots = true, hideRecents = true, webSearch = false, fallbacks = false))
    }

    private val current = MutableStateFlow(decode(safe.cautious[key]))
    private val read = MutableStateFlow(false)
    private val _real = MutableStateFlow(false)

    /** The settings; careful ones until the saved ones have been read, and while they can't be (see [real]). */
    val settings: StateFlow<AppSettings> = current

    /** True once it is known what [settings] are: the saved ones, or that those can't be read. */
    val loaded: StateFlow<Boolean> = read

    /**
     * [settings] are the saved ones. Not the same as "not unreadable": that turns first, and [settings] follow a moment
     * later. Look at this one first and at [settings] after it.
     */
    val real: StateFlow<Boolean> = _real

    init {
        scope.launch {
            safe.dataOrCautious.collect { p ->
                val saved = p !== safe.cautious
                if (!saved) _real.value = false
                current.value = decode(p[key])
                _real.value = saved
                read.value = true
            }
        }
    }

    private fun decodeOrNull(text: String): AppSettings? = runCatching { json.decodeFromString(AppSettings.serializer(), text) }.getOrNull()

    /** No text is a first start; one that can't be read never gets here ([safe]). */
    private fun decode(text: String?): AppSettings = text?.let(::decodeOrNull) ?: AppSettings()

    enum class Refusal { UNREADABLE, CHECK_ADDRESS }

    /** Why nothing may be sent to provider [id] now, or null. Ask this before reading [settings] for its address. */
    fun refusal(id: String): Refusal? = when {
        !real.value -> Refusal.UNREADABLE
        id in addresses.ids.value -> Refusal.CHECK_ADDRESS
        else -> null
    }

    /** The providers whose address has to be looked at first, after [startOver]. */
    val toCheck: StateFlow<Set<String>> = addresses.ids

    fun addressChecked(id: String) = addresses.done(id)

    /**
     * "Start over": the addresses of Anthropic and OpenAI are the official ones again, and the keys stay. A key for a server
     * of your own would go to them, so nothing is sent for [withKey] until you looked at the address. That is noted before
     * anything changes.
     */
    suspend fun startOver(withKey: Set<String>) {
        withContext(Dispatchers.IO) { addresses.ask(withKey) }
        safe.startOver()
    }

    private val _notSaved = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** A change that couldn't be saved although the settings can be read: the app says so ([com.vknxworks.askctrl.ui.components.NotSavedNotice]). */
    val notSaved: SharedFlow<Unit> = _notSaved

    /** Saves a change. False when that isn't possible: the settings stay as they were. [quiet]: whoever asks says so itself. */
    suspend fun update(quiet: Boolean = false, transform: (AppSettings) -> AppSettings): Boolean = try {
        safe.edit { p ->
            val s = transform(decode(p[key]))
            p[key] = json.encodeToString(AppSettings.serializer(), s)
        }
        true
    } catch (e: IOException) {
        if (!quiet && !safe.unreadable.value) _notSaved.tryEmit(Unit)
        false
    }
}

/** What is typed in a field that saves by itself. Until something is typed it shows what is saved, whenever that arrives. */
class TypedText {
    var typed by mutableStateOf<String?>(null)
        private set

    fun shown(saved: String) = typed ?: saved

    fun type(text: String) {
        typed = text
    }

    /** Null: nothing of yours to save. */
    fun toSave(saved: String): String? = typed?.takeIf { it != saved }
}
