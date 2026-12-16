package com.springrain.wintergreen.presentation.messages

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.springrain.wintergreen.di.AppContainer
import com.springrain.wintergreen.domain.model.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(private val c: AppContainer) : ViewModel() {
    private val identity = c.settings.settings.map { it.identity }.distinctUntilChanged()
    val me = identity.map { it.userId }.stateIn(viewModelScope, SharingStarted.Eagerly, "everley")
    val users = c.users.observeUsers().stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val messages = identity.flatMapLatest { c.messages.messages(it.userId) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val typing = c.orchestrator.typing
    val signal = c.orchestrator.signal
    val mode = c.settings.settings.map { it.mode }.stateIn(viewModelScope, SharingStarted.Eagerly, AppMode.LOCAL)
    val notes = c.messages.notes().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val calls = c.messages.calls().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recorder = VoiceRecorder(c.appContext)
    val player = VoicePlayer(c.appContext, viewModelScope)

    val replyTo = MutableStateFlow<DirectMessage?>(null)
    val editing = MutableStateFlow<DirectMessage?>(null)
    val searchQuery = MutableStateFlow("")

    fun markRead() = viewModelScope.launch { c.messages.markRead(me.value) }

    private suspend fun counterpart() = c.settings.current().identity.counterpart.userId

    private fun afterSend(id: Long) {
        c.sound.send()
        c.scope.launch { c.orchestrator.onUserMessage(id) }
    }

    fun sendText(text: String) = viewModelScope.launch {
        val t = text.trim()
        if (t.isEmpty()) return@launch
        editing.value?.let { e ->
            c.messages.edit(e.id, t)
            editing.value = null
            return@launch
        }
        val id = c.messages.send(me.value, counterpart(), MessageType.TEXT, t, replyToId = replyTo.value?.id)
        replyTo.value = null
        afterSend(id)
    }

    fun sendSticker(key: String) = viewModelScope.launch {
        val id = c.messages.send(me.value, counterpart(), MessageType.STICKER, "", stickerKey = key, replyToId = replyTo.value?.id)
        replyTo.value = null
        if (key == Stickers.SOS) c.sound.crystal()
        afterSend(id)
    }

    fun sendMedia(uris: List<Uri>) = viewModelScope.launch {
        uris.forEach { u ->
            val (path, type) = c.media.importFromPicker(u) ?: return@forEach
            val id = c.messages.send(me.value, counterpart(), if (type == MediaType.VIDEO) MessageType.VIDEO else MessageType.IMAGE, "", mediaUri = path)
            c.sound.shutter()
            afterSend(id)
        }
    }

    fun startRecording(): Boolean = recorder.start(c.media.newVoiceFile(), viewModelScope)

    fun stopRecording(send: Boolean) = viewModelScope.launch {
        if (!send) { recorder.cancel(); return@launch }
        val r = recorder.stop() ?: return@launch
        val id = c.messages.send(me.value, counterpart(), MessageType.VOICE, "", mediaUri = Uri.fromFile(r.file).toString(),
            durationMs = r.durationMs, waveform = r.waveform, replyToId = replyTo.value?.id)
        replyTo.value = null
        afterSend(id)
    }

    fun react(m: DirectMessage, emoji: String?) = viewModelScope.launch {
        val mine = m.reactions.firstOrNull { it.userId == me.value }?.emoji
        c.messages.react(m.id, me.value, if (mine == emoji) null else emoji)
        c.sound.pop()
    }

    fun togglePin(m: DirectMessage) = viewModelScope.launch { c.messages.togglePin(m.id) }
    fun recall(m: DirectMessage) = viewModelScope.launch { c.messages.recall(m.id); c.media.deleteIfOwned(m.mediaUri) }
    fun deleteForever(m: DirectMessage) = viewModelScope.launch { c.messages.deleteForever(m.id); c.media.deleteIfOwned(m.mediaUri) }
    fun crystal() = c.sound.crystal()
    fun switchToLocal() = viewModelScope.launch { c.orchestrator.switchMode(AppMode.LOCAL) }
    fun dismissSignal() = c.orchestrator.dismissSignal()

    fun setNote(text: String) = viewModelScope.launch { if (text.isBlank()) c.messages.clearNote(me.value) else c.messages.setNote(me.value, text) }

    override fun onCleared() {
        player.stop()
        recorder.cancel()
    }
}
