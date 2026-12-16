package com.springrain.wintergreen.data.engine

import com.springrain.wintergreen.data.remote.*
import com.springrain.wintergreen.domain.engine.*
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.domain.repository.SettingsRepository
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import retrofit2.HttpException
import java.io.IOException

/**
 * 透過使用者自架的後端代理呼叫 Claude（Anthropic Messages API）。
 * 任何設定缺漏、網路中斷、逾時或非 2xx 回應都轉為 EngineResult.Unavailable，由 UI 顯示「世界帷幕訊號微弱」，絕不崩潰或假裝成功。
 */
class ClaudeRemoteEngine(
    private val api: ClaudeProxyApi,
    private val settings: SettingsRepository
) : InteractionEngine {

    override val kind = EngineKind.REMOTE

    private suspend fun endpoint(path: String): Pair<String, String>? {
        val s = settings.current()
        if (s.backendUrl.isBlank()) return null
        return s.backendUrl.trimEnd('/') + path to "Bearer ${s.backendToken}"
    }

    private suspend fun <T> call(timeoutMs: Long, block: suspend () -> T): EngineResult<T> = try {
        EngineResult.Success(withTimeout(timeoutMs) { block() })
    } catch (e: TimeoutCancellationException) {
        EngineResult.Unavailable("後端回應逾時")
    } catch (e: HttpException) {
        EngineResult.Unavailable(
            when (e.code()) {
                401, 403 -> "後端驗證失敗（請確認 App Token 與後端 APP_CLIENT_TOKEN 一致）"
                429 -> "後端或 Claude API 流量限制，請稍後再試"
                else -> "後端錯誤 HTTP ${e.code()}"
            }
        )
    } catch (e: IOException) {
        EngineResult.Unavailable("無法連線後端：${e.message ?: "網路中斷"}")
    } catch (e: kotlinx.serialization.SerializationException) {
        EngineResult.Unavailable("後端回應格式錯誤")
    }

    suspend fun health(): EngineResult<HealthResponse> {
        val (url, auth) = endpoint("/api/health") ?: return EngineResult.Unavailable("尚未設定後端網址")
        return call(10_000) { api.health(url, auth) }
    }

    private fun List<ChatTurn>.toWire(): List<WireMessage> {
        // Messages API 需要 user / assistant 交替：合併連續同角色訊息
        val out = mutableListOf<WireMessage>()
        for (t in this) {
            val role = if (t.fromPartner) "user" else "assistant"
            if (out.isNotEmpty() && out.last().role == role) out[out.lastIndex] = WireMessage(role, out.last().content + "\n" + t.text)
            else out += WireMessage(role, t.text)
        }
        while (out.isNotEmpty() && out.first().role != "user") out.removeAt(0)
        return out
    }

    override suspend fun reply(ctx: ReplyContext): EngineResult<ChatReply> {
        val (url, auth) = endpoint("/api/chat") ?: return EngineResult.Unavailable("尚未設定後端網址")
        val wire = ctx.history.toWire()
        if (wire.isEmpty() || wire.last().role != "user") return EngineResult.Unavailable("沒有可回覆的訊息")
        return when (val r = call(75_000) {
            api.chat(url, auth, ChatRequest(ctx.systemPrompt, wire, ctx.mode?.temperature ?: 0.8f, ctx.mode?.key ?: "daily"))
        }) {
            is EngineResult.Success -> {
                val text = r.value.reply.trim()
                if (text.isEmpty()) EngineResult.Unavailable("Claude 沒有回覆內容（${r.value.stopReason ?: "未知原因"}）")
                else EngineResult.Success(ChatReply(text, r.value.sticker?.takeIf { k -> Stickers.all.any { it.key == k } }))
            }
            is EngineResult.Unavailable -> r
        }
    }

    override suspend fun autonomous(ctx: AutonomousContext): EngineResult<AutonomousPlan> {
        val (url, auth) = endpoint("/api/autonomous-post") ?: return EngineResult.Unavailable("尚未設定後端網址")
        val r = call(75_000) {
            api.autonomousPost(
                url, auth, AutonomousRequest(
                    systemPrompt = ctx.systemPrompt,
                    action = ctx.action.name,
                    localTime = SystemPromptBuilder.formatTime(ctx.now),
                    hour = SystemPromptBuilder.hourOf(ctx.now),
                    recentOwnPosts = ctx.recentOwnPosts,
                    recentChat = ctx.recentChat.toWire(),
                    targetCaption = ctx.targetCaption,
                    allowedIllustrations = Illustrations.keys.filter { it != "pinky_sleeve" },
                    temperature = ctx.mode?.temperature ?: 0.8f
                )
            )
        }
        return when (r) {
            is EngineResult.Success -> EngineResult.Success(
                AutonomousPlan(
                    text = r.value.text.trim(),
                    illustrationKey = r.value.illustrationKey?.takeIf { it in Illustrations.all },
                    locationTag = r.value.locationTag,
                    hashtags = r.value.hashtags.map { it.removePrefix("#") }.take(6)
                )
            )
            is EngineResult.Unavailable -> r
        }
    }

    override suspend fun summarize(actor: UserProfile, partner: UserProfile, transcript: List<ChatTurn>, existing: List<Memory>): EngineResult<SummaryResult> {
        val (url, auth) = endpoint("/api/summarize-memory") ?: return EngineResult.Unavailable("尚未設定後端網址")
        val wire = transcript.map { WireMessage(if (it.fromPartner) "user" else "assistant", it.text) }
        val r = call(90_000) {
            api.summarizeMemory(url, auth, SummarizeRequest(actor.displayName, partner.displayName, wire, existing.map { it.title }))
        }
        return when (r) {
            is EngineResult.Success -> EngineResult.Success(
                SummaryResult(
                    r.value.summary,
                    r.value.memories.map {
                        MemoryDraft(
                            MemoryCategory.entries.firstOrNull { c -> c.name == it.category } ?: MemoryCategory.SUMMARY,
                            it.title, it.content,
                            FactType.entries.firstOrNull { f -> f.name == it.factType } ?: FactType.INFERRED
                        )
                    }
                )
            )
            is EngineResult.Unavailable -> r
        }
    }
}
