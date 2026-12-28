package com.vknxworks.askctrl.ui.settings

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.vknxworks.askctrl.BuildConfig
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.container
import com.vknxworks.askctrl.data.settings.BackupFormatException
import com.vknxworks.askctrl.data.settings.ChosenFile
import com.vknxworks.askctrl.data.settings.SettingsExport
import com.vknxworks.askctrl.data.settings.SettingsBackups
import com.vknxworks.askctrl.ui.components.CtrlAlertDialog
import com.vknxworks.askctrl.ui.components.Group
import com.vknxworks.askctrl.ui.components.GroupRow
import com.vknxworks.askctrl.ui.lock.AppLock
import com.vknxworks.askctrl.ui.theme.CtrlColors
import com.vknxworks.askctrl.ui.theme.PulseAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * Backup and restore of AskCtrl's settings and projects as a JSON file in a place you pick (the same format as
 * AskCtrl for Linux). The file never holds an API key, a chat or the app lock; restoring one says what it replaces
 * and asks first, and privacy settings only get stricter.
 */
@Composable
fun BackupGroup() {
    val context = LocalContext.current
    val c = context.container
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<SettingsExport?>(null) }

    fun toast(id: Int) = Toast.makeText(context, id, Toast.LENGTH_LONG).show()

    /** Neither saves nor replaces settings that can't be read now. */
    fun readable() = c.settings.real.value.also { if (!it) toast(R.string.settings_unreadable) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        // Nothing to write: the file page made an empty file for it.
        fun nothing() = c.appScope.launch(Dispatchers.IO) { ChosenFile.deleteIfEmpty(context.applicationContext.contentResolver, uri) }
        if (!readable()) {
            nothing()
            return@rememberLauncherForActivityResult
        }
        // Asked again: they may have been closed since the file was picked. A backup without them would look whole.
        val projects = c.store.projectsForBackup()
        if (projects == null) {
            nothing()
            return@rememberLauncherForActivityResult toast(R.string.backup_projects_locked)
        }
        val part = c.store.unopened.value > 0
        val text = SettingsBackups.export(c.settings.settings.value, PulseAccent.enabled, PulseAccent.reduceTransparency, projects, BuildConfig.VERSION_NAME, OffsetDateTime.now().toString())
        val app = context.applicationContext
        // In the app's scope, so leaving Settings right after picking the file doesn't cut the file short.
        c.appScope.launch {
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    ChosenFile.write(app.contentResolver, uri) { it.write(text.toByteArray(Charsets.UTF_8)) }
                }
            }.isSuccess
            withContext(Dispatchers.Main) {
                Toast.makeText(app, if (!ok) R.string.backup_save_failed else if (part) R.string.backup_saved_part else R.string.backup_saved, Toast.LENGTH_LONG).show()
            }
        }
    }

    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                val text = withContext(Dispatchers.IO) { readSmall(context, uri) } ?: throw BackupFormatException(newer = false)
                SettingsBackups.parse(text)
            }
            result.onSuccess { pending = it }.onFailure { e ->
                toast(if (e is BackupFormatException && e.newer) R.string.backup_too_new else R.string.backup_not_valid)
            }
        }
    }

    Group(stringResource(R.string.backup_title), footer = stringResource(R.string.backup_footer)) {
        GroupRow(
            stringResource(R.string.backup_save),
            stringResource(R.string.backup_save_sub),
            icon = Icons.Outlined.FileDownload,
            onClick = { if (readable()) if (c.store.projectsForBackup() == null) toast(R.string.backup_projects_locked) else { AppLock.expectReturn(); save.launch("askctrl-backup-${LocalDate.now()}.json") } },
        )
        GroupRow(
            stringResource(R.string.backup_restore),
            stringResource(R.string.backup_restore_sub),
            icon = Icons.Outlined.FileUpload,
            onClick = { if (readable()) { AppLock.expectReturn(); open.launch(arrayOf("application/json", "text/*", "application/octet-stream")) } },
        )
    }

    pending?.let { b ->
        CtrlAlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.backup_restore_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.backup_restore_body, b.created?.take(10) ?: "?", b.projects.size, c.store.projects.value.size), Modifier.verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    val app = context.applicationContext
                    // In the app's scope, so leaving Settings straight away doesn't stop the import halfway.
                    c.appScope.launch {
                        val before = c.store.projectsForBackup()
                        if (before == null || !c.store.replaceProjects(b.projects)) {
                            withContext(Dispatchers.Main) { Toast.makeText(app, R.string.store_locked_projects, Toast.LENGTH_LONG).show() }
                            return@launch
                        }
                        if (!c.settings.update(quiet = true) { SettingsBackups.apply(b.settings, it) }) {
                            // All or nothing: the projects you had come back.
                            c.store.replaceProjects(before)
                            withContext(Dispatchers.Main) { Toast.makeText(app, R.string.settings_not_saved, Toast.LENGTH_LONG).show() }
                            return@launch
                        }
                        withContext(Dispatchers.Main) {
                            b.settings.wallpaperColour?.let { PulseAccent.set(it) }
                            b.settings.reduceTransparency?.let { PulseAccent.changeReduceTransparency(it) }
                        }
                        withContext(Dispatchers.Main) { Toast.makeText(app, R.string.backup_restored, Toast.LENGTH_LONG).show() }
                    }
                }) { Text(stringResource(R.string.backup_restore_confirm)) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) } },
        )
    }
}

private fun readSmall(context: Context, uri: Uri): String? =
    context.contentResolver.openInputStream(uri)?.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > SettingsBackups.MAX_BYTES) return@use null
        }
        out.toString(Charsets.UTF_8.name())
    }
