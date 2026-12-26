package com.vknxworks.askctrl.ui.components

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.vknxworks.askctrl.R
import kotlinx.coroutines.flow.SharedFlow

/** Says that a setting wasn't saved. */
@Composable
fun NotSavedNotice(notSaved: SharedFlow<Unit>) {
    val context = LocalContext.current
    LaunchedEffect(notSaved) { notSaved.collect { Toast.makeText(context, R.string.settings_not_saved, Toast.LENGTH_LONG).show() } }
}
