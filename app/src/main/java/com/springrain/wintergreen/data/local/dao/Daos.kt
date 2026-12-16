package com.springrain.wintergreen.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.springrain.wintergreen.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users") fun observeAll(): Flow<List<UserEntity>>
    @Query("SELECT * FROM users WHERE id = :id") fun observe(id: String): Flow<UserEntity?>
    @Query("SELECT * FROM users WHERE id = :id") suspend fun get(id: String): UserEntity?
    @Query("SELECT * FROM users") suspend fun getAll(): List<UserEntity>
    @Upsert suspend fun upsert(user: UserEntity)
    @Upsert suspend fun upsertAll(users: List<UserEntity>)
    @Query("SELECT COUNT(*) FROM users") suspend fun count(): Int
}

@Dao
interface PostDao {
    @Query("SELECT * FROM posts ORDER BY createdAt DESC") fun observeAll(): Flow<List<PostEntity>>
    @Query("SELECT * FROM post_media ORDER BY orderIndex") fun observeMedia(): Flow<List<PostMediaEntity>>
    @Query("SELECT * FROM posts WHERE id = :id") suspend fun get(id: Long): PostEntity?
    @Query("SELECT * FROM posts WHERE authorId = :authorId AND isDraft = 0 ORDER BY createdAt DESC LIMIT :limit")
    suspend fun recentByAuthor(authorId: String, limit: Int): List<PostEntity>
    @Query("SELECT * FROM posts WHERE authorId = :authorId AND isDraft = 0 AND isArchived = 0 ORDER BY createdAt DESC LIMIT 1")
    suspend fun latestByAuthor(authorId: String): PostEntity?
    @Query("SELECT * FROM post_media WHERE postId = :postId ORDER BY orderIndex") suspend fun mediaFor(postId: Long): List<PostMediaEntity>
    @Insert suspend fun insert(post: PostEntity): Long
    @Update suspend fun update(post: PostEntity)
    @Query("DELETE FROM posts WHERE id = :id") suspend fun delete(id: Long)
    @Insert suspend fun insertMedia(media: List<PostMediaEntity>)
    @Query("DELETE FROM post_media WHERE postId = :postId") suspend fun clearMedia(postId: Long)
    @Query("SELECT * FROM posts") suspend fun getAll(): List<PostEntity>
    @Query("SELECT * FROM post_media") suspend fun getAllMedia(): List<PostMediaEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(posts: List<PostEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllMedia(media: List<PostMediaEntity>)

    @Transaction
    suspend fun insertWithMedia(post: PostEntity, media: List<PostMediaEntity>): Long {
        val id = insert(post)
        insertMedia(media.mapIndexed { i, m -> m.copy(postId = id, orderIndex = i) })
        return id
    }

    @Transaction
    suspend fun replaceWithMedia(post: PostEntity, media: List<PostMediaEntity>) {
        update(post)
        clearMedia(post.id)
        insertMedia(media.mapIndexed { i, m -> m.copy(id = 0, postId = post.id, orderIndex = i) })
    }
}

@Dao
interface StoryDao {
    @Query("SELECT * FROM stories ORDER BY createdAt ASC") fun observeAll(): Flow<List<StoryEntity>>
    @Query("SELECT * FROM story_highlights ORDER BY createdAt ASC") fun observeHighlights(): Flow<List<StoryHighlightEntity>>
    @Query("SELECT * FROM highlight_stories") fun observeHighlightRefs(): Flow<List<HighlightStoryCrossRef>>
    @Insert suspend fun insert(story: StoryEntity): Long
    @Query("DELETE FROM stories WHERE id = :id") suspend fun delete(id: Long)
    @Query("UPDATE stories SET seenByEverley = 1 WHERE id = :id") suspend fun markSeenByEverley(id: Long)
    @Query("UPDATE stories SET seenByRainne = 1 WHERE id = :id") suspend fun markSeenByRainne(id: Long)
    @Query("SELECT * FROM stories WHERE authorId = :authorId ORDER BY createdAt DESC LIMIT 1") suspend fun latestByAuthor(authorId: String): StoryEntity?
    @Insert suspend fun insertHighlight(h: StoryHighlightEntity): Long
    @Update suspend fun updateHighlight(h: StoryHighlightEntity)
    @Query("DELETE FROM story_highlights WHERE id = :id") suspend fun deleteHighlight(id: Long)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addToHighlight(ref: HighlightStoryCrossRef)
    @Delete suspend fun removeFromHighlight(ref: HighlightStoryCrossRef)
    @Query("SELECT * FROM stories") suspend fun getAll(): List<StoryEntity>
    @Query("SELECT * FROM story_highlights") suspend fun getAllHighlights(): List<StoryHighlightEntity>
    @Query("SELECT * FROM highlight_stories") suspend fun getAllRefs(): List<HighlightStoryCrossRef>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<StoryEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllHighlights(items: List<StoryHighlightEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllRefs(items: List<HighlightStoryCrossRef>)
}

@Dao
interface ReelDao {
    @Query("SELECT * FROM reels ORDER BY createdAt DESC") fun observeAll(): Flow<List<ReelEntity>>
    @Insert suspend fun insert(reel: ReelEntity): Long
    @Query("DELETE FROM reels WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT * FROM reels") suspend fun getAll(): List<ReelEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<ReelEntity>)
}

@Dao
interface InteractionDao {
    @Query("SELECT * FROM comments ORDER BY createdAt ASC") fun observeComments(): Flow<List<CommentEntity>>
    @Query("SELECT * FROM comments WHERE targetType = :type AND targetId = :id ORDER BY createdAt ASC")
    fun observeCommentsFor(type: String, id: Long): Flow<List<CommentEntity>>
    @Insert suspend fun insertComment(c: CommentEntity): Long
    @Query("DELETE FROM comments WHERE id = :id OR parentId = :id") suspend fun deleteComment(id: Long)

