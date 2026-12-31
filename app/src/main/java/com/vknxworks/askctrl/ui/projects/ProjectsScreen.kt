package com.vknxworks.askctrl.ui.projects

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.container
import com.vknxworks.askctrl.data.core.Conversation
import com.vknxworks.askctrl.data.core.Models
import com.vknxworks.askctrl.data.now
import com.vknxworks.askctrl.data.store.ChatStore
import com.vknxworks.askctrl.data.store.Project
import com.vknxworks.askctrl.data.store.Providers
import com.vknxworks.askctrl.ui.chat.ModelPickerSheet
import com.vknxworks.askctrl.ui.chats.ChatMenus
import com.vknxworks.askctrl.ui.chats.ChatRow
import com.vknxworks.askctrl.ui.chats.StoreLocked
import com.vknxworks.askctrl.ui.chats.rememberChatMenus
import com.vknxworks.askctrl.ui.components.ConfirmDialog
import com.vknxworks.askctrl.ui.components.CtrlSquareButton
import com.vknxworks.askctrl.ui.components.CtrlTextField
import com.vknxworks.askctrl.ui.components.Group
import com.vknxworks.askctrl.ui.components.GroupRow
import com.vknxworks.askctrl.ui.components.LocalBottomClearance
import com.vknxworks.askctrl.ui.components.MenuItem
import com.vknxworks.askctrl.ui.components.MenuSheet
import com.vknxworks.askctrl.ui.components.MessageView
import com.vknxworks.askctrl.ui.components.PillButton
import com.vknxworks.askctrl.ui.components.ScreenTopBar
import com.vknxworks.askctrl.ui.components.SectionLabel
import com.vknxworks.askctrl.ui.components.TabTitle
import com.vknxworks.askctrl.ui.components.TextPromptDialog
import com.vknxworks.askctrl.ui.components.WarningCard
import com.vknxworks.askctrl.ui.components.plural
import com.vknxworks.askctrl.ui.components.providerName
import com.vknxworks.askctrl.ui.components.toast
import com.vknxworks.askctrl.ui.nav.ChatRoute
import com.vknxworks.askctrl.ui.nav.LocalNavigator
import com.vknxworks.askctrl.ui.nav.ProjectRoute
import com.vknxworks.askctrl.ui.nav.ProjectsRoute
import com.vknxworks.askctrl.ui.nav.rememberTabScrollState
import com.vknxworks.askctrl.ui.theme.CtrlColors
import com.vknxworks.askctrl.ui.theme.Gutter
import com.vknxworks.askctrl.ui.theme.glass
import kotlinx.coroutines.delay

/** The Projects tab: chats grouped with their own instructions and, if you like, their own model. */
@Composable
fun ProjectsScreen() {
    val ctx = LocalContext.current
    val c = ctx.container
    val nav = LocalNavigator.current
    val projects by c.store.projects.collectAsStateWithLifecycle()
    val chats by c.store.chats.collectAsStateWithLifecycle()
    val state by c.store.state.collectAsStateWithLifecycle()
    val unopened by c.store.unopened.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberTabScrollState(ProjectsRoute)).padding(bottom = LocalBottomClearance.current + 24.dp)) {
        TabTitle(stringResource(R.string.tab_projects), Modifier.statusBarsPadding()) {
            CtrlSquareButton(Icons.Outlined.Add, stringResource(R.string.new_project), onClick = { creating = true })
        }
        Text(stringResource(R.string.projects_intro), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = Gutter + 4.dp, vertical = 4.dp))
        val list = c.store.sortedProjects(projects)
        if (state == ChatStore.State.READY && unopened > 0) {
            WarningCard(stringResource(R.string.store_unopened), Icons.Outlined.Lock, Modifier.padding(horizontal = Gutter, vertical = 8.dp))
        }
        if (state == ChatStore.State.LOCKED) {
            StoreLocked(R.string.store_locked_projects_title, R.string.store_locked_projects_body)
        } else if (state == ChatStore.State.LOADING) {
            // Nothing yet: "No projects yet" would be a guess.
        } else if (list.isEmpty()) {
            MessageView(Icons.Outlined.Folder, stringResource(R.string.no_projects), null, Modifier.heightIn(min = 320.dp), actionLabel = stringResource(R.string.new_project), onAction = { creating = true })
        } else {
            Group {
                for (pr in list) {
                    val n = chats.count { it.project == pr.id }.toLong()
                    var sub = plural(R.string.n_chat_one, R.string.n_chat_other, n)
                    if (pr.model.isNotEmpty()) sub += " · ${Models.shortName(pr.model)}"
                    pr.instructions.lineSequence().firstOrNull()?.take(80)?.takeIf { it.isNotBlank() }?.let { sub += "\n$it" }
                    GroupRow(pr.name, sub, Icons.Outlined.Folder, showChevron = true) { nav.navigate(ProjectRoute(pr.id)) }
                }
            }
        }
    }
    if (creating) {
        TextPromptDialog(
            title = stringResource(R.string.new_project),
            placeholder = stringResource(R.string.name),
            confirm = stringResource(R.string.create),
            onDismiss = { creating = false },
        ) { name ->
            creating = false
            val pr = Project(id = Conversation.newId(), name = name, created = now())
            if (c.store.saveProject(pr)) nav.navigate(ProjectRoute(pr.id)) else ctx.toast(R.string.store_locked_projects)
        }
    }
}

