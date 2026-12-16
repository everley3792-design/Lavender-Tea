package com.springrain.wintergreen.data.repository

import com.springrain.wintergreen.data.local.entity.*
import com.springrain.wintergreen.domain.model.*

internal inline fun <reified E : Enum<E>> String.toEnum(default: E): E =
    enumValues<E>().firstOrNull { it.name == this } ?: default

internal fun UserEntity.toDomain() = UserProfile(
    id, handle, displayName, nicknames, pronouns, age, birthday, mbti,
    realm.toEnum(Realm.SURFACE), realmLabel, bio, heightCm, weightKg, avatarUri,
    appearance, personality, background, likes, dislikes, pets
)

internal fun UserProfile.toEntity() = UserEntity(
    id, handle, displayName, nicknames, pronouns, age, birthday, mbti,
    realm.name, realmLabel, bio, heightCm, weightKg, avatarUri,
    appearance, personality, background, likes, dislikes, pets
)

/** 找不到使用者時的保底顯示，避免資料暫時不一致時 UI 崩潰。 */
internal fun placeholderUser(id: String) = UserProfile(
    id, id, id, "", "", 0, "", "", Realm.SURFACE, "", "", 0, 0, null, "", "", "", "", "", ""
)

internal fun PostMediaEntity.toDomain() = MediaItem(id, uri, mediaType.toEnum(MediaType.ILLUSTRATION), illustrationKey)

internal fun MemoryEntity.toDomain() = Memory(
    id, category.toEnum(MemoryCategory.PROFILE), title, content, factType.toEnum(FactType.CONFIRMED),
    isPinned, priority, subjectId, createdAt, updatedAt, source
)

internal fun Memory.toEntity() = MemoryEntity(
    id, category.name, title, content, factType.name, isPinned, priority.coerceIn(1, 5), subjectId, createdAt, updatedAt, source
)

internal fun AiModeConfigEntity.toDomain() = AiModeConfig(id, key, name, description, systemPrompt, temperature, proactivity, memoryWeight, isBuiltIn, isActive)
internal fun AiModeConfig.toEntity() = AiModeConfigEntity(id, key, name, description, systemPrompt, temperature, proactivity, memoryWeight, isBuiltIn, isActive)

internal fun AutonomousScheduleLogEntity.toDomain() = ScheduleLog(id, actorId, action, summary, engine.toEnum(EngineKind.LOCAL), success, createdAt)

internal fun ActivityEntity.toDomain() = ActivityItem(
    id, actorId, recipientId, type.toEnum(ActivityType.LIKE), targetType, targetId, preview, createdAt, isRead, byAi
)

internal fun NoteEntity.toDomain() = StatusNote(id, authorId, text, createdAt, expiresAt)
internal fun CallLogEntity.toDomain() = CallLog(id, callerId, calleeId, startedAt, endedAt, durationSec, status.toEnum(CallStatus.FAILED))
