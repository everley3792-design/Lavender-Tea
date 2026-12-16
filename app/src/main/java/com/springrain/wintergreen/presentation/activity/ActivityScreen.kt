package com.springrain.wintergreen.presentation.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.springrain.wintergreen.di.AppContainer
import com.springrain.wintergreen.domain.model.ActivityItem
import com.springrain.wintergreen.domain.model.ActivityType
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.*
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ActivityViewModel(private val c: AppContainer) : ViewModel() {
    private val me = c.settings.settings.map { it.identity.userId }.distinctUntilChanged()
    val items = me.flatMapLatest { c.social.activities(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val users = c.users.observeUsers().stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val logs = c.memory.scheduleLogs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun markRead() = viewModelScope.launch { c.social.markActivitiesRead(c.settings.current().identity.userId) }
}

@Composable
fun ActivityScreen(nav: AppNavigator) {
    val vm = appViewModel { ActivityViewModel(it) }
    val items by vm.items.collectAsStateWithLifecycle()
    val users by vm.users.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf<ActivityType?>(null) }
    DisposableEffect(Unit) { onDispose { vm.markRead() } }

    Scaffold(containerColor = Palette.Cream, topBar = {
        TopAppBar(title = { Text("通知與活動") }, navigationIcon = { IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Palette.Cream))
    }) { pad ->
        val list = items
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            if (list != null) item {
                // 互動歷史統計
                ParchmentCard(Modifier.padding(12.dp).fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Stat("讚", list.count { it.type == ActivityType.LIKE })
                        Stat("留言", list.count { it.type == ActivityType.COMMENT || it.type == ActivityType.REPLY })
                        Stat("限動回覆", list.count { it.type == ActivityType.STORY_REPLY })
                        Stat("收藏", list.count { it.type == ActivityType.SAVE })
                        Stat("AI 主動", list.count { it.byAi })
                    }
                }
                Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(filter == null, { filter = null }, { Text("全部") })
                    listOf(ActivityType.LIKE to "讚", ActivityType.COMMENT to "留言", ActivityType.AI_ACTION to "動態", ActivityType.STORY_REPLY to "限動").forEach { (t, l) ->
                        FilterChip(filter == t, { filter = if (filter == t) null else t }, { Text(l) })
                    }
                }
            }
            val shown = list.orEmpty().filter { filter == null || it.type == filter }
            if (list != null && shown.isEmpty()) item { EmptyState("目前沒有新的動靜", "帷幕另一端的互動會出現在這裡。") }
            items(shown, key = { it.id }) { a -> ActivityRow(a, users[a.actorId], nav) }
        }
    }
}

@Composable
private fun Stat(label: String, n: Int) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text("$n", style = MaterialTheme.typography.titleLarge, color = Palette.Holly)
    Text(label, style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
}

@Composable
private fun ActivityRow(a: ActivityItem, actor: com.springrain.wintergreen.domain.model.UserProfile?, nav: AppNavigator) {
    Row(
        Modifier.fillMaxWidth().clickable {
            when (a.targetType) {
                "POST" -> a.targetId?.let { nav.post(it) }
                "REEL" -> nav.reels()
                "STORY" -> nav.chat()
                else -> if (a.type == ActivityType.NOTE) nav.inbox()
            }
        }.background(if (!a.isRead) Palette.MoonWhite.copy(alpha = 0.6f) else Palette.Cream).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(actor, 42.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(actor?.handle ?: a.actorId) }
                append(" ")
                append(when (a.type) {
                    ActivityType.LIKE -> a.preview
                    ActivityType.COMMENT -> "留言：${a.preview}"
                    ActivityType.REPLY -> "回覆了你：${a.preview}"
                    ActivityType.STORY_REPLY -> "回覆了你的限動：${a.preview}"
                    ActivityType.SAVE -> "收藏了你的貼文"
                    else -> a.preview
                })
            }, style = MaterialTheme.typography.bodyMedium, maxLines = 3, color = Palette.WoodDeep)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(relativeTime(a.createdAt), style = MaterialTheme.typography.labelSmall, color = Palette.Earth)
                if (a.byAi) {
                    Spacer(Modifier.width(6.dp))
                    Text("AI 主動", style = MaterialTheme.typography.labelSmall, color = Palette.Lavender,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Palette.Mist).padding(horizontal = 6.dp))
                }
            }
        }
        if (!a.isRead) CrystalGlow(Palette.Sunset, size = 6.dp)
    }
}
