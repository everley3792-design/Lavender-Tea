package com.springrain.wintergreen.presentation.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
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
class PostDetailViewModel(c: AppContainer, val postId: Long, val targetType: TargetType = TargetType.POST) : PostActionsViewModel(c) {
    val post = viewer.flatMapLatest { c.social.post(postId, it.userId) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val comments = c.social.comments(targetType, postId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val viewerId = viewer.map { it.userId }.stateIn(viewModelScope, SharingStarted.Eagerly, "everley")

    fun addComment(text: String, parent: Comment?) = viewModelScope.launch {
        if (text.isBlank()) return@launch
        val me = c.settings.current().identity.userId
        val id = c.social.addComment(targetType, postId, me, parent?.let { it.parentId ?: it.id }, text)
        c.sound.bubble()
        val owner = if (targetType == TargetType.POST) c.social.postAuthor(postId) else null
        val recipient = parent?.author?.id ?: owner
        if (recipient != null) c.social.logActivity(me, recipient, if (parent != null) ActivityType.REPLY else ActivityType.COMMENT, targetType.name, postId, text)
        // 對方的貼文或回覆對方時，對方（本地劇本／AI）會回覆
        if (recipient != null && recipient != me) c.scope.launch { c.orchestrator.onUserCommented(targetType, postId, parent?.let { it.parentId ?: it.id } ?: id, text) }
    }

    fun deleteComment(c2: Comment) = viewModelScope.launch { c.social.deleteComment(c2.id) }
}

@Composable
fun PostDetailScreen(nav: AppNavigator, postId: Long) {
    val vm = appViewModel(key = "post-$postId") { PostDetailViewModel(it, postId) }
    val post by vm.post.collectAsStateWithLifecycle()
    val comments by vm.comments.collectAsStateWithLifecycle()
    val particle by vm.heartParticle.collectAsStateWithLifecycle()
    val collections by vm.collections.collectAsStateWithLifecycle()
    val viewerId by vm.viewerId.collectAsStateWithLifecycle()
    val cb = rememberPostCallbacks(vm, nav).copy(onOpenComments = {}, onDelete = { vm.delete(it); nav.back() })

    Scaffold(
        containerColor = Palette.Cream,
        topBar = {
            TopAppBar(
                title = { Text("貼文") },
                navigationIcon = { IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Palette.Cream)
            )
        },
        bottomBar = { CommentComposer(onSend = vm::addComment) }
    ) { pad ->
        val p = post
        if (p == null) {
            EmptyState("這則貼文已不存在", "可能已被刪除或封存。", Modifier.padding(pad))
            return@Scaffold
        }
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            item { PostCard(p, viewerId, particle, collections, cb, expandedCaption = true) }
            item { Text("留言", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 4.dp), color = Palette.WoodDeep) }
            if (comments.isEmpty()) item { EmptyState("還沒有留言", "留下第一句話，讓帷幕另一端看見。") }
            items(comments, key = { it.id }) { c -> CommentThread(c, viewerId, nav, vm) }
        }
    }
}

/** 留言串：一層巢狀回覆。回覆對象透過 CompositionLocal 風格的狀態上傳給輸入框。 */
private val replyTarget = mutableStateOf<Comment?>(null)

@Composable
private fun CommentThread(c: Comment, viewerId: String, nav: AppNavigator, vm: PostDetailViewModel) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        CommentRow(c, viewerId, nav, vm)
        c.replies.forEach { r -> Box(Modifier.padding(start = 44.dp, top = 6.dp)) { CommentRow(r, viewerId, nav, vm) } }
    }
}

@Composable
private fun CommentRow(c: Comment, viewerId: String, nav: AppNavigator, vm: PostDetailViewModel) {
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.Top) {
        Avatar(c.author, 32.dp, modifier = Modifier.clickable { nav.profile(c.author.id) })
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(c.author.handle) }
                append("  "); append(c.text)
            }, style = MaterialTheme.typography.bodyMedium, color = Palette.WoodDeep)
            Row {
                Text(relativeTime(c.createdAt), style = MaterialTheme.typography.labelSmall, color = Palette.Earth)
                Spacer(Modifier.width(12.dp))
                Text("回覆", style = MaterialTheme.typography.labelSmall, color = Palette.Wood, modifier = Modifier.clickable { replyTarget.value = c })
                if (c.author.id == viewerId) {
                    Spacer(Modifier.width(12.dp))
                    Text("刪除", style = MaterialTheme.typography.labelSmall, color = Palette.Danger, modifier = Modifier.clickable { menu = true })
                }
            }
        }
    }
    if (menu) AlertDialog({ menu = false }, title = { Text("刪除留言？") },
        confirmButton = { TextButton({ menu = false; vm.deleteComment(c) }) { Text("刪除", color = Palette.Danger) } },
        dismissButton = { TextButton({ menu = false }) { Text("取消") } })
}

@Composable
fun CommentComposer(onSend: (String, Comment?) -> Unit) {
    var text by remember { mutableStateOf("") }
    val target by replyTarget
    Surface(color = Palette.Parchment, shadowElevation = 8.dp) {
        Column(Modifier.navigationBarsPadding().imePadding()) {
            if (target != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("回覆 @${target!!.author.handle}", style = MaterialTheme.typography.labelMedium, color = Palette.Wood, modifier = Modifier.weight(1f))
                    IconButton({ replyTarget.value = null }, Modifier.size(28.dp)) { Icon(Icons.Default.Close, "取消回覆", tint = Palette.Wood) }
                }
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(text, { text = it }, placeholder = { Text("留言…") }, modifier = Modifier.weight(1f), maxLines = 4,
                    shape = MaterialTheme.shapes.extraLarge)
                IconButton(onClick = { onSend(text, target); text = ""; replyTarget.value = null }, enabled = text.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Filled.Send, "送出", tint = if (text.isNotBlank()) Palette.Lake else Palette.Stitch)
                }
            }
        }
    }
}
