package com.vknxworks.askctrl.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.container
import com.vknxworks.askctrl.data.core.Api
import com.vknxworks.askctrl.data.core.Conversation
import com.vknxworks.askctrl.data.core.Kind
import com.vknxworks.askctrl.data.settings.CustomEndpoint
import com.vknxworks.askctrl.data.settings.TypedText
import com.vknxworks.askctrl.data.store.Providers
import com.vknxworks.askctrl.ui.chat.refreshModelLists
import com.vknxworks.askctrl.ui.chat.testProvider
import com.vknxworks.askctrl.ui.components.ConfirmDialog
import com.vknxworks.askctrl.ui.components.CtrlTextField
import com.vknxworks.askctrl.ui.components.Group
import com.vknxworks.askctrl.ui.components.GroupRow
import com.vknxworks.askctrl.ui.components.ScreenTopBar
import com.vknxworks.askctrl.ui.components.TextPromptDialog
import com.vknxworks.askctrl.ui.components.WarningCard
import com.vknxworks.askctrl.data.store.ApiKeys
import com.vknxworks.askctrl.ui.components.openUrl
import com.vknxworks.askctrl.ui.components.toast
import com.vknxworks.askctrl.ui.nav.LocalNavigator
import com.vknxworks.askctrl.ui.nav.ProviderRoute
import com.vknxworks.askctrl.ui.theme.CtrlColors
import com.vknxworks.askctrl.ui.theme.Gutter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ANTHROPIC_KEYS = "https://console.anthropic.com/settings/keys"
private const val OPENAI_KEYS = "https://platform.openai.com/api-keys"

@Composable
private fun keyStatus(id: String, kind: Kind, keys: Set<String>, unreadable: Boolean): String = stringResource(
    when {
        unreadable -> R.string.keys_unreadable_short
        kind == Kind.COMPATIBLE && id in keys -> R.string.with_key
        kind == Kind.COMPATIBLE -> R.string.no_api_key
        id in keys -> R.string.key_saved
        else -> R.string.no_key_yet
    },
)

/** Saved keys that can't be opened: why, and "Try again". Nothing when all is well. */
@Composable
private fun KeysTrouble(keys: ApiKeys) {
    val trouble by keys.trouble.collectAsStateWithLifecycle()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // Asked again when the page opens.
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { if (!keys.readable) keys.load() } }
    val why = trouble ?: return
    Column(Modifier.padding(horizontal = Gutter, vertical = 8.dp)) {
        WarningCard(stringResource(if (why == ApiKeys.Trouble.BUSY) R.string.keys_busy else R.string.keys_lost), Icons.Outlined.Key)
        androidx.compose.material3.TextButton(onClick = { scope.launch(Dispatchers.IO) { keys.load() } }) { Text(stringResource(R.string.unreadable_try)) }
    }
}

