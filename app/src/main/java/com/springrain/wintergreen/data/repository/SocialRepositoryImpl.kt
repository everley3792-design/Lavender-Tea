package com.springrain.wintergreen.data.repository

import com.springrain.wintergreen.data.local.dao.ActivityDao
import com.springrain.wintergreen.data.local.dao.InteractionDao
import com.springrain.wintergreen.data.local.dao.PostDao
import com.springrain.wintergreen.data.local.dao.UserDao
import com.springrain.wintergreen.data.local.entity.*
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.domain.repository.NewMedia
import com.springrain.wintergreen.domain.repository.SocialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * 貼文、留言、按讚、收藏與活動紀錄。
 * 雙人 App 的資料量小，採「多個 Room Flow → combine → 組裝領域模型」策略，任何一張表變動都會即時刷新 UI。
 */
class SocialRepositoryImpl(
    private val postDao: PostDao,
    private val interactionDao: InteractionDao,
    private val userDao: UserDao,
    private val activityDao: ActivityDao
) : SocialRepository {

    private data class Snapshot(
        val posts: List<PostEntity>,
        val media: Map<Long, List<PostMediaEntity>>,
        val likes: List<LikeEntity>,
        val comments: List<CommentEntity>,
        val collections: List<CollectionEntity>,
        val items: List<CollectionItemEntity>,
        val users: Map<String, UserProfile>
    )

    private val snapshot: Flow<Snapshot> = combine(
        postDao.observeAll(),
        postDao.observeMedia(),
        interactionDao.observeLikes(),
        interactionDao.observeComments(),
        combine(interactionDao.observeCollections(), interactionDao.observeCollectionItems(), userDao.observeAll()) { c, i, u -> Triple(c, i, u) }
    ) { posts, media, likes, comments, (cols, items, users) ->
        Snapshot(posts, media.groupBy { it.postId }, likes, comments, cols, items, users.associate { it.id to it.toDomain() })
    }

    private fun Snapshot.build(p: PostEntity, viewerId: String): Post {
        val postLikes = likes.filter { it.targetType == "POST" && it.targetId == p.id }
        val viewerCollections = collections.filter { it.ownerId == viewerId }.map { it.id }.toSet()
        return Post(
            id = p.id,
            author = users[p.authorId] ?: placeholderUser(p.authorId),
            caption = p.caption,
            locationTag = p.locationTag,
            hashtags = p.hashtags,
            media = media[p.id].orEmpty().sortedBy { it.orderIndex }.map { it.toDomain() },
            createdAt = p.createdAt,
            editedAt = p.editedAt,
            isArchived = p.isArchived,
            isDraft = p.isDraft,
            likeCount = postLikes.size,
            commentCount = comments.count { it.targetType == "POST" && it.targetId == p.id },
            likedByMe = postLikes.any { it.userId == viewerId },
            savedByMe = items.any { it.postId == p.id && it.collectionId in viewerCollections }
        )
    }

    override fun feed(viewerId: String): Flow<List<Post>> = snapshot.map { s ->
        s.posts.filter { !it.isDraft && !it.isArchived }.map { s.build(it, viewerId) }
    }

    override fun postsBy(authorId: String, viewerId: String): Flow<List<Post>> = snapshot.map { s ->
        s.posts.filter { it.authorId == authorId && !it.isDraft && !it.isArchived }.map { s.build(it, viewerId) }
    }

    override fun drafts(authorId: String): Flow<List<Post>> = snapshot.map { s ->
        s.posts.filter { it.authorId == authorId && it.isDraft }.map { s.build(it, authorId) }
    }

    override fun archived(authorId: String): Flow<List<Post>> = snapshot.map { s ->
        s.posts.filter { it.authorId == authorId && it.isArchived && !it.isDraft }.map { s.build(it, authorId) }
    }

    override fun post(id: Long, viewerId: String): Flow<Post?> = snapshot.map { s ->
        s.posts.firstOrNull { it.id == id }?.let { s.build(it, viewerId) }
    }

    override suspend fun recentCaptions(authorId: String, limit: Int): List<String> =
        postDao.recentByAuthor(authorId, limit).map { it.caption }

    override suspend fun latestPostOf(authorId: String): Long? = postDao.latestByAuthor(authorId)?.id
    override suspend fun postAuthor(id: Long): String? = postDao.get(id)?.authorId

    override suspend fun createPost(
        authorId: String, caption: String, location: String, hashtags: List<String>,
        media: List<NewMedia>, isDraft: Boolean, byAi: Boolean
    ): Long = postDao.insertWithMedia(
        PostEntity(authorId = authorId, caption = caption, locationTag = location, hashtags = hashtags,
            createdAt = System.currentTimeMillis(), isDraft = isDraft, byAi = byAi),
        media.map { PostMediaEntity(postId = 0, uri = it.uri, mediaType = it.type.name, illustrationKey = it.illustrationKey, orderIndex = 0) }
    )

    override suspend fun updatePost(id: Long, caption: String, location: String, hashtags: List<String>, media: List<NewMedia>?, isDraft: Boolean) {
        val old = postDao.get(id) ?: return
        val now = System.currentTimeMillis()
        val publishingDraft = old.isDraft && !isDraft
        val updated = old.copy(
            caption = caption, locationTag = location, hashtags = hashtags, isDraft = isDraft,
            createdAt = if (publishingDraft) now else old.createdAt,
            editedAt = if (!old.isDraft && !isDraft) now else old.editedAt
        )
        if (media == null) postDao.update(updated)
        else postDao.replaceWithMedia(updated, media.map {
            PostMediaEntity(postId = id, uri = it.uri, mediaType = it.type.name, illustrationKey = it.illustrationKey, orderIndex = 0)
        })
    }

    override suspend fun setArchived(id: Long, archived: Boolean) {
        postDao.get(id)?.let { postDao.update(it.copy(isArchived = archived)) }
    }

    override suspend fun deletePost(id: Long) = postDao.delete(id)

    override suspend fun toggleLike(type: TargetType, id: Long, userId: String): Boolean {
        val liked = interactionDao.isLiked(type.name, id, userId) > 0
        setLike(type, id, userId, !liked)
        return !liked
    }

    override suspend fun setLike(type: TargetType, id: Long, userId: String, liked: Boolean) {
        if (liked) interactionDao.insertLike(LikeEntity(type.name, id, userId, System.currentTimeMillis()))
        else {
            interactionDao.deleteLike(type.name, id, userId)
            activityDao.deleteMatching(type.name, id, userId, ActivityType.LIKE.name)
        }
    }

    override fun comments(type: TargetType, id: Long): Flow<List<Comment>> =
        combine(interactionDao.observeCommentsFor(type.name, id), userDao.observeAll()) { list, users ->
            val userMap = users.associate { it.id to it.toDomain() }
            fun toComment(c: CommentEntity, replies: List<Comment>) = Comment(
                c.id, type, c.targetId, userMap[c.authorId] ?: placeholderUser(c.authorId), c.parentId, c.text, c.createdAt, replies
            )
            val byParent = list.groupBy { it.parentId }
            fun build(c: CommentEntity): Comment = toComment(c, byParent[c.id].orEmpty().map { build(it) })
            byParent[null].orEmpty().map { build(it) }
        }

    override suspend fun addComment(type: TargetType, id: Long, authorId: String, parentId: Long?, text: String, byAi: Boolean): Long =
        interactionDao.insertComment(
            CommentEntity(targetType = type.name, targetId = id, authorId = authorId, parentId = parentId,
                text = text.trim(), createdAt = System.currentTimeMillis(), byAi = byAi)
        )

    override suspend fun deleteComment(id: Long) = interactionDao.deleteComment(id)

    override fun collections(ownerId: String): Flow<List<SavedCollection>> =
        combine(interactionDao.observeCollections(), interactionDao.observeCollectionItems()) { cols, items ->
            cols.filter { it.ownerId == ownerId }.map { c ->
                SavedCollection(c.id, c.ownerId, c.name, c.coverKey, c.isDefault, items.count { it.collectionId == c.id })
            }
        }

    override fun collectionPosts(collectionId: Long, viewerId: String): Flow<List<Post>> = snapshot.map { s ->
        val ids = s.items.filter { it.collectionId == collectionId }.sortedByDescending { it.addedAt }.map { it.postId }
        ids.mapNotNull { id -> s.posts.firstOrNull { it.id == id } }.map { s.build(it, viewerId) }
    }

    override fun savedPosts(ownerId: String): Flow<List<Post>> = snapshot.map { s ->
        val mine = s.collections.filter { it.ownerId == ownerId }.map { it.id }.toSet()
        val ids = s.items.filter { it.collectionId in mine }.sortedByDescending { it.addedAt }.map { it.postId }.distinct()
        ids.mapNotNull { id -> s.posts.firstOrNull { it.id == id } }.map { s.build(it, ownerId) }
    }

    private suspend fun ensureDefault(ownerId: String): Long =
        interactionDao.defaultCollection(ownerId)?.id
            ?: interactionDao.insertCollection(CollectionEntity(ownerId = ownerId, name = "全部收藏", coverKey = null, isDefault = true, createdAt = System.currentTimeMillis()))

    override suspend fun toggleSave(ownerId: String, postId: Long): Boolean {
        val saved = interactionDao.savedCount(ownerId, postId) > 0
        if (saved) interactionDao.unsaveEverywhere(ownerId, postId)
        else interactionDao.insertCollectionItem(CollectionItemEntity(ensureDefault(ownerId), postId, System.currentTimeMillis()))
        return !saved
    }

    override suspend fun addToCollection(ownerId: String, collectionId: Long, postId: Long) {
        val now = System.currentTimeMillis()
        interactionDao.insertCollectionItem(CollectionItemEntity(ensureDefault(ownerId), postId, now))
        interactionDao.insertCollectionItem(CollectionItemEntity(collectionId, postId, now))
    }

    override suspend fun removeFromCollection(collectionId: Long, postId: Long) = interactionDao.deleteCollectionItem(collectionId, postId)

    override suspend fun createCollection(ownerId: String, name: String): Long =
        interactionDao.insertCollection(CollectionEntity(ownerId = ownerId, name = name.trim(), coverKey = null, isDefault = false, createdAt = System.currentTimeMillis()))

    override suspend fun renameCollection(id: Long, name: String) {
        interactionDao.getAllCollections().firstOrNull { it.id == id }?.let { interactionDao.updateCollection(it.copy(name = name.trim())) }
    }

    override suspend fun deleteCollection(id: Long) = interactionDao.deleteCollection(id)

    override fun activities(recipientId: String): Flow<List<ActivityItem>> =
        activityDao.observeFor(recipientId).map { list -> list.map { it.toDomain() } }

    override fun unreadActivityCount(recipientId: String): Flow<Int> = activityDao.observeUnread(recipientId)
    override suspend fun markActivitiesRead(recipientId: String) = activityDao.markAllRead(recipientId)

    override suspend fun logActivity(actorId: String, recipientId: String, type: ActivityType, targetType: String?, targetId: Long?, preview: String, byAi: Boolean) {
        if (actorId == recipientId) return
        activityDao.insert(ActivityEntity(actorId = actorId, recipientId = recipientId, type = type.name, targetType = targetType,
            targetId = targetId, preview = preview.take(120), createdAt = System.currentTimeMillis(), byAi = byAi))
    }
}
