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
import com.vknxworks.askctrl.data.store.Providers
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
    val usage = UsageCounter(File(context.filesDir, "usage.json"), File(context.noBackupFilesDir, "usage.json.copy"))

    val generator = Generator(context, appScope, settings, store, apiKeys, usage)

    /** "Start over" for settings that can't be read. Keys that can't be opened now count as there. */
    suspend fun startOverSettings() = settings.startOver(if (apiKeys.readable) apiKeys.ids.value else setOf(Providers.ANTHROPIC, Providers.OPENAI))

    /** The app lock's PIN and fingerprint key (the shared Ctrl series lock). */
    val vault = LockVault(context, "askctrl")

    init {
        Http.userAgent = "AskCtrl/${BuildConfig.VERSION_NAME}"
        AppLock.onLocked = { onLocked() }
        appScope.launch(Dispatchers.IO) {
            apiKeys.load()
            usage.load()
            // Keys that can't be opened are asked for again: a few times, and once a minute for as long as the phone is busy.
            var tries = 0
            while (!apiKeys.readable && (tries < 4 || apiKeys.trouble.value == ApiKeys.Trouble.BUSY)) {
                kotlinx.coroutines.delay(longArrayOf(300, 1_000, 4_000, 15_000).getOrElse(tries++) { 60_000 })
                apiKeys.load()
            }
        }
    }

    /** Turns the app lock on with [pin]. */
    suspend fun enableLock(pin: String) {
        // Unlocked first, so the lock screen doesn't flash up while the PIN is being saved.
        AppLock.markUnlocked()
        withContext(Dispatchers.Default) { vault.setUp(pin) }
    }

    /** The PIN's key is lost and the phone's owner chose a new [pin]: it takes the place of the old one in one step. Everything else stays. */
    suspend fun resetLostLock(pin: String) {
        withContext(Dispatchers.Default) { vault.setUp(pin) }
        // Locked while the PIN was being saved: the new PIN counts, and it is asked for now.
        if (vault.isOpen) onUnlocked() else AppLock.lock()
    }

    /** After the PIN was confirmed. Nothing is sealed with the lock here. Throws, still on, when it can't or the app locked. */
    fun disableLock() = vault.turnOff()

    /**
     * "Forgot PIN?": the PIN can't be recovered, and skipping it would make the lock pointless, so everything behind
     * the lock (chats, projects, attachments, API keys, "About you", usage and every setting) is erased with it.
     * Android clears the storage in one go and closes the app.
     * It is written down before anything goes and finished at the next start when it is cut off ([LockReset]).
     */
    fun resetLock() {
        appScope.launch { runReset() }
    }

    /**
     * At the start, before anything is shown: finishes a reset that was cut off. One noted by 0.1.4 (which kept
     * the API keys) erases everything too.
     */
    fun finishReset() {
        if (vault.unfinishedReset != null) appScope.launch { runReset() }
    }

    private suspend fun runReset() {
        // No answer is being written (or paid for) while everything goes.
        withContext(Dispatchers.Main) { generator.stopAll() }
        val ok = LockReset.run(vault, LockReset.ERASE, eraseAll = { LockReset.eraseApp(context) }) { error("AskCtrl erases everything") }
        if (!ok) LockReset.tellFailed(context)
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
