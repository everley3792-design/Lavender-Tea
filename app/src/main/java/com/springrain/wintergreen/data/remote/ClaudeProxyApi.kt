package com.springrain.wintergreen.data.remote

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * 使用者自架的安全後端代理（backend/）。App 永遠不直接呼叫 Anthropic API，也不持有 Claude API Key。
 * 後端網址在執行期由設定頁決定，因此每個端點都以 @Url 傳入完整網址。
 */
interface ClaudeProxyApi {
    @GET suspend fun health(@Url url: String, @Header("Authorization") auth: String): HealthResponse
    @POST suspend fun chat(@Url url: String, @Header("Authorization") auth: String, @Body body: ChatRequest): ChatResponse
    @POST suspend fun autonomousPost(@Url url: String, @Header("Authorization") auth: String, @Body body: AutonomousRequest): AutonomousResponse
    @POST suspend fun summarizeMemory(@Url url: String, @Header("Authorization") auth: String, @Body body: SummarizeRequest): SummarizeResponse
}

@Serializable data class HealthResponse(val ok: Boolean, val model: String? = null, val version: String? = null)

@Serializable data class WireMessage(val role: String, val content: String)

@Serializable
data class ChatRequest(
    val systemPrompt: String,
    val messages: List<WireMessage>,
    val temperature: Float,
    val modeKey: String,
    val maxTokens: Int = 1024
)

@Serializable
data class ChatResponse(val reply: String, val sticker: String? = null, val model: String? = null, val stopReason: String? = null)

@Serializable
data class AutonomousRequest(
    val systemPrompt: String,
    val action: String,
    val localTime: String,
    val hour: Int,
    val recentOwnPosts: List<String>,
    val recentChat: List<WireMessage>,
    val targetCaption: String? = null,
    val allowedIllustrations: List<String>,
    val temperature: Float
)

@Serializable
data class AutonomousResponse(
    val text: String,
    val illustrationKey: String? = null,
    val locationTag: String? = null,
    val hashtags: List<String> = emptyList()
)

@Serializable
data class SummarizeRequest(
    val actorName: String,
    val partnerName: String,
    val transcript: List<WireMessage>,
    val existingMemoryTitles: List<String>
)

@Serializable data class WireMemory(val category: String, val title: String, val content: String, val factType: String)

@Serializable data class SummarizeResponse(val summary: String, val memories: List<WireMemory> = emptyList())
