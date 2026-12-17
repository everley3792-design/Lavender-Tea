package com.springrain.wintergreen.presentation.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Collections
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
import com.springrain.wintergreen.domain.model.Post
import com.springrain.wintergreen.domain.model.SearchResults
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.*
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class ExploreViewModel(c: AppContainer, initial: String) : ViewModel() {
    val query = MutableStateFlow(initial)
    private val viewer = c.settings.settings.map { it.identity.userId }.distinctUntilChanged()
    val all: StateFlow<List<Post>?> = viewer.flatMapLatest { c.social.feed(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val results: StateFlow<SearchResults> = combine(query.debounce(200), viewer) { q, v -> q to v }
        .flatMapLatest { (q, v) -> c.search(q, v) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchResults())
}

@Composable
fun ExploreScreen(nav: AppNavigator, initialQuery: String) {
    val vm = appViewModel(key = "explore-$initialQuery") { ExploreViewModel(it, initialQuery) }
    val query by vm.query.collectAsStateWithLifecycle()
    val all by vm.all.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val searching = query.isNotBlank()

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        OutlinedTextField(
            query, { vm.query.value = it },
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            placeholder = { Text("搜尋貼文、#標籤、記憶與聊天紀錄") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = { if (searching) IconButton({ vm.query.value = "" }) { Icon(Icons.Default.Close, "清除") } },
            singleLine = true, shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Palette.Parchment, focusedContainerColor = Palette.Parchment, unfocusedBorderColor = Palette.Ink, focusedBorderColor = com.springrain.wintergreen.presentation.theme.LocalActiveColors.current.primary)
        )
        val posts = if (searching) results.posts else all.orEmpty()
        LazyVerticalStaggeredGrid(
            StaggeredGridCells.Fixed(2), Modifier.fillMaxSize(),
            contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalItemSpacing = 8.dp
        ) {
            if (searching) {
                if (results.hashtags.isNotEmpty()) item(span = StaggeredGridItemSpan.FullLine) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        results.hashtags.take(6).forEach { tag ->
                            AssistChip(onClick = { vm.query.value = tag }, label = { Text("#$tag") })
                        }
                    }
                }
                if (results.memories.isNotEmpty()) item(span = StaggeredGridItemSpan.FullLine) {
                    ResultSection("長期記憶", results.memories.take(4).map { it.title to it.content }) { nav.memory() }
                }
                if (results.messages.isNotEmpty()) item(span = StaggeredGridItemSpan.FullLine) {
                    ResultSection("聊天紀錄", results.messages.take(4).map { clockTime(it.createdAt) to it.text }) { nav.chat(results.messages.first().id) }
                }
                item(span = StaggeredGridItemSpan.FullLine) {
                    Text("貼文（${posts.size}）", style = MaterialTheme.typography.titleSmall, color = Palette.Wood)
                }
                if (posts.isEmpty() && results.memories.isEmpty() && results.messages.isEmpty()) item(span = StaggeredGridItemSpan.FullLine) {
                    EmptyState("找不到「$query」", "試試別的關鍵字，例如：蛤蜊湯、Momo、塔羅。")
                }
            }
            items(posts, key = { it.id }) { post ->
                val tall = (post.id % 3L) == 0L
                Box(Modifier.fillMaxWidth().aspectRatio(if (tall) 0.7f else 1f).duoPress { nav.post(post.id) }.clip(RoundedCornerShape(18.dp)).border(2.dp, Palette.Ink, RoundedCornerShape(18.dp))) {
                    val m = post.media.firstOrNull()
                    MediaView(m?.uri, m?.type ?: com.springrain.wintergreen.domain.model.MediaType.ILLUSTRATION, m?.illustrationKey, Modifier.fillMaxSize(), showPlayBadge = false)
                    if (post.media.size > 1) Icon(Icons.Outlined.Collections, null, tint = Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp))
                    Text(post.locationTag, color = Color.White, style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).clip(RoundedCornerShape(50)).background(Palette.Ink.copy(alpha = 0.78f)).padding(horizontal = 8.dp, vertical = 3.dp))
                }
            }
        }
    }
}

@Composable
private fun ResultSection(title: String, rows: List<Pair<String, String>>, onOpen: () -> Unit) {
    ParchmentCard(Modifier.fillMaxWidth().duoPress(onClick = onOpen), corner = 16.dp, stitched = false) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Lake)
            rows.forEach { (a, b) ->
                Text("$a・$b", style = MaterialTheme.typography.bodySmall, color = Palette.WoodDeep, maxLines = 2, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
