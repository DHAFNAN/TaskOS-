package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.theme.ThemeMode
import com.example.domain.models.AutomaticBackupPreferences
import com.example.domain.models.BackupDestinationType
import com.example.domain.models.BackupPreferences
import com.example.domain.models.BackupStatus
import com.example.domain.models.BackupType
import com.example.domain.models.CarryOverDestinationPolicy
import com.example.domain.models.GamificationScopeType
import com.example.domain.models.PointTransactionType
import com.example.domain.models.ReminderPreferences
import com.example.domain.models.ScoringConfiguration

@Entity(
    tableName = "point_transactions",
    foreignKeys = [
        ForeignKey(
            entity = TaskOccurrenceEntity::class,
            parentColumns = ["id"],
            childColumns = ["occurrenceId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["occurrenceId"]),
        Index(value = ["localProfileId"]),
        Index(value = ["createdAt"]),
    ],
)
data class PointTransactionEntity(
    @PrimaryKey val id: String,
    val localProfileId: String,
    val occurrenceId: String? = null,
    val transactionType: PointTransactionType,
    val points: Int,
    val reason: String,
    val idempotencyKey: String,
    val createdAt: Long,
)

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: String,
    val themePreference: ThemeMode,
    val defaultTimezone: String,
    val globalCarryOverEnabled: Boolean,
    val globalCarryOverExpirationHours: Int,
    val globalCarryOverDestinationPolicy: CarryOverDestinationPolicy = CarryOverDestinationPolicy.NEXT_DAY,
    val defaultScoringConfiguration: ScoringConfiguration,
    val reminderPreferences: ReminderPreferences,
    val backupPreferences: BackupPreferences,
    val automaticBackupPreferences: AutomaticBackupPreferences,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "streak_records",
    indices = [
        Index(value = ["scopeType", "scopeId"], unique = true),
    ],
)
data class StreakRecordEntity(
    @PrimaryKey val id: String,
    val scopeType: GamificationScopeType,
    val scopeId: String,
    val currentStreak: Int,
    val longestStreak: Int,
    val lastEvaluatedOccurrenceId: String? = null,
    val lastEvaluatedDate: String? = null,
    val updatedAt: Long,
)

@Entity(
    tableName = "rank_progress",
    indices = [
        Index(value = ["scopeType", "scopeId"], unique = true),
    ],
)
data class RankProgressEntity(
    @PrimaryKey val id: String,
    val scopeType: GamificationScopeType,
    val scopeId: String,
    val totalPoints: Long,
    val rankLevel: Int,
    val rankTitle: String,
    val updatedAt: Long,
)

@Entity(
    tableName = "achievements",
    indices = [
        Index(value = ["code"], unique = true),
        Index(value = ["scopeType", "scopeId"]),
    ],
)
data class AchievementEntity(
    @PrimaryKey val id: String,
    val code: String,
    val title: String,
    val description: String,
    val scopeType: GamificationScopeType,
    val scopeId: String,
    val targetValue: Int,
    val currentProgress: Int,
    val isUnlocked: Boolean,
    val unlockedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "backup_metadata",
    indices = [
        Index(value = ["createdAt"]),
        Index(value = ["status"]),
        Index(value = ["destinationType"]),
    ],
)
data class BackupMetadataEntity(
    @PrimaryKey val id: String,
    val backupType: BackupType,
    val destinationType: BackupDestinationType,
    val fileName: String,
    val destinationUri: String? = null,
    val formatVersion: Int,
    val sizeBytes: Long,
    val checksumSha256: String,
    val isEncrypted: Boolean,
    val status: BackupStatus,
    val errorMessage: String? = null,
    val createdAt: Long,
)
