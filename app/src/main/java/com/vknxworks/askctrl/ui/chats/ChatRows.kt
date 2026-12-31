package com.vknxworks.askctrl.ui.chats

import com.vknxworks.askctrl.ui.components.linesAt
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.container
import com.vknxworks.askctrl.data.core.Conversation
import com.vknxworks.askctrl.data.core.Models
import com.vknxworks.askctrl.data.settings.ChosenFile
import com.vknxworks.askctrl.data.store.ChatStore
import com.vknxworks.askctrl.ui.chat.safeFileName
import com.vknxworks.askctrl.ui.components.ChoiceSheet
import com.vknxworks.askctrl.ui.components.ConfirmDialog
import com.vknxworks.askctrl.ui.components.MenuItem
import com.vknxworks.askctrl.ui.components.MenuSheet
import com.vknxworks.askctrl.ui.components.TextPromptDialog
import com.vknxworks.askctrl.ui.components.toast
import com.vknxworks.askctrl.ui.components.topDivider
import com.vknxworks.askctrl.ui.lock.AppLock
import com.vknxworks.askctrl.ui.nav.ChatRoute
import com.vknxworks.askctrl.ui.nav.LocalNavigator
import com.vknxworks.askctrl.ui.theme.CtrlColors
import com.vknxworks.askctrl.ui.theme.CtrlType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.withTimeoutOrNull

private fun startOfToday(): Long = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toEpochSecond()

/** When a chat was last changed: the time today, the weekday this week, else the date. */
fun whenText(ts: Long): String {
    val today = startOfToday()
    val t = Instant.ofEpochSecond(ts).atZone(ZoneId.systemDefault())
    val loc = Locale.getDefault()
    val pattern = when {
        ts >= today -> DateFormat.getBestDateTimePattern(loc, "jm")
        ts >= today - 6 * 86400 -> DateFormat.getBestDateTimePattern(loc, "EEE")
        else -> DateFormat.getBestDateTimePattern(loc, "dMMM")
    }
    return t.format(DateTimeFormatter.ofPattern(pattern, loc))
}

/** The list's section for a chat changed at [ts]. */
fun sectionOf(ts: Long): Int {
    val today = startOfToday()
    return when {
        ts >= today -> R.string.today
        ts >= today - 86400 -> R.string.yesterday
        ts >= today - 7 * 86400 -> R.string.previous_7_days
        ts >= today - 30 * 86400 -> R.string.previous_30_days
        else -> R.string.older
    }
}

/** Which chat's ⋮ menu is open, and what it asks. */
@Stable
class ChatMenuState {
    var menuFor by mutableStateOf<Conversation?>(null)
    var renameFor by mutableStateOf<Conversation?>(null)
    var moveFor by mutableStateOf<Conversation?>(null)
    var deleteFor by mutableStateOf<Conversation?>(null)
}

/** One chat in a list: title, the last message, model (and project) and time, with its ⋮ menu. */
@Composable
fun ChatRow(c: Conversation, showProject: Boolean, menus: ChatMenuState, divider: Boolean) {
    val nav = LocalNavigator.current
    val ctx = LocalContext.current
    val container = ctx.container
    val live by container.generator.live.collectAsStateWithLifecycle()
    val title = c.shownTitle().ifEmpty { stringResource(R.string.new_chat) }
    Row(
        Modifier.fillMaxWidth().then(if (divider) Modifier.topDivider(CtrlColors.Outline) else Modifier)
            .clickable { nav.navigate(ChatRoute(c.id)) }.heightIn(min = 64.dp).padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (c.pinned) {
                    Icon(Icons.Outlined.PushPin, null, Modifier.size(14.dp), tint = CtrlColors.AccentText)
                    Spacer(Modifier.width(6.dp))
                }
                if (live.containsKey(c.id)) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = CtrlColors.AccentText)
                    Spacer(Modifier.width(6.dp))
                }
                Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = linesAt(1), overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(whenText(c.updated), style = CtrlType.Data, color = CtrlColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val snippet = androidx.compose.runtime.remember(c.leaf, c.nodes.size) { c.snippet() }
            if (snippet.isNotEmpty()) Text(snippet, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            var meta = Models.shortName(c.model)
            if (showProject) container.store.project(c.project)?.let { meta += " · ${it.name}" }
            Text(meta, style = MaterialTheme.typography.labelMedium, color = CtrlColors.AccentText, maxLines = linesAt(1), overflow = TextOverflow.Ellipsis)
        }
        val desc = stringResource(R.string.more)
        Icon(
            Icons.Outlined.MoreVert, null,
            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable { menus.menuFor = c }.padding(12.dp).semantics { contentDescription = desc },
            tint = CtrlColors.Muted,
        )
    }
}

