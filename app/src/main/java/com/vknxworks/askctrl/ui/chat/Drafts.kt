package com.vknxworks.askctrl.ui.chat

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import com.vknxworks.askctrl.data.core.Attachment
import com.vknxworks.askctrl.data.core.Conversation

/**
 * What a chat screen holds that isn't saved yet: a new chat before its first message, what you're typing and the
 * files you attached. Kept while the screen is on the back stack (also when you step into Settings to add a key)
 * and dropped, with unsent attachments, when it's closed.
 */
class ChatDraft(conv: Conversation?) {
    val conv = mutableStateOf(conv)
    val text = mutableStateOf("")
    val pending = mutableStateListOf<Attachment>()
    var sharedTaken = false

    /** Made while the settings couldn't be read: its provider and model aren't the ones you chose. */
    var withoutSettings = false
}

object Drafts {
    private val map = HashMap<String, ChatDraft>()

    /** [withoutSettings]: looked at before [make] reads the settings. */
    fun get(id: String, withoutSettings: Boolean, make: () -> Conversation?): ChatDraft =
        map.getOrPut(id) { ChatDraft(make()).also { it.withoutSettings = withoutSettings } }

    fun remove(id: String): ChatDraft? = map.remove(id)
}
