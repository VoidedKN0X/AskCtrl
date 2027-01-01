package com.vknxworks.askctrl.ui.chat

import com.vknxworks.askctrl.ui.components.linesAt
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.outlined.Close
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.container
import com.vknxworks.askctrl.data.AttachException
import com.vknxworks.askctrl.data.Attachments
import com.vknxworks.askctrl.data.Live
import com.vknxworks.askctrl.data.core.Attachment
import com.vknxworks.askctrl.data.core.Conversation
import com.vknxworks.askctrl.data.core.Models
import com.vknxworks.askctrl.data.core.Node
import com.vknxworks.askctrl.data.core.Role
import com.vknxworks.askctrl.data.now
import com.vknxworks.askctrl.data.settings.ChosenFile
import com.vknxworks.askctrl.data.store.ChatStore
import com.vknxworks.askctrl.data.store.Providers
import com.vknxworks.askctrl.ui.components.ChoiceSheet
import com.vknxworks.askctrl.ui.components.ConfirmDialog
import com.vknxworks.askctrl.ui.components.CtrlAlertDialog
import com.vknxworks.askctrl.ui.components.CtrlBottomSheet
import com.vknxworks.askctrl.ui.components.CtrlSquareButton
import com.vknxworks.askctrl.ui.components.CtrlTextField
import com.vknxworks.askctrl.ui.components.GroupRow
import com.vknxworks.askctrl.ui.components.GroupSwitch
import com.vknxworks.askctrl.ui.components.MenuItem
import com.vknxworks.askctrl.ui.components.MenuSheet
import com.vknxworks.askctrl.ui.components.TextPromptDialog
import com.vknxworks.askctrl.ui.components.copyText
import com.vknxworks.askctrl.ui.components.openUrl
import com.vknxworks.askctrl.ui.components.plural
import com.vknxworks.askctrl.ui.components.providerName
import com.vknxworks.askctrl.ui.components.toast
import com.vknxworks.askctrl.ui.components.keyboardOnItsSide
import com.vknxworks.askctrl.ui.lock.AppLock
import com.vknxworks.askctrl.ui.nav.ChatRoute
import com.vknxworks.askctrl.ui.nav.LocalNavigator
import com.vknxworks.askctrl.ui.nav.OpenRequests
import com.vknxworks.askctrl.ui.nav.ProviderRoute
import com.vknxworks.askctrl.ui.theme.CtrlColors
import com.vknxworks.askctrl.ui.theme.CtrlType
import com.vknxworks.askctrl.ui.theme.Gutter
import com.vknxworks.askctrl.ui.theme.PulseColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** A new chat (in [project]): the project's model, or your default. */
private fun newConversation(context: android.content.Context, id: String, project: String): Conversation {
    val c = context.container
    val s = c.settings.settings.value
    var conv = Conversation(id = id, created = now(), updated = now(), provider = s.defaultProvider, model = s.defaultModel, webSearch = s.webSearch)
    c.store.project(project)?.let { pr ->
        conv = conv.copy(project = pr.id)
        if (pr.model.isNotEmpty() && Providers.get(s, pr.provider) != null) conv = conv.copy(provider = pr.provider, model = pr.model)
    }
    if (Providers.get(s, conv.provider) == null) conv = conv.copy(provider = Providers.ANTHROPIC, model = Models.ANTHROPIC_DEFAULT)
    return conv
}

private sealed class Sheet {
    data object Menu : Sheet()
    data object Attach : Sheet()
    data object Model : Sheet()
    data class RegenWith(val answer: String) : Sheet()
    data class AnswerMore(val node: Node) : Sheet()
    data object Project : Sheet()
}

/**
 * A conversation: your messages and the model's answers in Markdown, streaming answers with Stop, Regenerate (also
 * with another model), editing an earlier message into a new branch and flipping between branches, copying,
 * attachments (images, PDFs, text files, a photo), web search, the model picker, and sharing the chat.
 */
