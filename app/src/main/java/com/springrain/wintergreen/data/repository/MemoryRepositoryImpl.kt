package com.springrain.wintergreen.data.repository

import com.springrain.wintergreen.data.local.dao.MemoryDao
import com.springrain.wintergreen.data.local.entity.AutonomousScheduleLogEntity
import com.springrain.wintergreen.data.local.seed.DatabaseSeeder
import com.springrain.wintergreen.domain.model.*
import com.springrain.wintergreen.domain.repository.MemoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MemoryRepositoryImpl(private val dao: MemoryDao, private val seeder: DatabaseSeeder) : MemoryRepository {
    override fun memories(): Flow<List<Memory>> = dao.observeAll().map { l -> l.map { it.toDomain() } }
    override suspend fun all(): List<Memory> = dao.getAll().map { it.toDomain() }

    override suspend fun upsert(memory: Memory): Long {
        val now = System.currentTimeMillis()
        return if (memory.id == 0L) dao.insert(memory.copy(createdAt = now, updatedAt = now).toEntity())
        else { dao.update(memory.copy(updatedAt = now).toEntity()); memory.id }
    }

    override suspend fun delete(id: Long) = dao.delete(id)
    override suspend fun clear() = dao.clear()

    override suspend fun setPinned(id: Long, pinned: Boolean) {
        dao.getAll().firstOrNull { it.id == id }?.let { dao.update(it.copy(isPinned = pinned, updatedAt = System.currentTimeMillis())) }
    }

    override fun configs(): Flow<List<AiModeConfig>> = dao.observeConfigs().map { l -> l.map { it.toDomain() } }
    override suspend fun activeConfig(): AiModeConfig? = dao.activeConfig()?.toDomain()
    override suspend fun configByKey(key: String): AiModeConfig? = dao.getAllConfigs().firstOrNull { it.key == key }?.toDomain()
    override suspend fun upsertConfig(config: AiModeConfig) = dao.upsertConfig(config.toEntity())
    override suspend fun activate(id: Long) = dao.activateConfig(id)
    override suspend fun deleteConfig(id: Long) = dao.deleteConfig(id)
    override suspend fun restorePresets() = seeder.restoreAiPresets()

    override fun scheduleLogs(): Flow<List<ScheduleLog>> = dao.observeLogs().map { l -> l.map { it.toDomain() } }

    override suspend fun log(actorId: String, action: String, summary: String, engine: EngineKind, success: Boolean) {
        dao.insertLog(AutonomousScheduleLogEntity(actorId = actorId, action = action, summary = summary.take(200), engine = engine.name,
            success = success, createdAt = System.currentTimeMillis()))
    }

    override suspend fun successCountSince(actorId: String, since: Long): Int = dao.countSince(actorId, since)
    override suspend fun lastSuccessAt(actorId: String): Long? = dao.lastSuccess(actorId)
}
