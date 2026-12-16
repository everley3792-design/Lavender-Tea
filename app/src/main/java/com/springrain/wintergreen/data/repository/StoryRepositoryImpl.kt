package com.springrain.wintergreen.data.repository

import com.springrain.wintergreen.data.local.dao.InteractionDao
import com.springrain.wintergreen.data.local.dao.ReelDao
import com.springrain.wintergreen.data.local.dao.StoryDao
import com.springrain.wintergreen.data.local.dao.UserDao
import com.springrain.wintergreen.data.local.entity.*
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.domain.repository.NewMedia
import com.springrain.wintergreen.domain.repository.StoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** 限時動態（24 小時後自動成為典藏）、精選動態與 Reels。 */
class StoryRepositoryImpl(
    private val storyDao: StoryDao,
    private val reelDao: ReelDao,
    private val userDao: UserDao,
    private val interactionDao: InteractionDao
) : StoryRepository {

    private fun StoryEntity.toDomain(users: Map<String, UserProfile>, viewerId: String) = Story(
        id = id,
        author = users[authorId] ?: placeholderUser(authorId),
        mediaUri = mediaUri,
        mediaType = mediaType.toEnum(MediaType.ILLUSTRATION),
        illustrationKey = illustrationKey,
        text = text,
        sticker = sticker,
        bgColor = bgColor,
        createdAt = createdAt,
        expiresAt = expiresAt,
        seenByMe = if (viewerId == "everley") seenByEverley else seenByRainne
    )

    override fun stories(viewerId: String): Flow<List<Story>> =
        combine(storyDao.observeAll(), userDao.observeAll()) { stories, users ->
            val map = users.associate { it.id to it.toDomain() }
            stories.map { it.toDomain(map, viewerId) }
        }

    override suspend fun createStory(authorId: String, media: NewMedia?, text: String, sticker: String?, bgColor: Long, byAi: Boolean): Long {
        val now = System.currentTimeMillis()
        return storyDao.insert(
            StoryEntity(
                authorId = authorId, mediaUri = media?.uri, mediaType = (media?.type ?: MediaType.ILLUSTRATION).name,
                illustrationKey = media?.illustrationKey, text = text, sticker = sticker, bgColor = bgColor,
                createdAt = now, expiresAt = now + STORY_TTL,
                seenByEverley = authorId == "everley", seenByRainne = authorId == "rainne", byAi = byAi
            )
        )
    }

    override suspend fun deleteStory(id: Long) = storyDao.delete(id)

    override suspend fun markSeen(storyId: Long, viewerId: String) {
        if (viewerId == "everley") storyDao.markSeenByEverley(storyId) else storyDao.markSeenByRainne(storyId)
    }

    override fun highlights(ownerId: String, viewerId: String): Flow<List<Highlight>> =
        combine(storyDao.observeHighlights(), storyDao.observeHighlightRefs(), storyDao.observeAll(), userDao.observeAll()) { hs, refs, stories, users ->
            val map = users.associate { it.id to it.toDomain() }
            val storyMap = stories.associateBy { it.id }
            hs.filter { it.ownerId == ownerId }.map { h ->
                Highlight(
                    h.id, h.ownerId, h.title, h.coverKey,
                    refs.filter { it.highlightId == h.id }.mapNotNull { storyMap[it.storyId]?.toDomain(map, viewerId) }.sortedBy { it.createdAt }
                )
            }
        }

    override suspend fun createHighlight(ownerId: String, title: String, storyIds: List<Long>): Long {
        val cover = storyDao.getAll().firstOrNull { it.id in storyIds }?.illustrationKey
        val id = storyDao.insertHighlight(StoryHighlightEntity(ownerId = ownerId, title = title.trim(), coverKey = cover, createdAt = System.currentTimeMillis()))
        storyIds.forEach { storyDao.addToHighlight(HighlightStoryCrossRef(id, it)) }
        return id
    }

    override suspend fun addToHighlight(highlightId: Long, storyId: Long) = storyDao.addToHighlight(HighlightStoryCrossRef(highlightId, storyId))
    override suspend fun removeFromHighlight(highlightId: Long, storyId: Long) = storyDao.removeFromHighlight(HighlightStoryCrossRef(highlightId, storyId))

    override suspend fun renameHighlight(id: Long, title: String) {
        storyDao.getAllHighlights().firstOrNull { it.id == id }?.let { storyDao.updateHighlight(it.copy(title = title.trim())) }
    }

    override suspend fun deleteHighlight(id: Long) = storyDao.deleteHighlight(id)

    override fun reels(viewerId: String): Flow<List<Reel>> =
        combine(reelDao.observeAll(), userDao.observeAll(), interactionDao.observeLikes(), interactionDao.observeComments()) { reels, users, likes, comments ->
            val map = users.associate { it.id to it.toDomain() }
            reels.map { r ->
                val rl = likes.filter { it.targetType == "REEL" && it.targetId == r.id }
                Reel(
                    r.id, map[r.authorId] ?: placeholderUser(r.authorId), r.videoUri, r.illustrationKey, r.caption, r.audioLabel, r.createdAt,
                    rl.size, comments.count { it.targetType == "REEL" && it.targetId == r.id }, rl.any { it.userId == viewerId }
                )
            }
        }

    override suspend fun createReel(authorId: String, videoUri: String?, illustrationKey: String?, caption: String, audioLabel: String, byAi: Boolean): Long =
        reelDao.insert(ReelEntity(authorId = authorId, videoUri = videoUri, illustrationKey = illustrationKey, caption = caption,
            audioLabel = audioLabel, createdAt = System.currentTimeMillis(), byAi = byAi))

    override suspend fun deleteReel(id: Long) = reelDao.delete(id)

    companion object { const val STORY_TTL = 24 * 60 * 60 * 1000L }
}