    @Query("SELECT * FROM likes") fun observeLikes(): Flow<List<LikeEntity>>
    @Query("SELECT COUNT(*) FROM likes WHERE targetType = :type AND targetId = :id AND userId = :userId")
    suspend fun isLiked(type: String, id: Long, userId: String): Int
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertLike(like: LikeEntity)
    @Query("DELETE FROM likes WHERE targetType = :type AND targetId = :id AND userId = :userId")
    suspend fun deleteLike(type: String, id: Long, userId: String)

    @Query("SELECT * FROM collections ORDER BY isDefault DESC, createdAt ASC") fun observeCollections(): Flow<List<CollectionEntity>>
    @Query("SELECT * FROM collection_items") fun observeCollectionItems(): Flow<List<CollectionItemEntity>>
    @Query("SELECT * FROM collections WHERE ownerId = :ownerId AND isDefault = 1 LIMIT 1") suspend fun defaultCollection(ownerId: String): CollectionEntity?
    @Insert suspend fun insertCollection(c: CollectionEntity): Long
    @Update suspend fun updateCollection(c: CollectionEntity)
    @Query("DELETE FROM collections WHERE id = :id AND isDefault = 0") suspend fun deleteCollection(id: Long)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertCollectionItem(i: CollectionItemEntity)
    @Query("DELETE FROM collection_items WHERE collectionId = :collectionId AND postId = :postId") suspend fun deleteCollectionItem(collectionId: Long, postId: Long)
    @Query("DELETE FROM collection_items WHERE postId = :postId AND collectionId IN (SELECT id FROM collections WHERE ownerId = :ownerId)")
    suspend fun unsaveEverywhere(ownerId: String, postId: Long)
    @Query("SELECT COUNT(*) FROM collection_items ci JOIN collections c ON c.id = ci.collectionId WHERE c.ownerId = :ownerId AND ci.postId = :postId")
    suspend fun savedCount(ownerId: String, postId: Long): Int

