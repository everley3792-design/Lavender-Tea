package com.springrain.wintergreen.presentation.create

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.springrain.wintergreen.di.AppContainer
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.domain.repository.NewMedia
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.*
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class CreateKind(val label: String) { POST("貼文"), STORY("限時動態"), REEL("Reel") }

data class CreateState(
    val kind: CreateKind = CreateKind.POST,
    val media: List<NewMedia> = emptyList(),
    val caption: String = "",
    val location: String = "",
    val hashtags: String = "",
    val sticker: String = "",
    val bgColor: Long = 0xFF5B9A8B,
    val editingId: Long = -1L,
    val editingIsDraft: Boolean = false,
    val busy: Boolean = false
)

class CreateViewModel(private val c: AppContainer, kind: String, private val editId: Long) : ViewModel() {
    var state by mutableStateOf(CreateState(kind = CreateKind.entries.firstOrNull { it.name.equals(kind, true) } ?: CreateKind.POST))
        private set

    init {
        viewModelScope.launch {
            val s = c.settings.current()
            val me = c.users.getUser(s.identity.userId)
            state = state.copy(location = me?.realmLabel.orEmpty(), bgColor = if (s.identity == Identity.RAINNE) 0xFF5B9A8B else 0xFF2E4F4F)
            if (editId > 0) {
                val p = c.social.post(editId, s.identity.userId).first() ?: return@launch
                state = state.copy(
                    kind = CreateKind.POST, editingId = p.id, editingIsDraft = p.isDraft, caption = p.caption, location = p.locationTag,
                    hashtags = p.hashtags.joinToString(" ") { "#$it" },
                    media = p.media.map { NewMedia(it.uri, it.type, it.illustrationKey) }
                )
            }
        }
    }

    fun update(transform: (CreateState) -> CreateState) { state = transform(state) }

    fun addPicked(uris: List<android.net.Uri>) = viewModelScope.launch {
        state = state.copy(busy = true)
        val imported = uris.mapNotNull { c.media.importFromPicker(it) }.map { (u, t) -> NewMedia(u, t) }
        state = state.copy(busy = false, media = when (state.kind) {
            CreateKind.POST -> (state.media + imported).take(10)
            else -> imported.take(1)
        })
        if (imported.isNotEmpty()) c.sound.shutter()
    }

    fun addIllustration(key: String) {
        val m = NewMedia(null, MediaType.ILLUSTRATION, key)
        state = state.copy(media = if (state.kind == CreateKind.POST) (state.media + m).take(10) else listOf(m))
        c.sound.tap()
    }

    fun removeMedia(index: Int) { state = state.copy(media = state.media.filterIndexed { i, _ -> i != index }) }

    private fun tags() = Regex("#?([\\p{L}\\p{N}_]+)").findAll(state.hashtags).map { it.groupValues[1] }.distinct().take(10).toList()

    fun submit(asDraft: Boolean, done: () -> Unit) = viewModelScope.launch {
        val s = c.settings.current()
        val me = s.identity.userId
        val st = state
        state = st.copy(busy = true)
        when (st.kind) {
            CreateKind.POST -> {
                val media = st.media.ifEmpty { listOf(NewMedia(null, MediaType.ILLUSTRATION, if (s.identity == Identity.RAINNE) "oolong_tea" else "sketchbook")) }
                if (st.editingId > 0) {
                    c.social.updatePost(st.editingId, st.caption.trim(), st.location, tags(), media, asDraft)
                    if (st.editingIsDraft && !asDraft) launchReaction(TargetType.POST, st.editingId, st.caption)
                } else {
                    val id = c.social.createPost(me, st.caption.trim(), st.location, tags(), media, asDraft)
                    if (!asDraft) launchReaction(TargetType.POST, id, st.caption)
                }
            }
            CreateKind.STORY -> {
                val id = c.stories.createStory(me, st.media.firstOrNull() ?: NewMedia(null, MediaType.ILLUSTRATION, "rain_window"),
                    st.caption.trim(), st.sticker.ifBlank { null }, st.bgColor)
                launchReaction(TargetType.STORY, id, st.caption)
            }
            CreateKind.REEL -> {
                val m = st.media.firstOrNull()
                val id = c.stories.createReel(me, m?.uri?.takeIf { m.type == MediaType.VIDEO }, m?.illustrationKey ?: if (m?.type == MediaType.VIDEO) null else "rain_window",
                    st.caption.trim(), "原聲・${st.location}")
                launchReaction(TargetType.REEL, id, st.caption)
            }
        }
        c.sound.chime()
        state = state.copy(busy = false)
        done()
    }