/** The ⋮ menu of a chat in a list: rename, pin, move to a project, export, delete. */
@Composable
fun ChatMenus(menus: ChatMenuState) {
    val ctx = LocalContext.current
    val c = ctx.container
    // Kept when Android ends the app behind its file page.
    var exportId by rememberSaveable { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        val id = exportId
        exportId = null
        if (uri == null) return@rememberLauncherForActivityResult
        c.appScope.launch {
            // After such a new start the chats are there a moment later.
            withTimeoutOrNull(CHATS_READ_MS) { c.store.state.first { it != ChatStore.State.LOADING } }
            val md = id?.let(c.store::chat)?.toMarkdown(ctx.getString(R.string.you), ctx.getString(R.string.assistant))
            val ok = withContext(Dispatchers.IO) {
                if (md == null) {
                    ChosenFile.deleteIfEmpty(ctx.contentResolver, uri)
                    false
                } else {
                    runCatching { ChosenFile.write(ctx.contentResolver, uri) { it.write(md.toByteArray()) } }.isSuccess
                }
            }
            ctx.toast(if (ok) R.string.saved else R.string.write_failed)
        }
    }
    menus.menuFor?.let { conv ->
        MenuSheet(
            conv.displayTitle(),
            listOf(
                MenuItem(stringResource(R.string.rename), Icons.Outlined.Edit) { menus.renameFor = conv },
                MenuItem(stringResource(if (conv.pinned) R.string.unpin else R.string.pin), Icons.Outlined.PushPin) {
                    c.store.update(conv.id) { it.copy(pinned = !conv.pinned) }
                    ctx.toast(if (conv.pinned) R.string.unpinned else R.string.pinned)
                },
                MenuItem(stringResource(R.string.move_to_project_menu), Icons.Outlined.DriveFileMove) { menus.moveFor = conv },
                MenuItem(stringResource(R.string.export_markdown), Icons.Outlined.FileDownload) {
                    exportId = conv.id
                    AppLock.expectReturn()
                    export.launch("${safeFileName(conv.displayTitle())}.md")
                },
                MenuItem(stringResource(R.string.delete), Icons.Outlined.Delete, destructive = true) { menus.deleteFor = conv },
            ),
        ) { menus.menuFor = null }
    }
    menus.renameFor?.let { conv ->
        TextPromptDialog(
            title = stringResource(R.string.rename_chat),
            initial = conv.displayTitle(),
            placeholder = stringResource(R.string.title),
            confirm = stringResource(R.string.rename),
            onDismiss = { menus.renameFor = null },
        ) { t ->
            menus.renameFor = null
            c.store.update(conv.id) { it.copy(title = t, titled = true) }
        }
    }
    menus.moveFor?.let { conv ->
        val projects by c.store.projects.collectAsStateWithLifecycle()
        val opts = listOf("" to stringResource(R.string.no_project)) + c.store.sortedProjects(projects).map { it.id to it.name }
        ChoiceSheet(stringResource(R.string.move_to_project), opts, conv.project, onDismiss = { menus.moveFor = null }) { id ->
            c.store.update(conv.id) { it.copy(project = id) }
            menus.moveFor = null
        }
    }
    menus.deleteFor?.let { conv ->
        ConfirmDialog(stringResource(R.string.delete_chat_title), stringResource(R.string.delete_chat_body), stringResource(R.string.delete), onDismiss = { menus.deleteFor = null }) {
            menus.deleteFor = null
            c.generator.stop(conv.id)
            c.appScope.launch(Dispatchers.Main) { ctx.toast(if (c.store.delete(conv.id)) R.string.deleted else R.string.delete_failed) }
        }
    }
}

@Composable
fun rememberChatMenus() = remember { ChatMenuState() }

/** How long a chosen file waits for the chats to be read. */
private const val CHATS_READ_MS = 15_000L
