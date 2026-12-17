package com.springrain.wintergreen.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.springrain.wintergreen.domain.model.AppMode
import com.springrain.wintergreen.domain.model.AppSettings
import com.springrain.wintergreen.domain.model.MediaType
import com.springrain.wintergreen.domain.usecase.VeilSignal
import com.springrain.wintergreen.presentation.LocalContainer
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.*
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.LocalActiveColors
import com.springrain.wintergreen.presentation.theme.Palette
import com.springrain.wintergreen.presentation.theme.characterColors

/** 依台北時間給問候語。 */
private fun greeting(): String = when (java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Taipei")).hour) {
    in 5..10 -> "早安"
    in 11..13 -> "午安"
    in 14..17 -> "午後好"
    in 18..22 -> "晚安"
    else -> "還醒著嗎"
}

@Composable
fun HomeScreen(nav: AppNavigator, settings: AppSettings, unreadMessages: Int, unreadActivity: Int, topBar: @Composable () -> Unit) {
    val vm = appViewModel { HomeViewModel(it) }
    val feed by vm.feed.collectAsStateWithLifecycle()
    val ring by vm.storyRing.collectAsStateWithLifecycle()
    val particle by vm.heartParticle.collectAsStateWithLifecycle()
    val collections by vm.collections.collectAsStateWithLifecycle()
    val signal by LocalContainer.current.orchestrator.signal.collectAsStateWithLifecycle()
    val cb = rememberPostCallbacks(vm, nav)
    val me = settings.identity.userId
    val accent = LocalActiveColors.current.primary
    val meUser = ring.firstOrNull { it.user.id == me }?.user

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        // ── 頂列：頭像＋問候｜時間＋訊號 ──
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(meUser, 46.dp, modifier = Modifier.duoPress { nav.profile(me) })
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${greeting()}，${if (me == "rainne") "霖蘅" else "冬青"}", style = MaterialTheme.typography.headlineSmall, color = Palette.Ink, maxLines = 1)
                    Text("春霖與冬青", style = MaterialTheme.typography.labelMedium, color = Palette.Wood)
                }
                StatusCluster(aiMode = settings.mode == AppMode.AI, signalWeak = signal is VeilSignal.Weak,
                    modifier = Modifier.clip(CircleShape).background(Palette.Parchment).border(2.dp, Palette.Ink, CircleShape).padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
        item { topBar() }

        // ── 限時動態磚塊列：游標停在第一則未看的限動 ──
        item { SectionHeader("限時動態", Modifier.padding(top = 4.dp)) }
        item {
            val firstUnseen = ring.indexOfFirst { it.hasUnseen }.takeIf { it >= 0 } ?: 0
            var focus by remember(firstUnseen) { mutableIntStateOf(firstUnseen) }
            LazyRow(contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                itemsIndexed(ring, key = { _, it -> it.user.id }) { i, item ->
                    val isMe = item.user.id == me
                    val first = item.stories.firstOrNull()
                    val c = characterColors(item.user.id)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FocusTile(
                            focused = focus == i,
                            onClick = {
                                focus = i
                                if (item.stories.isNotEmpty()) nav.story(item.user.id) else if (isMe) nav.create("story")
                            },
                            onLongClick = if (isMe) ({ nav.create("story") }) else null,
                            modifier = Modifier.size(width = 128.dp, height = 168.dp)
                        ) {
                            if (first != null) {
                                MediaView(first.mediaUri, first.mediaType, first.illustrationKey, Modifier.fillMaxSize(), showPlayBadge = false)
                                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Palette.Ink.copy(alpha = 0.55f)))))
                            } else {
                                Box(Modifier.fillMaxSize().background(c.soft), contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(52.dp).clip(CircleShape).background(c.primary).border(2.dp, Palette.Ink, CircleShape), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Add, "新增限動", tint = Color.White, modifier = Modifier.size(30.dp))
                                    }
                                }
                            }
                            Row(Modifier.align(Alignment.BottomStart).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Avatar(item.user, 28.dp)
                                if (item.hasUnseen) {
                                    Spacer(Modifier.width(6.dp))
                                    TagPill("NEW", c.primary)
                                }
                            }
                            if (item.stories.size > 1) TagPill("${item.stories.size}", Palette.Ink, Modifier.align(Alignment.TopEnd).padding(8.dp))
                        }
                        Text(
                            if (isMe) "你的限動" else item.user.nicknames.substringBefore("／"),
                            style = MaterialTheme.typography.labelMedium, color = if (focus == i) accent else Palette.Ink,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        }

        // ── 圓形捷徑鍵 ──
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                item { RoundShortcut(Icons.AutoMirrored.Outlined.Send, "私訊", Palette.Lake, { nav.inbox() }, badge = unreadMessages) }
                item { RoundShortcut(Icons.Outlined.FavoriteBorder, "通知", Palette.Heart, { nav.activity() }, badge = unreadActivity) }
                item { RoundShortcut(Icons.Outlined.Call, "通話", Palette.Bamboo, { nav.call("out") }) }
                item { RoundShortcut(Icons.Outlined.BookmarkBorder, "收藏", Palette.Amber, { nav.collections() }) }
                item { RoundShortcut(Icons.Outlined.AutoAwesome, "記憶", Palette.Lavender, { nav.memory() }) }
                item { RoundShortcut(Icons.Outlined.Settings, "設定", Palette.Ink, { nav.settings() }) }
            }
        }

        item { SectionHeader("跨界動態", Modifier.padding(top = 4.dp)) }
        val posts = feed
        when {
            posts == null -> item { Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = accent) } }
            posts.isEmpty() -> item { EmptyState("帷幕兩側都還很安靜", "按下方 ＋ 發布第一則跨界貼文吧。") }
            else -> items(posts, key = { it.id }) { post ->
                PostCard(post, me, particle, collections, cb)
            }
        }
    }
}

@Composable
fun BadgedIcon(count: Int, onClick: () -> Unit, icon: @Composable () -> Unit) {
    IconButton(onClick = onClick) {
        BadgedBox(badge = { if (count > 0) Badge(containerColor = Palette.Sunset) { Text(if (count > 99) "99+" else "$count") } }) { icon() }
    }
}

@Composable
fun rememberPostCallbacks(vm: PostActionsViewModel, nav: AppNavigator) = PostCallbacks(
    onLike = vm::toggleLike,
    onDoubleTapLike = vm::likeByDoubleTap,
    onSave = vm::toggleSave,
    onSaveTo = vm::saveTo,
    onNewCollection = vm::createCollectionAndSave,
    onShare = vm::shareToDm,
    onOpenComments = { nav.post(it.id) },
    onOpenProfile = { nav.profile(it) },
    onEdit = { nav.create("post", it.id) },
    onArchive = { vm.archive(it, !it.isArchived) },
    onDelete = vm::delete,
    onHashtag = { nav.explore(it) }
)
