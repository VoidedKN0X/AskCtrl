package com.vknxworks.askctrl.ui.settings

import com.vknxworks.askctrl.ui.components.linesAt
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.askctrl.BuildConfig
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.ui.components.ConfirmDialog
import com.vknxworks.askctrl.ui.components.Group
import com.vknxworks.askctrl.ui.components.GroupRow
import com.vknxworks.askctrl.ui.components.CtrlAlertDialog
import com.vknxworks.askctrl.ui.components.CtrlButton
import com.vknxworks.askctrl.ui.components.CtrlSquareButton
import com.vknxworks.askctrl.ui.components.SectionLabel
import com.vknxworks.askctrl.ui.theme.CtrlColors
import com.vknxworks.askctrl.ui.theme.CtrlType
import com.vknxworks.askctrl.ui.lock.AppLock
import com.vknxworks.askctrl.ui.nav.LocalNavigator
import com.vknxworks.askctrl.ui.nav.SettingsRoute
import com.vknxworks.askctrl.ui.nav.AboutYouRoute
import com.vknxworks.askctrl.ui.nav.ProvidersRoute
import com.vknxworks.askctrl.ui.nav.UsageRoute
import com.vknxworks.askctrl.container
import com.vknxworks.askctrl.data.store.Providers
import com.vknxworks.askctrl.ui.components.openUrl
import com.vknxworks.askctrl.ui.components.plural
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.vknxworks.askctrl.ui.theme.Gutter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date

private const val SPONSOR_URL = "https://github.com/sponsors/VoidedKN0X"
private const val REPO_URL = "https://github.com/VoidedKN0X/AskCtrl"
private const val ISSUES_URL = "https://github.com/VoidedKN0X/AskCtrl/issues"
private const val LICENCE_URL = "https://www.gnu.org/licenses/gpl-3.0.html"

/**
 * The You page, opened from the profile picture on every tab: your chats and providers at a glance, Settings, where
 * your words go, and the About section every Ctrl app ends with.
 */
@Composable
fun YouScreen() {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val chats by c.store.chats.collectAsStateWithLifecycle()
    val projects by c.store.projects.collectAsStateWithLifecycle()
    val store by c.store.state.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val keys by c.apiKeys.ids.collectAsStateWithLifecycle()
    val keysTrouble by c.apiKeys.trouble.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        // Close button and a mono PROFILE label, like every Ctrl app's profile page.
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Gutter, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CtrlSquareButton(Icons.Outlined.Close, stringResource(R.string.back), onClick = nav::back)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { SectionLabel(stringResource(R.string.label_profile)) }
            Spacer(Modifier.size(44.dp))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 10.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(68.dp).clip(RoundedCornerShape(22.dp)).background(CtrlColors.Accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(30.dp), tint = CtrlColors.OnAccent)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, maxLines = linesAt(1), overflow = TextOverflow.Ellipsis)
                    Text(
                        if (store == com.vknxworks.askctrl.data.store.ChatStore.State.LOCKED) stringResource(R.string.store_locked)
                        else plural(R.string.n_chat_one, R.string.n_chat_other, chats.size.toLong()) + " · " + plural(R.string.n_project_one, R.string.n_project_other, projects.size.toLong()),
                        style = CtrlType.Data,
                        color = CtrlColors.Muted,
                    )
                }
            }

            Group(stringResource(R.string.label_app)) {
                GroupRow(stringResource(R.string.settings), stringResource(R.string.settings_subtitle), icon = Icons.Outlined.Tune, showChevron = true) { nav.navigate(SettingsRoute) }
                val ready = Providers.all(s).filter { Providers.ready(s, keys, it.id) }.map { it.name }
                GroupRow(stringResource(R.string.providers_and_keys), if (keysTrouble != null) stringResource(R.string.keys_unreadable_short) else if (ready.isEmpty()) stringResource(R.string.none_set_up) else ready.joinToString(", "), icon = Icons.Outlined.Key, showChevron = true) { nav.navigate(ProvidersRoute) }
                GroupRow(stringResource(R.string.about_you), stringResource(R.string.about_you_sub), icon = Icons.Outlined.Person, showChevron = true) { nav.navigate(AboutYouRoute) }
                GroupRow(stringResource(R.string.tab_usage), stringResource(R.string.usage_sub), icon = Icons.Outlined.Insights, showChevron = true) {
                    nav.nav.navigate(UsageRoute) {
                        popUpTo(nav.nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                    }
                }
            }

            Group(stringResource(R.string.where_words_go), footer = stringResource(R.string.where_words_go_footer)) {
                GroupRow("Anthropic", stringResource(R.string.claude_api_sub), icon = Icons.Outlined.Public, showChevron = true) { context.openUrl("https://www.anthropic.com/legal/privacy") }
                GroupRow("OpenAI", stringResource(R.string.openai_api_sub), icon = Icons.Outlined.Public, showChevron = true) { context.openUrl("https://openai.com/policies/privacy-policy/") }
            }

            Group(stringResource(R.string.group_about)) {
                GroupRow(stringResource(R.string.bugs_title), stringResource(R.string.bugs_subtitle), icon = Icons.Outlined.BugReport, showChevron = true) { context.openUrl(ISSUES_URL) }
                GroupRow(stringResource(R.string.source_title), stringResource(R.string.source_subtitle), icon = Icons.Outlined.Code, showChevron = true) { context.openUrl(REPO_URL) }
                GroupRow(stringResource(R.string.licence_title), stringResource(R.string.licence_subtitle), icon = Icons.Outlined.Gavel, value = "GPL-3.0", onClick = { context.openUrl(LICENCE_URL) })
            }

            Column(
                Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CtrlButton(stringResource(R.string.support_title), onClick = { context.openUrl(SPONSOR_URL) }, icon = Icons.Outlined.FavoriteBorder, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.support_sub), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, textAlign = TextAlign.Center)
                Text(stringResource(R.string.label_footer_badges).uppercase(), style = CtrlType.Label.copy(letterSpacing = 0.12.em), color = CtrlColors.Muted, textAlign = TextAlign.Center)
                Text(stringResource(R.string.about_footer, BuildConfig.VERSION_NAME), style = CtrlType.Data, color = CtrlColors.Muted, textAlign = TextAlign.Center)
            }
        }
    }
}
