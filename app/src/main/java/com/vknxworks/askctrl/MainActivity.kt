package com.vknxworks.askctrl

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.askctrl.ui.lock.AppLockGate
import com.vknxworks.askctrl.ui.lock.GuardWindow
import com.vknxworks.askctrl.ui.lock.AppLock
import com.vknxworks.askctrl.ui.lock.lockCovering
import com.vknxworks.askctrl.ui.nav.AppRoot
import com.vknxworks.askctrl.ui.nav.OpenRequests
import com.vknxworks.askctrl.ui.nav.ChatRoute
import com.vknxworks.askctrl.ui.nav.ProjectsRoute
import com.vknxworks.askctrl.ui.nav.UsageRoute
import com.vknxworks.askctrl.data.Attachments
import com.vknxworks.askctrl.data.core.Conversation
import android.net.Uri
import com.vknxworks.askctrl.ui.theme.AskCtrlTheme

private const val KEY_HANDLED_INTENTS = "handled_intents"

class MainActivity : ComponentActivity() {

    override fun onResume() {
        super.onResume()
        // The lock's time-away check (side trips such as a file picker end here).
        val c = container
        AppLock.onMainScreenShown(c.vault.enabled, c.settings.settings.value.lockTimeout.millis)
    }

    // Intents already taken, kept across process death: a task whose process Android ended in the background comes
    // back with the intent that reopened it (a notification, a shortcut, a shared or opened file) as its own, and
    // that one must be taken; one taken before the process ended must not be taken twice.
    private var handledIntents: List<String> = emptyList()

    private fun intentKey(i: Intent): String =
        listOf(i.action, i.dataString, i.type, i.extras?.keySet()?.sorted()?.joinToString(",") { k -> "$k=${i.extras?.get(k)}" })
            .joinToString("|")

    private fun isNewIntent(i: Intent?): Boolean = i?.action != null && i.action != Intent.ACTION_MAIN && intentKey(i) !in handledIntents

    private fun markHandled(i: Intent?) {
        if (i != null) handledIntents = (handledIntents - intentKey(i) + intentKey(i)).takeLast(10)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(KEY_HANDLED_INTENTS, ArrayList(handledIntents))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        markHandled(intent)
        takeIntent(intent)
    }

    /**
     * What another app or the launcher asked for: files shared with AskCtrl or opened with it (a new chat with them
     * attached), shared text (a new chat with it in the message field), or a launcher shortcut.
     */
    private fun takeIntent(intent: Intent?) {
        intent ?: return
        val uris = mutableListOf<Uri>()
        when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.let { uris += it }
            Intent.ACTION_SEND -> intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)?.let { uris += it }
            Intent.ACTION_SEND_MULTIPLE -> intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)?.let { uris += it }
            ACTION_NEW_CHAT -> OpenRequests.pending.value = ChatRoute(Conversation.newId(), isNew = true)
            ACTION_PROJECTS -> OpenRequests.pending.value = ProjectsRoute
            ACTION_USAGE -> OpenRequests.pending.value = UsageRoute
            else -> return
        }
        val files = uris.filter { it.scheme == "content" }.take(Attachments.MAX_PER_MESSAGE)
        val text = if (intent.action == Intent.ACTION_SEND) intent.getStringExtra(Intent.EXTRA_TEXT)?.take(100_000) else null
        if (files.isNotEmpty() || !text.isNullOrBlank()) {
            OpenRequests.sharedFiles.value = files
            OpenRequests.sharedText.value = text.orEmpty()
            OpenRequests.pending.value = ChatRoute(Conversation.newId(), isNew = true, shared = true)
        }
        // Once only, also after the activity is recreated.
        intent.action = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handledIntents = savedInstanceState?.getStringArrayList(KEY_HANDLED_INTENTS).orEmpty()
        if (savedInstanceState == null || isNewIntent(intent)) {
            markHandled(intent)
            takeIntent(intent)
        }
        enableEdgeToEdge()
        val c = container
        // Hidden from screenshots until the saved settings say otherwise, and no frame drawn before they're in.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val firstFrame = FirstFrameGate(this)
        setContent {
            // Follows the phone's dark theme setting. Status and navigation bars take the background colour,
            // with light icons in dark and dark icons in light.
            val dark = isSystemInDarkTheme()
            DisposableEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                onDispose { }
            }
            // Read before the settings: once this is true, the settings read below are the saved ones.
            val loaded by c.settings.loaded.collectAsStateWithLifecycle()
            val settings by c.settings.settings.collectAsStateWithLifecycle()
            SideEffect { if (loaded) firstFrame.ready = true }
            // "Hide in screenshots": FLAG_SECURE (also blanks the Recents preview). Always on, whatever the
            // switch says, while the lock screen or a PIN screen shows.
            val secure = !loaded || settings.hideScreenshots || lockCovering(c.vault) || com.vknxworks.askctrl.ui.lock.SecretScreens.showing > 0
            // "Hide in recent apps": a blank Recents card; screenshots still work. Always with the app lock on,
            // so Recents never shows what's behind the lock.
            val blankRecents = settings.hideRecents || c.vault.enabled
            // No overlays over the lock and PIN screens, and their content hidden from accessibility misuse.
            GuardWindow(lockCovering(c.vault), sensitive = true)
            LaunchedEffect(secure, blankRecents) {
                if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                setRecentsScreenshotEnabled(!blankRecents)
            }
            AskCtrlTheme(dark) {
                // Nothing of the app is shown while the app lock is locked.
                AppLockGate {
                    AppRoot()
                    val unreadable by c.settings.safe.notice.collectAsStateWithLifecycle()
                    com.vknxworks.askctrl.ui.components.NotSavedNotice(c.settings.notSaved)
                    if (unreadable) com.vknxworks.askctrl.ui.components.SettingsNotice(c.settings.safe::dismissNotice, c.settings.safe::tryAgain) { c.startOverSettings() }
                }
            }
        }
    }
}

/** The launcher shortcuts' actions (res/xml/shortcuts.xml), like AskCtrl for Linux's .desktop actions. */
const val ACTION_NEW_CHAT = "com.vknxworks.askctrl.NEW_CHAT"
const val ACTION_PROJECTS = "com.vknxworks.askctrl.PROJECTS"
const val ACTION_USAGE = "com.vknxworks.askctrl.USAGE"

/** The Ctrl / Signal backgrounds behind the status and navigation bars: dark #08080A, light #F5F5F1. */
private val DARK_BAR = android.graphics.Color.rgb(8, 8, 10)
private val LIGHT_BAR = android.graphics.Color.rgb(245, 245, 241)

/**
 * Holds back the window's first frame until the saved settings have been applied to what is drawn, so the
 * app doesn't flash its default settings first. The system's start screen stays up for those few
 * milliseconds; after [MAX_WAIT_MS] the frame is drawn regardless.
 */
internal class FirstFrameGate(activity: ComponentActivity) {
    /** Set once a composition has run with the saved settings. */
    @Volatile
    var ready = false

    init {
        val content: View = activity.findViewById(android.R.id.content)
        val started = SystemClock.uptimeMillis()
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!ready && SystemClock.uptimeMillis() - started < MAX_WAIT_MS) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }

    private companion object {
        const val MAX_WAIT_MS = 500L
    }
}
