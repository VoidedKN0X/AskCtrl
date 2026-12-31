package com.vknxworks.askctrl.ui.chat

import com.vknxworks.askctrl.ui.components.linesAt
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.container
import com.vknxworks.askctrl.data.core.ApiException
import com.vknxworks.askctrl.data.core.Http
import com.vknxworks.askctrl.data.core.Models
import com.vknxworks.askctrl.data.settings.ModelEntry
import com.vknxworks.askctrl.data.store.Providers
import com.vknxworks.askctrl.ui.components.CtrlBottomSheet
import com.vknxworks.askctrl.ui.components.GroupRow
import com.vknxworks.askctrl.ui.components.SectionLabel
import com.vknxworks.askctrl.ui.components.TextPromptDialog
import com.vknxworks.askctrl.ui.components.plural
import com.vknxworks.askctrl.ui.components.toast
import com.vknxworks.askctrl.ui.nav.LocalNavigator
import com.vknxworks.askctrl.ui.nav.ProviderRoute
import com.vknxworks.askctrl.ui.theme.CtrlColors
import com.vknxworks.askctrl.ui.theme.CtrlType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The model picker: every provider with its models and list prices; "Other model…" takes any id, and the lists can be
 * fetched from the providers again. A provider without its key offers to add one.
 */
@Composable
fun ModelPickerSheet(provider: String, model: String, onDismiss: () -> Unit, onPick: (String, String) -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val keys by c.apiKeys.ids.collectAsStateWithLifecycle()
    var otherFor by remember { mutableStateOf<String?>(null) }
    CtrlBottomSheet(onDismissRequest = onDismiss) {
        Text(stringResource(R.string.model), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        LazyColumn(Modifier.navigationBarsPadding()) {
            for (prov in Providers.all(s)) {
                item(key = "h-${prov.id}") { SectionLabel(prov.name, Modifier.padding(start = 24.dp, top = 14.dp, bottom = 4.dp)) }
                if (!Providers.ready(s, keys, prov.id)) {
                    item(key = "k-${prov.id}") {
                        GroupRow(stringResource(R.string.add_api_key), stringResource(R.string.add_api_key_sub), icon = Icons.Outlined.Key, showChevron = true) {
                            onDismiss()
                            nav.navigate(ProviderRoute(prov.id))
                        }
                    }
                    continue
                }
                val entries = Providers.models(s, prov.id).toMutableList()
                if (prov.id == provider && entries.none { it.first == model }) entries.add(0, model to Models.displayName(model))
                items(entries, key = { "m-${prov.id}-${it.first}" }) { (id, name) ->
                    val selected = prov.id == provider && id == model
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onDismiss(); onPick(prov.id, id) }.padding(horizontal = 24.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.bodyLarge, color = if (selected) CtrlColors.AccentText else CtrlColors.Text, maxLines = linesAt(1), overflow = TextOverflow.Ellipsis)
                            if (name != id) Text(id, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = linesAt(1), overflow = TextOverflow.Ellipsis)
                        }
                        Models.known(id)?.let { k ->
                            Spacer(Modifier.width(8.dp))
                            Text("${Models.price(k.input)} / ${Models.price(k.output)}", style = CtrlType.Data, color = CtrlColors.Muted)
                        }
                        if (selected) {
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Outlined.Check, stringResource(R.string.selected), Modifier.size(20.dp), tint = CtrlColors.AccentText)
                        }
                    }
                }
                item(key = "o-${prov.id}") {
                    GroupRow(stringResource(R.string.other_model), stringResource(R.string.other_model_sub), icon = Icons.Outlined.Add) { otherFor = prov.id }
                }
            }
            item(key = "refresh") {
                Spacer(Modifier.size(8.dp))
                GroupRow(stringResource(R.string.get_model_lists), null, icon = Icons.Outlined.Refresh) {
                    onDismiss()
                    refreshModelLists(context)
                }
                Spacer(Modifier.size(16.dp))
            }
        }
    }
    otherFor?.let { p ->
        TextPromptDialog(
            title = stringResource(R.string.model_id),
            body = stringResource(R.string.model_id_body),
            placeholder = "model-id",
            confirm = stringResource(R.string.use),
            keyboard = androidx.compose.ui.text.input.KeyboardType.Ascii,
            onDismiss = { otherFor = null },
        ) { id ->
            otherFor = null
            onDismiss()
            onPick(p, id)
        }
    }
}

/** Fetches every ready provider's model list (GET /models, which costs nothing) and keeps it for the pickers. */
fun refreshModelLists(context: Context) {
    val c = context.container
    if (!c.settings.real.value) return c.settings.safe.showNotice()
    context.toast(R.string.getting_lists)
    c.appScope.launch {
        val s = c.settings.settings.value
        var ok = 0
        val failed = mutableListOf<String>()
        for (p in Providers.all(s)) {
            if (!Providers.ready(s, c.apiKeys.ids.value, p.id)) continue
            if (c.settings.refusal(p.id) != null) {
                failed += p.name
                continue
            }
            val r = withContext(Dispatchers.IO) {
                runCatching { Providers.endpoint(s, c.apiKeys, p.id)?.let { Http.listModels(it) } }.getOrNull()
            }
            if (!r.isNullOrEmpty()) {
                ok++
                c.settings.update { x -> x.copy(modelLists = x.modelLists + (p.id to r.map { ModelEntry(it.first, it.second) })) }
            } else {
                failed += p.name
            }
        }
        context.toast(if (failed.isEmpty()) context.plural(R.string.updated_lists_one, R.string.updated_lists_other, ok.toLong()) else context.getString(R.string.lists_failed, failed.joinToString(", ")))
    }
}

/** Tests a provider: its model list (free). Saves the list it got. */
fun testProvider(context: Context, id: String) {
    val c = context.container
    if (!c.settings.real.value) return c.settings.safe.showNotice()
    if (c.settings.refusal(id) != null) return context.toast(R.string.check_address)
    context.toast(R.string.testing)
    c.appScope.launch {
        val s = c.settings.settings.value
        val r = withContext(Dispatchers.IO) {
            runCatching { Providers.endpoint(s, c.apiKeys, id)?.let { Http.listModels(it) } ?: throw IllegalStateException() }
        }
        r.onSuccess { list ->
            c.settings.update { x -> x.copy(modelLists = x.modelLists + (id to list.map { ModelEntry(it.first, it.second) })) }
            context.toast(context.plural(R.string.it_works_one, R.string.it_works_other, list.size.toLong()))
        }.onFailure { e ->
            context.toast(if (e is ApiException) com.vknxworks.askctrl.data.Generator.errorText(context, e.error, "") else context.getString(R.string.err_generic))
        }
    }
}
