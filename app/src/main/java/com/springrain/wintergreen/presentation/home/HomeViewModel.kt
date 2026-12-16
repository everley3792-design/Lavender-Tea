package com.springrain.wintergreen.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.springrain.wintergreen.di.AppContainer
import com.springrain.wintergreen.domain.model.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class StoryRingItem(val user: UserProfile, val stories: List<Story>, val hasUnseen: Boolean)

/** 共用的貼文互動動作（首頁、個人頁、探索、貼文詳情都會用到）。 */
open class PostActionsViewModel(protected val c: AppContainer) : ViewModel() {
    protected val viewer = c.settings.settings.map { it.identity }.distinctUntilChanged()
    val heartParticle = c.settings.settings.map { it.heartParticle }.stateIn(viewModelScope, SharingStarted.Eagerly, HeartParticle.HEART)
    val collections: StateFlow<List<SavedCollection>> = @OptIn(ExperimentalCoroutinesApi::class)
        viewer.flatMapLatest { c.social.collections(it.userId) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleLike(post: Post) = viewModelScope.launch {
        val me = c.settings.current().identity.userId
        val liked = c.social.toggleLike(TargetType.POST, post.id, me)
        if (liked) {
            c.sound.pop()
            c.social.logActivity(me, post.author.id, ActivityType.LIKE, "POST", post.id, "對你的貼文按了讚")
        }
    }

    fun likeByDoubleTap(post: Post) = viewModelScope.launch {
        val me = c.settings.current().identity.userId
        c.sound.pop()
        if (!post.likedByMe) {
            c.social.setLike(TargetType.POST, post.id, me, true)
            c.social.logActivity(me, post.author.id, ActivityType.LIKE, "POST", post.id, "對你的貼文按了讚")
        }
    }

    fun toggleSave(post: Post) = viewModelScope.launch {
        val me = c.settings.current().identity.userId
        val saved = c.social.toggleSave(me, post.id)
        c.sound.tap()
        if (saved) c.social.logActivity(me, post.author.id, ActivityType.SAVE, "POST", post.id, "收藏了你的貼文")
    }

    fun saveTo(post: Post, collectionId: Long) = viewModelScope.launch {
        c.social.addToCollection(c.settings.current().identity.userId, collectionId, post.id)
        c.sound.tap()
    }

    fun createCollectionAndSave(post: Post, name: String) = viewModelScope.launch {
        val me = c.settings.current().identity.userId
        val id = c.social.createCollection(me, name)
        c.social.addToCollection(me, id, post.id)
    }

    fun shareToDm(post: Post, note: String) = viewModelScope.launch {
        val s = c.settings.current()
        val id = c.messages.send(s.identity.userId, s.identity.counterpart.userId, MessageType.POST_SHARE, note, refId = post.id)
        c.sound.send()
        c.scope.launch { c.orchestrator.onUserMessage(id) }
    }

    fun archive(post: Post, archived: Boolean = true) = viewModelScope.launch { c.social.setArchived(post.id, archived) }
    fun delete(post: Post) = viewModelScope.launch {
        post.media.forEach { c.media.deleteIfOwned(it.uri) }
        c.social.deletePost(post.id)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(c: AppContainer) : PostActionsViewModel(c) {

    val feed: StateFlow<List<Post>?> = viewer.flatMapLatest { c.social.feed(it.userId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val notes: StateFlow<List<StatusNote>> = c.messages.notes().map { list -> list.filter { it.expiresAt > System.currentTimeMillis() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val storyRing: StateFlow<List<StoryRingItem>> = viewer.flatMapLatest { id ->
        combine(c.stories.stories(id.userId), c.users.observeUsers()) { stories, users ->
            val now = System.currentTimeMillis()
            val active = stories.filter { it.isActive(now) }
            // 自己永遠排第一，方便新增限動
            listOf(id, id.counterpart).mapNotNull { ident ->
                val u = users[ident.userId] ?: return@mapNotNull null
                val mine = active.filter { it.author.id == ident.userId }
                StoryRingItem(u, mine, mine.any { !it.seenByMe })
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