    private fun launchReaction(kind: TargetType, id: Long, caption: String) {
        // 對方的反應在 App 範圍執行，離開發布頁也不會中斷
        c.scope.launch { c.orchestrator.onUserPublished(kind, id, caption) }
    }
}

private val storyColors = listOf(0xFF5B9A8B, 0xFF7BAE9F, 0xFF2E4F4F, 0xFFE88D4F, 0xFFD99B52, 0xFF9D8EC7, 0xFF5C4433)
private val stickerPresets = listOf("🃏 星星", "🃏 月亮", "🃏 戰車", "☁ 微雨", "🍵 第三泡", "🍲 不加香菜", "🐰 Momo", "🐰 Lingo", "🔶 拉長石", "🌙 月光石")

@Composable
fun CreateScreen(nav: AppNavigator, kind: String, editId: Long) {
    val vm = appViewModel(key = "create-$kind-$editId") { CreateViewModel(it, kind, editId) }
    val st = vm.state
    var illustrationPicker by remember { mutableStateOf(false) }
    val pickMulti = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { vm.addPicked(it) }
    val pickOne = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { u -> vm.addPicked(listOf(u)) } }

    Scaffold(
        containerColor = Palette.Cream,
        topBar = {
            TopAppBar(
                title = { Text(if (st.editingId > 0) "編輯貼文" else "新增${st.kind.label}") },
                navigationIcon = { IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = { IconButton({ nav.drafts() }) { Icon(Icons.Outlined.Inventory2, "草稿與封存") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Palette.Cream)
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp)) {
            if (st.editingId <= 0) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    CreateKind.entries.forEachIndexed { i, k ->
                        SegmentedButton(selected = st.kind == k, onClick = { vm.update { it.copy(kind = k, media = emptyList()) } },
                            shape = SegmentedButtonDefaults.itemShape(i, CreateKind.entries.size)) { Text(k.label) }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // 媒體預覽
            if (st.kind == CreateKind.STORY) {
                Box(Modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(RoundedCornerShape(20.dp)).background(Color(st.bgColor)), contentAlignment = Alignment.Center) {
                    st.media.firstOrNull()?.let { MediaView(it.uri, it.type, it.illustrationKey, Modifier.fillMaxSize(), animated = true) }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                        if (st.sticker.isNotBlank()) Text(st.sticker, modifier = Modifier.clip(RoundedCornerShape(50)).background(Palette.Parchment).padding(horizontal = 12.dp, vertical = 4.dp))
                        if (st.caption.isNotBlank()) Text(st.caption, color = Color.White, style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x55000000)).padding(10.dp))
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(st.media) { i, m ->
                        Box(Modifier.size(if (st.kind == CreateKind.REEL) 160.dp else 120.dp, if (st.kind == CreateKind.REEL) 284.dp else 150.dp).clip(RoundedCornerShape(14.dp))) {
                            MediaView(m.uri, m.type, m.illustrationKey, Modifier.fillMaxSize())
                            Icon(Icons.Default.Close, "移除", tint = Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp)
                                .clip(CircleShape).background(Color(0x88000000)).clickable { vm.removeMedia(i) })
                        }
                    }
                    item {
                        Box(Modifier.size(120.dp, 150.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, Palette.Stitch, RoundedCornerShape(14.dp))
                            .clickable {
                                when (st.kind) {
                                    CreateKind.POST -> pickMulti.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                    CreateKind.REEL -> pickOne.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    CreateKind.STORY -> pickOne.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                }
                            }, contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Outlined.AddPhotoAlternate, null, tint = Palette.Wood)
                                Text(if (st.kind == CreateKind.REEL) "選擇影片" else "從相簿選擇", style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
                            }
                        }
                    }
                }
            }
            if (st.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp), color = Palette.Lake)
            Row(Modifier.padding(top = 8.dp)) {
                if (st.kind == CreateKind.STORY) {
                    OutlinedButton({ pickOne.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }) {
                        Icon(Icons.Outlined.AddPhotoAlternate, null); Spacer(Modifier.width(4.dp)); Text("相簿")
                    }
                    Spacer(Modifier.width(8.dp))
                }
                OutlinedButton({ illustrationPicker = true }) { Icon(Icons.Outlined.Brush, null); Spacer(Modifier.width(4.dp)); Text("手作插畫") }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(st.caption, { v -> vm.update { it.copy(caption = v) } }, Modifier.fillMaxWidth(),
                label = { Text(if (st.kind == CreateKind.STORY) "限動文字" else "說點什麼…") }, minLines = 3)
            if (st.kind == CreateKind.STORY) {
                Text("心情與塔羅貼紙", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    stickerPresets.forEach { s -> FilterChip(st.sticker == s, { vm.update { it.copy(sticker = if (it.sticker == s) "" else s) } }, { Text(s) }) }
                }
                Text("背景色", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    storyColors.forEach { col ->
                        Box(Modifier.size(32.dp).clip(CircleShape).background(Color(col))
                            .border(if (st.bgColor == col) 3.dp else 0.dp, Palette.Parchment, CircleShape)
                            .clickable { vm.update { it.copy(bgColor = col) } })
                    }
                }
            } else {
                OutlinedTextField(st.location, { v -> vm.update { it.copy(location = v) } }, Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text("位面座標") }, singleLine = true)
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("表層界・台中", "裡世界・絕冬綠蔭茶屋", "裡世界・絕冬河堤").forEach { loc ->
                        AssistChip({ vm.update { it.copy(location = loc) } }, { Text(loc, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                if (st.kind == CreateKind.POST) OutlinedTextField(st.hashtags, { v -> vm.update { it.copy(hashtags = v) } }, Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text("#標籤（以空白分隔）") }, singleLine = true)
            }

            Spacer(Modifier.height(20.dp))
            Row {
                if (st.kind == CreateKind.POST) {
                    OutlinedButton({ vm.submit(true) { nav.back() } }, Modifier.weight(1f), enabled = !st.busy) { Text("存成草稿") }
                    Spacer(Modifier.width(12.dp))
                }
                Button({ vm.submit(false) { nav.back() } }, Modifier.weight(1f), enabled = !st.busy && (st.kind != CreateKind.REEL || st.media.isNotEmpty() || st.caption.isNotBlank()),
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Holly)) {
                    Text(if (st.editingId > 0 && !st.editingIsDraft) "儲存變更" else "發布")
                }
            }
        }
    }

    if (illustrationPicker) {
        AlertDialog(
            onDismissRequest = { illustrationPicker = false },
            title = { Text("選擇手作插畫") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Illustrations.all.entries.filter { it.key != "pinky_sleeve" }.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                            row.forEach { (key, label) ->
                                Column(Modifier.weight(1f).clickable { vm.addIllustration(key); illustrationPicker = false }, horizontalAlignment = Alignment.CenterHorizontally) {
                                    IllustrationArt(key, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp)))
                                    Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ illustrationPicker = false }) { Text("關閉") } }
        )
    }
}
