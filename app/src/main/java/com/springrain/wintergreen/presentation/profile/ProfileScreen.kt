package com.springrain.wintergreen.presentation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.automirrored.outlined.Send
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
import androidx.compose.ui.layout.layout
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

        LazyVerticalGrid(GridCells.Fixed(3), Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(span = { GridItemSpan(3) }) {
                // 墨水滴落頁首
                Box(Modifier.bleed(14.dp).fillMaxWidth().clip(InkDripShape(30.dp)).background(Palette.Ink)) {
                    Box(Modifier.align(Alignment.TopEnd).offset(x = 40.dp, y = (-30).dp).size(150.dp).clip(CircleShape).background(colors.primary.copy(alpha = 0.35f)))
                    Box(Modifier.align(Alignment.TopStart).offset(x = (-30).dp, y = 60.dp).size(80.dp).clip(CircleShape).background(colors.secondary.copy(alpha = 0.25f)))
                    Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 52.dp, start = 16.dp, end = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.clip(CircleShape).background(Palette.Parchment).padding(4.dp)) {
                            Avatar(u, 96.dp, ring = stories.isNotEmpty(), unseen = stories.any { !it.seenByMe },
                                modifier = Modifier.duoPress(enabled = stories.isNotEmpty()) { nav.story(userId) })
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(u.displayName, style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
                        Text("@${u.handle}・${u.pronouns}・${u.mbti}", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        RealmTag(u.realmLabel)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Stat("${posts.orEmpty().size}", "貼文", colors.primary)
                            Stat("${reels.size}", "Reels", colors.secondary)
                            Stat("${highlights.size}", "精選", Palette.Butter)
                        }
                    }
                }
            }
            item(span = { GridItemSpan(3) }) {
                Column(Modifier.padding(horizontal = 2.dp, vertical = 4.dp)) {
                    DuoCard(Modifier.fillMaxWidth(), onClick = { detailsOpen = true }) {
                        Column(Modifier.padding(16.dp)) {
                            Text(u.bio, style = MaterialTheme.typography.bodyMedium, color = Palette.Ink)
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TagPill("${u.age} 歲", colors.primary)
                                Spacer(Modifier.width(6.dp))
                                TagPill(u.birthday, colors.secondary, filled = false)
                                Spacer(Modifier.weight(1f))
                                Text("人物手帳 ›", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isMe) {
                            DuoButton("編輯檔案", { nav.editProfile() }, Modifier.weight(1f), icon = Icons.Outlined.Edit)
                            DuoOutlinedButton("收藏", { nav.collections() }, Modifier.weight(1f), icon = Icons.Outlined.BookmarkBorder)
                            RoundIconButton(Icons.Outlined.Inventory2, "草稿與典藏", { nav.drafts() }, size = 46.dp)
                            RoundIconButton(Icons.Outlined.Settings, "設定", { nav.settings() }, size = 46.dp)
                        } else {
                            DuoButton("傳訊息", { nav.chat() }, Modifier.weight(1f), icon = Icons.AutoMirrored.Outlined.Send)
                            DuoOutlinedButton("靈脈通話", { nav.call("out") }, Modifier.weight(1f), icon = Icons.Outlined.Call)
                        }
                    }
                }
            }
            item(span = { GridItemSpan(3) }) {
                LazyRow(Modifier.bleed(14.dp).padding(top = 8.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(highlights, key = { it.id }) { h ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp).clickable(enabled = h.stories.isNotEmpty()) { nav.story(userId, highlight = h.id) }) {
                            Box(Modifier.size(64.dp).clip(CircleShape).border(2.dp, Palette.Ink, CircleShape).background(Palette.Parchment).padding(4.dp).clip(CircleShape)) {
                                val first = h.stories.firstOrNull()
                                MediaView(first?.mediaUri, first?.mediaType ?: MediaType.ILLUSTRATION, h.coverKey ?: first?.illustrationKey, Modifier.fillMaxSize(), showPlayBadge = false)
                            }
                            Text(h.title, style = MaterialTheme.typography.labelSmall, maxLines = 1, textAlign = TextAlign.Center)
                        }
                    }
                    if (isMe) item {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp).clickable { nav.storyArchive() }) {
                            Box(Modifier.size(64.dp).clip(CircleShape).background(Palette.Parchment).border(2.dp, Palette.Ink, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Add, "新增精選", tint = Palette.Wood)
                            }
                            Text("新增", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            item(span = { GridItemSpan(3) }) {
                Row(Modifier.padding(horizontal = 2.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DuoChip("貼文", tab == 0, { tab = 0 }, icon = Icons.Outlined.GridOn)
                    DuoChip("Reels", tab == 1, { tab = 1 }, icon = Icons.Outlined.Movie)
                    DuoChip("被標註", tab == 2, { tab = 2 }, icon = Icons.Outlined.AssignmentInd)
                }
            }
            if (tab == 1) {
                if (reels.isEmpty()) item(span = { GridItemSpan(3) }) { EmptyState("還沒有 Reels", "短影音會出現在這裡。") }
                items(reels, key = { "r${it.id}" }) { r ->
                    Box(Modifier.aspectRatio(9f / 16f).duoPress { nav.reels() }.clip(RoundedCornerShape(16.dp)).border(2.dp, Palette.Ink, RoundedCornerShape(16.dp))) {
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
                    Box(Modifier.aspectRatio(1f).duoPress { nav.post(id) }.clip(RoundedCornerShape(16.dp)).border(2.dp, Palette.Ink, RoundedCornerShape(16.dp))) {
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
private fun Stat(value: String, label: String, accent: Color) {
    Column(
        Modifier.width(86.dp).clip(RoundedCornerShape(18.dp)).background(Palette.Parchment).border(2.dp, accent, RoundedCornerShape(18.dp)).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = Palette.Ink)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
    }
}

/** 讓頁首在有左右內距的格狀清單中仍能滿版延伸。 */
private fun Modifier.bleed(horizontal: androidx.compose.ui.unit.Dp) = this.layout { measurable, constraints ->
    val p = horizontal.roundToPx()
    val w = constraints.maxWidth + p * 2
    val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-p, 0) }
}
