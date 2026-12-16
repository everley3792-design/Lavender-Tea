package com.springrain.wintergreen.presentation.memory

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.springrain.wintergreen.di.AppContainer
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.ParchmentCard
import com.springrain.wintergreen.presentation.components.EmptyState
import com.springrain.wintergreen.presentation.components.relativeTime
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MemoryViewModel(private val c: AppContainer) : ViewModel() {
    val query = MutableStateFlow("")
    val category = MutableStateFlow<MemoryCategory?>(null)
    val toast = MutableStateFlow<String?>(null)
    val busy = MutableStateFlow(false)
    val memories = combine(c.memory.memories(), query, category) { list, q, cat ->
        list.filter { m ->
            (cat == null || m.category == cat) &&
                (q.isBlank() || m.title.contains(q, true) || m.content.contains(q, true))
        }.sortedWith(compareByDescending<Memory> { it.isPinned }.thenByDescending { it.priority }.thenByDescending { it.updatedAt })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun save(m: Memory) = viewModelScope.launch { c.memory.upsert(m.copy(updatedAt = System.currentTimeMillis())) }
    fun delete(m: Memory) = viewModelScope.launch { c.memory.delete(m.id) }
    fun togglePin(m: Memory) = viewModelScope.launch { c.memory.setPinned(m.id, !m.isPinned) }
    fun clearAll() = viewModelScope.launch { c.memory.clear(); toast.value = "已清空所有長期記憶" }

    private fun work(block: suspend () -> String) = viewModelScope.launch {
        busy.value = true
        toast.value = runCatching { block() }.getOrElse { "發生錯誤：${it.message ?: it.javaClass.simpleName}" }
        busy.value = false
    }

    fun summarize() = work { c.orchestrator.summarizeRecent() }
    fun export(uri: Uri) = work {
        val json = c.backup.exportMemories()
        withContext(Dispatchers.IO) { c.appContext.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) } ?: error("無法寫入檔案") }
        "已匯出記憶 JSON"
    }
    fun import(uri: Uri, replace: Boolean) = work {
        val json = withContext(Dispatchers.IO) { c.appContext.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: error("無法讀取檔案") }
        "已匯入 ${c.backup.importMemories(json, replace)} 筆記憶"
    }
}

