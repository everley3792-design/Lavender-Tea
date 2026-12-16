package com.springrain.wintergreen.presentation.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.springrain.wintergreen.domain.model.AppSettings
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.*
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette
import androidx.compose.foundation.background

@Composable
fun HomeScreen(nav: AppNavigator, settings: AppSettings, unreadMessages: Int, unreadActivity: Int, topBar: @Composable () -> Unit) {
    val vm = appViewModel { HomeViewModel(it) }
    val feed by vm.feed.collectAsStateWithLifecycle()
    val ring by vm.storyRing.collectAsStateWithLifecycle()
    val particle by vm.heartParticle.collectAsStateWithLifecycle()
    val collections by vm.collections.collectAsStateWithLifecycle()
    val cb = rememberPostCallbacks(vm, nav)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("春霖與冬青", style = MaterialTheme.typography.headlineSmall, color = Palette.WoodDeep)
                    Text("Spring Rain & Wintergreen", style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
                }
                BadgedIcon(unreadActivity, { nav.activity() }) { Icon(Icons.Outlined.FavoriteBorder, "通知", tint = Palette.WoodDeep) }
                BadgedIcon(unreadMessages, { nav.inbox() }) { Icon(Icons.AutoMirrored.Outlined.Send, "私訊", tint = Palette.WoodDeep) }
            }
        }
        item { topBar() }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(ring, key = { it.user.id }) { item ->
                    val isMe = item.user.id == settings.identity.userId
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(76.dp).clickable {
                        if (item.stories.isNotEmpty()) nav.story(item.user.id) else if (isMe) nav.create("story")
                    }) {
                        Box {
                            Avatar(item.user, 64.dp, ring = item.stories.isNotEmpty(), unseen = item.hasUnseen)
                            if (isMe) Icon(Icons.Default.Add, "新增限動", tint = Palette.Parchment,
                                modifier = Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape).background(Palette.Sunset).clickable { nav.create("story") }.padding(2.dp))
                        }
                        Text(if (isMe) "你的限動" else item.user.nicknames.substringBefore("／"), style = MaterialTheme.typography.labelSmall,
                            color = Palette.WoodDeep, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        item { StitchDivider(Modifier.padding(horizontal = 16.dp)) }
        val posts = feed
        when {
            posts == null -> item { Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Palette.Lake) } }
            posts.isEmpty() -> item { EmptyState("帷幕兩側都還很安靜", "按下方 ＋ 發布第一則跨界貼文吧。") }
            else -> items(posts, key = { it.id }) { post ->
                PostCard(post, settings.identity.userId, particle, collections, cb)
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