/** A project's page: a new chat in it, its instructions (saved as you type), its model and its chats. */
@Composable
fun ProjectScreen(id: String) {
    val ctx = LocalContext.current
    val c = ctx.container
    val nav = LocalNavigator.current
    val projects by c.store.projects.collectAsStateWithLifecycle()
    val chats by c.store.chats.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val pr = projects.firstOrNull { it.id == id }
    if (pr == null) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    var instructions by remember(id) { mutableStateOf(pr.instructions) }
    // Saved a moment after you stop typing.
    LaunchedEffect(instructions) {
        if (instructions == c.store.project(id)?.instructions) return@LaunchedEffect
        delay(700)
        c.store.project(id)?.let { c.store.saveProject(it.copy(instructions = instructions)) }
    }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val menus = rememberChatMenus()
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(pr.name) {
            CtrlSquareButton(Icons.Outlined.MoreVert, stringResource(R.string.more), onClick = { menu = true })
        }
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            PillButton(
                stringResource(R.string.new_chat_in_project),
                onClick = { nav.navigate(ChatRoute(Conversation.newId(), isNew = true, project = id)) },
                icon = Icons.Outlined.Add,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 6.dp),
            )
            Group(stringResource(R.string.instructions), footer = stringResource(R.string.instructions_footer)) {
                CtrlTextField(
                    value = instructions,
                    onValueChange = { instructions = it.take(20_000) },
                    minLines = 5,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().padding(8.dp).heightIn(max = 320.dp),
                )
            }
            Group(stringResource(R.string.model)) {
                val sub = if (pr.model.isEmpty()) stringResource(R.string.your_default_model) else "${Models.displayName(pr.model)} · ${providerName(s, pr.provider)}"
                GroupRow(stringResource(R.string.model_for_new_chats), sub, Icons.Outlined.AutoAwesome, showChevron = true) { picking = true }
                if (pr.model.isNotEmpty()) {
                    GroupRow(stringResource(R.string.use_default_model), icon = Icons.Outlined.Undo) {
                        c.store.saveProject(pr.copy(provider = "", model = ""))
                        ctx.toast(R.string.saved)
                    }
                }
            }
            val list = c.store.sorted(chats.filter { it.project == id })
            SectionLabel(plural(R.string.n_chat_one, R.string.n_chat_other, list.size.toLong()), Modifier.padding(start = Gutter + 16.dp, top = 12.dp, bottom = 8.dp))
            if (list.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = Gutter).glass()) {
                    list.forEachIndexed { i, x -> ChatRow(x, showProject = false, menus = menus, divider = i > 0) }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
    ChatMenus(menus)
    if (menu) {
        MenuSheet(
            pr.name,
            listOf(
                MenuItem(stringResource(R.string.rename), Icons.Outlined.Edit) { renaming = true },
                MenuItem(stringResource(R.string.delete_project), Icons.Outlined.Delete, destructive = true) { deleting = true },
            ),
        ) { menu = false }
    }
    if (renaming) {
        TextPromptDialog(title = stringResource(R.string.rename_project), initial = pr.name, placeholder = stringResource(R.string.name), confirm = stringResource(R.string.rename), onDismiss = { renaming = false }) { n ->
            renaming = false
            c.store.saveProject(pr.copy(name = n))
        }
    }
    if (deleting) {
        ConfirmDialog(stringResource(R.string.delete_project_title), stringResource(R.string.delete_project_body), stringResource(R.string.delete), onDismiss = { deleting = false }) {
            deleting = false
            c.store.deleteProject(id)
            ctx.toast(R.string.deleted)
            nav.back()
        }
    }
    if (picking) {
        val (p0, m0) = if (pr.model.isEmpty()) s.defaultProvider to s.defaultModel else pr.provider to pr.model
        ModelPickerSheet(p0, m0, onDismiss = { picking = false }) { p, m ->
            c.store.project(id)?.let { c.store.saveProject(it.copy(provider = p, model = m)) }
        }
    }
}
