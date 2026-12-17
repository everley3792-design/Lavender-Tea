package com.springrain.wintergreen.presentation.messages

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.domain.usecase.VeilSignal
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.*
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette
import com.springrain.wintergreen.presentation.theme.characterColors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val reactionEmojis = listOf("❤️", "🥹", "😂", "🍵", "🔶", "🐰")
private val labradoriteQuips = listOf(
    "拉長石閃了一下橘光：她剛剛一定在想妳。",
    "拉長石：今晚帷幕很薄，適合說真心話。",
    "拉長石發燙中——直覺說，妳該去喝水了。",
    "拉長石閃爍兩次：那隻翠鳥其實還是青椒。",
    "拉長石暖暖的：同一場雨，兩個世界都聽得見。"
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(nav: AppNavigator, focusId: Long) {
    val vm = appViewModel { ChatViewModel(it) }
    val msgs by vm.messages.collectAsStateWithLifecycle()
    val me by vm.me.collectAsStateWithLifecycle()
    val users by vm.users.collectAsStateWithLifecycle()
    val typing by vm.typing.collectAsStateWithLifecycle()
    val signal by vm.signal.collectAsStateWithLifecycle()
    val mode by vm.mode.collectAsStateWithLifecycle()
    val replyTo by vm.replyTo.collectAsStateWithLifecycle()
    val editing by vm.editing.collectAsStateWithLifecycle()
    val query by vm.searchQuery.collectAsStateWithLifecycle()
    val playingId by vm.player.playingId.collectAsStateWithLifecycle()
    val playProgress by vm.player.progress.collectAsStateWithLifecycle()
    val other = users[if (me == "everley") "rainne" else "everley"]
    val list = msgs.orEmpty()
    val listState = rememberLazyListState()
    var searchOpen by remember { mutableStateOf(false) }
    var actionFor by remember { mutableStateOf<DirectMessage?>(null) }
    var stickerPanel by remember { mutableStateOf(false) }
    var quip by remember { mutableStateOf<String?>(null) }
    var flash by remember { mutableIntStateOf(0) }
    var highlightId by remember { mutableLongStateOf(focusId) }

    LaunchedEffect(list.size, me) { vm.markRead() }
    LaunchedEffect(list.size, typing) {
        if (list.isNotEmpty()) {
            val idx = if (highlightId > 0) list.indexOfFirst { it.id == highlightId }.takeIf { it >= 0 } else null
            listState.animateScrollToItem(idx ?: (list.size + if (typing) 1 else 0).coerceAtLeast(1) - 1)
        }
    }
    LaunchedEffect(highlightId) { if (highlightId > 0) { delay(2500); highlightId = -1 } }
    LaunchedEffect(quip) { if (quip != null) { delay(3200); quip = null } }

    val pinned = list.filter { it.isPinned && !it.isDeleted }
    val shown = if (searchOpen && query.isNotBlank()) list.filter { it.text.contains(query, true) } else list
    val lastMineRead = list.lastOrNull { it.senderId == me }

    Scaffold(
        containerColor = Palette.Cream,
        topBar = {
            Column(Modifier.background(Palette.Cream).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "返回", { nav.back() }, size = 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Avatar(other, 36.dp, modifier = Modifier.clickable { other?.let { nav.profile(it.id) } })
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(other?.displayName.orEmpty(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            when {
                                typing -> "正在穿過帷幕輸入…"
                                mode == AppMode.AI && signal is VeilSignal.Weak -> "帷幕訊號微弱"
                                mode == AppMode.AI -> "AI 互動模式・${other?.realmLabel.orEmpty()}"
                                else -> "本地手帳模式・${other?.realmLabel.orEmpty()}"
                            },
                            style = MaterialTheme.typography.labelSmall, color = if (typing) Palette.Lake else Palette.Wood
                        )
                    }
                    Box(Modifier.clickable { flash++; vm.crystal(); quip = labradoriteQuips.random() }.padding(6.dp)) {
                        CrystalGlow(Palette.Sunset, size = 12.dp)
                    }
                    RoundIconButton(Icons.Outlined.Call, "靈脈語音通話", { nav.call("out") }, size = 40.dp, tint = Palette.Lake)
                    Spacer(Modifier.width(8.dp))
                    RoundIconButton(Icons.Outlined.Search, "搜尋聊天", { searchOpen = !searchOpen; if (!searchOpen) vm.searchQuery.value = "" }, size = 40.dp,
                        background = if (searchOpen) Palette.Butter else Palette.Parchment)
                }
                AnimatedVisibility(searchOpen) {
                    OutlinedTextField(query, { vm.searchQuery.value = it }, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        placeholder = { Text("搜尋聊天紀錄") }, singleLine = true, shape = RoundedCornerShape(50))
                }
                if (pinned.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().clickable { highlightId = pinned.last().id }.background(Palette.MoonWhite).padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PushPin, null, tint = Palette.Lake, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("置頂：${preview(pinned.last())}", style = MaterialTheme.typography.labelMedium, maxLines = 1, color = Palette.WoodDeep)
                    }
                }
                VeilSignalBanner(if (mode == AppMode.AI) signal else VeilSignal.Idle, onSwitchLocal = vm::switchToLocal, onDismiss = vm::dismissSignal)
            }
        },
        bottomBar = {
            ChatInput(vm, replyTo, editing, stickerPanel, onToggleStickers = { stickerPanel = !stickerPanel }, users = users)
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(shown, key = { it.id }) { m ->
                    MessageBubble(
                        m = m, mine = m.senderId == me, sender = users[m.senderId], highlighted = m.id == highlightId,
                        showRead = m.id == lastMineRead?.id && m.readAt != null,
                        playing = playingId == m.id, playProgress = if (playingId == m.id) playProgress else 0f,
                        onPlay = { m.mediaUri?.let { u -> vm.player.toggle(m.id, u) } },
                        onLongPress = { actionFor = m },
                        onSwipeReply = { vm.replyTo.value = m },
                        onOpenPost = { id -> nav.post(id) },
                        onReplyJump = { id -> highlightId = id }
                    )
                }
                if (typing) item { TypingBubble(other) }
            }
            // 拉長石夕陽橘光彩蛋
            LabradoriteFlash(flash)
            AnimatedVisibility(quip != null, Modifier.align(Alignment.TopCenter).padding(top = 12.dp), enter = fadeIn() + slideInVertically(), exit = fadeOut()) {
                Text(quip.orEmpty(), color = Palette.WoodDeep, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(Color(0xFFFBE1C9), Palette.Mist))).padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
    }

    actionFor?.let { m ->
        MessageActions(m, mine = m.senderId == me, onDismiss = { actionFor = null },
            onReact = { vm.react(m, it); actionFor = null },
            onReply = { vm.replyTo.value = m; actionFor = null },
            onPin = { vm.togglePin(m); actionFor = null },
            onEdit = { vm.editing.value = m; actionFor = null },
            onRecall = { vm.recall(m); actionFor = null },
            onDelete = { vm.deleteForever(m); actionFor = null })
    }
}