    @Query("SELECT * FROM comments") suspend fun getAllComments(): List<CommentEntity>
    @Query("SELECT * FROM likes") suspend fun getAllLikes(): List<LikeEntity>
    @Query("SELECT * FROM collections") suspend fun getAllCollections(): List<CollectionEntity>
    @Query("SELECT * FROM collection_items") suspend fun getAllCollectionItems(): List<CollectionItemEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllComments(items: List<CommentEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllLikes(items: List<LikeEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllCollections(items: List<CollectionEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllCollectionItems(items: List<CollectionItemEntity>)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM direct_messages ORDER BY createdAt ASC") fun observeAll(): Flow<List<DirectMessageEntity>>
    @Query("SELECT * FROM message_reactions") fun observeReactions(): Flow<List<MessageReactionEntity>>
    @Query("SELECT * FROM direct_messages WHERE isDeleted = 0 ORDER BY createdAt DESC LIMIT :limit") suspend fun recent(limit: Int): List<DirectMessageEntity>
    @Query("SELECT * FROM direct_messages WHERE id = :id") suspend fun get(id: Long): DirectMessageEntity?
    @Insert suspend fun insert(m: DirectMessageEntity): Long
    @Update suspend fun update(m: DirectMessageEntity)
    @Query("DELETE FROM direct_messages WHERE id = :id") suspend fun hardDelete(id: Long)
    @Query("UPDATE direct_messages SET readAt = :now WHERE receiverId = :readerId AND readAt IS NULL") suspend fun markAllRead(readerId: String, now: Long)
    @Query("SELECT COUNT(*) FROM direct_messages WHERE receiverId = :readerId AND readAt IS NULL AND isDeleted = 0") fun observeUnread(readerId: String): Flow<Int>
    @Upsert suspend fun upsertReaction(r: MessageReactionEntity)
    @Query("DELETE FROM message_reactions WHERE messageId = :messageId AND userId = :userId") suspend fun deleteReaction(messageId: Long, userId: String)

    @Query("SELECT * FROM notes ORDER BY createdAt DESC") fun observeNotes(): Flow<List<NoteEntity>>
    @Insert suspend fun insertNote(n: NoteEntity): Long
    @Query("DELETE FROM notes WHERE authorId = :authorId") suspend fun clearNotes(authorId: String)

    @Query("SELECT * FROM call_logs ORDER BY startedAt DESC") fun observeCalls(): Flow<List<CallLogEntity>>
    @Insert suspend fun insertCall(c: CallLogEntity): Long
    @Update suspend fun updateCall(c: CallLogEntity)
    @Query("SELECT * FROM call_logs WHERE id = :id") suspend fun getCall(id: Long): CallLogEntity?

    @Query("SELECT * FROM direct_messages") suspend fun getAll(): List<DirectMessageEntity>
    @Query("SELECT * FROM message_reactions") suspend fun getAllReactions(): List<MessageReactionEntity>
    @Query("SELECT * FROM notes") suspend fun getAllNotes(): List<NoteEntity>
    @Query("SELECT * FROM call_logs") suspend fun getAllCalls(): List<CallLogEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<DirectMessageEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllReactions(items: List<MessageReactionEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllNotes(items: List<NoteEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllCalls(items: List<CallLogEntity>)
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY isPinned DESC, priority DESC, updatedAt DESC") fun observeAll(): Flow<List<MemoryEntity>>
    @Query("SELECT * FROM memories ORDER BY isPinned DESC, priority DESC, updatedAt DESC") suspend fun getAll(): List<MemoryEntity>
    @Insert suspend fun insert(m: MemoryEntity): Long
    @Update suspend fun update(m: MemoryEntity)
    @Query("DELETE FROM memories WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM memories") suspend fun clear()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<MemoryEntity>)

    @Query("SELECT * FROM ai_mode_configs ORDER BY isBuiltIn DESC, id ASC") fun observeConfigs(): Flow<List<AiModeConfigEntity>>
    @Query("SELECT * FROM ai_mode_configs WHERE isActive = 1 LIMIT 1") suspend fun activeConfig(): AiModeConfigEntity?
    @Query("SELECT * FROM ai_mode_configs") suspend fun getAllConfigs(): List<AiModeConfigEntity>
    @Upsert suspend fun upsertConfig(c: AiModeConfigEntity)
    @Query("DELETE FROM ai_mode_configs WHERE id = :id AND isBuiltIn = 0") suspend fun deleteConfig(id: Long)
    @Query("UPDATE ai_mode_configs SET isActive = (id = :id)") suspend fun activateConfig(id: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllConfigs(items: List<AiModeConfigEntity>)

    @Query("SELECT * FROM autonomous_schedule_logs ORDER BY createdAt DESC LIMIT 100") fun observeLogs(): Flow<List<AutonomousScheduleLogEntity>>
    @Insert suspend fun insertLog(l: AutonomousScheduleLogEntity): Long
    @Query("SELECT COUNT(*) FROM autonomous_schedule_logs WHERE actorId = :actorId AND success = 1 AND createdAt >= :since") suspend fun countSince(actorId: String, since: Long): Int
    @Query("SELECT MAX(createdAt) FROM autonomous_schedule_logs WHERE actorId = :actorId AND success = 1") suspend fun lastSuccess(actorId: String): Long?
    @Query("SELECT * FROM autonomous_schedule_logs") suspend fun getAllLogs(): List<AutonomousScheduleLogEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAllLogs(items: List<AutonomousScheduleLogEntity>)
}

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activities WHERE recipientId = :recipientId ORDER BY createdAt DESC") fun observeFor(recipientId: String): Flow<List<ActivityEntity>>
    @Query("SELECT COUNT(*) FROM activities WHERE recipientId = :recipientId AND isRead = 0") fun observeUnread(recipientId: String): Flow<Int>
    @Insert suspend fun insert(a: ActivityEntity): Long
    @Query("UPDATE activities SET isRead = 1 WHERE recipientId = :recipientId") suspend fun markAllRead(recipientId: String)
    @Query("DELETE FROM activities WHERE targetType = :type AND targetId = :id AND actorId = :actorId AND type = :activityType")
    suspend fun deleteMatching(type: String, id: Long, actorId: String, activityType: String)
    @Query("SELECT * FROM activities") suspend fun getAll(): List<ActivityEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<ActivityEntity>)
}
