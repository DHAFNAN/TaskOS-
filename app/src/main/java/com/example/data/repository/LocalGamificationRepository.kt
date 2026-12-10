package com.example.data.repository

import com.example.core.common.AppDispatchers
import com.example.data.local.dao.GamificationDao
import com.example.data.local.mapper.toDomain
import com.example.data.local.mapper.toEntity
import com.example.domain.models.Achievement
import com.example.domain.models.GamificationScopeType
import com.example.domain.models.RankProgress
import com.example.domain.models.StreakRecord
import com.example.domain.repository.GamificationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LocalGamificationRepository(
    private val gamificationDao: GamificationDao,
    private val dispatchers: AppDispatchers,
) : GamificationRepository {

    override suspend fun upsertStreakRecord(record: StreakRecord) = withContext(dispatchers.io) {
        gamificationDao.upsertStreakRecord(record.toEntity())
    }

    override suspend fun getStreakRecord(
        scopeType: GamificationScopeType,
        scopeId: String,
    ): StreakRecord? = withContext(dispatchers.io) {
        gamificationDao.getStreakRecord(scopeType, scopeId)?.toDomain()
    }

    override fun observeAllStreakRecords(): Flow<List<StreakRecord>> =
        gamificationDao.observeAllStreakRecords().map { list -> list.map { it.toDomain() } }

    override suspend fun upsertRankProgress(progress: RankProgress) =
        withContext(dispatchers.io) {
            gamificationDao.upsertRankProgress(progress.toEntity())
        }

    override suspend fun getRankProgress(
        scopeType: GamificationScopeType,
        scopeId: String,
    ): RankProgress? = withContext(dispatchers.io) {
        gamificationDao.getRankProgress(scopeType, scopeId)?.toDomain()
    }

    override fun observeAllRankProgress(): Flow<List<RankProgress>> =
        gamificationDao.observeAllRankProgress().map { list -> list.map { it.toDomain() } }

    override suspend fun upsertAchievement(achievement: Achievement) =
        withContext(dispatchers.io) {
            gamificationDao.upsertAchievement(achievement.toEntity())
        }

    override suspend fun getAchievementByCode(code: String): Achievement? =
        withContext(dispatchers.io) {
            gamificationDao.getAchievementByCode(code)?.toDomain()
        }

    override fun observeAchievements(): Flow<List<Achievement>> =
        gamificationDao.observeAchievements().map { list -> list.map { it.toDomain() } }
}
