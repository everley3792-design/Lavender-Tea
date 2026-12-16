package com.springrain.wintergreen.data.repository

import com.springrain.wintergreen.data.local.dao.UserDao
import com.springrain.wintergreen.domain.model.UserProfile
import com.springrain.wintergreen.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class UserRepositoryImpl(private val dao: UserDao) : UserRepository {
    override fun observeUsers(): Flow<Map<String, UserProfile>> =
        dao.observeAll().map { list -> list.associate { it.id to it.toDomain() } }

    override fun observeUser(id: String): Flow<UserProfile?> = dao.observe(id).map { it?.toDomain() }
    override suspend fun getUser(id: String): UserProfile? = dao.get(id)?.toDomain()
    override suspend fun updateUser(profile: UserProfile) = dao.upsert(profile.toEntity())
}