@Composable
fun ChatScreen(route: ChatRoute) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val draft = remember(route.id) { Drafts.get(route.id, withoutSettings = route.isNew && !c.settings.real.value) { if (route.isNew) newConversation(context, route.id, route.project) else null } }
    val real by c.settings.real.collectAsStateWithLifecycle()
    LaunchedEffect(real, route.id) {
        if (real && draft.withoutSettings) {
            draft.withoutSettings = false
            if (c.store.chat(route.id) == null) draft.conv.value = newConversation(context, route.id, route.project)
        }
    }
    val chats by c.store.chats.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val keys by c.apiKeys.ids.collectAsStateWithLifecycle()
    val keysTrouble by c.apiKeys.trouble.collectAsStateWithLifecycle()
    val liveMap by c.generator.live.collectAsStateWithLifecycle()
    val stored = chats.firstOrNull { it.id == route.id }
    val conv = stored ?: draft.conv.value
    val saved = stored != null
    val live = liveMap[route.id]
    var text by draft.text
    val pending = draft.pending
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var editing by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var selectText by remember { mutableStateOf<String?>(null) }
    // Tapped Send while the settings can't be read: a dialog, because a toast cuts the text off at the largest text sizes.
    var notSent by remember { mutableStateOf(false) }

    // Closed (popped off the back stack): unsent attachments go with the draft.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_DESTROY) Drafts.remove(route.id)?.pending?.forEach { c.store.deleteBlob(it.blob) }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    if (conv == null) {
        // Deleted (here or elsewhere). Not while the chats are still being read, as when Android ended the app behind a file page.
        val loading = c.store.state.collectAsStateWithLifecycle().value == ChatStore.State.LOADING
        LaunchedEffect(loading) { if (!loading && c.store.chat(route.id) == null) nav.back() }
        return
    }

    fun update(f: (Conversation) -> Conversation) {
        if (saved) c.store.update(route.id, f) else draft.conv.value = draft.conv.value?.let(f)
    }

    fun addFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            for (u in uris) {
                if (pending.size >= Attachments.MAX_PER_MESSAGE) {
                    context.toast(R.string.attach_max)
                    break
                }
                val r = withContext(Dispatchers.IO) { runCatching { Attachments.attach(context, c.store, u) } }
                r.onSuccess { pending += it }.onFailure { e -> context.toast(if (e is AttachException) e.message.orEmpty() else context.getString(R.string.attach_unreadable)) }
            }
        }
    }

    // Files and text shared with AskCtrl: attached to this new chat once.
    LaunchedEffect(route.shared) {
        if (route.shared && !draft.sharedTaken) {
            draft.sharedTaken = true
            val t = OpenRequests.sharedText.value
            if (t.isNotBlank()) text = t
            OpenRequests.sharedText.value = ""
            val files = OpenRequests.sharedFiles.value
            OpenRequests.sharedFiles.value = emptyList()
            addFiles(files)
        }
    }

    val ready = Providers.ready(s, keys, conv.provider)
    val busy = live != null

    // Whether the list follows the end of the chat (off while you've scrolled up to read).
    var stick by remember { mutableStateOf(true) }

    fun send() {
        if (busy) return
        val body = text.trimEnd()
        if (body.isBlank() && pending.isEmpty()) return
        // Nothing is saved for it: the chat would keep a provider that isn't the one you chose.
        if (!c.settings.real.value || draft.withoutSettings) {
            notSent = true
            return
        }
        if (!ready) {
            when {
                Providers.get(s, conv.provider) == null -> context.toast(R.string.err_no_provider)
                keysTrouble != null -> context.toast(R.string.keys_unreadable_short)
                else -> context.toast(context.getString(R.string.add_key_first, Providers.name(s, conv.provider)))
            }
            return
        }
        if (!c.store.available) {
            context.toast(R.string.store_locked_send)
            return
        }
        val parent = conv.path().lastOrNull()?.id
        val (next, uid) = conv.push(Node(role = Role.USER, text = body, attachments = pending.toList(), created = now()), parent)
        val toSave = next.copy(updated = now()).let { if (it.title.isEmpty()) it.copy(title = it.guessTitle()) else it }
        c.store.save(toSave)
        text = ""
        pending.clear()
        // Sending from further up the chat goes to the end, to your message and the answer coming in.
        stick = true
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        c.generator.generate(conv.id, uid, conv.provider, conv.model)
    }

    fun regenerate(answerId: String, other: Pair<String, String>?) {
        if (busy) return
        val parent = conv.node(answerId)?.parent ?: return
        val (prov, model) = other ?: (conv.provider to conv.model)
        if (!c.settings.real.value) {
            notSent = true
            return
        }
        if (!Providers.ready(s, keys, prov)) {
            when {
                Providers.get(s, prov) == null -> context.toast(R.string.err_no_provider)
                keysTrouble != null -> context.toast(R.string.keys_unreadable_short)
                else -> context.toast(context.getString(R.string.add_key_first, Providers.name(s, prov)))
            }
            return
        }
        c.generator.generate(conv.id, parent, prov, model)
    }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val md = conv.toMarkdown(context.getString(R.string.you), context.getString(R.string.assistant))
        c.appScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { ChosenFile.write(context.contentResolver, uri) { it.write(md.toByteArray()) } }.isSuccess }
            context.toast(if (ok) R.string.saved else R.string.write_failed)
        }
    }
    val pickImages = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(Attachments.MAX_PER_MESSAGE)) { addFiles(it) }
    val pickDocs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { addFiles(it) }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = photoUri ?: return@rememberLauncherForActivityResult
        photoUri = null
        if (ok) {
            scope.launch {
                val r = withContext(Dispatchers.IO) { runCatching { Attachments.attach(context, c.store, u) } }
                r.onSuccess { pending += it }.onFailure { e -> context.toast(e.message.orEmpty()) }
                withContext(Dispatchers.IO) { File(context.cacheDir, "camera").listFiles()?.forEach { it.delete() } }
            }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        // Top bar: back, the title (tap to rename), the model, the menu.
        // Its menus and questions stand outside it: nothing goes away with it.
        val low = keyboardOnItsSide()
        if (low) Spacer(Modifier.statusBarsPadding())
        else Row(
            Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 72.dp).padding(horizontal = Gutter, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CtrlSquareButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), onClick = nav::back)
            Spacer(Modifier.width(12.dp))
            val title = if (conv.title.isEmpty() && conv.nodes.isEmpty()) stringResource(R.string.new_chat) else conv.shownTitle()
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = linesAt(1),
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { renaming = true }.padding(vertical = 4.dp),
            )
            Spacer(Modifier.width(8.dp))
            ModelChip(Models.shortName(conv.model)) { sheet = Sheet.Model }
            Spacer(Modifier.width(8.dp))
            CtrlSquareButton(Icons.Outlined.MoreVert, stringResource(R.string.more), onClick = { sheet = Sheet.Menu })
        }

        val listState = rememberLazyListState()
        LaunchedEffect(listState) {
            snapshotFlow { listState.isScrollInProgress }.collect { if (!it) stick = !listState.canScrollForward }
        }
        val path = conv.path()
        // Stay at the bottom while an answer streams in, unless you scrolled up.
        LaunchedEffect(live?.text?.length, live?.thinking?.length, path.size, editing) {
            if (stick && path.isNotEmpty() && editing == null) {
                listState.scrollToItem(path.size - 1)
                listState.scrollBy(100_000f)
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Gutter, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (path.isEmpty()) item("empty") { EmptyChat(conv) }
            items(path, key = { it.id }) { n ->
                when (n.role) {
                    Role.USER -> if (editing == n.id) {
                        EditCard(n, onCancel = { editing = null }) { newText ->
                            if (busy) return@EditCard
                            editing = null
                            val (next, uid) = conv.push(Node(role = Role.USER, text = newText, attachments = n.attachments, created = now()), n.parent)
                            update { next.copy(updated = now()) }
                            stick = true
                            c.generator.generate(conv.id, uid, conv.provider, conv.model)
                        }
                    } else {
                        UserMessage(conv, n, onSwitch = { d -> if (!busy) conv.switchSibling(n.id, d)?.let { x -> update { x } } }) {
                            if (busy) context.toast(R.string.stop_first) else editing = n.id
                        }
                    }
                    Role.ASSISTANT -> Answer(
                        conv, n, if (live?.node == n.id) live else null,
                        onRegenerate = { regenerate(n.id, null) },
                        onMore = { sheet = Sheet.AnswerMore(n) },
                        onSwitch = { d -> if (!busy) conv.switchSibling(n.id, d)?.let { x -> update { x } } },
                    )
                }
            }
        }

        // The composer. While an earlier message is edited on a phone on its side, the keyboard leaves room for that one only.
        if (!low || editing == null) Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Gutter, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!ready) {
                // Without the settings, or when its server was removed, nothing is known about this chat's provider: no key would help.
                val gone = Providers.get(s, conv.provider) == null
                // Narrow or large text: the button goes under the message, so the message isn't squeezed to a word a line.
                // The message field gets its room first; this takes what is left and scrolls: with large text on a phone on its side it pushed the field behind the keyboard.
                androidx.compose.foundation.layout.BoxWithConstraints(
                    Modifier.weight(1f, fill = false).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CtrlColors.Surface).border(1.dp, CtrlColors.Outline, RoundedCornerShape(18.dp)).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                ) {
                    val stacked = maxWidth / androidx.compose.ui.platform.LocalDensity.current.fontScale < 300.dp
                    val message = @Composable { m: Modifier ->
                        Row(m, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Key, null, Modifier.size(20.dp), tint = CtrlColors.Muted)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                when {
                                    !real -> stringResource(R.string.settings_unreadable)
                                    gone -> stringResource(R.string.err_no_provider)
                                    keysTrouble != null -> stringResource(R.string.keys_unreadable_short)
                                    else -> stringResource(R.string.add_key_banner, Providers.name(s, conv.provider))
                                },
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    val button = @Composable { m: Modifier ->
                        when {
                            !real -> TextButton(onClick = { c.appScope.launch { if (!c.settings.safe.tryAgain()) context.toast(R.string.settings_unreadable_still) } }, modifier = m) { Text(stringResource(R.string.settings_unreadable_try_again)) }
                            gone -> Spacer(m)
                            else -> TextButton(onClick = { nav.navigate(ProviderRoute(conv.provider)) }, modifier = m) { Text(stringResource(if (keysTrouble != null) R.string.keys_unreadable_more else R.string.add_key)) }
                        }
                    }
                    if (stacked) {
                        Column(Modifier.fillMaxWidth()) {
                            message(Modifier.padding(top = 8.dp, end = 10.dp))
                            button(Modifier.align(Alignment.End))
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            message(Modifier.weight(1f))
                            button(Modifier)
                        }
                    }
                }
            }
            // No room for them next to the keyboard on its side: the "+" is coloured then.
            if (pending.isNotEmpty() && !low) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (a in pending.toList()) AttachmentChip(a) {
                        pending.remove(a)
                        c.store.deleteBlob(a.blob)
                    }
                }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                CtrlSquareButton(Icons.Outlined.Add, stringResource(R.string.attach), onClick = { sheet = Sheet.Attach }, size = 52.dp, tint = if (low && pending.isNotEmpty()) CtrlColors.AccentText else CtrlColors.Text)
                Spacer(Modifier.width(8.dp))
                CtrlTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.ask_anything)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = if (s.enterSends) ImeAction.Send else ImeAction.Default),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    // A hardware keyboard: Ctrl+Enter always sends; Enter sends when chosen (Shift+Enter: a new line).
                    onEnter = { ctrl, shift -> if (ctrl || (s.enterSends && !shift)) { send(); true } else false },
                    modifier = Modifier.weight(1f).heightIn(max = 180.dp),
                )
                Spacer(Modifier.width(8.dp))
                val desc = stringResource(if (busy) R.string.stop else R.string.send)
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(if (busy) CtrlColors.Error else PulseColors.Strong)
                        .clickable { if (busy) c.generator.stop(conv.id) else send() }
                        .semantics { contentDescription = desc },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (busy) Icons.Outlined.Stop else Icons.AutoMirrored.Outlined.Send, null, Modifier.size(22.dp), tint = if (busy) CtrlColors.OnError else PulseColors.OnStrong)
                }
            }
        }
    }

    // ---------------------------------------------------------------- sheets and dialogs

    when (val sh = sheet) {
        Sheet.Menu -> {
            val items = mutableListOf(MenuItem(stringResource(R.string.rename), Icons.Outlined.Edit) { renaming = true })
            if (saved) {
                items += MenuItem(stringResource(if (conv.pinned) R.string.unpin else R.string.pin), Icons.Outlined.PushPin) {
                    val p = !conv.pinned
                    update { it.copy(pinned = p) }
                    context.toast(if (p) R.string.pinned else R.string.unpinned)
                }
            }
            items += MenuItem(stringResource(R.string.move_to_project_menu), Icons.Outlined.DriveFileMove) { sheet = Sheet.Project }
            if (conv.nodes.isNotEmpty()) {
                val md = { conv.toMarkdown(context.getString(R.string.you), context.getString(R.string.assistant)) }
                items += MenuItem(stringResource(R.string.copy_markdown), Icons.Outlined.ContentCopy) { context.copyText(md()) }
                items += MenuItem(stringResource(R.string.share), Icons.Outlined.Share) {
                    AppLock.expectReturn()
                    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, md()).putExtra(Intent.EXTRA_SUBJECT, conv.displayTitle())
                    context.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                items += MenuItem(stringResource(R.string.export_markdown), Icons.Outlined.FileDownload) {
                    AppLock.expectReturn()
                    export.launch("${safeFileName(conv.displayTitle())}.md")
                }
            }
            if (saved) items += MenuItem(stringResource(R.string.delete), Icons.Outlined.Delete, destructive = true) { deleting = true }
            MenuSheet(null, items) { if (sheet == Sheet.Menu) sheet = null }
        }
        Sheet.Attach -> CtrlBottomSheet(onDismissRequest = { sheet = null }) {
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
                GroupRow(stringResource(R.string.photo_or_image), icon = Icons.Outlined.Image) {
                    sheet = null
                    AppLock.expectReturn()
                    pickImages.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                GroupRow(stringResource(R.string.take_photo), icon = Icons.Outlined.PhotoCamera) {
                    sheet = null
                    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                    val f = File(dir, "photo-${System.currentTimeMillis()}.jpg")
                    val u = FileProvider.getUriForFile(context, "${context.packageName}.camera", f)
                    photoUri = u
                    AppLock.expectReturn()
                    runCatching { takePhoto.launch(u) }.onFailure { context.toast(R.string.no_camera) }
                }
                GroupRow(stringResource(R.string.pdf), icon = Icons.Outlined.PictureAsPdf) {
                    sheet = null
                    AppLock.expectReturn()
                    pickDocs.launch(arrayOf("application/pdf"))
                }
                GroupRow(stringResource(R.string.text_file), icon = Icons.Outlined.Description) {
                    sheet = null
                    AppLock.expectReturn()
                    pickDocs.launch(arrayOf("text/*", "application/json", "application/xml", "application/x-yaml", "application/toml", "application/javascript", "application/sql", "application/octet-stream"))
                }
                GroupSwitch(stringResource(R.string.web_search), stringResource(R.string.web_search_sub), conv.webSearch, Icons.Outlined.Language) { on ->
                    update { it.copy(webSearch = on) }
                }
            }
        }
        Sheet.Model -> ModelPickerSheet(conv.provider, conv.model, onDismiss = { sheet = null }) { p, m -> update { it.copy(provider = p, model = m) } }
        is Sheet.RegenWith -> ModelPickerSheet(conv.provider, conv.model, onDismiss = { sheet = null }) { p, m -> regenerate(sh.answer, p to m) }
        is Sheet.AnswerMore -> MenuSheet(
            null,
            listOf(
                MenuItem(stringResource(R.string.regen_other), Icons.Outlined.AutoAwesome) { sheet = Sheet.RegenWith(sh.node.id) },
                MenuItem(stringResource(R.string.select_text), Icons.Outlined.TextFields) { selectText = sh.node.text },
            ),
        ) { if (sheet is Sheet.AnswerMore) sheet = null }
        Sheet.Project -> {
            val projects by c.store.projects.collectAsStateWithLifecycle()
            val opts = listOf("" to stringResource(R.string.no_project)) + c.store.sortedProjects(projects).map { it.id to it.name }
            ChoiceSheet(stringResource(R.string.move_to_project), opts, conv.project, onDismiss = { sheet = null }) { id ->
                update { it.copy(project = id) }
                sheet = null
            }
        }
        null -> {}
    }
    if (renaming) {
        TextPromptDialog(
            title = stringResource(R.string.rename_chat),
            initial = conv.displayTitle(),
            placeholder = stringResource(R.string.title),
            confirm = stringResource(R.string.rename),
            onDismiss = { renaming = false },
        ) { t ->
            renaming = false
            update { it.copy(title = t, titled = true) }
        }
    }
    if (notSent) {
        CtrlAlertDialog(
            onDismissRequest = { notSent = false },
            title = { Text(stringResource(R.string.settings_unreadable), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.settings_unreadable_send), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton(onClick = {
                    notSent = false
                    c.appScope.launch { if (!c.settings.safe.tryAgain()) c.settings.safe.showNotice() }
                }) { Text(stringResource(R.string.settings_unreadable_try_again)) }
            },
            dismissButton = { TextButton(onClick = { notSent = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (deleting) {
        ConfirmDialog(stringResource(R.string.delete_chat_title), stringResource(R.string.delete_chat_body), stringResource(R.string.delete), onDismiss = { deleting = false }) {
            deleting = false
            c.generator.stop(conv.id)
            c.appScope.launch(Dispatchers.Main) { context.toast(if (c.store.delete(conv.id)) R.string.deleted else R.string.delete_failed) }
            nav.back()
        }
    }
    selectText?.let { t ->
        CtrlAlertDialog(
            onDismissRequest = { selectText = null },
            title = { Text(stringResource(R.string.select_text), style = MaterialTheme.typography.titleLarge) },
            text = { SelectionContainer(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) { Text(t, style = MaterialTheme.typography.bodyLarge, color = CtrlColors.Text) } },
            confirmButton = { TextButton(onClick = { selectText = null }) { Text(stringResource(R.string.done)) } },
        )
    }
}

/** A file name from a chat's title: letters, digits, spaces and dashes only. */
fun safeFileName(s: String): String {
    val n = s.map { if (it.isLetterOrDigit() || it == ' ' || it == '-') it else ' ' }.joinToString("").split(' ').filter { it.isNotBlank() }.joinToString(" ")
    return if (n.isEmpty()) "chat" else n.take(60)
}

@Composable
private fun ModelChip(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val desc = stringResource(R.string.model)
    Row(
        Modifier.heightIn(min = 44.dp).widthIn(max = 150.dp).clip(shape).background(CtrlColors.Surface).border(1.dp, CtrlColors.ControlOutline, shape)
            .clickable(onClick = onClick).padding(start = 12.dp, end = 8.dp).semantics { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.size(18.dp), tint = CtrlColors.Muted)
    }
}

@Composable
private fun EmptyChat(conv: Conversation) {
    val c = LocalContext.current.container
    val s by c.settings.settings.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().padding(top = 80.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(68.dp).clip(RoundedCornerShape(22.dp)).background(PulseColors.Tile), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(30.dp), tint = CtrlColors.Text)
        }
        Text(stringResource(R.string.how_can_i_help), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        var sub = stringResource(R.string.model_provider, Models.displayName(conv.model), providerName(s, conv.provider))
        c.store.project(conv.project)?.let { sub += "\n" + stringResource(R.string.in_project, it.name) }
        Text(sub, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SmallAction(icon: ImageVector, desc: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled, onClick = onClick).semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(19.dp), tint = if (enabled) CtrlColors.Muted else CtrlColors.Muted.copy(alpha = 0.35f)) }
}

/** ‹ 1/2 › between the versions of a message. */
@Composable
private fun BranchNav(conv: Conversation, id: String, onSwitch: (Int) -> Unit) {
    val (pos, total) = conv.siblingPos(id)
    if (total < 2) return
    val haptics = LocalHapticFeedback.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        SmallAction(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.previous_version), pos > 1) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSwitch(-1)
        }
        Text("$pos/$total", style = CtrlType.Data, color = CtrlColors.Muted)
        SmallAction(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.next_version), pos < total) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSwitch(1)
        }
    }
}

