package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.AchievementEntity
import com.example.data.local.entity.RankProgressEntity
import com.example.data.local.entity.StreakRecordEntity
import com.example.domain.models.GamificationScopeType
import kotlinx.coroutines.flow.Flow

@Dao
interface GamificationDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStreakRecord(record: StreakRecordEntity)

    @Query("SELECT * FROM streak_records WHERE scopeType = :scopeType AND scopeId = :scopeId LIMIT 1")
    suspend fun getStreakRecord(scopeType: GamificationScopeType, scopeId: String): StreakRecordEntity?

    @Query("SELECT * FROM streak_records ORDER BY updatedAt DESC")
    fun observeAllStreakRecords(): Flow<List<StreakRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRankProgress(progress: RankProgressEntity)

    @Query("SELECT * FROM rank_progress WHERE scopeType = :scopeType AND scopeId = :scopeId LIMIT 1")
    suspend fun getRankProgress(scopeType: GamificationScopeType, scopeId: String): RankProgressEntity?

    @Query("SELECT * FROM rank_progress ORDER BY totalPoints DESC")
    fun observeAllRankProgress(): Flow<List<RankProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievement(achievement: AchievementEntity)

    @Query("SELECT * FROM achievements WHERE code = :code LIMIT 1")
    suspend fun getAchievementByCode(code: String): AchievementEntity?

    @Query("SELECT * FROM achievements ORDER BY isUnlocked DESC, updatedAt DESC")
    fun observeAchievements(): Flow<List<AchievementEntity>>
}
