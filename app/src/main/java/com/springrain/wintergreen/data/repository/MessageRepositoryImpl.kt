package com.springrain.wintergreen.data.repository

import com.springrain.wintergreen.data.local.dao.MessageDao
import com.springrain.wintergreen.data.local.entity.*
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.domain.repository.MessageRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class MessageRepositoryImpl(private val dao: MessageDao) : MessageRepository {

    private fun DirectMessageEntity.toDomain(all: Map<Long, DirectMessageEntity>, reactions: List<MessageReactionEntity>, depth: Int = 0): DirectMessage =
        DirectMessage(
            id = id, senderId = senderId, receiverId = receiverId, type = type.toEnum(MessageType.TEXT),
            text = if (isDeleted) "" else text, mediaUri = if (isDeleted) null else mediaUri, durationMs = durationMs,
            waveform = waveform, stickerKey = stickerKey,
            replyTo = if (depth == 0) replyToId?.let { all[it] }?.toDomain(all, reactions, 1) else null,
            refId = refId, createdAt = createdAt, readAt = readAt, editedAt = editedAt, isDeleted = isDeleted, isPinned = isPinned,
            reactions = reactions.filter { it.messageId == id }.map { Reaction(it.userId, it.emoji) }
        )

    override fun messages(viewerId: String): Flow<List<DirectMessage>> =
        combine(dao.observeAll(), dao.observeReactions()) { list, reactions ->
            val map = list.associateBy { it.id }
            list.map { it.toDomain(map, reactions) }
        }

    override fun unreadCount(readerId: String): Flow<Int> = dao.observeUnread(readerId)

    override suspend fun recent(limit: Int): List<DirectMessage> {
        val list = dao.recent(limit).reversed()
        val map = list.associateBy { it.id }
        return list.map { it.toDomain(map, emptyList()) }
    }

    override suspend fun get(id: Long): DirectMessage? = dao.get(id)?.let { it.toDomain(mapOf(it.id to it), emptyList(), 1) }

    override suspend fun send(
        senderId: String, receiverId: String, type: MessageType, text: String, mediaUri: String?, durationMs: Long,
        waveform: List<Float>, stickerKey: String?, replyToId: Long?, refId: Long?, byAi: Boolean
    ): Long = dao.insert(
        DirectMessageEntity(
            senderId = senderId, receiverId = receiverId, type = type.name, text = text, mediaUri = mediaUri,
            durationMs = durationMs, waveform = waveform, stickerKey = stickerKey, replyToId = replyToId, refId = refId,
            createdAt = System.currentTimeMillis(), byAi = byAi
        )
    )

    override suspend fun edit(id: Long, newText: String) {
        dao.get(id)?.takeIf { !it.isDeleted }?.let { dao.update(it.copy(text = newText, editedAt = System.currentTimeMillis())) }
    }

    /** 收回：保留一則「訊息已收回」的佔位，移除內容與媒體引用。 */
    override suspend fun recall(id: Long) {
        dao.get(id)?.let { dao.update(it.copy(isDeleted = true, text = "", mediaUri = null, isPinned = false)) }
    }

    override suspend fun deleteForever(id: Long) = dao.hardDelete(id)

    override suspend fun togglePin(id: Long) {
        dao.get(id)?.let { dao.update(it.copy(isPinned = !it.isPinned)) }
    }

    override suspend fun react(messageId: Long, userId: String, emoji: String?) {
        if (emoji == null) dao.deleteReaction(messageId, userId)
        else dao.upsertReaction(MessageReactionEntity(messageId, userId, emoji, System.currentTimeMillis()))
    }

    override suspend fun markRead(readerId: String) = dao.markAllRead(readerId, System.currentTimeMillis())

    override fun notes(): Flow<List<StatusNote>> = dao.observeNotes().map { list -> list.map { it.toDomain() } }

    override suspend fun setNote(authorId: String, text: String) {
        val now = System.currentTimeMillis()
        dao.clearNotes(authorId)
        dao.insertNote(NoteEntity(authorId = authorId, text = text.take(60), createdAt = now, expiresAt = now + 24 * 3_600_000L))
    }

    override suspend fun clearNote(authorId: String) = dao.clearNotes(authorId)

    override fun calls(): Flow<List<CallLog>> = dao.observeCalls().map { list -> list.map { it.toDomain() } }

    override suspend fun startCall(callerId: String, calleeId: String, status: CallStatus): Long =
        dao.insertCall(CallLogEntity(callerId = callerId, calleeId = calleeId, startedAt = System.currentTimeMillis(), endedAt = null, durationSec = 0, status = status.name))

    override suspend fun finishCall(id: Long, status: CallStatus) {
        val c = dao.getCall(id) ?: return
        val end = System.currentTimeMillis()
        val dur = if (status == CallStatus.CONNECTED || status == CallStatus.LOCAL_TEST) ((end - c.startedAt) / 1000).toInt() else 0
        dao.updateCall(c.copy(endedAt = end, durationSec = dur, status = status.name))
    }
}
