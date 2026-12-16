package com.springrain.wintergreen.domain.model

/** 角色完整檔案。bible 為可編輯的長篇角色設定，會被注入 AI Prompt。 */
data class UserProfile(
    val id: String,
    val handle: String,
    val displayName: String,
    val nicknames: String,
    val pronouns: String,
    val age: Int,
    val birthday: String,
    val mbti: String,
    val realm: Realm,
    val realmLabel: String,
    val bio: String,
    val heightCm: Int,
    val weightKg: Int,
    val avatarUri: String?,
    val appearance: String,
    val personality: String,
    val background: String,
    val likes: String,
    val dislikes: String,
    val pets: String
) {
    val identity: Identity get() = Identity.fromUserId(id)
}

data class MediaItem(
    val id: Long,
    val uri: String?,
    val type: MediaType,
    val illustrationKey: String?
)

data class Post(
    val id: Long,
    val author: UserProfile,
    val caption: String,
    val locationTag: String,
    val hashtags: List<String>,
    val media: List<MediaItem>,
    val createdAt: Long,
    val editedAt: Long?,
    val isArchived: Boolean,
    val isDraft: Boolean,
    val likeCount: Int,
    val commentCount: Int,
    val likedByMe: Boolean,
    val savedByMe: Boolean
)

data class Comment(
    val id: Long,
    val targetType: TargetType,
    val targetId: Long,
    val author: UserProfile,
    val parentId: Long?,
    val text: String,
    val createdAt: Long,
    val replies: List<Comment> = emptyList()
)

data class Story(
    val id: Long,
    val author: UserProfile,
    val mediaUri: String?,
    val mediaType: MediaType,
    val illustrationKey: String?,
    val text: String,
    val sticker: String?,
    val bgColor: Long,
    val createdAt: Long,
    val expiresAt: Long,
    val seenByMe: Boolean
) {
    fun isActive(now: Long = System.currentTimeMillis()) = expiresAt > now
}

data class Highlight(
    val id: Long,
    val ownerId: String,
    val title: String,
    val coverKey: String?,
    val stories: List<Story>
)

data class Reel(
    val id: Long,
    val author: UserProfile,
    val videoUri: String?,
    val illustrationKey: String?,
    val caption: String,
    val audioLabel: String,
    val createdAt: Long,
    val likeCount: Int,
    val commentCount: Int,
    val likedByMe: Boolean
)

data class SavedCollection(
    val id: Long,
    val ownerId: String,
    val name: String,
    val coverKey: String?,
    val isDefault: Boolean,
    val itemCount: Int
)

data class Reaction(val userId: String, val emoji: String)

data class DirectMessage(
    val id: Long,
    val senderId: String,
    val receiverId: String,
    val type: MessageType,
    val text: String,
    val mediaUri: String?,
    val durationMs: Long,
    val waveform: List<Float>,
    val stickerKey: String?,
    val replyTo: DirectMessage?,
    val refId: Long?,
    val createdAt: Long,
    val readAt: Long?,
    val editedAt: Long?,
    val isDeleted: Boolean,
    val isPinned: Boolean,
    val reactions: List<Reaction>
)

data class StatusNote(
    val id: Long,
    val authorId: String,
    val text: String,
    val createdAt: Long,
    val expiresAt: Long
)

data class CallLog(
    val id: Long,
    val callerId: String,
    val calleeId: String,
    val startedAt: Long,
    val endedAt: Long?,
    val durationSec: Int,
    val status: CallStatus
)

data class Memory(
    val id: Long,
    val category: MemoryCategory,
    val title: String,
    val content: String,
    val factType: FactType,
    val isPinned: Boolean,
    val priority: Int,
    val subjectId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val source: String
)

data class AiModeConfig(
    val id: Long,
    val key: String,
    val name: String,
    val description: String,
    val systemPrompt: String,
    val temperature: Float,
    val proactivity: Float,
    val memoryWeight: Float,
    val isBuiltIn: Boolean,
    val isActive: Boolean
)

data class ActivityItem(
    val id: Long,
    val actorId: String,
    val recipientId: String,
    val type: ActivityType,
    val targetType: String?,
    val targetId: Long?,
    val preview: String,
    val createdAt: Long,
    val isRead: Boolean,
    val byAi: Boolean
)

data class ScheduleLog(
    val id: Long,
    val actorId: String,
    val action: String,
    val summary: String,
    val engine: EngineKind,
    val success: Boolean,
    val createdAt: Long
)

/** 全域搜尋結果。 */
data class SearchResults(
    val posts: List<Post> = emptyList(),
    val memories: List<Memory> = emptyList(),
    val messages: List<DirectMessage> = emptyList(),
    val hashtags: List<String> = emptyList()
)

data class AppSettings(
    val identity: Identity = Identity.EVERLEY,
    val mode: AppMode = AppMode.LOCAL,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.7f,
    val ambient: AmbientSound = AmbientSound.NONE,
    val ambientVolume: Float = 0.4f,
    val heartParticle: HeartParticle = HeartParticle.HEART,
    val offlineAutoReply: Boolean = true,
    val autonomousEnabled: Boolean = true,
    val dailyLimit: Int = 6,
    val quietStartHour: Int = 1,
    val quietEndHour: Int = 7,
    val cooldownMinutes: Int = 90,
    val backendUrl: String = "",
    val backendToken: String = "",
    val signalingUrl: String = "",
    val stunUrl: String = "stun:stun.l.google.com:19302",
    val turnUrl: String = "",
    val turnUsername: String = "",
    val turnPassword: String = "",
    val cloudSyncEnabled: Boolean = false,
    val supabaseUrl: String = "",
    val supabaseAnonKey: String = "",
    val syncSpaceId: String = "",
    val lastSyncAt: Long = 0L
)
