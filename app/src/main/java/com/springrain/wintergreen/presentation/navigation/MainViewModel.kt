package com.springrain.wintergreen.presentation.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.springrain.wintergreen.di.AppContainer
import com.springrain.wintergreen.domain.model.AppMode
import com.springrain.wintergreen.domain.model.AppSettings
import com.springrain.wintergreen.domain.model.Identity
import com.springrain.wintergreen.domain.model.UserProfile
import com.springrain.wintergreen.domain.usecase.VeilSignal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/** 全 App 共用狀態：目前身份、模式、角色資料、未讀數、帷幕訊號。 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(private val c: AppContainer) : ViewModel() {

    val settings: StateFlow<AppSettings?> = c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val users: StateFlow<Map<String, UserProfile>> = c.users.observeUsers().stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val identity = c.settings.settings.map { it.identity }.distinctUntilChanged()

    val unreadMessages: StateFlow<Int> = identity.flatMapLatest { c.messages.unreadCount(it.userId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val unreadActivity: StateFlow<Int> = identity.flatMapLatest { c.social.unreadActivityCount(it.userId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val signal: StateFlow<VeilSignal> = c.orchestrator.signal
    val callState = c.callManager.state

    fun setIdentity(identity: Identity) = viewModelScope.launch {
        c.sound.crystal()
        c.orchestrator.switchIdentity(identity)
        c.callManager.stopListening()
        c.callManager.startListening()
    }

    fun setMode(mode: AppMode) = viewModelScope.launch {
        c.sound.tap()
        c.orchestrator.switchMode(mode)
    }

    fun dismissSignal() = c.orchestrator.dismissSignal()

    fun onForeground() = c.callManager.startListening()
    fun onBackground() = c.callManager.stopListening()
}
