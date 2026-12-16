package com.springrain.wintergreen.domain.repository

import com.springrain.wintergreen.domain.model.*
import kotlinx.coroutines.flow.Flow

data class NewMedia(val uri: String?, val type: MediaType, val illustrationKey: String? = null)

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun current(): AppSettings
    suspend fun update(transform: (AppSettings) -> AppSettings)
}

interface UserRepository {
    fun observeUsers(): Flow<Map<String, UserProfile>>
    fun observeUser(id: String): Flow<UserProfile?>
    suspend fun getUser(id: String): UserProfile?
    suspend fun updateUser(profile: UserProfile)
}

interface SocialRepository {
    fun feed(viewerId: String): Flow<List<Post>>
    fun postsBy(authorId: String, viewerId: String): Flow<List<Post>>
    fun drafts(authorId: String): Flow<List<Post>>
    fun archived(authorId: String): Flow<List<Post>>
    fun post(id: Long, viewerId: String): Flow<Post?>
    suspend fun recentCaptions(authorId: String, limit: Int): List<String>
    suspend fun latestPostOf(authorId: String): Long?
    suspend fun postAuthor(id: Long): String?
    suspend fun createPost(authorId: String, caption: String, location: String, hashtags: List<String>, media: List<NewMedia>, isDraft: Boolean, byAi: Boolean = false): Long
    suspend fun updatePost(id: Long, caption: String, location: String, hashtags: List<String>, media: List<NewMedia>?, isDraft: Boolean)
    suspend fun setArchived(id: Long, archived: Boolean)
    suspend fun deletePost(id: Long)

    suspend fun toggleLike(type: TargetType, id: Long, userId: String): Boolean
    suspend fun setLike(type: TargetType, id: Long, userId: String, liked: Boolean)
    fun comments(type: TargetType, id: Long): Flow<List<Comment>>
    suspend fun addComment(type: TargetType, id: Long, authorId: String, parentId: Long?, text: String, byAi: Boolean = false): Long
    suspend fun deleteComment(id: Long)

    fun collections(ownerId: String): Flow<List<SavedCollection>>
    fun collectionPosts(collectionId: Long, viewerId: String): Flow<List<Post>>
    fun savedPosts(ownerId: String): Flow<List<Post>>
    suspend fun toggleSave(ownerId: String, postId: Long): Boolean
    suspend fun addToCollection(ownerId: String, collectionId: Long, postId: Long)
    suspend fun removeFromCollection(collectionId: Long, postId: Long)
    suspend fun createCollection(ownerId: String, name: String): Long
    suspend fun renameCollection(id: Long, name: String)
    suspend fun deleteCollection(id: Long)

    fun activities(recipientId: String): Flow<List<ActivityItem>>
    fun unreadActivityCount(recipientId: String): Flow<Int>
    suspend fun markActivitiesRead(recipientId: String)
    suspend fun logActivity(actorId: String, recipientId: String, type: ActivityType, targetType: String?, targetId: Long?, preview: String, byAi: Boolean = false)
}

interface StoryRepository {
    fun stories(viewerId: String): Flow<List<Story>>
    suspend fun createStory(authorId: String, media: NewMedia?, text: String, sticker: String?, bgColor: Long, byAi: Boolean = false): Long
    suspend fun deleteStory(id: Long)
    suspend fun markSeen(storyId: Long, viewerId: String)
    fun highlights(ownerId: String, viewerId: String): Flow<List<Highlight>>
    suspend fun createHighlight(ownerId: String, title: String, storyIds: List<Long>): Long
    suspend fun addToHighlight(highlightId: Long, storyId: Long)
    suspend fun removeFromHighlight(highlightId: Long, storyId: Long)
    suspend fun renameHighlight(id: Long, title: String)
    suspend fun deleteHighlight(id: Long)

    fun reels(viewerId: String): Flow<List<Reel>>
    suspend fun createReel(authorId: String, videoUri: String?, illustrationKey: String?, caption: String, audioLabel: String, byAi: Boolean = false): Long
    suspend fun deleteReel(id: Long)
}

interface MessageRepository {
    fun messages(viewerId: String): Flow<List<DirectMessage>>
    fun unreadCount(readerId: String): Flow<Int>
    suspend fun recent(limit: Int): List<DirectMessage>
    suspend fun get(id: Long): DirectMessage?
    suspend fun send(
        senderId: String, receiverId: String, type: MessageType, text: String,
        mediaUri: String? = null, durationMs: Long = 0, waveform: List<Float> = emptyList(),
        stickerKey: String? = null, replyToId: Long? = null, refId: Long? = null, byAi: Boolean = false
    ): Long
    suspend fun edit(id: Long, newText: String)
    suspend fun recall(id: Long)
    suspend fun deleteForever(id: Long)
    suspend fun togglePin(id: Long)
    suspend fun react(messageId: Long, userId: String, emoji: String?)
    suspend fun markRead(readerId: String)

    fun notes(): Flow<List<StatusNote>>
    suspend fun setNote(authorId: String, text: String)
    suspend fun clearNote(authorId: String)

    fun calls(): Flow<List<CallLog>>
    suspend fun startCall(callerId: String, calleeId: String, status: CallStatus): Long
    suspend fun finishCall(id: Long, status: CallStatus)
}

interface MemoryRepository {
    fun memories(): Flow<List<Memory>>
    suspend fun all(): List<Memory>
    suspend fun upsert(memory: Memory): Long
    suspend fun delete(id: Long)
    suspend fun clear()
    suspend fun setPinned(id: Long, pinned: Boolean)

    fun configs(): Flow<List<AiModeConfig>>
    suspend fun activeConfig(): AiModeConfig?
    suspend fun configByKey(key: String): AiModeConfig?
    suspend fun upsertConfig(config: AiModeConfig)
    suspend fun activate(id: Long)
    suspend fun deleteConfig(id: Long)
    suspend fun restorePresets()

    fun scheduleLogs(): Flow<List<ScheduleLog>>
    suspend fun log(actorId: String, action: String, summary: String, engine: EngineKind, success: Boolean)
    suspend fun successCountSince(actorId: String, since: Long): Int
    suspend fun lastSuccessAt(actorId: String): Long?
}

interface BackupRepository {
    suspend fun exportAll(): String
    suspend fun importAll(json: String)
    suspend fun exportMemories(): String
    suspend fun importMemories(json: String, replace: Boolean): Int
}

sealed interface SyncResult {
    data class Ok(val message: String) : SyncResult
    data class NotConfigured(val message: String) : SyncResult
    data class Failed(val message: String) : SyncResult
}

/** 選配雲端同步層。未設定時一律回傳 NotConfigured，App 完全本地運作。 */
interface SyncRepository {
    suspend fun push(): SyncResult
    suspend fun pull(): SyncResult
}
