package com.vknxworks.askctrl

import android.content.Context
import com.vknxworks.askctrl.data.Generator
import com.vknxworks.askctrl.data.core.Http
import com.vknxworks.askctrl.data.crypto.DataKeyStore
import com.vknxworks.askctrl.data.crypto.KeystoreWrapper
import com.vknxworks.askctrl.data.lock.LockReset
import com.vknxworks.askctrl.data.lock.LockVault
import com.vknxworks.askctrl.data.settings.SettingsRepository
import com.vknxworks.askctrl.data.store.ApiKeys
import com.vknxworks.askctrl.data.store.ChatStore
import com.vknxworks.askctrl.data.store.UsageCounter
import com.vknxworks.askctrl.ui.lock.AppLock
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Manual dependency container; one per process. */
class AppContainer(val context: Context) {
    /**
     * Work that outlives a screen (answers being written, saving chats and settings). A failure there (for example
     * a full disk) must never close the app, so it's dropped here instead of crashing.
     */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, _ -> })

    val settings = SettingsRepository(context, appScope)

    /**
     * The key chats, projects and attachments are encrypted with at rest, wrapped by a Keystore key. Nothing is
     * asked of the phone's secure hardware on the main thread: the store loads on a background thread.
     */
    private val dataKeys = DataKeyStore(context.filesDir, KeystoreWrapper("askctrl_data_at_rest"))

    /** Chats, projects and attachments, sealed. */
    val store = ChatStore(context.filesDir, dataKeys, appScope)

    /** The API keys, encrypted with their own Keystore key; never in a backup. */
    val apiKeys = ApiKeys(File(context.filesDir, "api_keys.bin"), KeystoreWrapper("askctrl_api_keys"))

    /** Tokens and estimated cost per provider and model (only counts). */
    val usage = UsageCounter(File(context.filesDir, "usage.json"))

    val generator = Generator(context, appScope, settings, store, apiKeys, usage)

    /** The app lock's PIN and fingerprint key (the shared Ctrl series lock). */
    val vault = LockVault(context, "askctrl")

    init {
        Http.userAgent = "AskCtrl/${BuildConfig.VERSION_NAME}"
        AppLock.onLocked = { onLocked() }
        appScope.launch(Dispatchers.IO) {
            apiKeys.load()
            usage.load()
        }
    }

    /** Turns the app lock on with [pin]. */
    suspend fun enableLock(pin: String) {
        // Unlocked first, so the lock screen doesn't flash up while the PIN is being saved.
        AppLock.markUnlocked()
        withContext(Dispatchers.Default) { vault.setUp(pin) }
    }

    /** Turns the app lock off (after the PIN was confirmed). */
    fun disableLock() {
        vault.disable()
    }

    /**
     * "Forgot PIN?": the PIN can't be recovered, and skipping it would make the lock pointless, so what the lock
     * protects (your chats, projects and attachments) is deleted and the lock turned off. Settings and API keys stay,
     * as in AskCtrl for Linux.
     * It is written down before anything goes and finished at the next start when it is cut off ([LockReset]).
     */
    fun resetLock() {
        appScope.launch { runReset(LockReset.KEEP) }
    }

    /** At the start, before anything is shown: finishes a reset that was cut off. */
    fun finishReset() {
        vault.unfinishedReset?.let { appScope.launch { runReset(it) } }
    }

    private suspend fun runReset(what: String) {
        val ok = LockReset.run(vault, what, eraseAll = { false }) {
            withContext(Dispatchers.Main) { generator.stopAll() }
            store.wipe()
        }
        if (ok) AppLock.markUnlocked() else LockReset.tellFailed(context)
    }

    fun onLocked() {
        vault.close()
    }

    fun onUnlocked() {
        AppLock.markUnlocked()
    }
}

val Context.container: AppContainer
    get() = (applicationContext as AskCtrlApp).container