@Composable
fun MemoryScreen(nav: AppNavigator) {
    val vm = appViewModel { MemoryViewModel(it) }
    val list by vm.memories.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val cat by vm.category.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(toast) { toast?.let { snackbar.showSnackbar(it); vm.toast.value = null } }
    var editing by remember { mutableStateOf<Memory?>(null) }
    var menu by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var importReplace by remember { mutableStateOf(false) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::export) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { u -> vm.import(u, importReplace) } }

    Scaffold(
        containerColor = Palette.Cream,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton({
                val now = System.currentTimeMillis()
                editing = Memory(0, MemoryCategory.PINNED, "", "", FactType.CONFIRMED, false, 3, null, now, now, "manual")
            }, containerColor = Palette.Lake) { Icon(Icons.Filled.Add, "新增記憶", tint = Palette.Parchment) }
        },
        topBar = {
            TopAppBar(title = { Text("長期記憶") },
                navigationIcon = { IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = {
                    if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    IconButton({ vm.summarize() }, enabled = !busy) { Icon(Icons.Outlined.AutoAwesome, "立即摘要近期對話") }
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "更多") }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem({ Text("匯出 JSON") }, { menu = false; exporter.launch("spring-rain-memories.json") })
                            DropdownMenuItem({ Text("匯入 JSON（合併）") }, { menu = false; importReplace = false; importer.launch(arrayOf("application/json", "*/*")) })
                            DropdownMenuItem({ Text("匯入 JSON（取代全部）") }, { menu = false; importReplace = true; importer.launch(arrayOf("application/json", "*/*")) })
                            DropdownMenuItem({ Text("清空所有記憶", color = Palette.Danger) }, { menu = false; confirmClear = true })
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Palette.Cream))
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(query, { vm.query.value = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text("搜尋記憶") }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, singleLine = true)
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FilterChip(cat == null, { vm.category.value = null }, { Text("全部") }) }
                items(MemoryCategory.entries) { c -> FilterChip(cat == c, { vm.category.value = if (cat == c) null else c }, { Text(c.label) }) }
            }
            val l = list
            when {
                l == null -> Unit
                l.isEmpty() -> EmptyState("沒有符合的記憶", "新增一則，或在 AI 模式下讓對話自動摘要。")
                else -> LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(l, key = { it.id }) { m ->
                        ParchmentCard(Modifier.fillMaxWidth().clickable { editing = m }, stitched = m.isPinned) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(m.factType.tag, style = MaterialTheme.typography.labelSmall, color = when (m.factType) {
                                        FactType.CONFIRMED -> Palette.Bamboo; FactType.INFERRED -> Palette.Lake; FactType.UNKNOWN -> Palette.Earth
                                    })
                                    Text("・${m.category.label}・優先 ${m.priority}", style = MaterialTheme.typography.labelSmall, color = Palette.Wood, modifier = Modifier.weight(1f))
                                    IconButton({ vm.togglePin(m) }, Modifier.size(32.dp)) {
                                        Icon(if (m.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, if (m.isPinned) "取消置頂" else "置頂", tint = Palette.Lake)
                                    }
                                }
                                Text(m.title, fontWeight = FontWeight.Bold)
                                Text(m.content, style = MaterialTheme.typography.bodySmall, maxLines = 4)
                                Text("${relativeTime(m.updatedAt)}・來源：${m.source}", style = MaterialTheme.typography.labelSmall, color = Palette.Earth)
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { m -> MemoryEditor(m, onDismiss = { editing = null }, onDelete = { vm.delete(m); editing = null }) { vm.save(it); editing = null } }
    if (confirmClear) AlertDialog({ confirmClear = false }, title = { Text("清空所有記憶？") },
        text = { Text("這會刪除所有長期記憶（包含置頂）。建議先匯出 JSON 備份。") },
        confirmButton = { TextButton({ vm.clearAll(); confirmClear = false }) { Text("清空", color = Palette.Danger) } },
        dismissButton = { TextButton({ confirmClear = false }) { Text("取消") } })
}

@Composable
private fun MemoryEditor(m: Memory, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Memory) -> Unit) {
    var d by remember(m.id) { mutableStateOf(m) }
    ModalBottomSheet(onDismiss, containerColor = Palette.Cream, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (m.id == 0L) "新增記憶" else "編輯記憶", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            OutlinedTextField(d.title, { d = d.copy(title = it) }, Modifier.fillMaxWidth(), label = { Text("標題") }, singleLine = true)
            OutlinedTextField(d.content, { d = d.copy(content = it) }, Modifier.fillMaxWidth().heightIn(min = 120.dp), label = { Text("內容") })
            Text("事實類型", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FactType.entries.forEach { f -> FilterChip(d.factType == f, { d = d.copy(factType = f) }, { Text(f.label) }) }
            }
            Text("分類", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(MemoryCategory.entries) { c -> FilterChip(d.category == c, { d = d.copy(category = c) }, { Text(c.label) }) }
            }
            Text("優先度 ${d.priority}（1–5）", style = MaterialTheme.typography.labelLarge)
            Slider(d.priority.toFloat(), { d = d.copy(priority = it.toInt().coerceIn(1, 5)) }, valueRange = 1f..5f, steps = 3)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(d.isPinned, { d = d.copy(isPinned = it) }); Text("置頂（每次對話都會帶入）")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (m.id != 0L) OutlinedButton(onDelete, Modifier.weight(1f)) { Text("刪除", color = Palette.Danger) }
                Button({ onSave(d) }, Modifier.weight(1f), enabled = d.title.isNotBlank() && d.content.isNotBlank()) { Text("儲存") }
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}