fun preview(m: DirectMessage): String = when {
    m.isDeleted -> "訊息已收回"
    m.type == MessageType.TEXT || m.type == MessageType.STORY_REPLY -> m.text
    m.type == MessageType.IMAGE -> "📷 照片"
    m.type == MessageType.VIDEO -> "🎞 影片"
    m.type == MessageType.VOICE -> "🎙 語音 ${m.durationMs / 1000} 秒"
    m.type == MessageType.STICKER -> "貼圖：${Stickers.label(m.stickerKey)}"
    m.type == MessageType.POST_SHARE -> "分享了一則貼文"
    m.type == MessageType.CALL -> "📞 ${m.text}"
    else -> m.text
}

@Composable
private fun LabradoriteFlash(trigger: Int) {
    if (trigger == 0) return
    val a = remember(trigger) { Animatable(0.55f) }
    LaunchedEffect(trigger) { a.animateTo(0f, tween(1400, easing = FastOutSlowInEasing)) }
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Palette.Sunset.copy(alpha = a.value), Palette.Amber.copy(alpha = a.value * 0.4f), Color.Transparent))))
}

@Composable
private fun TypingBubble(other: UserProfile?) {
    val tr = rememberInfiniteTransition(label = "typing")
    Row(verticalAlignment = Alignment.Bottom) {
        Avatar(other, 26.dp)
        Spacer(Modifier.width(6.dp))
        Row(Modifier.clip(RoundedCornerShape(18.dp)).background(Palette.Parchment).border(2.dp, Palette.Ink, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
            repeat(3) { i ->
                val y by tr.animateFloat(0f, -6f, infiniteRepeatable(tween(420, delayMillis = i * 140), RepeatMode.Reverse), label = "dot$i")
                Box(Modifier.padding(horizontal = 2.dp).offset { IntOffset(0, y.roundToInt()) }.size(7.dp).clip(CircleShape).background(Palette.Lake))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    m: DirectMessage, mine: Boolean, sender: UserProfile?, highlighted: Boolean, showRead: Boolean,
    playing: Boolean, playProgress: Float,
    onPlay: () -> Unit, onLongPress: () -> Unit, onSwipeReply: () -> Unit, onOpenPost: (Long) -> Unit, onReplyJump: (Long) -> Unit
) {
    if (m.type == MessageType.SYSTEM) {
        Text(m.text, style = MaterialTheme.typography.labelSmall, color = Palette.Wood, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        return
    }
    val colors = characterColors(m.senderId)
    var drag by remember { mutableFloatStateOf(0f) }
    val animDrag by animateFloatAsState(drag, label = "drag")
    val appear = remember { Animatable(0.85f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(Spring.DampingRatioMediumBouncy)) }
    val bg = when {
        highlighted -> Palette.Mist
        mine -> colors.soft
        else -> Palette.Parchment
    }
    val fg = Palette.Ink
    val bubbleShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = if (mine) 22.dp else 6.dp, bottomEnd = if (mine) 6.dp else 22.dp)
    val outlined = !(m.type == MessageType.STICKER && !m.isDeleted)

    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        Box(Modifier.fillMaxWidth()) {
            if (animDrag > 30f) Icon(Icons.AutoMirrored.Filled.Reply, null, tint = Palette.Wood.copy(alpha = (animDrag / 120f).coerceIn(0f, 1f)),
                modifier = Modifier.align(if (mine) Alignment.CenterEnd else Alignment.CenterStart))
            Row(
                Modifier.align(if (mine) Alignment.CenterEnd else Alignment.CenterStart)
                    .offset { IntOffset(if (mine) -animDrag.roundToInt() else animDrag.roundToInt(), 0) }
                    .graphicsLayer { scaleX = appear.value; scaleY = appear.value }
                    .pointerInput(m.id) {
                        detectHorizontalDragGestures(
                            onDragEnd = { if (drag > 110f) onSwipeReply(); drag = 0f },
                            onDragCancel = { drag = 0f }
                        ) { _, delta -> drag = (drag + if (mine) -delta else delta).coerceIn(0f, 160f) }
                    },
                verticalAlignment = Alignment.Bottom
            ) {
                if (!mine) { Avatar(sender, 26.dp); Spacer(Modifier.width(6.dp)) }
                Column(
                    Modifier.widthIn(max = 280.dp)
                        .clip(bubbleShape)
                        .then(if (outlined) Modifier.border(2.dp, if (mine) colors.primary else Palette.Ink, bubbleShape) else Modifier)
                        .background(if (m.type == MessageType.STICKER && !m.isDeleted) Color.Transparent else bg)
                        .combinedClickable(onClick = {
                            when {
                                m.type == MessageType.VOICE -> onPlay()
                                m.type == MessageType.POST_SHARE -> m.refId?.let(onOpenPost)
                            }
                        }, onLongClick = onLongPress)
                        .padding(if (m.type == MessageType.IMAGE || m.type == MessageType.VIDEO || m.type == MessageType.STICKER) 4.dp else 12.dp)
                ) {
                    m.replyTo?.let { r ->
                        Text("↩ ${preview(r)}", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.75f), maxLines = 2,
                            modifier = Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(8.dp)).background(fg.copy(alpha = 0.1f))
                                .clickable { onReplyJump(r.id) }.padding(6.dp))
                    }
                    if (m.isDeleted) {
                        Text("訊息已收回", style = MaterialTheme.typography.bodyMedium, color = fg.copy(alpha = 0.6f))
                    } else when (m.type) {
                        MessageType.TEXT -> Text(m.text, style = MaterialTheme.typography.bodyLarge, color = fg)
                        MessageType.STORY_REPLY -> {
                            Text("回覆了限時動態", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.7f))
                            Text(m.text, style = MaterialTheme.typography.bodyLarge, color = fg)
                        }
                        MessageType.IMAGE -> MediaView(m.mediaUri, MediaType.IMAGE, null, Modifier.size(220.dp, 260.dp).clip(RoundedCornerShape(14.dp)))
                        MessageType.VIDEO -> {
                            var play by remember { mutableStateOf(false) }
                            Box(Modifier.size(220.dp, 300.dp).clip(RoundedCornerShape(14.dp)).clickable { play = !play }) {
                                if (play && m.mediaUri != null) VideoPlayer(m.mediaUri, playing = true, muted = false, modifier = Modifier.fillMaxSize(), loop = false)
                                else MediaView(m.mediaUri, MediaType.VIDEO, null, Modifier.fillMaxSize())
                            }
                        }
                        MessageType.VOICE -> VoiceBubble(m, playing, playProgress, fg)
                        MessageType.STICKER -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IllustrationArt(m.stickerKey, Modifier.size(120.dp).clip(RoundedCornerShape(20.dp)), animated = true)
                            Text(Stickers.label(m.stickerKey), style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
                        }
                        MessageType.POST_SHARE -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Article, null, tint = fg)
                                Spacer(Modifier.width(6.dp))
                                Text("分享了一則貼文・點擊查看", style = MaterialTheme.typography.labelLarge, color = fg)
                            }
                            if (m.text.isNotBlank()) Text(m.text, style = MaterialTheme.typography.bodyMedium, color = fg, modifier = Modifier.padding(top = 4.dp))
                        }
                        MessageType.CALL -> Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Call, null, tint = fg, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(m.text, style = MaterialTheme.typography.bodyMedium, color = fg)
                        }
                        MessageType.SYSTEM -> Unit
                    }
                }
            }
        }
        if (m.reactions.isNotEmpty()) {
            Text(m.reactions.joinToString(" ") { it.emoji }, modifier = Modifier.padding(horizontal = 36.dp).offset(y = (-4).dp)
                .clip(RoundedCornerShape(50)).background(Palette.Parchment).border(1.5.dp, Palette.Ink, RoundedCornerShape(50)).padding(horizontal = 6.dp, vertical = 2.dp))
        }
        Row(Modifier.padding(horizontal = if (mine) 4.dp else 36.dp)) {
            Text(clockTime(m.createdAt) + (if (m.editedAt != null && !m.isDeleted) "・已編輯" else "") + if (m.isPinned) "・📌" else "",
                style = MaterialTheme.typography.labelSmall, color = Palette.Earth)
            if (showRead) Text("・已讀", style = MaterialTheme.typography.labelSmall, color = Palette.Lake)
        }
    }
}

