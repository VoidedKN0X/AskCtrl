package com.vknxworks.askctrl.ui.chats

import androidx.compose.material3.TextButton
import com.vknxworks.askctrl.ui.components.toast
import androidx.compose.runtime.remember
import com.vknxworks.askctrl.ui.components.ConfirmDialog
import com.vknxworks.askctrl.ui.components.WarningCard
import com.vknxworks.askctrl.data.store.ApiKeys
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.container
import com.vknxworks.askctrl.data.core.Conversation
import com.vknxworks.askctrl.data.core.Kind
import com.vknxworks.askctrl.data.store.ChatStore
import com.vknxworks.askctrl.data.store.Providers
import com.vknxworks.askctrl.ui.components.CtrlTextField
import com.vknxworks.askctrl.ui.components.LocalBottomClearance
import com.vknxworks.askctrl.ui.components.MessageView
import com.vknxworks.askctrl.ui.components.PillButton
import com.vknxworks.askctrl.ui.components.SectionLabel
import com.vknxworks.askctrl.ui.components.TabTitle
import com.vknxworks.askctrl.ui.components.plural
import com.vknxworks.askctrl.ui.nav.ChatRoute
import com.vknxworks.askctrl.ui.nav.ChatsRoute
import com.vknxworks.askctrl.ui.nav.LocalNavigator
import com.vknxworks.askctrl.ui.nav.ProvidersRoute
import com.vknxworks.askctrl.ui.nav.rememberTabListState
import com.vknxworks.askctrl.ui.theme.CtrlColors
import com.vknxworks.askctrl.ui.theme.Gutter
import com.vknxworks.askctrl.ui.theme.glass

/** The Chats tab: search, pinned chats first, then by day (Today, Yesterday, Previous 7 and 30 days, Older). */
@Composable
fun ChatsScreen() {
    val ctx = LocalContext.current
    val c = ctx.container
    val nav = LocalNavigator.current
    val state by c.store.state.collectAsStateWithLifecycle()
    val mayStart by c.store.mayStartEmpty.collectAsStateWithLifecycle()
    val unopened by c.store.unopened.collectAsStateWithLifecycle()
    var starting by remember { mutableStateOf(false) }
    val all by c.store.chats.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val keys by c.apiKeys.ids.collectAsStateWithLifecycle()
    val keysTrouble by c.apiKeys.trouble.collectAsStateWithLifecycle()
    var q by rememberSaveable { mutableStateOf("") }
    val menus = rememberChatMenus()
    val list = c.store.sorted(all).filter { q.isBlank() || it.matches(q.trim()) }
    val bottom = LocalBottomClearance.current

    if (starting) {
        ConfirmDialog(stringResource(R.string.start_empty_title), stringResource(R.string.start_empty_body), stringResource(R.string.start_empty), onDismiss = { starting = false }) {
            starting = false
            c.appScope.launch { if (!c.store.startEmpty()) ctx.toast(R.string.start_empty_failed) }
        }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = rememberTabListState(ChatsRoute), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottom + 96.dp)) {
            item("title") { TabTitle(stringResource(R.string.tab_chats), Modifier.statusBarsPadding()) }
            item("search") {
                CtrlTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text(stringResource(R.string.search_chats)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 4.dp),
                )
            }
            when {
                state == ChatStore.State.LOCKED -> item("locked") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MessageView(
                            Icons.Outlined.Lock, stringResource(R.string.store_locked), stringResource(R.string.store_locked_body), Modifier.padding(top = 40.dp),
                            actionLabel = stringResource(R.string.unreadable_try), onAction = { c.store.retry() },
                        )
                        if (mayStart) TextButton(onClick = { starting = true }) { Text(stringResource(R.string.start_empty), color = CtrlColors.Muted) }
                    }
                }
                state == ChatStore.State.LOADING -> {}
                else -> {}
            }
            if (state == ChatStore.State.READY && unopened > 0 && q.isBlank()) item("unopened") {
                WarningCard(stringResource(R.string.store_unopened), Icons.Outlined.Lock, Modifier.padding(horizontal = Gutter, vertical = 8.dp))
            }
            if (state == ChatStore.State.READY) when {
                list.isEmpty() && q.isNotBlank() -> item("none") { MessageView(Icons.Outlined.SearchOff, stringResource(R.string.no_chats_found), null, Modifier.padding(top = 40.dp)) }
                list.isEmpty() -> item("empty") {
                    val ready = Providers.all(s).any { it.kind != Kind.COMPATIBLE && Providers.ready(s, keys, it.id) } || s.endpoints.isNotEmpty()
                    if (ready) {
                        MessageView(Icons.AutoMirrored.Outlined.Chat, stringResource(R.string.no_chats_yet), stringResource(R.string.no_chats_yet_body), Modifier.padding(top = 40.dp))
                    } else {
                        MessageView(
                            Icons.Outlined.Key, stringResource(if (keysTrouble != null) R.string.keys_unreadable_short else R.string.add_key_to_start),
                            stringResource(when (keysTrouble) { null -> R.string.add_key_to_start_body; ApiKeys.Trouble.BUSY -> R.string.keys_busy; ApiKeys.Trouble.LOST -> R.string.keys_lost }), Modifier.padding(top = 40.dp),
                            actionLabel = stringResource(if (keysTrouble != null) R.string.providers_and_keys else R.string.add_provider), onAction = { nav.navigate(ProvidersRoute) },
                        )
                    }
                }
                else -> {
                    if (q.isNotBlank()) item("count") {
                        Text(plural(R.string.n_chat_one, R.string.n_chat_other, list.size.toLong()), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, modifier = Modifier.padding(start = Gutter + 16.dp, top = 6.dp))
                    }
                    val groups = LinkedHashMap<Int, MutableList<Conversation>>()
                    for (x in list) groups.getOrPut(if (x.pinned) R.string.pinned else sectionOf(x.updated)) { mutableListOf() } += x
                    for ((sec, chats) in groups) {
                        item("sec-$sec") {
                            Column(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 10.dp)) {
                                SectionLabel(stringResource(sec), Modifier.padding(start = 16.dp, bottom = 8.dp))
                                Column(Modifier.fillMaxWidth().glass()) {
                                    chats.forEachIndexed { i, x -> ChatRow(x, showProject = true, menus = menus, divider = i > 0) }
                                }
                            }
                        }
                    }
                }
            }
        }
        // "New chat", floating above the tab bar on the right.
        if (state == ChatStore.State.READY) {
            PillButton(
                stringResource(R.string.new_chat),
                onClick = { nav.navigate(ChatRoute(Conversation.newId(), isNew = true)) },
                icon = Icons.Outlined.Add,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = Gutter, bottom = bottom + 12.dp),
            )
        }
    }
    ChatMenus(menus)
}
