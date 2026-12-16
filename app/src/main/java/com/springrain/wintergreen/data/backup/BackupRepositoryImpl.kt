package com.springrain.wintergreen.data.backup

import androidx.room.withTransaction
import com.springrain.wintergreen.data.local.AppDatabase
import com.springrain.wintergreen.data.local.entity.*
import com.springrain.wintergreen.domain.repository.BackupRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupBundle(
    val schema: Int = 1,
    val exportedAt: Long,
    val users: List<UserEntity>,
    val posts: List<PostEntity>,
    val postMedia: List<PostMediaEntity>,
    val stories: List<StoryEntity>,
    val highlights: List<StoryHighlightEntity>,
    val highlightRefs: List<HighlightStoryCrossRef>,
    val reels: List<ReelEntity>,
    val comments: List<CommentEntity>,
    val likes: List<LikeEntity>,
    val collections: List<CollectionEntity>,
    val collectionItems: List<CollectionItemEntity>,
    val messages: List<DirectMessageEntity>,
    val reactions: List<MessageReactionEntity>,
    val notes: List<NoteEntity>,
    val calls: List<CallLogEntity>,
    val memories: List<MemoryEntity>,
    val aiConfigs: List<AiModeConfigEntity>,
    val scheduleLogs: List<AutonomousScheduleLogEntity>,
    val activities: List<ActivityEntity>
)

@Serializable
data class MemoryBundle(val schema: Int = 1, val exportedAt: Long, val memories: List<MemoryEntity>)

/**
 * 隱私備份：完整 JSON 匯出／匯入（媒體檔案以 URI 參照，需連同 App 私有目錄一起備份才能還原圖片與語音）。
 */
class BackupRepositoryImpl(private val db: AppDatabase) : BackupRepository {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    override suspend fun exportAll(): String {
        val bundle = BackupBundle(
            exportedAt = System.currentTimeMillis(),
            users = db.userDao().getAll(),
            posts = db.postDao().getAll(),
            postMedia = db.postDao().getAllMedia(),
            stories = db.storyDao().getAll(),
            highlights = db.storyDao().getAllHighlights(),
            highlightRefs = db.storyDao().getAllRefs(),
            reels = db.reelDao().getAll(),
            comments = db.interactionDao().getAllComments(),
            likes = db.interactionDao().getAllLikes(),
            collections = db.interactionDao().getAllCollections(),
            collectionItems = db.interactionDao().getAllCollectionItems(),
            messages = db.messageDao().getAll(),
            reactions = db.messageDao().getAllReactions(),
            notes = db.messageDao().getAllNotes(),
            calls = db.messageDao().getAllCalls(),
            memories = db.memoryDao().getAll(),
            aiConfigs = db.memoryDao().getAllConfigs(),
            scheduleLogs = db.memoryDao().getAllLogs(),
            activities = db.activityDao().getAll()
        )
        return json.encodeToString(BackupBundle.serializer(), bundle)
    }

    override suspend fun importAll(json: String) {
        val b = this.json.decodeFromString(BackupBundle.serializer(), json)
        db.withTransaction {
            db.clearAllTables()
            db.userDao().upsertAll(b.users)
            db.postDao().insertAll(b.posts)
            db.postDao().insertAllMedia(b.postMedia)
            db.storyDao().insertAll(b.stories)
            db.storyDao().insertAllHighlights(b.highlights)
            db.storyDao().insertAllRefs(b.highlightRefs)
            db.reelDao().insertAll(b.reels)
            db.interactionDao().insertAllComments(b.comments)
            db.interactionDao().insertAllLikes(b.likes)
            db.interactionDao().insertAllCollections(b.collections)
            db.interactionDao().insertAllCollectionItems(b.collectionItems)
            db.messageDao().insertAll(b.messages)
            db.messageDao().insertAllReactions(b.reactions)
            db.messageDao().insertAllNotes(b.notes)
            db.messageDao().insertAllCalls(b.calls)
            db.memoryDao().insertAll(b.memories)
            db.memoryDao().insertAllConfigs(b.aiConfigs)
            db.memoryDao().insertAllLogs(b.scheduleLogs)
            db.activityDao().insertAll(b.activities)
        }
    }

    override suspend fun exportMemories(): String =
        json.encodeToString(MemoryBundle.serializer(), MemoryBundle(exportedAt = System.currentTimeMillis(), memories = db.memoryDao().getAll()))

    override suspend fun importMemories(json: String, replace: Boolean): Int {
        val b = this.json.decodeFromString(MemoryBundle.serializer(), json)
        db.withTransaction {
            if (replace) db.memoryDao().clear()
            // 合併模式：重新編號避免覆蓋現有記憶
            db.memoryDao().insertAll(if (replace) b.memories else b.memories.map { it.copy(id = 0) })
        }
        return b.memories.size
    }
}
