package com.springrain.wintergreen.presentation.story

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class StoryViewerViewModel(private val c: AppContainer, private val authorId: String, private val highlightId: Long, private val archive: Boolean) : ViewModel() {
    private val viewer = c.settings.settings.map { it.identity }.distinctUntilChanged()
    val viewerId = viewer.map { it.userId }.stateIn(viewModelScope, SharingStarted.Eagerly, "everley")

    val stories: StateFlow<List<Story>?> = viewer.flatMapLatest { v ->
        if (highlightId > 0) c.stories.highlights(authorId, v.userId).map { hs -> hs.firstOrNull { it.id == highlightId }?.stories.orEmpty() }
        else c.stories.stories(v.userId).map { list ->
            val now = System.currentTimeMillis()
            list.filter { it.author.id == authorId && (archive || it.isActive(now)) }.sortedBy { it.createdAt }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val highlights = viewer.flatMapLatest { c.stories.highlights(it.userId, it.userId) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun markSeen(story: Story) = viewModelScope.launch { c.stories.markSeen(story.id, viewerId.value) }

    fun reply(story: Story, text: String) = viewModelScope.launch {
        val s = c.settings.current()
        val id = c.messages.send(s.identity.userId, story.author.id, MessageType.STORY_REPLY, text, refId = story.id)
        c.social.logActivity(s.identity.userId, story.author.id, ActivityType.STORY_REPLY, "STORY", story.id, text)
        c.sound.send()
        c.scope.launch { c.orchestrator.onUserMessage(id) }
    }

    fun delete(story: Story) = viewModelScope.launch {
        c.media.deleteIfOwned(story.mediaUri)
        c.stories.deleteStory(story.id)
    }

    fun addToHighlight(story: Story, highlightId: Long) = viewModelScope.launch { c.stories.addToHighlight(highlightId, story.id); c.sound.chime() }
    fun newHighlight(story: Story, title: String) = viewModelScope.launch { c.stories.createHighlight(viewerId.value, title, listOf(story.id)); c.sound.chime() }
    fun removeFromHighlight(story: Story) = viewModelScope.launch { if (highlightId > 0) c.stories.removeFromHighlight(highlightId, story.id) }
}

@Composable
fun StoryViewerScreen(nav: AppNavigator, authorId: String, highlightId: Long, archive: Boolean) {
    val vm = appViewModel(key = "story-$authorId-$highlightId-$archive") { StoryViewerViewModel(it, authorId, highlightId, archive) }
    val stories by vm.stories.collectAsStateWithLifecycle()
    val viewerId by vm.viewerId.collectAsStateWithLifecycle()
    val highlights by vm.highlights.collectAsStateWithLifecycle()
    val list = stories ?: return
    if (list.isEmpty()) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    var index by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var reply by remember { mutableStateOf("") }
    var highlightDialog by remember { mutableStateOf(false) }
    val story = list[index.coerceIn(0, list.lastIndex)]
    val isMine = story.author.id == viewerId
    val duration = if (story.mediaType == MediaType.VIDEO) 15_000L else 6_000L

    LaunchedEffect(story.id) { vm.markSeen(story); progress = 0f }
    LaunchedEffect(story.id, paused, highlightDialog, reply.isNotEmpty()) {
        val step = 50L
        while (progress < 1f) {
            if (!paused && !highlightDialog && reply.isEmpty()) progress += step.toFloat() / duration
            delay(step)
        }
        if (index < list.lastIndex) index++ else nav.back()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AnimatedContent(story, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "story") { s ->
            Box(Modifier.fillMaxSize().background(Color(s.bgColor))) {
                if (s.mediaUri != null && s.mediaType == MediaType.VIDEO) VideoPlayer(s.mediaUri, playing = !paused, muted = false, modifier = Modifier.fillMaxSize())
                else MediaView(s.mediaUri, s.mediaType, s.illustrationKey, Modifier.fillMaxSize(), animated = true)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x66000000), Color.Transparent, Color.Transparent, Color(0x88000000)))))
            }
        }
        // 點擊左右切換、長按暫停
        Box(Modifier.fillMaxSize().pointerInput(list.size) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val start = System.currentTimeMillis()
                paused = true
                val up = waitForUpOrCancellation()
                paused = false
                if (up != null && System.currentTimeMillis() - start < 250) {
                    if (down.position.x < size.width / 3) { if (index > 0) { index--; progress = 0f } }
                    else { if (index < list.lastIndex) { index++; progress = 0f } else nav.back() }
                }
            }
        })

        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                list.forEachIndexed { i, _ ->
                    LinearProgressIndicator(
                        progress = { when { i < index -> 1f; i == index -> progress.coerceIn(0f, 1f); else -> 0f } },
                        modifier = Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)),
                        color = Palette.Parchment, trackColor = Color(0x55FFFFFF)
                    )
                }
            }
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(story.author, 34.dp)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(story.author.handle, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Text("${relativeTime(story.createdAt)}・${story.author.realmLabel}", color = Color(0xCCFFFFFF), style = MaterialTheme.typography.labelSmall)
                }
                if (isMine) {
                    IconButton({ highlightDialog = true }) { Icon(Icons.Outlined.AutoAwesome, "加入精選", tint = Color.White) }
                    IconButton({ vm.delete(story); if (list.size == 1) nav.back() else if (index == list.lastIndex) index-- }) { Icon(Icons.Outlined.Delete, "刪除", tint = Color.White) }
                }
                IconButton({ nav.back() }) { Icon(Icons.Default.Close, "關閉", tint = Color.White) }
            }
        }

        Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            story.sticker?.let {
                Text(it, color = Palette.WoodDeep, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Palette.Parchment.copy(alpha = 0.92f)).padding(horizontal = 14.dp, vertical = 6.dp))
                Spacer(Modifier.height(12.dp))
            }
            if (story.text.isNotBlank()) Text(story.text, color = Color.White, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0x55000000)).padding(14.dp))
        }

        if (!isMine) {
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().imePadding().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(reply, { reply = it }, placeholder = { Text("回覆 ${story.author.nicknames.substringBefore("／")}…", color = Color(0xCCFFFFFF)) },
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(50), singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.White, unfocusedBorderColor = Color(0x99FFFFFF)))
                IconButton({ vm.reply(story, reply); reply = "" }, enabled = reply.isNotBlank()) { Icon(Icons.AutoMirrored.Filled.Send, "回覆", tint = Color.White) }
            }
        } else if (highlightId > 0) {
            TextButton({ vm.removeFromHighlight(story) }, Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) { Text("從此精選移除", color = Color.White) }
        }
    }

    if (highlightDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { highlightDialog = false },
            title = { Text("加入精選動態") },
            text = {
                Column {
                    highlights.forEach { h ->
                        Text(h.title, Modifier.fillMaxWidth().clickable { vm.addToHighlight(story, h.id); highlightDialog = false }.padding(vertical = 10.dp))
                    }
                    OutlinedTextField(title, { title = it }, label = { Text("新精選名稱") }, singleLine = true)
                }
            },
            confirmButton = { TextButton({ vm.newHighlight(story, title); highlightDialog = false }, enabled = title.isNotBlank()) { Text("建立") } },
            dismissButton = { TextButton({ highlightDialog = false }) { Text("取消") } }
        )
    }
}
