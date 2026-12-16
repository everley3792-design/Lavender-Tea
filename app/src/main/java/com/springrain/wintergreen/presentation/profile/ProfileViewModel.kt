package com.springrain.wintergreen.presentation.profile

import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.springrain.wintergreen.di.AppContainer
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.presentation.home.PostActionsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(c: AppContainer, private val userId: String) : PostActionsViewModel(c) {
    val me = viewer.map { it.userId }.stateIn(viewModelScope, SharingStarted.Eagerly, "everley")
    val user = c.users.observeUser(userId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val posts = viewer.flatMapLatest { c.social.postsBy(userId, it.userId) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val reels = viewer.flatMapLatest { v -> c.stories.reels(v.userId).map { l -> l.filter { it.author.id == userId } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    /** 「被標註」分頁：對方貼文中提到此人暱稱或 @帳號 的貼文。 */
    val tagged = combine(viewer, user) { v, u -> v to u }.flatMapLatest { (v, u) ->
        if (u == null) flowOf(emptyList()) else c.social.feed(v.userId).map { feed ->
            val keys = listOf("@${u.handle}") + u.nicknames.split("／", "/", "、", ",").map { it.trim() }.filter { it.length >= 2 }
            feed.filter { p -> p.author.id != userId && keys.any { k -> p.caption.contains(k, true) } }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val highlights = viewer.flatMapLatest { c.stories.highlights(userId, it.userId) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val activeStories = viewer.flatMapLatest { v -> c.stories.stories(v.userId).map { l -> l.filter { it.author.id == userId && it.isActive() } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun save(profile: UserProfile) = viewModelScope.launch { c.users.updateUser(profile); c.sound.chime() }

    suspend fun importAvatar(uri: Uri): String? = c.media.importFromPicker(uri)?.takeIf { it.second == MediaType.IMAGE }?.first
}

class CollectionsViewModel(c: AppContainer) : PostActionsViewModel(c) {
    val me = viewer.map { it.userId }.stateIn(viewModelScope, SharingStarted.Eagerly, "everley")
    @OptIn(ExperimentalCoroutinesApi::class)
    val saved = viewer.flatMapLatest { c.social.savedPosts(it.userId) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun create(name: String) = viewModelScope.launch { c.social.createCollection(c.settings.current().identity.userId, name) }
    fun rename(id: Long, name: String) = viewModelScope.launch { c.social.renameCollection(id, name) }
    fun delete(id: Long) = viewModelScope.launch { c.social.deleteCollection(id) }
}

class CollectionDetailViewModel(c: AppContainer, val collectionId: Long) : PostActionsViewModel(c) {
    val me = viewer.map { it.userId }.stateIn(viewModelScope, SharingStarted.Eagerly, "everley")
    @OptIn(ExperimentalCoroutinesApi::class)
    val posts = viewer.flatMapLatest { c.social.collectionPosts(collectionId, it.userId) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun remove(postId: Long) = viewModelScope.launch { c.social.removeFromCollection(collectionId, postId) }
}
