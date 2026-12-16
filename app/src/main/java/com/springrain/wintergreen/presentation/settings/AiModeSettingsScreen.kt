package com.springrain.wintergreen.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.springrain.wintergreen.di.AppContainer
import com.springrain.wintergreen.domain.model.AiModeConfig
import com.springrain.wintergreen.domain.model.EngineKind
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.relativeTime
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class AiModeViewModel(private val c: AppContainer) : ViewModel() {
    val configs = c.memory.configs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val logs = c.memory.scheduleLogs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun activate(cfg: AiModeConfig) = viewModelScope.launch { c.memory.activate(cfg.id); c.sound.chime() }
    fun save(cfg: AiModeConfig) = viewModelScope.launch { c.memory.upsertConfig(cfg) }
    fun restore() = viewModelScope.launch { c.memory.restorePresets() }
}

@Composable
fun AiModeSettingsScreen(nav: AppNavigator) {
    val vm = appViewModel { AiModeViewModel(it) }
    val configs by vm.configs.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<AiModeConfig?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = Palette.Cream,
        topBar = {
            Column {
                TopAppBar(title = { Text("AI 互動模式") },
                    navigationIcon = { IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                    actions = { IconButton({ confirmRestore = true }) { Icon(Icons.Outlined.RestartAlt, "還原預設模式") } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Palette.Cream))
                TabRow(tab, containerColor = Palette.Cream) {
                    Tab(tab == 0, { tab = 0 }, text = { Text("模式") })
                    Tab(tab == 1, { tab = 1 }, text = { Text("自主排程紀錄") })
                }
            }
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (tab == 0) {
                items(configs, key = { it.id }) { cfg ->
                    Section(cfg.name) {
                        Text(cfg.description, style = MaterialTheme.typography.bodySmall, color = Palette.Wood)
                        Text("風格溫度 %.1f・主動性 %d%%・記憶權重 %d%%".format(cfg.temperature, (cfg.proactivity * 100).roundToInt(), (cfg.memoryWeight * 100).roundToInt()),
                            style = MaterialTheme.typography.labelMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (cfg.isActive) {
                                Icon(Icons.Filled.CheckCircle, null, tint = Palette.Bamboo)
                                Text(" 使用中", color = Palette.Bamboo, modifier = Modifier.weight(1f))
                            } else {
                                Button({ vm.activate(cfg) }, colors = ButtonDefaults.buttonColors(containerColor = Palette.Lake)) { Text("啟用") }
                                Spacer(Modifier.weight(1f))
                            }
                            TextButton({ editing = cfg }) { Text("編輯") }
                        }
                    }
                }
                item { Text("溫度會轉為提示詞中的「風格自由度」描述交由後端處理；主動性影響自主排程的觸發機率；記憶權重決定送入多少長期記憶。", style = MaterialTheme.typography.labelSmall, color = Palette.Wood) }
            } else {
                if (logs.isEmpty()) item { Text("尚無自主排程紀錄。", color = Palette.Wood) }
                items(logs, key = { it.id }) { log ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Palette.Parchment).padding(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("${if (log.actorId == "rainne") "霖蘅" else "冬青"}・${log.action}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                            Text("${relativeTime(log.createdAt)}・${if (log.engine == EngineKind.REMOTE) "Claude 後端" else "本地引擎"}",
                                style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
                        }
                        Text(if (log.success) "成功" else "略過", color = if (log.success) Palette.Bamboo else Palette.Danger, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }

    editing?.let { cfg -> ModeEditor(cfg, onDismiss = { editing = null }) { vm.save(it); editing = null } }
    if (confirmRestore) AlertDialog({ confirmRestore = false }, title = { Text("還原預設模式") },
        text = { Text("6 種內建模式的提示詞與參數會恢復為原廠設定。") },
        confirmButton = { TextButton({ vm.restore(); confirmRestore = false }) { Text("還原") } },
        dismissButton = { TextButton({ confirmRestore = false }) { Text("取消") } })
}

@Composable
private fun ModeEditor(cfg: AiModeConfig, onDismiss: () -> Unit, onSave: (AiModeConfig) -> Unit) {
    var d by remember(cfg.id) { mutableStateOf(cfg) }
    ModalBottomSheet(onDismiss, containerColor = Palette.Cream, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("編輯：${cfg.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            OutlinedTextField(d.name, { d = d.copy(name = it) }, Modifier.fillMaxWidth(), label = { Text("名稱") }, singleLine = true)
            OutlinedTextField(d.description, { d = d.copy(description = it) }, Modifier.fillMaxWidth(), label = { Text("說明") })
            OutlinedTextField(d.systemPrompt, { d = d.copy(systemPrompt = it) }, Modifier.fillMaxWidth().heightIn(min = 180.dp), label = { Text("模式提示詞（疊加在人設與世界觀之上）") })
            Text("風格溫度 %.1f".format(d.temperature))
            Slider(d.temperature, { d = d.copy(temperature = (it * 10).roundToInt() / 10f) }, valueRange = 0f..1f)
            Text("主動性 ${(d.proactivity * 100).roundToInt()}%")
            Slider(d.proactivity, { d = d.copy(proactivity = it) })
            Text("記憶權重 ${(d.memoryWeight * 100).roundToInt()}%")
            Slider(d.memoryWeight, { d = d.copy(memoryWeight = it) })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onDismiss, Modifier.weight(1f)) { Text("取消") }
                Button({ onSave(d) }, Modifier.weight(1f), enabled = d.name.isNotBlank()) { Text("儲存") }
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}
