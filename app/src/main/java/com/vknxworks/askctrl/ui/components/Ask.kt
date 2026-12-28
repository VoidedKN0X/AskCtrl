package com.vknxworks.askctrl.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.data.settings.AppSettings
import com.vknxworks.askctrl.data.store.Providers
import com.vknxworks.askctrl.ui.lock.AppLock
import com.vknxworks.askctrl.ui.theme.CtrlColors
import java.util.Locale

/** One row of a menu sheet (the series has no dropdown menus). */
class MenuItem(val label: String, val icon: ImageVector? = null, val destructive: Boolean = false, val subtitle: String? = null, val onClick: () -> Unit)

/** A menu as a bottom sheet of rows; picking one closes it first. */
@Composable
fun MenuSheet(title: String?, items: List<MenuItem>, onDismiss: () -> Unit) {
    CtrlBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 12.dp).verticalScroll(rememberScrollState())) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            for (it in items) {
                GroupRow(
                    it.label,
                    it.subtitle,
                    icon = it.icon,
                    iconTint = if (it.destructive) CtrlColors.Error else CtrlColors.Text,
                    titleColor = if (it.destructive) CtrlColors.Error else CtrlColors.Text,
                    onClick = {
                        onDismiss()
                        it.onClick()
                    },
                )
            }
        }
    }
}

/** Asks for a line of text (a title, a model id, an address). */
@Composable
fun TextPromptDialog(
    title: String,
    body: String? = null,
    initial: String = "",
    placeholder: String? = null,
    confirm: String,
    keyboard: KeyboardType = KeyboardType.Text,
    maxLength: Int = 200,
    /** Why what was typed isn't accepted, under the field. */
    error: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    CtrlAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (body != null) {
                    Text(body, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                }
                CtrlTextField(
                    value = text,
                    onValueChange = { text = it.take(maxLength) },
                    singleLine = true,
                    placeholder = placeholder?.let { p -> { Text(p) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboard,
                        capitalization = if (keyboard == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
                        autoCorrectEnabled = keyboard == KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) Text(error, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Error, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(text.trim()) }, enabled = text.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) } },
    )
}

/** "1 chat" / "2 chats": the one/other pair of strings AskCtrl for Linux uses (in French 0 is singular too). */
fun Context.plural(@StringRes one: Int, @StringRes other: Int, n: Long): String {
    val single = n == 1L || (n == 0L && Locale.getDefault().language == "fr")
    return getString(if (single) one else other, n.toInt())
}

@Composable
fun plural(@StringRes one: Int, @StringRes other: Int, n: Long): String = LocalContext.current.plural(one, other, n)

/** The provider's name; its internal ID means nothing to you when it isn't in the settings (any more, or while they can't be read). */
@Composable
fun providerName(s: AppSettings, id: String): String = Providers.get(s, id)?.name ?: stringResource(R.string.own_server)

fun Context.toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

fun Context.toast(@StringRes id: Int) = Toast.makeText(this, id, Toast.LENGTH_SHORT).show()

/** Opens a web page in the browser (a short trip for the app lock). */
fun Context.openUrl(url: String) {
    try {
        AppLock.expectReturn()
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
    }
}

/** Puts [text] on the clipboard (Android shows that it was copied). */
fun Context.copyText(text: String) {
    val cm = getSystemService(android.content.ClipboardManager::class.java)
    cm?.setPrimaryClip(android.content.ClipData.newPlainText("AskCtrl", text).apply { description.extras = android.os.PersistableBundle().apply { putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true) } })
}

/** Muted colour for small captions. */
val CaptionColor: Color @Composable get() = CtrlColors.Muted