@Composable
private fun VoiceBubble(m: DirectMessage, playing: Boolean, progress: Float, fg: Color) {
    val tr = rememberInfiniteTransition(label = "wave")
    val pulse by tr.animateFloat(0.85f, 1.15f, infiniteRepeatable(tween(400), RepeatMode.Reverse), label = "pulse")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "暫停" else "播放", tint = fg)
        Spacer(Modifier.width(6.dp))
        val wave = m.waveform.ifEmpty { List(30) { 0.3f } }
        Canvas(Modifier.width(150.dp).height(30.dp)) {
            val step = size.width / wave.size
            wave.forEachIndexed { i, v ->
                val h = size.height * v.coerceIn(0.08f, 1f) * (if (playing) pulse.coerceAtMost(1f + v * 0.15f) else 1f)
                val x = i * step + step / 2
                val played = i.toFloat() / wave.size <= progress
                drawLine(if (played) fg else fg.copy(alpha = 0.4f), Offset(x, (size.height - h) / 2), Offset(x, (size.height + h) / 2), step * 0.6f, StrokeCap.Round)
            }
        }
        Spacer(Modifier.width(6.dp))
        Text("${m.durationMs / 1000}″", style = MaterialTheme.typography.labelMedium, color = fg)
    }
}

@Composable
private fun MessageActions(
    m: DirectMessage, mine: Boolean, onDismiss: () -> Unit, onReact: (String) -> Unit, onReply: () -> Unit,
    onPin: () -> Unit, onEdit: () -> Unit, onRecall: () -> Unit, onDelete: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Palette.Parchment) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            reactionEmojis.forEach { e ->
                Text(e, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.clip(CircleShape).clickable { onReact(e) }.padding(8.dp))
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Palette.Linen)
        @Composable fun item(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, color: Color = Palette.WoodDeep, onClick: () -> Unit) =
            ListItem(headlineContent = { Text(label, color = color) }, leadingContent = { Icon(icon, null, tint = color) },
                modifier = Modifier.clickable(onClick = onClick), colors = ListItemDefaults.colors(containerColor = Palette.Parchment))
        if (!m.isDeleted) {
            item(Icons.AutoMirrored.Filled.Reply, "回覆", onClick = onReply)
            if (m.text.isNotBlank()) item(Icons.Outlined.ContentCopy, "複製") { clipboard.setText(AnnotatedString(m.text)); onDismiss() }
            item(Icons.Outlined.PushPin, if (m.isPinned) "取消置頂" else "置頂訊息", onClick = onPin)
            if (mine && m.type == MessageType.TEXT) item(Icons.Outlined.Edit, "編輯", onClick = onEdit)
            if (mine) item(Icons.Outlined.Undo, "收回", onClick = onRecall)
        }
        item(Icons.Outlined.Delete, "從本機刪除", Palette.Danger, onClick = onDelete)
        Spacer(Modifier.navigationBarsPadding().height(12.dp))
    }
}

