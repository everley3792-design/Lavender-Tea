package com.springrain.wintergreen.domain.engine

import com.springrain.wintergreen.domain.model.*

data class ChatTurn(val fromPartner: Boolean, val text: String)

/** 引擎回覆結果：Unavailable 代表帷幕訊號微弱（後端未設定／斷線／逾時），呼叫端必須優雅降級。 */
sealed interface EngineResult<out T> {
    data class Success<T>(val value: T) : EngineResult<T>
    data class Unavailable(val reason: String) : EngineResult<Nothing>
}

data class ReplyContext(
    val actor: UserProfile,
    val partner: UserProfile,
    val systemPrompt: String,
    val history: List<ChatTurn>,
    val latestText: String,
    val latestSticker: String?,
    val latestType: MessageType,
    val mode: AiModeConfig?,
    val now: Long = System.currentTimeMillis()
)

data class ChatReply(val text: String, val stickerKey: String? = null)

data class AutonomousContext(
    val actor: UserProfile,
    val partner: UserProfile,
    val systemPrompt: String,
    val action: AutonomousAction,
    val recentOwnPosts: List<String>,
    val recentChat: List<ChatTurn>,
    val targetCaption: String?,
    val mode: AiModeConfig?,
    val now: Long = System.currentTimeMillis()
)

data class AutonomousPlan(
    val text: String,
    val illustrationKey: String? = null,
    val locationTag: String? = null,
    val hashtags: List<String> = emptyList()
)

data class MemoryDraft(val category: MemoryCategory, val title: String, val content: String, val factType: FactType)

data class SummaryResult(val summary: String, val memories: List<MemoryDraft>)

/** 兩種引擎共用的介面：LocalOfflineEngine（零 API）與 ClaudeRemoteEngine（後端代理）。 */
interface InteractionEngine {
    val kind: EngineKind
    suspend fun reply(ctx: ReplyContext): EngineResult<ChatReply>
    suspend fun autonomous(ctx: AutonomousContext): EngineResult<AutonomousPlan>
    suspend fun summarize(actor: UserProfile, partner: UserProfile, transcript: List<ChatTurn>, existing: List<Memory>): EngineResult<SummaryResult>
}