/** Providers: your Anthropic and OpenAI API keys, and the OpenAI-compatible servers you add. */
@Composable
fun ProvidersScreen() {
    val ctx = LocalContext.current
    val c = ctx.container
    val nav = LocalNavigator.current
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val keys by c.apiKeys.ids.collectAsStateWithLifecycle()
    val trouble by c.apiKeys.trouble.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.providers))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            Text(stringResource(R.string.providers_intro), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = Gutter + 4.dp, vertical = 4.dp))
            KeysTrouble(c.apiKeys)
            Group(stringResource(R.string.api_keys), footer = stringResource(R.string.api_keys_footer)) {
                GroupRow("Anthropic (Claude)", keyStatus(Providers.ANTHROPIC, Kind.ANTHROPIC, keys, trouble != null), Icons.Outlined.AutoAwesome, showChevron = true) { nav.navigate(ProviderRoute(Providers.ANTHROPIC)) }
                GroupRow("OpenAI", keyStatus(Providers.OPENAI, Kind.OPENAI, keys, trouble != null), Icons.Outlined.AutoAwesome, showChevron = true) { nav.navigate(ProviderRoute(Providers.OPENAI)) }
            }
            Group(stringResource(R.string.your_servers), footer = stringResource(R.string.your_servers_footer)) {
                for (e in s.endpoints) {
                    GroupRow(e.name, "${e.baseUrl} · ${keyStatus(e.id, Kind.COMPATIBLE, keys, trouble != null)}", Icons.Outlined.Dns, showChevron = true) { nav.navigate(ProviderRoute(e.id)) }
                }
                GroupRow(stringResource(R.string.add_server), icon = Icons.Outlined.Add) { adding = true }
            }
            Group {
                GroupRow(stringResource(R.string.get_model_lists), icon = Icons.Outlined.Refresh) { refreshModelLists(ctx) }
            }
        }
    }
    if (adding) {
        // Said in the dialog, which stays open: a toast would be cut off after two lines, and the address lost.
        var refused by remember { mutableStateOf<Int?>(null) }
        TextPromptDialog(
            title = stringResource(R.string.add_server),
            body = stringResource(R.string.add_server_body),
            initial = "http://127.0.0.1:11434/v1",
            placeholder = "https://…/v1",
            confirm = stringResource(R.string.add),
            keyboard = KeyboardType.Uri,
            maxLength = 400,
            error = refused?.let { stringResource(it) },
            onDismiss = { adding = false },
        ) { raw ->
            val url = raw.trim().trimEnd('/')
            if (!(url.startsWith("http://") || url.startsWith("https://"))) {
                refused = R.string.address_scheme
                return@TextPromptDialog
            }
            // Plain HTTP only to your own network: a key or a chat must not cross the internet unencrypted.
            if (com.vknxworks.askctrl.data.core.PrivateHosts.isPublicPlainHttp(url)) {
                refused = R.string.address_plain_http_public
                return@TextPromptDialog
            }
            adding = false
            val host = url.substringAfter("://").substringBefore('/')
            val name = when {
                host.contains("11434") -> "Ollama"
                host.contains("openrouter") -> "OpenRouter"
                else -> host
            }
            val id = "ep-${Conversation.newId()}"
            c.appScope.launch {
                if (c.settings.update(quiet = true) { it.copy(endpoints = it.endpoints + CustomEndpoint(id, name, url, emptyList())) }) nav.navigate(ProviderRoute(id))
                else ctx.toast(R.string.settings_not_saved)
            }
        }
    }
}

