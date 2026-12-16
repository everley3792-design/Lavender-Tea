package com.springrain.wintergreen.presentation.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.springrain.wintergreen.di.AppContainer
import com.springrain.wintergreen.domain.engine.EngineResult
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.domain.repository.SyncResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(private val c: AppContainer) : ViewModel() {
    val settings: StateFlow<AppSettings?> = c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val users = c.users.observeUsers().stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val logs = c.memory.scheduleLogs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 一次性提示訊息（Snackbar）。 */
    val toast = MutableStateFlow<String?>(null)
    val busy = MutableStateFlow(false)

    fun update(transform: (AppSettings) -> AppSettings) = viewModelScope.launch { c.settings.update(transform) }

    fun setIdentity(i: Identity) = viewModelScope.launch {
        c.orchestrator.switchIdentity(i); c.sound.crystal()
        c.callManager.stopListening(); c.callManager.startListening()
    }
    fun setMode(m: AppMode) = viewModelScope.launch { c.orchestrator.switchMode(m); c.sound.tap() }
    fun previewSound() = c.sound.chime()

    private fun work(block: suspend () -> String) = viewModelScope.launch {
        busy.value = true
        toast.value = runCatching { block() }.getOrElse { "發生錯誤：${it.message ?: it.javaClass.simpleName}" }
        busy.value = false
    }

    fun testBackend() = work {
        when (val r = c.remoteEngine.health()) {
            is EngineResult.Success -> if (r.value.ok) "帷幕訊號穩定：後端已連線（模型 ${r.value.model ?: "未回報"}）" else "後端已連線，但伺服器尚未設定 ANTHROPIC_API_KEY"
            is EngineResult.Unavailable -> "世界帷幕訊號微弱（後端未連線）：${r.reason}"
        }
    }

    fun runAutonomousNow() = work {
        val o = c.orchestrator.runAutonomous(force = true)
        o.message
    }

    fun reconnectSignaling() = viewModelScope.launch {
        c.callManager.stopListening(); c.callManager.startListening()
        toast.value = if (settings.value?.signalingUrl.isNullOrBlank()) "尚未設定訊號伺服器，通話將顯示未連接狀態" else "已重新連線訊號伺服器"
    }

    fun syncPush() = work { c.sync.push().text() }
    fun syncPull() = work { c.sync.pull().text() }
    private fun SyncResult.text() = when (this) {
        is SyncResult.Ok -> message
        is SyncResult.NotConfigured -> message
        is SyncResult.Failed -> "同步失敗：$message"
    }

    fun exportBackup(uri: Uri) = work {
        val json = c.backup.exportAll()
        withContext(Dispatchers.IO) { c.appContext.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) } ?: error("無法寫入檔案") }
        "已匯出完整備份（${json.length / 1024} KB）"
    }

    fun importBackup(uri: Uri) = work {
        val json = withContext(Dispatchers.IO) { c.appContext.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: error("無法讀取檔案") }
        c.backup.importAll(json)
        "已還原備份，所有貼文、訊息與記憶已載入"
    }
}