@Composable
private fun ChatInput(
    vm: ChatViewModel, replyTo: DirectMessage?, editing: DirectMessage?, stickerPanel: Boolean,
    onToggleStickers: () -> Unit, users: Map<String, UserProfile>
) {
    val ctx = LocalContext.current
    var text by remember(editing?.id) { mutableStateOf(editing?.text.orEmpty()) }
    var recording by remember { mutableStateOf(false) }
    val level by vm.recorder.level.collectAsStateWithLifecycle()
    val elapsed by vm.recorder.elapsed.collectAsStateWithLifecycle()
    var permissionDenied by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { vm.sendMedia(it) }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) recording = vm.startRecording() else permissionDenied = true
    }

    Surface(color = Palette.Cream) {
        Column(Modifier.navigationBarsPadding().imePadding()) {
            (replyTo ?: editing)?.let { r ->
                Row(Modifier.fillMaxWidth().background(Palette.MoonWhite).padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        (if (editing != null) "編輯訊息：" else "回覆 ${users[r.senderId]?.nicknames?.substringBefore("／").orEmpty()}：") + preview(r),
                        style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.weight(1f), color = Palette.WoodDeep
                    )
                    IconButton({ vm.replyTo.value = null; vm.editing.value = null; text = "" }, Modifier.size(28.dp)) { Icon(Icons.Default.Close, "取消") }
                }
            }
            if (permissionDenied) Text("需要麥克風權限才能錄製語音訊息（可在系統設定中開啟）", style = MaterialTheme.typography.labelSmall,
                color = Palette.Danger, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            if (recording) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size((14 + level * 16).dp).clip(CircleShape).background(Palette.Heart))
                    Spacer(Modifier.width(10.dp))
                    Text("錄音中 ${elapsed / 1000}.${(elapsed % 1000) / 100}″", Modifier.weight(1f), color = Palette.WoodDeep)
                    TextButton({ vm.stopRecording(false); recording = false }) { Text("取消", color = Palette.Danger) }
                    DuoButton("傳送", { vm.stopRecording(true); recording = false }, compact = true, color = Palette.Lake, icon = Icons.AutoMirrored.Filled.Send)
                }
            } else {
                Row(Modifier.padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundIconButton(Icons.Outlined.Image, "傳送照片或影片", { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                        size = 40.dp, tint = Palette.Lake)
                    Spacer(Modifier.width(6.dp))
                    RoundIconButton(Icons.Outlined.EmojiNature, "貼圖", onToggleStickers, size = 40.dp, tint = Palette.Ink,
                        background = if (stickerPanel) Palette.Butter else Palette.Parchment)
                    Spacer(Modifier.width(6.dp))
                    OutlinedTextField(text, { text = it }, Modifier.weight(1f), placeholder = { Text("傳訊息穿過帷幕…") }, maxLines = 5,
                        shape = RoundedCornerShape(24.dp))
                    Spacer(Modifier.width(6.dp))
                    val accent = com.springrain.wintergreen.presentation.theme.LocalActiveColors.current.primary
                    if (text.isBlank()) {
                        RoundIconButton(Icons.Outlined.Mic, "錄製語音", {
                            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) recording = vm.startRecording()
                            else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                        }, size = 46.dp, tint = Palette.Ink)
                    } else {
                        RoundIconButton(Icons.AutoMirrored.Filled.Send, "送出", { vm.sendText(text); text = "" }, size = 46.dp, tint = Color.White, background = accent)
                    }
                }
            }
            AnimatedVisibility(stickerPanel) {
                LazyVerticalGrid(GridCells.Fixed(4), Modifier.height(220.dp).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Stickers.all) { s ->
                        Column(Modifier.duoPress { vm.sendSticker(s.key) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            IllustrationArt(s.key, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).border(2.dp, if (s.key == Stickers.SOS) Palette.Lavender else Palette.Ink, RoundedCornerShape(16.dp)))
                            Text(s.label.substringBefore("（"), style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                color = if (s.key == Stickers.SOS) Palette.Lavender else Palette.Wood)
                        }
                    }
                }
            }
        }
    }
}
