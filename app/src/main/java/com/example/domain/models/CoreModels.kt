package com.example.domain.models

import com.example.core.theme.ThemeMode

const val GLOBAL_GAMIFICATION_SCOPE_ID = "__global__"
const val DEFAULT_LOCAL_PROFILE_ID = "local_default"
const val DEFAULT_USER_SETTINGS_ID = "default"

data class Category(
    val id: String,
    val name: String,
    val description: String = "",
    val color: Long,
    val icon: String,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long? = null,
) : DomainModel

data class Section(
    val id: String,
    val categoryId: String,
    val name: String,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long? = null,
) : DomainModel

data class CategoryScoringConfig(
    val categoryId: String,
    val scoringConfiguration: ScoringConfiguration,
    val updatedAt: Long,
) : DomainModel

data class TaskTemplate(
    val id: String,
    val categoryId: String,
    val sectionId: String? = null,
    val title: String,
    val description: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val measurementType: MeasurementType = MeasurementType.YES_NO,
    val measurementTarget: Double? = null,
    val measurementUnit: String? = null,
    val measurementUnitId: String? = null,
    val completionPolicy: CompletionPolicy = CompletionPolicy.STRICT,
    val scheduledStartTime: String? = null, // HH:mm
    val scheduledEndTime: String? = null, // HH:mm (if < startTime, indicates overnight schedule)
    val timezoneId: String,
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val recurrenceConfiguration: RecurrenceConfiguration = RecurrenceConfiguration(),
    val carryOverOverride: CarryOverOverride = CarryOverOverride.INHERIT_GLOBAL,
    val carryOverDestinationOverride: CarryOverDestinationOverride = CarryOverDestinationOverride.INHERIT_GLOBAL,
    val carryOverExpirationHours: Int? = null,
    val customScoringConfiguration: ScoringConfiguration? = null,
    val customReminderPreferences: ReminderPreferences? = null,
    val isActive: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long? = null,
) : DomainModel

data class TaskOccurrence(
    val id: String,
    val taskTemplateId: String,
    val categoryId: String,
    val templateTitleSnapshot: String,
    val measurementTypeSnapshot: MeasurementType,
    val measurementTargetSnapshot: Double? = null,
    val measurementUnitSnapshot: String? = null,
    val completionPolicySnapshot: CompletionPolicy = CompletionPolicy.STRICT,
    val scheduledDate: String, // ISO-8601 YYYY-MM-DD
    val scheduledStartAt: Long? = null,
    val scheduledEndAt: Long? = null,
    val timezoneId: String,
    val status: OccurrenceStatus = OccurrenceStatus.PENDING,
    val actualStartedAt: Long? = null,
    val completedAt: Long? = null,
    val isCarryOver: Boolean = false,
    val originalOccurrenceId: String? = null,
    val carryOverExpiresAt: Long? = null,
    val measurementValue: Double? = null,
    val createdAt: Long,
    val updatedAt: Long,
) : DomainModel {
    val occurrenceSlotKey: String
        get() = if (isCarryOver && originalOccurrenceId != null) {
            "CARRYOVER_$originalOccurrenceId"
        } else {
            "PRIMARY"
        }
}

data class TaskCompletion(
    val id: String,
    val occurrenceId: String,
    val completionStatus: CompletionStatus,
    val actualStartedAt: Long? = null,
    val completedAt: Long,
    val measurementValue: Double? = null,
    val completionSource: CompletionSource = CompletionSource.USER_MANUAL,
    val createdAt: Long,
) : DomainModel

data class TaskProgressLog(
    val id: String,
    val occurrenceId: String,
    val measurementValue: Double,
    val loggedAt: Long,
    val createdAt: Long,
) : DomainModel

data class TaskCompletionEvent(
    val id: String,
    val occurrenceId: String,
    val completionId: String? = null,
    val eventType: CompletionEventType,
    val completionStatus: CompletionStatus,
    val measurementValue: Double? = null,
    val completionSource: CompletionSource = CompletionSource.USER_MANUAL,
    val recordedAt: Long,
    val idempotencyKey: String,
    val createdAt: Long,
) : DomainModel

data class PointTransaction(
    val id: String,
    val localProfileId: String = DEFAULT_LOCAL_PROFILE_ID,
    val occurrenceId: String? = null,
    val transactionType: PointTransactionType,
    val points: Int,
    val reason: String,
    val idempotencyKey: String,
    val createdAt: Long,
) : DomainModel

data class MeasurementUnit(
    val id: String,
    val name: String,
    val symbol: String,
    val measurementType: MeasurementType,
    val isBuiltIn: Boolean = false,
    val createdAt: Long,
) : DomainModel

data class UserSettings(
    val id: String = DEFAULT_USER_SETTINGS_ID,
    val themePreference: ThemeMode = ThemeMode.SYSTEM,
    val defaultTimezone: String,
    val globalCarryOverEnabled: Boolean = true,
    val globalCarryOverExpirationHours: Int = 24,
    val globalCarryOverDestinationPolicy: CarryOverDestinationPolicy = CarryOverDestinationPolicy.NEXT_DAY,
    val defaultScoringConfiguration: ScoringConfiguration = ScoringConfiguration(),
    val reminderPreferences: ReminderPreferences = ReminderPreferences(),
    val backupPreferences: BackupPreferences = BackupPreferences(),
    val automaticBackupPreferences: AutomaticBackupPreferences = AutomaticBackupPreferences(),
    val createdAt: Long,
    val updatedAt: Long,
) : DomainModel

data class StreakRecord(
    val id: String,
    val scopeType: GamificationScopeType,
    val scopeId: String = GLOBAL_GAMIFICATION_SCOPE_ID,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastEvaluatedOccurrenceId: String? = null,
    val lastEvaluatedDate: String? = null,
    val updatedAt: Long,
) : DomainModel

data class RankProgress(
    val id: String,
    val scopeType: GamificationScopeType,
    val scopeId: String = GLOBAL_GAMIFICATION_SCOPE_ID,
    val totalPoints: Long = 0L,
    val rankLevel: Int = 1,
    val rankTitle: String = "Novice",
    val updatedAt: Long,
) : DomainModel

data class Achievement(
    val id: String,
    val code: String,
    val title: String,
    val description: String,
    val scopeType: GamificationScopeType,
    val scopeId: String = GLOBAL_GAMIFICATION_SCOPE_ID,
    val targetValue: Int,
    val currentProgress: Int = 0,
    val isUnlocked: Boolean = false,
    val unlockedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
) : DomainModel

data class BackupMetadata(
    val id: String,
    val backupType: BackupType,
    val destinationType: BackupDestinationType,
    val fileName: String,
    val destinationUri: String? = null,
    val formatVersion: Int,
    val sizeBytes: Long,
    val checksumSha256: String,
    val isEncrypted: Boolean = false,
    val status: BackupStatus,
    val errorMessage: String? = null,
    val createdAt: Long,
) : DomainModel
