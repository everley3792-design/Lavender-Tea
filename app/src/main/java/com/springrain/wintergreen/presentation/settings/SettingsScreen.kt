package com.springrain.wintergreen.presentation.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.*
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(nav: AppNavigator) {
    val vm = appViewModel { SettingsViewModel(it) }
    val s = vm.settings.collectAsStateWithLifecycle().value ?: return
    val toast by vm.toast.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(toast) { toast?.let { snackbar.showSnackbar(it); vm.toast.value = null } }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::exportBackup) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::importBackup) }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        vm.toast.value = if (ok) "已允許通知" else "未允許通知：背景時將不會跳出提醒"
    }
    var confirmImport by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Palette.Cream,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(title = { Text("設定") },
                navigationIcon = { IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = { if (busy) CircularProgressIndicator(Modifier.size(22.dp).padding(end = 4.dp), strokeWidth = 2.dp) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Palette.Cream))
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Section("身份與模式") {
                Text("目前操作身份", style = MaterialTheme.typography.labelLarge)
                SegmentedPill("冬青 Everley", "春霖 Rainne", s.identity == Identity.EVERLEY, Palette.Holly, Palette.Lake,
                    onLeft = { vm.setIdentity(Identity.EVERLEY) }, onRight = { vm.setIdentity(Identity.RAINNE) }, modifier = Modifier.fillMaxWidth())
                Text("互動模式", style = MaterialTheme.typography.labelLarge)
                SegmentedPill("本地手帳模式", "AI 互動模式", s.mode == AppMode.LOCAL, Palette.Wood, Palette.Lavender,
                    onLeft = { vm.setMode(AppMode.LOCAL) }, onRight = { vm.setMode(AppMode.AI) }, modifier = Modifier.fillMaxWidth())
                Text("兩種模式共用同一個資料庫，切換不會遺失任何貼文、訊息或記憶。", style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
                Toggle("本地模式自動回覆", "依關鍵字規則（胃痛、蛤蜊湯、下雨、Momo…）由對方回應", s.offlineAutoReply) { v -> vm.update { it.copy(offlineAutoReply = v) } }
                NavRow("AI 互動模式設定（6 種模式、提示詞、溫度）") { nav.aiSettings() }
                NavRow("長期記憶管理") { nav.memory() }
            }

            Section("聲音與氛圍") {
                Toggle("介面音效", "點擊、送出、按讚、拉長石等音效", s.soundEnabled) { v -> vm.update { it.copy(soundEnabled = v) } }
                Labeled("音效音量 ${(s.soundVolume * 100).roundToInt()}%") {
                    Slider(s.soundVolume, { v -> vm.update { it.copy(soundVolume = v) } }, onValueChangeFinished = vm::previewSound, enabled = s.soundEnabled)
                }
                Text("背景氛圍音", style = MaterialTheme.typography.labelLarge)
                AmbientSound.entries.forEach { a ->
                    Row(Modifier.fillMaxWidth().clickable { vm.update { it.copy(ambient = a) } }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(s.ambient == a, { vm.update { it.copy(ambient = a) } })
                        Text(a.label)
                    }
                }
                Labeled("氛圍音量 ${(s.ambientVolume * 100).roundToInt()}%") {
                    Slider(s.ambientVolume, { v -> vm.update { it.copy(ambientVolume = v) } }, enabled = s.ambient != AmbientSound.NONE)
                }
                DuoOutlinedButton("一鍵全部靜音", { vm.update { it.copy(soundEnabled = false, ambient = AmbientSound.NONE) } }, compact = true)
                Text("按讚粒子", style = MaterialTheme.typography.labelLarge)
                HeartParticle.entries.forEach { p ->
                    Row(Modifier.fillMaxWidth().clickable { vm.update { it.copy(heartParticle = p) } }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(s.heartParticle == p, { vm.update { it.copy(heartParticle = p) } })
                        Text(p.label)
                    }
                }
            }

            Section("自主社群互動（AI 模式）") {
                Toggle("啟用自主互動", "WorkManager 每 30 分鐘評估一次，由對方主動發文、留言或私訊", s.autonomousEnabled) { v -> vm.update { it.copy(autonomousEnabled = v) } }
                Labeled("每日上限 ${s.dailyLimit} 次") {
                    Slider(s.dailyLimit.toFloat(), { v -> vm.update { it.copy(dailyLimit = v.roundToInt()) } }, valueRange = 1f..20f, steps = 18)
                }
                Labeled("冷卻時間 ${s.cooldownMinutes} 分鐘") {
                    Slider(s.cooldownMinutes.toFloat(), { v -> vm.update { it.copy(cooldownMinutes = (v / 15).roundToInt() * 15) } }, valueRange = 15f..360f)
                }
                Labeled("免打擾時段 %02d:00 – %02d:00（台北時間）".format(s.quietStartHour, s.quietEndHour)) {
                    RangeSlider(s.quietStartHour.toFloat()..s.quietEndHour.toFloat(), { r ->
                        vm.update { it.copy(quietStartHour = r.start.roundToInt(), quietEndHour = r.endInclusive.roundToInt()) }
                    }, valueRange = 0f..23f, steps = 22)
                }
                DuoButton("立即觸發一次自主行為", { vm.runAutonomousNow() }, enabled = !busy, color = Palette.Lake)
                Text("立即觸發會略過機率、冷卻與免打擾判斷；本地模式下使用離線劇本。", style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
            }

            Section("Claude 後端代理") {
                Text("API Key 只存在你部署的後端伺服器，App 內只保存後端網址與 App 存取權杖。", style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
                SettingField("後端網址（例：https://your-proxy.example.com）", s.backendUrl) { v -> vm.update { it.copy(backendUrl = v.trim()) } }
                SettingField("App 存取權杖（APP_CLIENT_TOKEN）", s.backendToken, secret = true) { v -> vm.update { it.copy(backendToken = v.trim()) } }
                DuoOutlinedButton("測試後端連線", { vm.testBackend() }, enabled = !busy, compact = true)
            }

            Section("靈脈語音通話（WebRTC）") {
                SettingField("訊號伺服器 WebSocket（例：wss://your-proxy.example.com/signal）", s.signalingUrl) { v -> vm.update { it.copy(signalingUrl = v.trim()) } }
                SettingField("STUN", s.stunUrl) { v -> vm.update { it.copy(stunUrl = v.trim()) } }
                SettingField("TURN（選填，例：turn:turn.example.com:3478）", s.turnUrl) { v -> vm.update { it.copy(turnUrl = v.trim()) } }
                SettingField("TURN 帳號", s.turnUsername) { v -> vm.update { it.copy(turnUsername = v.trim()) } }
                SettingField("TURN 密碼", s.turnPassword, secret = true) { v -> vm.update { it.copy(turnPassword = v) } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DuoOutlinedButton("重新連線", { vm.reconnectSignaling() }, compact = true)
                    DuoOutlinedButton("本地離線語音測試", { nav.call("test") }, compact = true)
                }
            }

            Section("雲端同步（選配：Supabase）") {
                Toggle("啟用雲端同步", "未啟用時 App 完全離線運作", s.cloudSyncEnabled) { v -> vm.update { it.copy(cloudSyncEnabled = v) } }
                SettingField("Supabase Project URL", s.supabaseUrl) { v -> vm.update { it.copy(supabaseUrl = v.trim()) } }
                SettingField("Supabase anon key", s.supabaseAnonKey, secret = true) { v -> vm.update { it.copy(supabaseAnonKey = v.trim()) } }
                SettingField("同步空間 ID（兩台裝置填相同值）", s.syncSpaceId) { v -> vm.update { it.copy(syncSpaceId = v.trim()) } }
                if (s.lastSyncAt > 0) Text("上次同步：${relativeTime(s.lastSyncAt)}", style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DuoOutlinedButton("上傳到雲端", { vm.syncPush() }, enabled = !busy, compact = true)
                    DuoOutlinedButton("從雲端還原", { vm.syncPull() }, enabled = !busy, compact = true)
                }
            }

            Section("備份與通知") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DuoOutlinedButton("匯出完整備份", { exportLauncher.launch("spring-rain-backup-${System.currentTimeMillis() / 1000}.json") }, enabled = !busy, compact = true)
                    DuoOutlinedButton("匯入備份", { confirmImport = true }, enabled = !busy, compact = true)
                }
                if (Build.VERSION.SDK_INT >= 33) DuoOutlinedButton("允許通知", { notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS) }, compact = true)
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (confirmImport) AlertDialog(
        onDismissRequest = { confirmImport = false },
        title = { Text("匯入備份") },
        text = { Text("匯入會以備份檔內容取代目前所有資料（貼文、訊息、記憶、設定模式）。確定要繼續嗎？") },
        confirmButton = { TextButton({ confirmImport = false; importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("選擇檔案") } },
        dismissButton = { TextButton({ confirmImport = false }) { Text("取消") } }
    )
}

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    ParchmentCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Palette.WoodDeep)
            StitchDivider()
            content()
        }
    }
}

@Composable
fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
        }
        Switch(checked, onChange)
    }
}

@Composable
private fun Labeled(label: String, content: @Composable () -> Unit) {
    Column { Text(label, style = MaterialTheme.typography.labelLarge); content() }
}

@Composable
private fun NavRow(label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.Wood)
    }
}

/** 文字欄位：輸入狀態保留在畫面內（避免 DataStore 回寫造成游標跳動），每次變更同步寫入設定。 */
@Composable
fun SettingField(label: String, value: String, secret: Boolean = false, onCommit: (String) -> Unit) {
    var text by remember(label) { mutableStateOf(value) }
    OutlinedTextField(
        text, { text = it; onCommit(it) }, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else KeyboardType.Uri)
    )
}
