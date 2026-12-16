package com.springrain.wintergreen.presentation.create

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.springrain.wintergreen.domain.model.MediaType
import com.springrain.wintergreen.domain.model.Post
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.*
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class DraftsArchiveViewModel(private val c: AppContainer) : ViewModel() {
    private val me = c.settings.settings.map { it.identity.userId }.distinctUntilChanged()
    val drafts = me.flatMapLatest { c.social.drafts(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val archived = me.flatMapLatest { c.social.archived(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val storyArchive = me.flatMapLatest { id -> c.stories.stories(id).map { l -> l.filter { it.author.id == id }.sortedByDescending { it.createdAt } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val meId = me.stateIn(viewModelScope, SharingStarted.Eagerly, "everley")

    fun unarchive(p: Post) = viewModelScope.launch { c.social.setArchived(p.id, false) }
    fun delete(p: Post) = viewModelScope.launch { p.media.forEach { c.media.deleteIfOwned(it.uri) }; c.social.deletePost(p.id) }
}

@Composable
fun DraftsArchiveScreen(nav: AppNavigator, initialTab: Int = 0) {
    val vm = appViewModel { DraftsArchiveViewModel(it) }
    val drafts by vm.drafts.collectAsStateWithLifecycle()
    val archived by vm.archived.collectAsStateWithLifecycle()
    val stories by vm.storyArchive.collectAsStateWithLifecycle()
    val meId by vm.meId.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(initialTab) }

    Scaffold(containerColor = Palette.Cream, topBar = {
        TopAppBar(title = { Text("草稿與典藏") }, navigationIcon = { IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Palette.Cream))
    }) { pad ->
        Column(Modifier.padding(pad)) {
            TabRow(tab, containerColor = Palette.Cream) {
                listOf("草稿 ${drafts.size}", "封存貼文 ${archived.size}", "限動典藏 ${stories.size}").forEachIndexed { i, t ->
                    Tab(tab == i, { tab = i }, text = { Text(t) })
                }
            }
            when (tab) {
                0 -> PostGrid(drafts, "沒有草稿", "在發布頁按「存成草稿」就會出現在這裡。", onOpen = { nav.create("post", it.id) }) { p ->
                    TextButton({ vm.delete(p) }) { Text("刪除", color = Palette.Danger) }
                }
                1 -> PostGrid(archived, "沒有封存的貼文", "封存後只有你看得到，可以隨時取消封存。", onOpen = { nav.post(it.id) }) { p ->
                    TextButton({ vm.unarchive(p) }) { Text("取消封存") }
                }
                else -> if (stories.isEmpty()) EmptyState("沒有限動", "發布過的限時動態 24 小時後會自動收進這裡。") else
                    LazyVerticalGrid(GridCells.Fixed(3), contentPadding = PaddingValues(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(stories, key = { it.id }) { s ->
                            Box(Modifier.aspectRatio(9f / 16f).clip(RoundedCornerShape(10.dp)).clickable { nav.story(meId, archive = true) }) {
                                MediaView(s.mediaUri, s.mediaType, s.illustrationKey, Modifier.fillMaxSize(), showPlayBadge = false)
                                Text(java.text.SimpleDateFormat("M/d", java.util.Locale.TAIWAN).format(java.util.Date(s.createdAt)), color = Color.White,
                                    style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.TopStart).padding(4.dp))
                                if (!s.isActive()) Text("已典藏", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp))
                            }
                        }
                    }
            }
        }
    }
}

@Composable
private fun PostGrid(posts: List<Post>, emptyTitle: String, emptyBody: String, onOpen: (Post) -> Unit, actions: @Composable (Post) -> Unit) {
    if (posts.isEmpty()) { EmptyState(emptyTitle, emptyBody); return }
    LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(posts, key = { it.id }) { p ->
            ParchmentCard(corner = 14.dp, stitched = false) {
                val m = p.media.firstOrNull()
                MediaView(m?.uri, m?.type ?: MediaType.ILLUSTRATION, m?.illustrationKey, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).clickable { onOpen(p) })
                Text(p.caption.ifBlank { "（沒有文字）" }, maxLines = 2, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { actions(p) }
            }
        }
    }
}
