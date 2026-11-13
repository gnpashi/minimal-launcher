package com.minimal.launcher.agent

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.minimal.launcher.ChatMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob

/**
 * One conversation for the whole app, so the home screen and the assist overlay show the same
 * chat, and a reply keeps streaming after the overlay closes.
 */
object ChatStore {
    val chat = mutableStateListOf<ChatMessage>()
    var busy by mutableStateOf(false)
    var conversationId: String? = null
    var job: Job? = null
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}
