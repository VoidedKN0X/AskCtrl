package com.vknxworks.askctrl.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cached
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.container
import com.vknxworks.askctrl.data.core.Models
import com.vknxworks.askctrl.data.lock.LockVault
import com.vknxworks.askctrl.data.settings.AppSettings
import com.vknxworks.askctrl.data.settings.LockTimeout
import com.vknxworks.askctrl.data.settings.Price
import com.vknxworks.askctrl.data.store.Providers
import com.vknxworks.askctrl.ui.chat.ModelPickerSheet
import com.vknxworks.askctrl.ui.components.ConfirmDialog
import com.vknxworks.askctrl.ui.components.Group
import com.vknxworks.askctrl.ui.components.GroupChoice
import com.vknxworks.askctrl.ui.components.GroupRow
import com.vknxworks.askctrl.ui.components.GroupSwitch
import com.vknxworks.askctrl.ui.components.ScreenTopBar
import com.vknxworks.askctrl.ui.components.TextPromptDialog
import com.vknxworks.askctrl.ui.components.plural
import com.vknxworks.askctrl.ui.components.toast
import com.vknxworks.askctrl.ui.lock.AppLock
import com.vknxworks.askctrl.ui.lock.PinRequest
import com.vknxworks.askctrl.ui.lock.findActivity
import com.vknxworks.askctrl.ui.nav.AboutYouRoute
import com.vknxworks.askctrl.ui.nav.LocalNavigator
import com.vknxworks.askctrl.ui.nav.ProvidersRoute
import com.vknxworks.askctrl.ui.theme.CtrlColors
import com.vknxworks.askctrl.ui.theme.PulseAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Settings, opened from the You page: providers and keys, new chats, how answers are asked for (length, temperature,
 * thinking, caching), custom instructions, typing, prices, chats on this phone, backup and restore, appearance, and
 * privacy and security (the app lock). AskCtrl follows the phone's dark theme, like every Ctrl app on Android.
 */
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val keys by c.apiKeys.ids.collectAsStateWithLifecycle()
    val keysTrouble by c.apiKeys.trouble.collectAsStateWithLifecycle()
    val chats by c.store.chats.collectAsStateWithLifecycle()
    fun set(t: (AppSettings) -> AppSettings) {
        c.appScope.launch { c.settings.update(t) }
    }
    var pickDefault by remember { mutableStateOf(false) }
    var addPrice by remember { mutableStateOf(false) }
    var deleteAll by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.settings))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 4.dp, bottom = 24.dp)) {
            Group(stringResource(R.string.providers)) {
                val ready = Providers.all(s).filter { Providers.ready(s, keys, it.id) }.map { it.name }
                GroupRow(stringResource(R.string.providers_and_keys), if (keysTrouble != null) stringResource(R.string.keys_unreadable_short) else if (ready.isEmpty()) stringResource(R.string.none_set_up) else ready.joinToString(", "), Icons.Outlined.Key, showChevron = true) { nav.navigate(ProvidersRoute) }
            }

            Group(stringResource(R.string.new_chats)) {
                GroupRow(stringResource(R.string.default_model), "${Models.displayName(s.defaultModel)} · ${Providers.name(s, s.defaultProvider)}", Icons.Outlined.AutoAwesome, showChevron = true) { pickDefault = true }
                GroupSwitch(stringResource(R.string.search_the_web), stringResource(R.string.search_the_web_sub), s.webSearch, Icons.Outlined.Language) { on -> set { it.copy(webSearch = on) } }
            }

            Group(stringResource(R.string.answers), footer = stringResource(R.string.answers_footer)) {
                val lengths = listOf(1024, 2048, 4096, 8000, 16000, 32000, 64000, 128000).map { it to context.getString(R.string.n_tokens, Models.tokens(it.toLong())) }
                GroupChoice(stringResource(R.string.max_length), lengths, s.maxTokens, Icons.AutoMirrored.Outlined.ShortText, fallbackLabel = s.maxTokens.toString()) { v -> set { it.copy(maxTokens = v) } }
                val temps = listOf(-1 to stringResource(R.string.model_default)) + listOf(0 to "0", 3 to "0.3", 7 to "0.7", 10 to "1.0", 13 to "1.3")
                val cur = s.temperature?.let { Math.round(it * 10).toInt() } ?: -1
                GroupChoice(stringResource(R.string.temperature), temps, cur, Icons.Outlined.Thermostat, fallbackLabel = s.temperature?.toString().orEmpty()) { v -> set { it.copy(temperature = if (v < 0) null else v / 10.0) } }
                val efforts = listOf(
                    "" to stringResource(R.string.model_default),
                    "low" to stringResource(R.string.effort_low),
                    "medium" to stringResource(R.string.effort_medium),
                    "high" to stringResource(R.string.effort_high),
                    "xhigh" to stringResource(R.string.effort_xhigh),
                    "max" to stringResource(R.string.effort_max),
                )
                GroupChoice(stringResource(R.string.thinking_effort), efforts, s.effort, Icons.Outlined.Psychology) { v -> set { it.copy(effort = v) } }
                GroupSwitch(stringResource(R.string.show_thinking), stringResource(R.string.show_thinking_sub), s.showThinking, Icons.Outlined.Visibility) { on -> set { it.copy(showThinking = on) } }
                val budgets = listOf(0 to stringResource(R.string.off), 2048 to "2k", 4096 to "4k", 8192 to "8k", 16000 to "16k", 32000 to "32k")
                GroupChoice(stringResource(R.string.thinking_budget), budgets, s.thinkingBudget, Icons.Outlined.Timer, fallbackLabel = s.thinkingBudget.toString()) { v -> set { it.copy(thinkingBudget = v) } }
                GroupSwitch(stringResource(R.string.prompt_caching), stringResource(R.string.prompt_caching_sub), s.caching, Icons.Outlined.Cached) { on -> set { it.copy(caching = on) } }
                GroupSwitch(stringResource(R.string.retry_declined), stringResource(R.string.retry_declined_sub), s.fallbacks, Icons.Outlined.Refresh) { on -> set { it.copy(fallbacks = on) } }
            }

            Group(stringResource(R.string.custom_instructions)) {
                val sub = if (s.aboutYou.isBlank()) stringResource(R.string.not_set) else s.aboutYou.lineSequence().first().take(60)
                GroupRow(stringResource(R.string.about_you), sub, Icons.Outlined.Person, showChevron = true) { nav.navigate(AboutYouRoute) }
            }

            Group(stringResource(R.string.typing)) {
                GroupSwitch(stringResource(R.string.enter_sends), stringResource(R.string.enter_sends_sub), s.enterSends, Icons.Outlined.Keyboard) { on -> set { it.copy(enterSends = on) } }
            }

            Group(stringResource(R.string.prices), footer = stringResource(R.string.prices_footer)) {
                for (p in s.prices) {
                    GroupRow(p.model, "${Models.price(p.input)} / ${Models.price(p.output)}", Icons.Outlined.Insights, trailing = {
                        TextButton(onClick = { set { x -> x.copy(prices = x.prices.filter { it.model != p.model }) } }) { Text(stringResource(R.string.remove), color = CtrlColors.Error) }
                    })
                }
                GroupRow(stringResource(R.string.set_price), icon = Icons.Outlined.Add) { addPrice = true }
            }

            Group(stringResource(R.string.chats_on_phone), footer = stringResource(R.string.chats_on_phone_footer)) {
                val size = remember(chats) { c.store.diskUsage() }
                GroupRow(
                    plural(R.string.n_chat_one, R.string.n_chat_other, chats.size.toLong()),
                    stringResource(R.string.on_disk, String.format(Locale.getDefault(), "%.1f MB", size / 1048576.0)),
                    Icons.Outlined.SdStorage,
                )
                GroupRow(stringResource(R.string.delete_all_chats), stringResource(R.string.delete_all_chats_sub), Icons.Outlined.DeleteSweep, onClick = if (chats.isNotEmpty()) ({ deleteAll = true }) else null)
            }

            BackupGroup()

            PrivacyAndSecurityGroup(s)
        }
    }
    if (pickDefault) {
        ModelPickerSheet(s.defaultProvider, s.defaultModel, onDismiss = { pickDefault = false }) { p, m -> set { it.copy(defaultProvider = p, defaultModel = m) } }
    }
    if (addPrice) {
        TextPromptDialog(
            title = stringResource(R.string.set_price),
            body = stringResource(R.string.set_price_body),
            placeholder = "model 1.0 2.0",
            confirm = stringResource(R.string.save),
            keyboard = androidx.compose.ui.text.input.KeyboardType.Ascii,
            onDismiss = { addPrice = false },
        ) { line ->
            addPrice = false
            val parts = line.split(Regex("\\s+"))
            val i = parts.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()
            val o = parts.getOrNull(2)?.replace(',', '.')?.toDoubleOrNull()
            if (parts.size == 3 && i != null && o != null && i >= 0 && o >= 0) {
                val model = parts[0]
                set { x -> x.copy(prices = x.prices.filter { it.model != model } + Price(model, i, o)) }
            } else {
                context.toast(R.string.price_invalid)
            }
        }
    }
    if (deleteAll) {
        ConfirmDialog(stringResource(R.string.delete_all_title), stringResource(R.string.delete_all_body), stringResource(R.string.delete_all), onDismiss = { deleteAll = false }) {
            deleteAll = false
            // Not while they can't be opened: nobody could see what goes.
            if (!c.store.available) context.toast(R.string.store_locked) else {
                c.generator.stopAll()
                c.appScope.launch(Dispatchers.Main) { context.toast(if (c.store.deleteAll()) R.string.deleted else R.string.delete_failed) }
            }
        }
    }
}