@Composable
private fun UserMessage(conv: Conversation, n: Node, onSwitch: (Int) -> Unit, onEdit: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (n.attachments.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (a in n.attachments) AttachmentChip(a, null)
            }
        }
        if (n.text.isNotEmpty()) {
            Text(
                n.text,
                style = MaterialTheme.typography.bodyLarge,
                color = PulseColors.TabInk,
                modifier = Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)).background(PulseColors.TabFill).padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            BranchNav(conv, n.id, onSwitch)
            SmallAction(Icons.Outlined.ContentCopy, stringResource(R.string.copy)) { context.copyText(n.text) }
            SmallAction(Icons.Outlined.Edit, stringResource(R.string.edit), onClick = onEdit)
        }
    }
}

/** Editing an earlier message: an editor in its place; sending makes a new branch from there. */
@Composable
private fun EditCard(n: Node, onCancel: () -> Unit, onSend: (String) -> Unit) {
    // Kept while the message is scrolled off the page.
    var t by rememberSaveable(n.id) { mutableStateOf(n.text) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CtrlColors.Surface).border(1.dp, CtrlColors.Outline, RoundedCornerShape(22.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CtrlTextField(t, { t = it }, Modifier.fillMaxWidth().heightIn(max = 260.dp), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        Text(stringResource(R.string.edit_note), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) }
            TextButton(onClick = { if (t.isNotBlank() || n.attachments.isNotEmpty()) onSend(t) }) { Text(stringResource(R.string.send)) }
        }
    }
}