/** One provider: its key (kept encrypted, never shown again), testing the connection, and where it is. */
@Composable
fun ProviderScreen(id: String) {
    com.vknxworks.askctrl.ui.lock.SecretScreen()
    val ctx = LocalContext.current
    val c = ctx.container
    val nav = LocalNavigator.current
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val keys by c.apiKeys.ids.collectAsStateWithLifecycle()
    val trouble by c.apiKeys.trouble.collectAsStateWithLifecycle()
    val toCheck by c.settings.toCheck.collectAsStateWithLifecycle()
    val real by c.settings.real.collectAsStateWithLifecycle()
    val prov = Providers.get(s, id)
    if (prov == null) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    val builtin = prov.kind != Kind.COMPATIBLE
    val endpoint = s.endpoints.firstOrNull { it.id == id }
    var key by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var removingKey by remember { mutableStateOf(false) }
    var removingServer by remember { mutableStateOf(false) }
    var url by remember(prov.baseUrl) { mutableStateOf(prov.baseUrl) }
    var urlRefused by remember(prov.baseUrl) { mutableStateOf(false) }
    var name by remember(prov.name) { mutableStateOf(prov.name) }
    var models by remember(endpoint?.models) { mutableStateOf(endpoint?.models?.joinToString(", ").orEmpty()) }

    fun saveKey() {
        val k = key.trim()
        if (k.isEmpty()) return
        key = ""
        c.appScope.launch {
            val ok = withContext(Dispatchers.IO) { c.apiKeys.set(id, k) }
            ctx.toast(if (ok) R.string.key_saved_toast else R.string.key_save_failed)
        }
    }

    fun saveUrl() {
        val u = url.trim().trimEnd('/')
        if (!(u.startsWith("http://") || u.startsWith("https://"))) {
            ctx.toast(R.string.address_scheme)
            return
        }
        // A new address over plain HTTP must be on your own network (a saved one keeps working, with a warning below).
        if (com.vknxworks.askctrl.data.core.PrivateHosts.isPublicPlainHttp(u) && u != prov.baseUrl) {
            urlRefused = true
            return
        }
        urlRefused = false
        c.appScope.launch {
            val ok = c.settings.update(quiet = true) { p ->
                when (id) {
                    Providers.ANTHROPIC -> p.copy(anthropicUrl = u)
                    Providers.OPENAI -> p.copy(openaiUrl = u)
                    else -> p.copy(endpoints = p.endpoints.map { if (it.id == id) it.copy(baseUrl = u) else it })
                }
            }
            if (ok) c.settings.addressChecked(id)
            ctx.toast(if (ok) R.string.saved else R.string.settings_not_saved)
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(prov.name)
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            val footer = stringResource(
                when (prov.kind) {
                    Kind.ANTHROPIC -> R.string.key_footer_anthropic
                    Kind.OPENAI -> R.string.key_footer_openai
                    Kind.COMPATIBLE -> R.string.key_footer_server
                },
            )
            KeysTrouble(c.apiKeys)
            if (real && id in toCheck) {
                Column(Modifier.padding(horizontal = Gutter, vertical = 8.dp)) {
                    WarningCard(stringResource(R.string.check_address_page, prov.name, prov.baseUrl), Icons.Outlined.Key)
                    TextButton(onClick = { c.settings.addressChecked(id) }) { Text(stringResource(R.string.check_address_ok)) }
                }
            }
            Group(stringResource(R.string.api_key), footer = footer) {
                CtrlTextField(
                    value = key,
                    onValueChange = { key = it.take(500) },
                    label = { Text(stringResource(if (id in keys) R.string.replace_key else R.string.paste_key)) },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { saveKey() }),
                    onEnter = { _, _ -> saveKey(); true },
                    trailingIcon = {
                        androidx.compose.foundation.layout.Row {
                            IconButton(onClick = { showKey = !showKey }) { Icon(if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, null) }
                            if (key.isNotBlank()) IconButton(onClick = { saveKey() }) { Icon(Icons.Outlined.CheckCircle, stringResource(R.string.save), tint = CtrlColors.AccentText) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                )
                GroupRow(keyStatus(id, prov.kind, keys, trouble != null), icon = Icons.Outlined.Key)
                if (builtin) {
                    val link = if (prov.kind == Kind.ANTHROPIC) ANTHROPIC_KEYS else OPENAI_KEYS
                    GroupRow(stringResource(R.string.get_a_key), link.removePrefix("https://"), Icons.Outlined.OpenInBrowser, showChevron = true) { ctx.openUrl(link) }
                }
                GroupRow(stringResource(R.string.test_connection), stringResource(R.string.test_connection_sub), Icons.Outlined.NetworkCheck) { testProvider(ctx, id) }
                if (id in keys) GroupRow(stringResource(R.string.remove_key), icon = Icons.Outlined.Delete) { removingKey = true }
            }
            Group(stringResource(R.string.server), footer = stringResource(if (builtin) R.string.server_footer_builtin else R.string.server_footer_custom)) {
                CtrlTextField(
                    value = url,
                    onValueChange = { url = it.take(500) },
                    label = { Text(stringResource(R.string.address)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { saveUrl() }),
                    onEnter = { _, _ -> saveUrl(); true },
                    trailingIcon = if (url.trim().trimEnd('/') != prov.baseUrl) ({ IconButton(onClick = { saveUrl() }) { Icon(Icons.Outlined.CheckCircle, stringResource(R.string.save), tint = CtrlColors.AccentText) } }) else null,
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                )
                if (urlRefused) Text(stringResource(R.string.address_plain_http_public), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                // An address saved before this rule existed keeps working, but says what it costs.
                else if (com.vknxworks.askctrl.data.core.PrivateHosts.isPublicPlainHttp(prov.baseUrl)) {
                    Text(stringResource(R.string.address_plain_http_warning), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                }
                if (builtin) {
                    GroupRow(stringResource(R.string.official_address), icon = Icons.AutoMirrored.Outlined.Undo) {
                        val u = if (id == Providers.ANTHROPIC) Api.ANTHROPIC_URL else Api.OPENAI_URL
                        url = u
                        c.appScope.launch {
                            val ok = c.settings.update(quiet = true) { p -> if (id == Providers.ANTHROPIC) p.copy(anthropicUrl = u) else p.copy(openaiUrl = u) }
                            if (ok) c.settings.addressChecked(id)
                            ctx.toast(if (ok) R.string.saved else R.string.settings_not_saved)
                        }
                    }
                } else {
                    CtrlTextField(
                        value = name,
                        onValueChange = { name = it.take(100) },
                        label = { Text(stringResource(R.string.name)) },
                        singleLine = true,
                        trailingIcon = if (name.isNotBlank() && name.trim() != prov.name) ({
                            IconButton(onClick = {
                                val n = name.trim()
                                c.appScope.launch {
                                    val ok = c.settings.update(quiet = true) { p -> p.copy(endpoints = p.endpoints.map { if (it.id == id) it.copy(name = n) else it }) }
                                    ctx.toast(if (ok) R.string.saved else R.string.settings_not_saved)
                                }
                            }) { Icon(Icons.Outlined.CheckCircle, stringResource(R.string.save), tint = CtrlColors.AccentText) }
                        }) else null,
                        leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                    )
                    val modelsNow = endpoint?.models?.joinToString(", ").orEmpty()
                    CtrlTextField(
                        value = models,
                        onValueChange = { models = it.take(2000) },
                        label = { Text(stringResource(R.string.models_list)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                        leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null) },
                        trailingIcon = if (models != modelsNow) ({
                            IconButton(onClick = {
                                val list = models.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                                c.appScope.launch {
                                    val ok = c.settings.update(quiet = true) { p -> p.copy(endpoints = p.endpoints.map { if (it.id == id) it.copy(models = list) else it }) }
                                    ctx.toast(if (ok) R.string.saved else R.string.settings_not_saved)
                                }
                            }) { Icon(Icons.Outlined.CheckCircle, stringResource(R.string.save), tint = CtrlColors.AccentText) }
                        }) else null,
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                    )
                }
            }
            if (!builtin) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { removingServer = true }, modifier = Modifier.padding(horizontal = Gutter)) {
                    Icon(Icons.Outlined.Delete, null, tint = CtrlColors.Error)
                    Text(stringResource(R.string.remove_server), color = CtrlColors.Error, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
    if (removingKey) {
        ConfirmDialog(stringResource(R.string.remove_key_title), stringResource(R.string.remove_key_body), stringResource(R.string.remove), onDismiss = { removingKey = false }) {
            removingKey = false
            c.appScope.launch {
                val ok = withContext(Dispatchers.IO) { c.apiKeys.set(id, "") }
                ctx.toast(if (ok) R.string.removed else R.string.key_save_failed)
            }
        }
    }
    if (removingServer) {
        ConfirmDialog(stringResource(R.string.remove_server_title), stringResource(R.string.remove_server_body), stringResource(R.string.remove), onDismiss = { removingServer = false }) {
            removingServer = false
            c.appScope.launch {
                val ok = c.settings.update(quiet = true) { p -> p.copy(endpoints = p.endpoints.filter { it.id != id }, modelLists = p.modelLists - id) }
                if (ok) withContext(Dispatchers.IO) { c.apiKeys.set(id, "") }
                ctx.toast(if (ok) R.string.removed else R.string.settings_not_saved)
            }
            nav.back()
        }
    }
}

/** "About you": custom instructions for every chat, saved as you type. */
@Composable
fun AboutYouScreen() {
    val c = LocalContext.current.container
    // Only what you typed is saved, so an empty field never takes the place of what you wrote before.
    val saved by c.settings.settings.collectAsStateWithLifecycle()
    val real by c.settings.real.collectAsStateWithLifecycle()
    val field = remember { TypedText() }
    val ctx = LocalContext.current
    LaunchedEffect(field.typed) {
        val text = field.toSave(c.settings.settings.value.aboutYou) ?: return@LaunchedEffect
        kotlinx.coroutines.delay(600)
        if (!c.settings.update(quiet = true) { it.copy(aboutYou = text) }) ctx.toast(R.string.settings_not_saved)
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.about_you))
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            Text(stringResource(R.string.about_you_intro), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = Gutter + 4.dp, vertical = 4.dp))
            Group(footer = stringResource(R.string.about_you_example)) {
                CtrlTextField(
                    value = field.shown(saved.aboutYou),
                    onValueChange = { if (c.settings.real.value) field.type(it.take(20_000)) },
                    enabled = real,
                    minLines = 8,
                    keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                )
            }
        }
    }
}
