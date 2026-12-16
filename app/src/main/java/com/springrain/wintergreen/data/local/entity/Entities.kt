package com.springrain.wintergreen.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val handle: String,
    val displayName: String,
    val nicknames: String,
    val pronouns: String,
    val age: Int,
    val birthday: String,
    val mbti: String,
    val realm: String,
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
)

@Serializable
@Entity(
    tableName = "posts",
    indices = [Index("authorId"), Index("createdAt")]
)
data class PostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val authorId: String,
    val caption: String,
    val locationTag: String,
    val hashtags: List<String>,
    val createdAt: Long,
    val editedAt: Long? = null,
    val isArchived: Boolean = false,
    val isDraft: Boolean = false,
    val byAi: Boolean = false
)

@Serializable
@Entity(
    tableName = "post_media",
    foreignKeys = [ForeignKey(PostEntity::class, ["id"], ["postId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("postId")]
)
data class PostMediaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val postId: Long,
    val uri: String?,
    val mediaType: String,
    val illustrationKey: String?,
    val orderIndex: Int
)

@Serializable
@Entity(tableName = "stories", indices = [Index("authorId"), Index("expiresAt")])
data class StoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val authorId: String,
    val mediaUri: String?,
    val mediaType: String,
    val illustrationKey: String?,
    val text: String,
    val sticker: String?,
    val bgColor: Long,
    val createdAt: Long,
    val expiresAt: Long,
    val seenByEverley: Boolean = false,
    val seenByRainne: Boolean = false,
    val byAi: Boolean = false
)

@Serializable
@Entity(tableName = "story_highlights", indices = [Index("ownerId")])
data class StoryHighlightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: String,
    val title: String,
    val coverKey: String?,
    val createdAt: Long
)

@Serializable
@Entity(
    tableName = "highlight_stories",
    primaryKeys = ["highlightId", "storyId"],
    foreignKeys = [
        ForeignKey(StoryHighlightEntity::class, ["id"], ["highlightId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(StoryEntity::class, ["id"], ["storyId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("storyId")]
)
data class HighlightStoryCrossRef(val highlightId: Long, val storyId: Long)

@Serializable
@Entity(tableName = "reels", indices = [Index("authorId")])
data class ReelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val authorId: String,
    val videoUri: String?,
    val illustrationKey: String?,
    val caption: String,
    val audioLabel: String,
    val createdAt: Long,
    val byAi: Boolean = false
)

@Serializable
@Entity(tableName = "comments", indices = [Index(value = ["targetType", "targetId"]), Index("parentId")])
data class CommentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetType: String,
    val targetId: Long,
    val authorId: String,
    val parentId: Long?,
    val text: String,
    val createdAt: Long,
    val byAi: Boolean = false
)

@Serializable
@Entity(tableName = "likes", primaryKeys = ["targetType", "targetId", "userId"])
data class LikeEntity(
    val targetType: String,
    val targetId: Long,
    val userId: String,
    val createdAt: Long
)

@Serializable
@Entity(tableName = "collections", indices = [Index("ownerId")])
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: String,
    val name: String,
    val coverKey: String?,
    val isDefault: Boolean,
    val createdAt: Long
)

@Serializable
@Entity(
    tableName = "collection_items",
    primaryKeys = ["collectionId", "postId"],
    foreignKeys = [
        ForeignKey(CollectionEntity::class, ["id"], ["collectionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(PostEntity::class, ["id"], ["postId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("postId")]
)
data class CollectionItemEntity(val collectionId: Long, val postId: Long, val addedAt: Long)

@Serializable
@Entity(tableName = "direct_messages", indices = [Index("createdAt"), Index("senderId")])
data class DirectMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val senderId: String,
    val receiverId: String,
    val type: String,
    val text: String,
    val mediaUri: String? = null,
    val durationMs: Long = 0,
    val waveform: List<Float> = emptyList(),
    val stickerKey: String? = null,
    val replyToId: Long? = null,
    val refId: Long? = null,
    val createdAt: Long,
    val readAt: Long? = null,
    val editedAt: Long? = null,
    val isDeleted: Boolean = false,
    val isPinned: Boolean = false,
    val byAi: Boolean = false
)

@Serializable
@Entity(
    tableName = "message_reactions",
    primaryKeys = ["messageId", "userId"],
    foreignKeys = [ForeignKey(DirectMessageEntity::class, ["id"], ["messageId"], onDelete = ForeignKey.CASCADE)]
)
data class MessageReactionEntity(val messageId: Long, val userId: String, val emoji: String, val createdAt: Long)

@Serializable
@Entity(tableName = "notes", indices = [Index("authorId")])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val authorId: String,
    val text: String,
    val createdAt: Long,
    val expiresAt: Long
)

@Serializable
@Entity(tableName = "call_logs")
data class CallLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val callerId: String,
    val calleeId: String,
    val startedAt: Long,
    val endedAt: Long?,
    val durationSec: Int,
    val status: String
)

@Serializable
@Entity(tableName = "memories", indices = [Index("category"), Index("isPinned")])
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val title: String,
    val content: String,
    val factType: String,
    val isPinned: Boolean,
    val priority: Int,
    val subjectId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val source: String
)

@Serializable
@Entity(tableName = "ai_mode_configs", indices = [Index(value = ["key"], unique = true)])
data class AiModeConfigEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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

@Serializable
@Entity(tableName = "autonomous_schedule_logs", indices = [Index("createdAt")])
data class AutonomousScheduleLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actorId: String,
    val action: String,
    val summary: String,
    val engine: String,
    val success: Boolean,
    val createdAt: Long
)

@Serializable
@Entity(tableName = "activities", indices = [Index("recipientId"), Index("createdAt")])
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actorId: String,
    val recipientId: String,
    val type: String,
    val targetType: String?,
    val targetId: Long?,
    val preview: String,
    val createdAt: Long,
    val isRead: Boolean = false,
    val byAi: Boolean = false
)