/** Appearance, then privacy and security: the shared Ctrl series app lock and hiding AskCtrl in screenshots. */
@Composable
private fun PrivacyAndSecurityGroup(settings: AppSettings) {
    val context = LocalContext.current
    val c = context.container
    val bioAvailable = remember { AppLock.biometricAvailable(context) }
    val lockOn = c.vault.enabled
    Group(stringResource(R.string.pulse_appearance)) {
        GroupSwitch(stringResource(R.string.pulse_wallpaper), stringResource(R.string.pulse_wallpaper_subtitle), checked = PulseAccent.enabled, onChange = { PulseAccent.set(it) })
        GroupSwitch(stringResource(R.string.island_reduce_transparency), stringResource(R.string.island_reduce_transparency_subtitle), checked = PulseAccent.reduceTransparency, onChange = { PulseAccent.changeReduceTransparency(it) })
    }
    Group(stringResource(R.string.group_privacy), footer = if (lockOn) stringResource(R.string.privacy_footer) else null) {
        GroupSwitch(stringResource(R.string.app_lock), stringResource(R.string.app_lock_subtitle), checked = lockOn, icon = Icons.Outlined.Lock) { on ->
            AppLock.request = if (on) PinRequest.ENABLE else PinRequest.DISABLE
        }
        if (lockOn) {
            GroupRow(
                stringResource(R.string.lock_change_pin),
                stringResource(R.string.lock_change_pin_subtitle, LockVault.PIN_MIN),
                icon = Icons.Outlined.Password,
                showChevron = true,
                onClick = { AppLock.request = PinRequest.CHANGE },
            )
            GroupSwitch(
                stringResource(R.string.lock_fingerprint),
                stringResource(if (bioAvailable || c.vault.biometricEnabled) R.string.lock_fingerprint_subtitle else R.string.lock_fingerprint_unavailable),
                checked = c.vault.biometricEnabled,
                icon = Icons.Outlined.Fingerprint,
            ) { on ->
                if (!on) {
                    c.vault.disableBiometric()
                } else if (bioAvailable) {
                    val activity = context.findActivity()
                    val cipher = c.vault.biometricEnrolCipher()
                    if (activity == null || cipher == null) {
                        Toast.makeText(context, context.getString(R.string.lock_fingerprint_setup_failed), Toast.LENGTH_SHORT).show()
                    } else {
                        AppLock.biometricPrompt(activity, context.getString(R.string.lock_fingerprint_enable_title), context.getString(R.string.lock_fingerprint_enable_subtitle), cipher) { unlocked ->
                            if (!c.vault.finishBiometricEnrol(unlocked)) {
                                Toast.makeText(context, context.getString(R.string.lock_fingerprint_setup_failed), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
            GroupChoice(stringResource(R.string.lock_again), LockTimeout.entries.map { it to stringResource(it.label) }, settings.lockTimeout, icon = Icons.Outlined.Timer) { t ->
                c.appScope.launch { c.settings.update { it.copy(lockTimeout = t) } }
            }
        }
        GroupSwitch(stringResource(R.string.hide_screenshots), stringResource(R.string.hide_screenshots_subtitle), checked = settings.hideScreenshots, icon = Icons.Outlined.VisibilityOff) { on ->
            c.appScope.launch { c.settings.update { it.copy(hideScreenshots = on) } }
        }
        GroupSwitch(stringResource(R.string.hide_recents), stringResource(R.string.hide_recents_subtitle), checked = settings.hideRecents, icon = Icons.Outlined.Layers) { on ->
            c.appScope.launch { c.settings.update { it.copy(hideRecents = on) } }
        }
    }
}
