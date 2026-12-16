package com.springrain.wintergreen.domain.usecase

import com.springrain.wintergreen.domain.engine.*
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.domain.repository.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random

sealed interface VeilSignal {
    data object Idle : VeilSignal
    data object Stable : VeilSignal
    data class Weak(val reason: String) : VeilSignal
}

/**
 * 雙模式統一調度器：根據目前模式分流到 LocalOfflineEngine 或 ClaudeRemoteEngine。
 * 兩者讀寫同一套 Room 資料庫，切換模式時資料 100% 保留。
 * 「帷幕另一端」永遠是目前操作身份的對方（預設由 AI 驅動霖蘅；切成霖蘅視角則驅動艾洛）。
 */
class InteractionOrchestrator(
    private val settings: SettingsRepository,
    private val users: UserRepository,
    private val social: SocialRepository,
    private val stories: StoryRepository,
    private val messages: MessageRepository,
    private val memory: MemoryRepository,
    private val localEngine: InteractionEngine,
    private val remoteEngine: InteractionEngine,
    private val promptBuilder: SystemPromptBuilder,
    private val notifier: InteractionNotifier,
    private val random: Random = Random.Default
) {
    private val _signal = MutableStateFlow<VeilSignal>(VeilSignal.Idle)
    val signal: StateFlow<VeilSignal> = _signal.asStateFlow()

    private val _typing = MutableStateFlow(false)
    val typing: StateFlow<Boolean> = _typing.asStateFlow()

    private val replyLock = Mutex()

    private suspend fun engineFor(s: AppSettings): InteractionEngine = if (s.mode == AppMode.AI) remoteEngine else localEngine

    private data class Cast(val me: UserProfile, val other: UserProfile)

    private suspend fun cast(s: AppSettings): Cast? {
        val me = users.getUser(s.identity.userId) ?: return null
        val other = users.getUser(s.identity.counterpart.userId) ?: return null
        return Cast(me, other)
    }

    private fun <T> handle(result: EngineResult<T>, s: AppSettings): T? = when (result) {
        is EngineResult.Success -> { if (s.mode == AppMode.AI) _signal.value = VeilSignal.Stable; result.value }
        is EngineResult.Unavailable -> { if (s.mode == AppMode.AI) _signal.value = VeilSignal.Weak(result.reason); null }
    }

    fun dismissSignal() { _signal.value = VeilSignal.Idle }

    suspend fun switchMode(mode: AppMode) {
        settings.update { it.copy(mode = mode) }
        _signal.value = VeilSignal.Idle
    }

    suspend fun switchIdentity(identity: Identity) {
        settings.update { it.copy(identity = identity) }
    }

    private suspend fun buildPrompt(actor: UserProfile, partner: UserProfile, topic: String, calm: Boolean): Pair<String, AiModeConfig?> {
        val mode = memory.activeConfig()
        val effective = if (calm) memory.configByKey("night_calm") ?: mode else mode
        return promptBuilder.build(actor, partner, effective, memory.all(), topic, calm) to effective
    }

    /** 使用者傳出訊息後，由帷幕另一端回覆。 */
    suspend fun onUserMessage(messageId: Long) = replyLock.withLock {
        val s = settings.current()
        if (s.mode == AppMode.LOCAL && !s.offlineAutoReply) return@withLock
        val cast = cast(s) ?: return@withLock
        val latest = messages.get(messageId) ?: return@withLock
        if (latest.senderId != cast.me.id) return@withLock
        val calm = latest.stickerKey == Stickers.SOS || latest.text.contains("勾衣袖")
        if (calm) notifier.cue(InteractionNotifier.Cue.CRYSTAL)

        val history = messages.recent(30).filter { !it.isDeleted && it.type != MessageType.SYSTEM }.map { m ->
            ChatTurn(fromPartner = m.senderId == cast.me.id, text = describe(m))
        }
        val (prompt, mode) = buildPrompt(cast.other, cast.me, latest.text, calm)
        _typing.value = true
        try {
            if (s.mode == AppMode.LOCAL) delay(900L + random.nextLong(1600L))
            val reply = handle(
                engineFor(s).reply(ReplyContext(cast.other, cast.me, prompt, history, latest.text, latest.stickerKey, latest.type, mode)), s
            ) ?: return@withLock
            val byAi = s.mode == AppMode.AI
            val id = messages.send(cast.other.id, cast.me.id, MessageType.TEXT, reply.text, byAi = byAi)
            reply.stickerKey?.let { messages.send(cast.other.id, cast.me.id, MessageType.STICKER, "", stickerKey = it, byAi = byAi) }
            notifier.cue(InteractionNotifier.Cue.MESSAGE)
            notifier.notifyFromVeil(cast.other.displayName, reply.text, "chat?focus=$id")
            if (byAi) maybeAutoSummarize(s, cast)
        } finally {
            _typing.value = false
        }
    }

    /** 使用者發布貼文／限動／Reel 後，對方可能按讚、留言。 */
    suspend fun onUserPublished(kind: TargetType, id: Long, caption: String) {
        val s = settings.current()
        if (s.mode == AppMode.LOCAL && !s.offlineAutoReply) return
        val cast = cast(s) ?: return
        delay(1500L + random.nextLong(2500L))
        val byAi = s.mode == AppMode.AI
        if (kind != TargetType.STORY) {
            social.setLike(kind, id, cast.other.id, true)
            social.logActivity(cast.other.id, cast.me.id, ActivityType.LIKE, kind.name, id, "對你的${if (kind == TargetType.POST) "貼文" else "Reel"}按了讚", byAi)
            notifier.cue(InteractionNotifier.Cue.LIKE)
        }
        val (prompt, mode) = buildPrompt(cast.other, cast.me, caption, false)
        val plan = handle(
            engineFor(s).autonomous(
                AutonomousContext(cast.other, cast.me, prompt, if (kind == TargetType.STORY) AutonomousAction.MESSAGE else AutonomousAction.COMMENT,
                    emptyList(), emptyList(), caption, mode)
            ), s
        ) ?: return
        if (plan.text.isBlank()) return
        if (kind == TargetType.STORY) {
            val mid = messages.send(cast.other.id, cast.me.id, MessageType.STORY_REPLY, plan.text, refId = id, byAi = byAi)
            social.logActivity(cast.other.id, cast.me.id, ActivityType.STORY_REPLY, "STORY", id, plan.text, byAi)
            notifier.notifyFromVeil(cast.other.displayName, "回覆了你的限時動態：${plan.text}", "chat?focus=$mid")
        } else {
            social.addComment(kind, id, cast.other.id, null, plan.text, byAi)
            social.logActivity(cast.other.id, cast.me.id, ActivityType.COMMENT, kind.name, id, plan.text, byAi)
            notifier.notifyFromVeil(cast.other.displayName, "留言：${plan.text}", if (kind == TargetType.POST) "post/$id" else "reels")
        }
        notifier.cue(InteractionNotifier.Cue.NOTIFY)
    }

    /** 回覆留言（巢狀）：當使用者回覆對方的留言時，對方會再回覆一次。 */
    suspend fun onUserCommented(kind: TargetType, targetId: Long, commentId: Long, text: String) {
        val s = settings.current()
        if (s.mode == AppMode.LOCAL && !s.offlineAutoReply) return
        val cast = cast(s) ?: return
        delay(1200L + random.nextLong(2000L))
        val (prompt, mode) = buildPrompt(cast.other, cast.me, text, false)
        val reply = handle(
            engineFor(s).reply(ReplyContext(cast.other, cast.me, prompt, listOf(ChatTurn(true, "（在貼文留言）$text")), text, null, MessageType.TEXT, mode)), s
        ) ?: return
        val byAi = s.mode == AppMode.AI
        social.addComment(kind, targetId, cast.other.id, commentId, reply.text.take(300), byAi)
        social.logActivity(cast.other.id, cast.me.id, ActivityType.REPLY, kind.name, targetId, reply.text, byAi)
        notifier.cue(InteractionNotifier.Cue.NOTIFY)
    }

    data class AutonomousOutcome(val ran: Boolean, val message: String)

    /**
     * 自主社群行為。force = true 時略過機率、冷卻與免打擾判斷（設定頁的「立即觸發」）。
     */
    suspend fun runAutonomous(force: Boolean = false, forcedAction: AutonomousAction? = null): AutonomousOutcome {
        val s = settings.current()
        if (!force) {
            if (s.mode != AppMode.AI) return AutonomousOutcome(false, "本地模式下不執行自主排程")
            if (!s.autonomousEnabled) return AutonomousOutcome(false, "自主互動已關閉")
        }
        val cast = cast(s) ?: return AutonomousOutcome(false, "角色資料不存在")
        val actor = cast.other
        val now = System.currentTimeMillis()
        val hour = SystemPromptBuilder.hourOf(now)
        val mode = memory.activeConfig()
        if (!force) {
            if (inQuietHours(hour, s.quietStartHour, s.quietEndHour)) return AutonomousOutcome(false, "免打擾時段")
            val dayStart = now - 24 * 3_600_000L
            if (memory.successCountSince(actor.id, dayStart) >= s.dailyLimit) return AutonomousOutcome(false, "已達每日上限 ${s.dailyLimit} 次")
            val last = memory.lastSuccessAt(actor.id) ?: 0L
            if (now - last < s.cooldownMinutes * 60_000L) return AutonomousOutcome(false, "冷卻中")
            if (random.nextFloat() > (mode?.proactivity ?: 0.5f)) return AutonomousOutcome(false, "本輪機率未觸發")
        }
        val action = forcedAction ?: chooseAction(hour, mode)
        val recentOwn = social.recentCaptions(actor.id, 10)
        val recentChat = messages.recent(16).filter { !it.isDeleted }.map { ChatTurn(it.senderId == cast.me.id, describe(it)) }
        val partnerPostId = social.latestPostOf(cast.me.id)
        val targetCaption = partnerPostId?.let { social.post(it, actor.id).first()?.caption }
        val (prompt, effMode) = buildPrompt(actor, cast.me, targetCaption ?: recentChat.lastOrNull()?.text.orEmpty(), false)
        val engine = engineFor(s)
        val plan = handle(engine.autonomous(AutonomousContext(actor, cast.me, prompt, action, recentOwn, recentChat, targetCaption, effMode)), s)
        if (plan == null) {
            memory.log(actor.id, action.name, "引擎無法使用：${(signal.value as? VeilSignal.Weak)?.reason ?: "未知"}", engine.kind, false)
            return AutonomousOutcome(false, "帷幕訊號微弱，未執行")
        }
        val byAi = engine.kind == EngineKind.REMOTE
        val summary = execute(action, plan, actor, cast.me, partnerPostId, byAi) ?: run {
            memory.log(actor.id, action.name, "沒有可互動的目標", engine.kind, false)
            return AutonomousOutcome(false, "沒有可互動的目標")
        }
        memory.log(actor.id, action.name, summary, engine.kind, true)
        return AutonomousOutcome(true, "${action.label}：$summary")
    }

    private suspend fun execute(action: AutonomousAction, plan: AutonomousPlan, actor: UserProfile, partner: UserProfile, partnerPostId: Long?, byAi: Boolean): String? {
        val illustration = plan.illustrationKey ?: Illustrations.keys.filter { it != "pinky_sleeve" }.random(random)
        when (action) {
            AutonomousAction.POST -> {
                val id = social.createPost(actor.id, plan.text, plan.locationTag ?: actor.realmLabel, plan.hashtags,
                    listOf(NewMedia(null, MediaType.ILLUSTRATION, illustration)), isDraft = false, byAi = byAi)
                social.logActivity(actor.id, partner.id, ActivityType.AI_ACTION, "POST", id, "發布了新貼文：${plan.text}", byAi)
                notifier.notifyFromVeil(actor.displayName, "發布了新貼文：${plan.text}", "post/$id")
            }
            AutonomousAction.STORY -> {
                val id = stories.createStory(actor.id, NewMedia(null, MediaType.ILLUSTRATION, illustration), plan.text,
                    plan.hashtags.firstOrNull()?.let { "✦ $it" }, if (actor.identity == Identity.RAINNE) 0xFF5B9A8B else 0xFF2E4F4F, byAi)
                social.logActivity(actor.id, partner.id, ActivityType.AI_ACTION, "STORY", id, "發布了限時動態：${plan.text}", byAi)
                notifier.notifyFromVeil(actor.displayName, "發布了限時動態", "home")
            }
            AutonomousAction.REEL -> {
                val id = stories.createReel(actor.id, null, illustration, plan.text, "原聲・${actor.realmLabel}", byAi)
                social.logActivity(actor.id, partner.id, ActivityType.AI_ACTION, "REEL", id, "發布了 Reel：${plan.text}", byAi)
                notifier.notifyFromVeil(actor.displayName, "發布了新的 Reel", "reels")
            }
            AutonomousAction.NOTE -> {
                messages.setNote(actor.id, plan.text.take(60))
                social.logActivity(actor.id, partner.id, ActivityType.NOTE, null, null, "更新了便利貼：${plan.text.take(60)}", byAi)
            }
            AutonomousAction.LIKE -> {
                val pid = partnerPostId ?: return null
                social.setLike(TargetType.POST, pid, actor.id, true)
                social.logActivity(actor.id, partner.id, ActivityType.LIKE, "POST", pid, "對你的貼文按了讚", byAi)
                notifier.cue(InteractionNotifier.Cue.LIKE)
            }
            AutonomousAction.SAVE -> {
                val pid = partnerPostId ?: return null
                val post = social.post(pid, actor.id).first() ?: return null
                if (!post.savedByMe) social.toggleSave(actor.id, pid)
                social.logActivity(actor.id, partner.id, ActivityType.SAVE, "POST", pid, "收藏了你的貼文", byAi)
            }
            AutonomousAction.COMMENT -> {
                val pid = partnerPostId ?: return null
                if (plan.text.isBlank()) return null
                social.addComment(TargetType.POST, pid, actor.id, null, plan.text, byAi)
                social.logActivity(actor.id, partner.id, ActivityType.COMMENT, "POST", pid, plan.text, byAi)
                notifier.notifyFromVeil(actor.displayName, "留言：${plan.text}", "post/$pid")
            }
            AutonomousAction.MESSAGE -> {
                if (plan.text.isBlank()) return null
                val id = messages.send(actor.id, partner.id, MessageType.TEXT, plan.text, byAi = byAi)
                notifier.notifyFromVeil(actor.displayName, plan.text, "chat?focus=$id")
            }
        }
        notifier.cue(InteractionNotifier.Cue.NOTIFY)
        return plan.text.ifBlank { action.label }.take(80)
    }

    private fun chooseAction(hour: Int, mode: AiModeConfig?): AutonomousAction {
        if (mode?.key == "quiet") return listOf(AutonomousAction.NOTE, AutonomousAction.LIKE, AutonomousAction.LIKE, AutonomousAction.SAVE).random(random)
        val weights: List<Pair<AutonomousAction, Int>> = when (hour) {
            in 5..10 -> listOf(AutonomousAction.POST to 3, AutonomousAction.STORY to 4, AutonomousAction.NOTE to 3, AutonomousAction.MESSAGE to 2, AutonomousAction.LIKE to 2)
            in 11..16 -> listOf(AutonomousAction.POST to 4, AutonomousAction.REEL to 2, AutonomousAction.STORY to 2, AutonomousAction.COMMENT to 3, AutonomousAction.LIKE to 2, AutonomousAction.SAVE to 1)
            in 17..21 -> listOf(AutonomousAction.POST to 3, AutonomousAction.STORY to 3, AutonomousAction.MESSAGE to 3, AutonomousAction.COMMENT to 2, AutonomousAction.REEL to 1)
            else -> listOf(AutonomousAction.MESSAGE to 5, AutonomousAction.NOTE to 3, AutonomousAction.STORY to 1, AutonomousAction.LIKE to 1)
        }
        var r = random.nextInt(weights.sumOf { it.second })
        for ((a, w) in weights) { if (r < w) return a; r -= w }
        return AutonomousAction.NOTE
    }

    /** 手動或自動對近期對話做摘要，寫入長期記憶。 */
    suspend fun summarizeRecent(): String {
        val s = settings.current()
        val cast = cast(s) ?: return "角色資料不存在"
        val transcript = messages.recent(40).filter { !it.isDeleted && it.type != MessageType.SYSTEM }
            .map { ChatTurn(it.senderId == cast.me.id, describe(it)) }
        val existing = memory.all()
        val result = handle(engineFor(s).summarize(cast.other, cast.me, transcript, existing), s) ?: return "帷幕訊號微弱，摘要未完成"
        val now = System.currentTimeMillis()
        memory.upsert(Memory(0, MemoryCategory.SUMMARY, "對話摘要 ${SystemPromptBuilder.formatTime(now)}", result.summary,
            FactType.INFERRED, false, 2, null, now, now, if (s.mode == AppMode.AI) "AUTO_SUMMARY" else "LOCAL_SUMMARY"))
        val titles = existing.map { it.title }.toSet()
        result.memories.filter { it.title !in titles }.forEach {
            memory.upsert(Memory(0, it.category, it.title, it.content, it.factType, false, 3, null, now, now, "AUTO_SUMMARY"))
        }
        return "已新增摘要與 ${result.memories.count { it.title !in titles }} 則記憶"
    }

    private suspend fun maybeAutoSummarize(s: AppSettings, cast: Cast) {
        val lastSummary = memory.all().filter { it.source == "AUTO_SUMMARY" && it.category == MemoryCategory.SUMMARY }.maxOfOrNull { it.createdAt } ?: 0L
        val count = messages.recent(60).count { it.createdAt > lastSummary }
        if (count >= 24) summarizeRecent()
    }

    private fun describe(m: DirectMessage): String = when (m.type) {
        MessageType.TEXT -> m.text
        MessageType.IMAGE -> "（傳了一張照片）${m.text}".trim()
        MessageType.VIDEO -> "（傳了一段影片）${m.text}".trim()
        MessageType.VOICE -> "（傳了一段 ${m.durationMs / 1000} 秒的語音訊息）"
        MessageType.STICKER -> if (m.stickerKey == Stickers.SOS) "（傳了「小指輕勾衣袖」求救暗號貼圖）" else "（傳了貼圖：${Stickers.label(m.stickerKey)}）"
        MessageType.STORY_REPLY -> "（回覆限時動態）${m.text}"
        MessageType.POST_SHARE -> "（分享了一則貼文）${m.text}".trim()
        MessageType.CALL -> "（語音通話紀錄）"
        MessageType.SYSTEM -> m.text
    }

    companion object {
        fun inQuietHours(hour: Int, start: Int, end: Int): Boolean =
            if (start == end) false else if (start < end) hour in start until end else hour >= start || hour < end
    }
}