@Composable
private fun Answer(conv: Conversation, n: Node, live: Live?, onRegenerate: () -> Unit, onMore: () -> Unit, onSwitch: (Int) -> Unit) {
    val context = LocalContext.current
    val text = live?.text ?: n.text
    val thinking = live?.thinking ?: n.thinking
    val sources = live?.sources ?: n.sources
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(16.dp), tint = CtrlColors.AccentText)
            Spacer(Modifier.width(6.dp))
            Text(Models.displayName(n.model), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = CtrlColors.Muted)
        }
        // Thinking, folded.
        if (thinking.isNotBlank()) {
            var open by remember(n.id) { mutableStateOf(false) }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { open = !open }.padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(if (live != null && text.isEmpty()) R.string.thinking else R.string.thought_process), style = MaterialTheme.typography.labelLarge, color = CtrlColors.Muted)
                    Icon(if (open) Icons.Outlined.KeyboardArrowDown else Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp), tint = CtrlColors.Muted)
                }
                if (open) Text(thinking.trim(), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted, modifier = Modifier.padding(top = 6.dp, start = 10.dp))
            }
        }
        // A web search running, or the answer starting.
        if (live != null) {
            val status = when {
                live.searching != null && live.searching.isEmpty() -> stringResource(R.string.searching_web)
                live.searching != null -> stringResource(R.string.searching_web_for, live.searching)
                live.text.isEmpty() && live.thinking.isEmpty() -> stringResource(R.string.writing)
                live.text.isEmpty() -> stringResource(R.string.thinking)
                else -> null
            }
            if (status != null) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = CtrlColors.AccentText)
                Spacer(Modifier.width(10.dp))
                Text(status, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = linesAt(1), overflow = TextOverflow.Ellipsis)
            }
        }
        if (text.isNotEmpty()) MdView(text)
        if (sources.isNotEmpty()) SourceChips(sources) { context.openUrl(it) }
        val notes = mutableListOf<String>()
        (live?.notice ?: n.notice).takeIf { it.isNotEmpty() }?.let { notes += it }
        if (live == null) when (n.stop) {
            "stopped" -> notes += stringResource(R.string.stopped)
            "max_tokens" -> notes += stringResource(R.string.length_limit)
            "refusal" -> notes += stringResource(R.string.declined)
        }
        if (notes.isNotEmpty()) Text(notes.joinToString("\n"), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
        if (live == null && n.stop == "error") {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CtrlColors.Error.copy(alpha = 0.12f)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(n.error, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Text)
                TextButton(onClick = onRegenerate, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text(stringResource(R.string.try_again)) }
            }
        }
        if (live == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallAction(Icons.Outlined.ContentCopy, stringResource(R.string.copy)) { context.copyText(n.text) }
                SmallAction(Icons.Outlined.Refresh, stringResource(R.string.regenerate), onClick = onRegenerate)
                SmallAction(Icons.Outlined.MoreHoriz, stringResource(R.string.more), onClick = onMore)
                BranchNav(conv, n.id, onSwitch)
            }
            n.usage?.let { u ->
                val parts = mutableListOf("${Models.tokens(u.totalIn)} ${stringResource(R.string.tokens_in)} · ${Models.tokens(u.output)} ${stringResource(R.string.tokens_out)}")
                if (u.searches > 0) parts += plural(R.string.n_search_one, R.string.n_search_other, u.searches)
                if (u.cost > 0) parts += Models.money(u.cost)
                Text(parts.joinToString(" · "), style = CtrlType.Data, color = CtrlColors.Muted)
            }
        }
    }
}

