package com.vknxworks.askctrl.ui.chats

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.container
import com.vknxworks.askctrl.ui.components.ConfirmDialog
import com.vknxworks.askctrl.ui.components.MessageView
import com.vknxworks.askctrl.ui.components.toast
import com.vknxworks.askctrl.ui.theme.CtrlColors
import kotlinx.coroutines.launch

/** Instead of the list, on Chats and on Projects, while the phone doesn't give their key: never "nothing here yet". */
@Composable
fun StoreLocked(title: Int = R.string.store_locked, body: Int = R.string.store_locked_body) {
    val ctx = LocalContext.current
    val c = ctx.container
    val mayStart by c.store.mayStartEmpty.collectAsStateWithLifecycle()
    var starting by remember { mutableStateOf(false) }
    if (starting) {
        ConfirmDialog(stringResource(R.string.start_empty_title), stringResource(R.string.start_empty_body), stringResource(R.string.start_empty), onDismiss = { starting = false }) {
            starting = false
            c.appScope.launch { if (!c.store.startEmpty()) ctx.toast(R.string.start_empty_failed) }
        }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        MessageView(
            Icons.Outlined.Lock, stringResource(title), stringResource(body), Modifier.padding(top = 40.dp),
            actionLabel = stringResource(R.string.unreadable_try), onAction = { c.store.retry() },
        )
        if (mayStart) TextButton(onClick = { starting = true }) { Text(stringResource(R.string.start_empty), color = CtrlColors.Muted) }
    }
}
