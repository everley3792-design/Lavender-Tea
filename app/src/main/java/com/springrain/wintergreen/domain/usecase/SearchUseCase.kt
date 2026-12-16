package com.springrain.wintergreen.domain.usecase

import com.springrain.wintergreen.domain.model.SearchResults
import com.springrain.wintergreen.domain.repository.MemoryRepository
import com.springrain.wintergreen.domain.repository.MessageRepository
import com.springrain.wintergreen.domain.repository.SocialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** 全域搜尋：貼文內容、標籤、長期記憶關鍵字與聊天紀錄。 */
class SearchUseCase(
    private val social: SocialRepository,
    private val memory: MemoryRepository,
    private val messages: MessageRepository
) {
    operator fun invoke(query: String, viewerId: String): Flow<SearchResults> =
        combine(social.feed(viewerId), memory.memories(), messages.messages(viewerId)) { posts, mems, msgs ->
            val q = query.trim().removePrefix("#")
            if (q.isEmpty()) return@combine SearchResults()
            SearchResults(
                posts = posts.filter { p -> p.caption.contains(q, true) || p.hashtags.any { it.contains(q, true) } || p.locationTag.contains(q, true) },
                memories = mems.filter { it.title.contains(q, true) || it.content.contains(q, true) },
                messages = msgs.filter { !it.isDeleted && it.text.contains(q, true) },
                hashtags = posts.flatMap { it.hashtags }.distinct().filter { it.contains(q, true) }
            )
        }
}