@Composable
private fun SourceChips(list: List<com.vknxworks.askctrl.data.core.Source>, open: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        list.forEachIndexed { i, src ->
            val host = src.url.substringAfter("://").substringBefore('/').removePrefix("www.")
            val shape = RoundedCornerShape(12.dp)
            Text(
                "${i + 1} $host",
                style = MaterialTheme.typography.labelMedium,
                color = CtrlColors.Text,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clip(shape).background(CtrlColors.Surface).border(1.dp, CtrlColors.Outline, shape).clickable { open(src.url) }
                    .padding(horizontal = 10.dp, vertical = 6.dp).semantics { contentDescription = src.title.ifEmpty { src.url } },
            )
        }
    }
}

/** An attachment as a chip (images as a small picture). [onRemove]: an × to take it off. */
@Composable
private fun AttachmentChip(a: Attachment, onRemove: (() -> Unit)?) {
    val c = LocalContext.current.container
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.clip(shape).background(CtrlColors.Surface).border(1.dp, CtrlColors.Outline, shape).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (a.kind == com.vknxworks.askctrl.data.core.AttachKind.IMAGE) {
            val thumb by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, a.blob) {
                value = withContext(Dispatchers.IO) { c.store.blob(a.blob)?.let { Attachments.thumbnail(it) } }
            }
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(PulseColors.Tile), contentAlignment = Alignment.Center) {
                thumb?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.size(44.dp), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
            }
        } else {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(PulseColors.Tile), contentAlignment = Alignment.Center) {
                Icon(if (a.kind == com.vknxworks.askctrl.data.core.AttachKind.PDF) Icons.Outlined.PictureAsPdf else Icons.Outlined.Description, null, Modifier.size(20.dp), tint = CtrlColors.Text)
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.widthIn(max = 140.dp)) {
            Text(a.name, style = MaterialTheme.typography.labelLarge, maxLines = linesAt(1), overflow = TextOverflow.MiddleEllipsis)
            val kind = when (a.kind) {
                com.vknxworks.askctrl.data.core.AttachKind.IMAGE -> stringResource(R.string.image)
                com.vknxworks.askctrl.data.core.AttachKind.PDF -> "PDF"
                com.vknxworks.askctrl.data.core.AttachKind.TEXT -> stringResource(R.string.text)
            }
            Text("$kind · ${Attachments.humanSize(a.size)}", style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = linesAt(1), overflow = TextOverflow.Ellipsis)
        }
        if (onRemove != null) {
            SmallAction(Icons.Outlined.Close, stringResource(R.string.remove), onClick = onRemove)
        }
    }
}

