package com.springrain.wintergreen.presentation.reels

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.springrain.wintergreen.di.AppContainer
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.*
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ReelsViewModel(private val c: AppContainer) : ViewModel() {
    private val viewer = c.settings.settings.map { it.identity }.distinctUntilChanged()
    val viewerId = viewer.map { it.userId }.stateIn(viewModelScope, SharingStarted.Eagerly, "everley")
    val reels = viewer.flatMapLatest { c.stories.reels(it.userId) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val particle = c.settings.settings.map { it.heartParticle }.stateIn(viewModelScope, SharingStarted.Eagerly, HeartParticle.HEART)

    fun comments(id: Long) = c.social.comments(TargetType.REEL, id)

    fun toggleLike(r: Reel, forceOn: Boolean = false) = viewModelScope.launch {
        val me = viewerId.value
        if (forceOn) c.social.setLike(TargetType.REEL, r.id, me, true) else c.social.toggleLike(TargetType.REEL, r.id, me)
        if (forceOn || !r.likedByMe) { c.sound.pop(); c.social.logActivity(me, r.author.id, ActivityType.LIKE, "REEL", r.id, "對你的 Reel 按了讚") }
    }

    fun comment(r: Reel, text: String) = viewModelScope.launch {
        if (text.isBlank()) return@launch
        val me = viewerId.value
        val id = c.social.addComment(TargetType.REEL, r.id, me, null, text)
        c.sound.bubble()
        c.social.logActivity(me, r.author.id, ActivityType.COMMENT, "REEL", r.id, text)
        if (r.author.id != me) c.scope.launch { c.orchestrator.onUserCommented(TargetType.REEL, r.id, id, text) }
    }

    fun delete(r: Reel) = viewModelScope.launch { c.media.deleteIfOwned(r.videoUri); c.stories.deleteReel(r.id) }
}

@Composable
fun ReelsScreen(nav: AppNavigator) {
    val vm = appViewModel { ReelsViewModel(it) }
    val reels by vm.reels.collectAsStateWithLifecycle()
    val viewerId by vm.viewerId.collectAsStateWithLifecycle()
    val particle by vm.particle.collectAsStateWithLifecycle()
    var muted by remember { mutableStateOf(false) }
    var commentsFor by remember { mutableStateOf<Reel?>(null) }
    val list = reels

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (list.isNullOrEmpty()) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (list == null) "載入中…" else "還沒有 Reels", color = Color.White)
                TextButton({ nav.create("reel") }) { Text("從相簿選一段影片發布", color = Palette.Amber) }
            }
        } else {
            val pager = rememberPagerState { list.size }
            VerticalPager(pager, Modifier.fillMaxSize(), key = { list[it].id }) { page ->
                val reel = list[page]
                ReelPage(reel, active = pager.currentPage == page, muted = muted, viewerId = viewerId, particle = particle,
                    onToggleMute = { muted = !muted }, onLike = { vm.toggleLike(reel) }, onDoubleTap = { vm.toggleLike(reel, true) },
                    onComments = { commentsFor = reel }, onDelete = { vm.delete(reel) }, onProfile = { nav.profile(reel.author.id) })
            }
        }
        Row(Modifier.statusBarsPadding().padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Reels", color = Color.White, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton({ nav.create("reel") }) { Icon(Icons.Outlined.AddBox, "發布 Reel", tint = Color.White) }
        }
    }

    commentsFor?.let { reel ->
        val comments by remember(reel.id) { vm.comments(reel.id) }.collectAsStateWithLifecycle(emptyList())
        var text by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { commentsFor = null }, containerColor = Palette.Parchment) {
            Text("留言", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp))
            LazyColumn(Modifier.heightIn(max = 380.dp)) {
                if (comments.isEmpty()) item { EmptyState("還沒有留言", "說點什麼吧。") }
                items(comments, key = { it.id }) { cm ->
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Avatar(cm.author, 30.dp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(cm.author.handle, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                            Text(cm.text, style = MaterialTheme.typography.bodyMedium)
                            cm.replies.forEach { r -> Text("↳ ${r.author.handle}：${r.text}", style = MaterialTheme.typography.bodySmall, color = Palette.Wood) }
                        }
                    }
                }
            }
            Row(Modifier.padding(12.dp).navigationBarsPadding().imePadding(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(text, { text = it }, Modifier.weight(1f), placeholder = { Text("留言…") }, shape = RoundedCornerShape(50))
                IconButton({ vm.comment(reel, text); text = "" }, enabled = text.isNotBlank()) { Icon(Icons.AutoMirrored.Filled.Send, "送出", tint = Palette.Lake) }
            }
        }
    }
}

@Composable
private fun ReelPage(
    reel: Reel, active: Boolean, muted: Boolean, viewerId: String, particle: HeartParticle,
    onToggleMute: () -> Unit, onLike: () -> Unit, onDoubleTap: () -> Unit, onComments: () -> Unit, onDelete: () -> Unit, onProfile: () -> Unit
) {
    var playing by remember(reel.id) { mutableStateOf(true) }
    var burst by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().pointerInput(reel.id) {
        detectTapGestures(onTap = { playing = !playing }, onDoubleTap = { burst++; onDoubleTap() })
    }) {
        if (reel.videoUri != null) VideoPlayer(reel.videoUri, playing = active && playing, muted = muted, modifier = Modifier.fillMaxSize())
        else {
            IllustrationArt(reel.illustrationKey, Modifier.fillMaxSize(), animated = active && playing)
            Text("插畫動態（無影片檔）", color = Color(0xAAFFFFFF), style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp))
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color(0xAA000000)))))
        HeartBurst(burst, particle, Modifier.fillMaxSize())
        if (!playing) Icon(Icons.Default.PlayArrow, "播放", tint = Color.White, modifier = Modifier.align(Alignment.Center).size(72.dp))

        Column(Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 16.dp, end = 88.dp, bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(reel.author, 34.dp, modifier = Modifier.pointerInput(Unit) { detectTapGestures { onProfile() } })
                Spacer(Modifier.width(8.dp))
                Text(reel.author.handle, color = Color.White, fontWeight = FontWeight.Bold)
            }
            Text(reel.caption, color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.MusicNote, null, tint = Color.White, modifier = Modifier.size(14.dp))
                Text(reel.audioLabel, color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
        Column(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 8.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(onLike) { Icon(if (reel.likedByMe) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, "讚", tint = if (reel.likedByMe) Palette.Heart else Color.White) }
            Text("${reel.likeCount}", color = Color.White, style = MaterialTheme.typography.labelSmall)
            IconButton(onComments) { Icon(Icons.Outlined.ChatBubbleOutline, "留言", tint = Color.White) }
            Text("${reel.commentCount}", color = Color.White, style = MaterialTheme.typography.labelSmall)
            IconButton(onToggleMute) { Icon(if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, "靜音切換", tint = Color.White) }
            if (reel.author.id == viewerId) IconButton(onDelete) { Icon(Icons.Outlined.Delete, "刪除", tint = Color.White) }
        }
    }
}
