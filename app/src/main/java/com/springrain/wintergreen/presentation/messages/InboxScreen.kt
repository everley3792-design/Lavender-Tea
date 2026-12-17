package com.springrain.wintergreen.presentation.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CallMissed
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.springrain.wintergreen.domain.model.CallStatus
import com.springrain.wintergreen.domain.model.StatusNote
import com.springrain.wintergreen.domain.model.UserProfile
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.*
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette

@Composable
fun InboxScreen(nav: AppNavigator) {
    val vm = appViewModel { ChatViewModel(it) }
    val me by vm.me.collectAsStateWithLifecycle()
    val users by vm.users.collectAsStateWithLifecycle()
    val msgs by vm.messages.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val calls by vm.calls.collectAsStateWithLifecycle()
    val typing by vm.typing.collectAsStateWithLifecycle()
    val otherId = if (me == "everley") "rainne" else "everley"
    val other = users[otherId]
    val last = msgs?.lastOrNull()
    val unread = msgs.orEmpty().count { it.senderId == otherId && it.readAt == null }
    var editNote by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    val activeNotes = notes.filter { it.expiresAt > now }

    Scaffold(
        containerColor = Palette.Cream,
        topBar = {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "返回", { nav.back() })
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text("私訊", style = MaterialTheme.typography.headlineSmall)
                    Text(users[me]?.handle?.let { "@$it" }.orEmpty(), style = MaterialTheme.typography.labelMedium, color = Palette.Earth)
                }
                RoundIconButton(Icons.Outlined.Science, "本地離線語音測試", { nav.call("test") }, tint = Palette.Lavender)
                RoundIconButton(Icons.Outlined.Call, "語音通話", { nav.call("out") }, tint = Color.White, background = Palette.Lake)
            }
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    item { NoteBubble(users[me], activeNotes.firstOrNull { it.authorId == me }, mine = true) { editNote = true } }
                    item { NoteBubble(other, activeNotes.firstOrNull { it.authorId == otherId }, mine = false) { nav.chat() } }
                }
            }
            item { SectionHeader("訊息") }
            item {
              DuoCard(Modifier.fillMaxWidth().padding(horizontal = 14.dp), onClick = { nav.chat() }, corner = 24.dp) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(other, 56.dp, ring = true, unseen = unread > 0)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(other?.displayName.orEmpty(), fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.Medium)
                        Text(
                            when {
                                typing -> "正在輸入…"
                                last == null -> "還沒有訊息，先說聲雨夜好？"
                                else -> (if (last.senderId == me) "你：" else "") + preview(last) + "・" + relativeTime(last.createdAt)
                            },
                            style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (unread > 0 || typing) Palette.WoodDeep else Palette.Earth
                        )
                    }
                    if (unread > 0) Box(Modifier.size(22.dp).clip(CircleShape).background(Palette.Heart), contentAlignment = Alignment.Center) {
                        Text("$unread", style = MaterialTheme.typography.labelSmall, color = Palette.Parchment)
                    }
                }
              }
            }
            if (calls.isNotEmpty()) {
                item { Spacer(Modifier.height(10.dp)); SectionHeader("通話紀錄") }
                items(calls.take(30), key = { it.id }) { log ->
                    val outgoing = log.callerId == me
                    val ok = log.status == CallStatus.CONNECTED || log.status == CallStatus.LOCAL_TEST
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(CircleShape).background(if (ok) Palette.MoonWhite else Palette.Peach).border(2.dp, Palette.Ink, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(if (!ok) Icons.Outlined.CallMissed else Icons.Outlined.Call, null, Modifier.size(18.dp),
                                tint = if (ok) Palette.Lake else Palette.Danger)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                when (log.status) {
                                    CallStatus.CONNECTED -> if (outgoing) "撥出的靈脈通話" else "接聽的靈脈通話"
                                    CallStatus.MISSED -> "未接通話"
                                    CallStatus.DECLINED -> "已拒接"
                                    CallStatus.FAILED -> "帷幕訊號中斷"
                                    CallStatus.LOCAL_TEST -> "本地離線語音測試"
                                }, style = MaterialTheme.typography.bodyMedium
                            )
                            Text(relativeTime(log.startedAt), style = MaterialTheme.typography.labelSmall, color = Palette.Earth)
                        }
                        if (log.durationSec > 0) Text("%d:%02d".format(log.durationSec / 60, log.durationSec % 60), style = MaterialTheme.typography.labelMedium, color = Palette.Wood)
                    }
                }
            }
        }
    }

    if (editNote) {
        var text by remember { mutableStateOf(activeNotes.firstOrNull { it.authorId == me }?.text.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editNote = false },
            title = { Text("留一則便利貼（24 小時）") },
            text = {
                OutlinedTextField(text, { if (it.length <= 60) text = it }, placeholder = { Text("今天的心情、想喝的湯…") },
                    supportingText = { Text("${text.length}/60") })
            },
            confirmButton = { TextButton({ vm.setNote(text); editNote = false }) { Text("分享") } },
            dismissButton = {
                TextButton({ vm.setNote(""); editNote = false }) { Text("清除便利貼", color = Palette.Danger) }
            }
        )
    }
}

@Composable
private fun NoteBubble(user: UserProfile?, note: StatusNote?, mine: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(96.dp).duoPress(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.BottomCenter) {
            Text(
                note?.text ?: if (mine) "＋ 留便利貼" else "…",
                style = MaterialTheme.typography.labelSmall, maxLines = 3, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (mine) Palette.Peach else Palette.MoonWhite)
                    .border(2.dp, Palette.Ink, RoundedCornerShape(14.dp)).padding(horizontal = 8.dp, vertical = 6.dp),
                color = if (note == null) Palette.Earth else Palette.WoodDeep
            )
        }
        Spacer(Modifier.height(4.dp))
        Avatar(user, 60.dp)
        Text(if (mine) "你的便利貼" else user?.displayName?.substringBefore(" ").orEmpty(), style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}
