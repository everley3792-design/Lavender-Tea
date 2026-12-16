package com.springrain.wintergreen.presentation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.*
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette
import com.springrain.wintergreen.presentation.theme.characterColors

@Composable
fun ProfileScreen(nav: AppNavigator, userId: String, showBack: Boolean, topBar: @Composable () -> Unit = {}) {
    val vm = appViewModel(key = "profile_$userId") { ProfileViewModel(it, userId) }
    val user by vm.user.collectAsStateWithLifecycle()
    val me by vm.me.collectAsStateWithLifecycle()
    val posts by vm.posts.collectAsStateWithLifecycle()
    val reels by vm.reels.collectAsStateWithLifecycle()
    val tagged by vm.tagged.collectAsStateWithLifecycle()
    val highlights by vm.highlights.collectAsStateWithLifecycle()
    val stories by vm.activeStories.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detailsOpen by remember { mutableStateOf(false) }
    val isMe = me == userId
    val u = user
    val colors = characterColors(userId)

    Column(Modifier.fillMaxSize().background(Palette.Cream)) {
        if (showBack) {
            Row(Modifier.fillMaxWidth().statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
                Text(u?.handle?.let { "@$it" }.orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        } else topBar()

        if (u == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = colors.primary) }; return@Column }

        val gridItems: List<Pair<Long, MediaItem?>> = when (tab) {
            0 -> posts.orEmpty().map { it.id to it.media.firstOrNull() }
            2 -> tagged.map { it.id to it.media.firstOrNull() }
            else -> emptyList()
        }

        LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            item(span = { GridItemSpan(3) }) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(u, 86.dp, ring = stories.isNotEmpty(), unseen = stories.any { !it.seenByMe },
                            modifier = Modifier.clickable(enabled = stories.isNotEmpty()) { nav.story(userId) })
                        Spacer(Modifier.width(16.dp))
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Stat("${posts.orEmpty().size}", "貼文")
                            Stat("${reels.size}", "Reels")
                            Stat("${highlights.size}", "精選")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(u.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${u.pronouns}・${u.mbti}・${u.age} 歲・${u.birthday}", style = MaterialTheme.typography.labelMedium, color = Palette.Wood)
                    Spacer(Modifier.height(4.dp))
                    RealmTag(u.realmLabel)
                    Spacer(Modifier.height(6.dp))
                    Text(u.bio, style = MaterialTheme.typography.bodyMedium)
                    TextButton({ detailsOpen = true }, contentPadding = PaddingValues(0.dp)) { Text("查看完整人物手帳", color = colors.primary) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isMe) {
                            OutlinedButton({ nav.editProfile() }, Modifier.weight(1f)) { Text("編輯個人檔案") }
                            OutlinedButton({ nav.collections() }, Modifier.weight(1f)) { Text("收藏") }
                            IconButton({ nav.drafts() }) { Icon(Icons.Outlined.Inventory2, "草稿與典藏", tint = colors.primary) }
                            IconButton({ nav.settings() }) { Icon(Icons.Outlined.Settings, "設定", tint = colors.primary) }
                        } else {
                            Button({ nav.chat() }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = colors.primary)) { Text("傳訊息") }
                            OutlinedButton({ nav.call("out") }, Modifier.weight(1f)) { Text("靈脈通話") }
                        }
                    }
                }
            }
            item(span = { GridItemSpan(3) }) {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(highlights, key = { it.id }) { h ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp).clickable(enabled = h.stories.isNotEmpty()) { nav.story(userId, highlight = h.id) }) {
                            Box(Modifier.size(64.dp).clip(CircleShape).background(Palette.Linen).padding(3.dp).clip(CircleShape)) {
                                val first = h.stories.firstOrNull()
                                MediaView(first?.mediaUri, first?.mediaType ?: MediaType.ILLUSTRATION, h.coverKey ?: first?.illustrationKey, Modifier.fillMaxSize(), showPlayBadge = false)
                            }
                            Text(h.title, style = MaterialTheme.typography.labelSmall, maxLines = 1, textAlign = TextAlign.Center)
                        }
                    }
                    if (isMe) item {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp).clickable { nav.storyArchive() }) {
                            Box(Modifier.size(64.dp).clip(CircleShape).background(Palette.Parchment), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Add, "新增精選", tint = Palette.Wood)
                            }
                            Text("新增", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            item(span = { GridItemSpan(3) }) {
                TabRow(tab, containerColor = Palette.Cream, contentColor = colors.primary, modifier = Modifier.padding(top = 10.dp)) {
                    Tab(tab == 0, { tab = 0 }, icon = { Icon(Icons.Outlined.GridOn, "貼文") })
                    Tab(tab == 1, { tab = 1 }, icon = { Icon(Icons.Outlined.Movie, "Reels") })
                    Tab(tab == 2, { tab = 2 }, icon = { Icon(Icons.Outlined.AssignmentInd, "被標註") })
                }
            }
            if (tab == 1) {
                if (reels.isEmpty()) item(span = { GridItemSpan(3) }) { EmptyState("還沒有 Reels", "短影音會出現在這裡。") }
                items(reels, key = { "r${it.id}" }) { r ->
                    Box(Modifier.aspectRatio(9f / 16f).clickable { nav.reels() }) {
                        MediaView(r.videoUri, if (r.videoUri != null) MediaType.VIDEO else MediaType.ILLUSTRATION, r.illustrationKey, Modifier.fillMaxSize())
                        Row(Modifier.align(Alignment.BottomStart).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Favorite, null, tint = Palette.Parchment, modifier = Modifier.size(12.dp))
                            Text(" ${r.likeCount}", style = MaterialTheme.typography.labelSmall, color = Palette.Parchment)
                        }
                    }
                }
            } else {
                if (gridItems.isEmpty() && (tab == 2 || posts != null)) item(span = { GridItemSpan(3) }) {
                    EmptyState(if (tab == 0) "還沒有貼文" else "尚無被標註的貼文", if (tab == 0) "第一張照片，會從哪一場雨開始？" else "對方在貼文中提到你時，會出現在這裡。")
                }
                items(gridItems, key = { "p${it.first}" }) { (id, m) ->
                    Box(Modifier.aspectRatio(1f).clickable { nav.post(id) }) {
                        MediaView(m?.uri, m?.type ?: MediaType.ILLUSTRATION, m?.illustrationKey, Modifier.fillMaxSize())
                    }
                }
            }
            item(span = { GridItemSpan(3) }) { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (detailsOpen && u != null) {
        ModalBottomSheet({ detailsOpen = false }, containerColor = Palette.Parchment) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp).navigationBarsPadding()) {
                Text("人物手帳・${u.displayName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                StitchDivider(Modifier.padding(vertical = 8.dp))
                listOf(
                    "暱稱" to u.nicknames, "身高體重" to "${u.heightCm} cm・${u.weightKg} kg", "外貌" to u.appearance,
                    "個性" to u.personality, "背景" to u.background, "喜歡" to u.likes, "不喜歡" to u.dislikes, "寵物" to u.pets
                ).filter { it.second.isNotBlank() }.forEach { (k, v) ->
                    Text(k, style = MaterialTheme.typography.labelLarge, color = colors.primary, modifier = Modifier.padding(top = 8.dp))
                    Text(v, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
    }
}
