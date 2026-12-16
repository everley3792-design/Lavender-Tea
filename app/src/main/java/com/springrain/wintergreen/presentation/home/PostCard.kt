package com.springrain.wintergreen.presentation.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.springrain.wintergreen.domain.model.HeartParticle
import com.springrain.wintergreen.domain.model.Post
import com.springrain.wintergreen.domain.model.SavedCollection
import com.springrain.wintergreen.presentation.components.*
import com.springrain.wintergreen.presentation.theme.Palette

data class PostCallbacks(
    val onLike: (Post) -> Unit,
    val onDoubleTapLike: (Post) -> Unit,
    val onSave: (Post) -> Unit,
    val onSaveTo: (Post, Long) -> Unit,
    val onNewCollection: (Post, String) -> Unit,
    val onShare: (Post, String) -> Unit,
    val onOpenComments: (Post) -> Unit,
    val onOpenProfile: (String) -> Unit,
    val onEdit: (Post) -> Unit,
    val onArchive: (Post) -> Unit,
    val onDelete: (Post) -> Unit,
    val onHashtag: (String) -> Unit
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PostCard(
    post: Post,
    viewerId: String,
    particle: HeartParticle,
    collections: List<SavedCollection>,
    cb: PostCallbacks,
    modifier: Modifier = Modifier,
    expandedCaption: Boolean = false
) {
    var burst by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var saveSheet by remember { mutableStateOf(false) }
    var shareDialog by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val likeScale by animateFloatAsState(if (post.likedByMe) 1f else 0.9f, spring(Spring.DampingRatioHighBouncy), label = "like")

    ParchmentCard(modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(post.author, 38.dp, modifier = Modifier.clickable { cb.onOpenProfile(post.author.id) })
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("@${post.author.handle}", style = MaterialTheme.typography.titleSmall, color = Palette.WoodDeep, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { cb.onOpenProfile(post.author.id) })
                RealmTag(post.locationTag)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreHoriz, "更多", tint = Palette.Wood) }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    if (post.author.id == viewerId) {
                        DropdownMenuItem({ Text("編輯貼文") }, onClick = { menu = false; cb.onEdit(post) })
                        DropdownMenuItem({ Text(if (post.isArchived) "取消封存" else "封存") }, onClick = { menu = false; cb.onArchive(post) })
                        DropdownMenuItem({ Text("刪除", color = Palette.Danger) }, onClick = { menu = false; confirmDelete = true })
                    }
                    DropdownMenuItem({ Text("加入收藏夾…") }, onClick = { menu = false; saveSheet = true })
                    DropdownMenuItem({ Text("分享至私訊") }, onClick = { menu = false; shareDialog = true })
                }
            }
        }

        // 多圖橫向輪播 + 雙擊愛心
        val pager = rememberPagerState { post.media.size.coerceAtLeast(1) }
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 5f).padding(horizontal = 10.dp).clip(RoundedCornerShape(16.dp))) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                val m = post.media.getOrNull(page)
                MediaView(
                    m?.uri, m?.type ?: com.springrain.wintergreen.domain.model.MediaType.ILLUSTRATION, m?.illustrationKey,
                    Modifier.fillMaxSize().pointerInput(post.id) {
                        detectTapGestures(onDoubleTap = { burst++; cb.onDoubleTapLike(post) })
                    }
                )
            }
            HeartBurst(burst, particle, Modifier.fillMaxSize())
            if (post.media.size > 1) {
                Text("${pager.currentPage + 1}/${post.media.size}", style = MaterialTheme.typography.labelSmall, color = Palette.Parchment,
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(RoundedCornerShape(50)).background(Palette.WoodDeep.copy(alpha = 0.6f)).padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
        if (post.media.size > 1) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
                repeat(post.media.size) { i ->
                    val active = pager.currentPage == i
                    val w by animateFloatAsState(if (active) 16f else 6f, label = "dot")
                    Box(Modifier.padding(horizontal = 2.dp).height(6.dp).width(w.dp).clip(CircleShape).background(if (active) Palette.Lake else Palette.Stitch))
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (!post.likedByMe) burst++; cb.onLike(post) }) {
                Icon(if (post.likedByMe) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, "按讚",
                    tint = if (post.likedByMe) Palette.Heart else Palette.WoodDeep, modifier = Modifier.scale(likeScale))
            }
            IconButton(onClick = { cb.onOpenComments(post) }) { Icon(Icons.Outlined.ChatBubbleOutline, "留言", tint = Palette.WoodDeep) }
            IconButton(onClick = { shareDialog = true }) { Icon(Icons.AutoMirrored.Outlined.Send, "分享", tint = Palette.WoodDeep) }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { cb.onSave(post) }) {
                Icon(if (post.savedByMe) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, "收藏", tint = if (post.savedByMe) Palette.Amber else Palette.WoodDeep)
            }
        }
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 14.dp)) {
            if (post.likeCount > 0) Text("${post.likeCount} 個讚", style = MaterialTheme.typography.labelLarge, color = Palette.WoodDeep)
            var expanded by remember { mutableStateOf(expandedCaption) }
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(post.author.handle) }
                    append("  ")
                    append(post.caption)
                },
                style = MaterialTheme.typography.bodyMedium, color = Palette.WoodDeep,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                modifier = Modifier.padding(top = 4.dp).clickable { expanded = !expanded }
            )
            if (post.hashtags.isNotEmpty()) {
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    post.hashtags.take(4).forEach { tag ->
                        Text("#$tag", style = MaterialTheme.typography.labelMedium, color = Palette.Lake, modifier = Modifier.clickable { cb.onHashtag(tag) })
                    }
                }
            }
            if (post.commentCount > 0) {
                Text("查看全部 ${post.commentCount} 則留言", style = MaterialTheme.typography.bodySmall, color = Palette.Wood,
                    modifier = Modifier.padding(top = 4.dp).clickable { cb.onOpenComments(post) })
            }
            Text(relativeTime(post.createdAt) + if (post.editedAt != null) "・已編輯" else "", style = MaterialTheme.typography.labelSmall, color = Palette.Earth,
                modifier = Modifier.padding(top = 2.dp))
        }
    }

    if (saveSheet) SaveToCollectionDialog(collections, onDismiss = { saveSheet = false }, onPick = { cb.onSaveTo(post, it); saveSheet = false },
        onCreate = { cb.onNewCollection(post, it); saveSheet = false })
    if (shareDialog) ShareToDmDialog(onDismiss = { shareDialog = false }, onSend = { cb.onShare(post, it); shareDialog = false })
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("刪除這則貼文？") }, text = { Text("刪除後無法復原，相關留言與收藏也會一起移除。") },
        confirmButton = { TextButton({ confirmDelete = false; cb.onDelete(post) }) { Text("刪除", color = Palette.Danger) } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("取消") } }
    )
}

@Composable
fun SaveToCollectionDialog(collections: List<SavedCollection>, onDismiss: () -> Unit, onPick: (Long) -> Unit, onCreate: (String) -> Unit) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("加入私密收藏夾") },
        text = {
            Column {
                collections.filterNot { it.isDefault }.forEach { col ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(col.id) }.padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IllustrationArt(col.coverKey, Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)))
                        Spacer(Modifier.width(10.dp))
                        Text(col.name, Modifier.weight(1f))
                        Text("${col.itemCount}", color = Palette.Wood, style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedTextField(newName, { newName = it }, label = { Text("新收藏夾名稱") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton({ if (newName.isNotBlank()) onCreate(newName) }, enabled = newName.isNotBlank()) { Text("建立並加入") } },
        dismissButton = { TextButton(onDismiss) { Text("取消") } }
    )
}

@Composable
fun ShareToDmDialog(onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("分享到帷幕另一端") },
        text = { OutlinedTextField(note, { note = it }, label = { Text("附上一句話（選填）") }, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton({ onSend(note) }) { Text("傳送") } },
        dismissButton = { TextButton(onDismiss) { Text("取消") } }
    )
}
