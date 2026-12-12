package com.example.data.local.mapper

import com.example.data.local.entity.AchievementEntity
import com.example.data.local.entity.BackupMetadataEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CategoryScoringConfigEntity
import com.example.data.local.entity.MeasurementUnitEntity
import com.example.data.local.entity.PointTransactionEntity
import com.example.data.local.entity.RankProgressEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.local.entity.StreakRecordEntity
import com.example.data.local.entity.TaskCompletionEntity
import com.example.data.local.entity.TaskCompletionEventEntity
import com.example.data.local.entity.TaskOccurrenceEntity
import com.example.data.local.entity.TaskProgressLogEntity
import com.example.data.local.entity.TaskTemplateEntity
import com.example.data.local.entity.UserSettingsEntity
import com.example.domain.models.Achievement
import com.example.domain.models.BackupMetadata
import com.example.domain.models.Category
import com.example.domain.models.CategoryScoringConfig
import com.example.domain.models.MeasurementUnit
import com.example.domain.models.PointTransaction
import com.example.domain.models.RankProgress
import com.example.domain.models.Section
import com.example.domain.models.StreakRecord
import com.example.domain.models.TaskCompletion
import com.example.domain.models.TaskCompletionEvent
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskProgressLog
import com.example.domain.models.TaskTemplate
import com.example.domain.models.UserSettings

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    description = description,
    color = color,
    icon = icon,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
)

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    name = name,
    description = description,
    color = color,
    icon = icon,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
)

fun SectionEntity.toDomain(): Section = Section(
    id = id,
    categoryId = categoryId,
    name = name,
    sortOrder = sortOrder,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
)

fun Section.toEntity(): SectionEntity = SectionEntity(
    id = id,
    categoryId = categoryId,
    name = name,
    sortOrder = sortOrder,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
)

fun CategoryScoringConfigEntity.toDomain(): CategoryScoringConfig = CategoryScoringConfig(
    categoryId = categoryId,
    scoringConfiguration = scoringConfiguration,
    updatedAt = updatedAt,
)

fun CategoryScoringConfig.toEntity(): CategoryScoringConfigEntity = CategoryScoringConfigEntity(
    categoryId = categoryId,
    scoringConfiguration = scoringConfiguration,
    updatedAt = updatedAt,
)

fun MeasurementUnitEntity.toDomain(): MeasurementUnit = MeasurementUnit(
    id = id,
    name = name,
    symbol = symbol,
    measurementType = measurementType,
    isBuiltIn = isBuiltIn,
    createdAt = createdAt,
)

fun MeasurementUnit.toEntity(): MeasurementUnitEntity = MeasurementUnitEntity(
    id = id,
    name = name,
    symbol = symbol,
    measurementType = measurementType,
    isBuiltIn = isBuiltIn,
    createdAt = createdAt,
)

fun TaskTemplateEntity.toDomain(): TaskTemplate = TaskTemplate(
    id = id,
    categoryId = categoryId,
    sectionId = sectionId,
    title = title,
    description = description,
    priority = priority,
    measurementType = measurementType,
    measurementTarget = measurementTarget,
    measurementUnit = measurementUnit,
    measurementUnitId = measurementUnitId,
    completionPolicy = completionPolicy,
    scheduledStartTime = scheduledStartTime,
    scheduledEndTime = scheduledEndTime,
    timezoneId = timezoneId,
    recurrenceType = recurrenceType,
    recurrenceConfiguration = recurrenceConfiguration,
    carryOverOverride = carryOverOverride,
    carryOverDestinationOverride = carryOverDestinationOverride,
    carryOverExpirationHours = carryOverExpirationHours,
    customScoringConfiguration = customScoringConfiguration,
    customReminderPreferences = customReminderPreferences,
    isActive = isActive,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
)

fun TaskTemplate.toEntity(): TaskTemplateEntity = TaskTemplateEntity(
    id = id,
    categoryId = categoryId,
    sectionId = sectionId,
    title = title,
    description = description,
    priority = priority,
    measurementType = measurementType,
    measurementTarget = measurementTarget,
    measurementUnit = measurementUnit,
    measurementUnitId = measurementUnitId,
    completionPolicy = completionPolicy,
    scheduledStartTime = scheduledStartTime,
    scheduledEndTime = scheduledEndTime,
    timezoneId = timezoneId,
    recurrenceType = recurrenceType,
    recurrenceConfiguration = recurrenceConfiguration,
    carryOverOverride = carryOverOverride,
    carryOverDestinationOverride = carryOverDestinationOverride,
    carryOverExpirationHours = carryOverExpirationHours,
    customScoringConfiguration = customScoringConfiguration,
    customReminderPreferences = customReminderPreferences,
    isActive = isActive,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
)

fun TaskOccurrenceEntity.toDomain(): TaskOccurrence = TaskOccurrence(
    id = id,
    taskTemplateId = taskTemplateId,
    categoryId = categoryId,
    templateTitleSnapshot = templateTitleSnapshot,
    measurementTypeSnapshot = measurementTypeSnapshot,
    measurementTargetSnapshot = measurementTargetSnapshot,
    measurementUnitSnapshot = measurementUnitSnapshot,
    completionPolicySnapshot = completionPolicySnapshot,
    scheduledDate = scheduledDate,
    scheduledStartAt = scheduledStartAt,
    scheduledEndAt = scheduledEndAt,
    timezoneId = timezoneId,
    status = status,
    actualStartedAt = actualStartedAt,
    completedAt = completedAt,
    isCarryOver = isCarryOver,
    originalOccurrenceId = originalOccurrenceId,
    carryOverExpiresAt = carryOverExpiresAt,
    measurementValue = measurementValue,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun TaskOccurrence.toEntity(): TaskOccurrenceEntity = TaskOccurrenceEntity(
    id = id,
    taskTemplateId = taskTemplateId,
    categoryId = categoryId,
    templateTitleSnapshot = templateTitleSnapshot,
    measurementTypeSnapshot = measurementTypeSnapshot,
    measurementTargetSnapshot = measurementTargetSnapshot,
    measurementUnitSnapshot = measurementUnitSnapshot,
    completionPolicySnapshot = completionPolicySnapshot,
    scheduledDate = scheduledDate,
    scheduledStartAt = scheduledStartAt,
    scheduledEndAt = scheduledEndAt,
    timezoneId = timezoneId,
    status = status,
    actualStartedAt = actualStartedAt,
    completedAt = completedAt,
    isCarryOver = isCarryOver,
    originalOccurrenceId = originalOccurrenceId,
    carryOverExpiresAt = carryOverExpiresAt,
    measurementValue = measurementValue,
    occurrenceSlotKey = occurrenceSlotKey,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun TaskCompletionEntity.toDomain(): TaskCompletion = TaskCompletion(
    id = id,
    occurrenceId = occurrenceId,
    completionStatus = completionStatus,
    actualStartedAt = actualStartedAt,
    completedAt = completedAt,
    measurementValue = measurementValue,
    completionSource = completionSource,
    createdAt = createdAt,
)

fun TaskCompletion.toEntity(): TaskCompletionEntity = TaskCompletionEntity(
    id = id,
    occurrenceId = occurrenceId,
    completionStatus = completionStatus,
    actualStartedAt = actualStartedAt,
    completedAt = completedAt,
    measurementValue = measurementValue,
    completionSource = completionSource,
    createdAt = createdAt,
)

fun TaskProgressLogEntity.toDomain(): TaskProgressLog = TaskProgressLog(
    id = id,
    occurrenceId = occurrenceId,
    measurementValue = measurementValue,
    loggedAt = loggedAt,
    createdAt = createdAt,
)

fun TaskProgressLog.toEntity(): TaskProgressLogEntity = TaskProgressLogEntity(
    id = id,
    occurrenceId = occurrenceId,
    measurementValue = measurementValue,
    loggedAt = loggedAt,
    createdAt = createdAt,
)

fun TaskCompletionEventEntity.toDomain(): TaskCompletionEvent = TaskCompletionEvent(
    id = id,
    occurrenceId = occurrenceId,
    completionId = completionId,
    eventType = eventType,
    completionStatus = completionStatus,
    measurementValue = measurementValue,
    completionSource = completionSource,
    recordedAt = recordedAt,
    idempotencyKey = idempotencyKey,
    createdAt = createdAt,
)

fun TaskCompletionEvent.toEntity(): TaskCompletionEventEntity = TaskCompletionEventEntity(
    id = id,
    occurrenceId = occurrenceId,
    completionId = completionId,
    eventType = eventType,
    completionStatus = completionStatus,
    measurementValue = measurementValue,
    completionSource = completionSource,
    recordedAt = recordedAt,
    idempotencyKey = idempotencyKey,
    createdAt = createdAt,
)

fun PointTransactionEntity.toDomain(): PointTransaction = PointTransaction(
    id = id,
    localProfileId = localProfileId,
    occurrenceId = occurrenceId,
    transactionType = transactionType,
    points = points,
    reason = reason,
    idempotencyKey = idempotencyKey,
    createdAt = createdAt,
)

fun PointTransaction.toEntity(): PointTransactionEntity = PointTransactionEntity(
    id = id,
    localProfileId = localProfileId,
    occurrenceId = occurrenceId,
    transactionType = transactionType,
    points = points,
    reason = reason,
    idempotencyKey = idempotencyKey,
    createdAt = createdAt,
)

fun UserSettingsEntity.toDomain(): UserSettings = UserSettings(
    id = id,
    themePreference = themePreference,
    defaultTimezone = defaultTimezone,
    globalCarryOverEnabled = globalCarryOverEnabled,
    globalCarryOverExpirationHours = globalCarryOverExpirationHours,
    globalCarryOverDestinationPolicy = globalCarryOverDestinationPolicy,
    defaultScoringConfiguration = defaultScoringConfiguration,
    reminderPreferences = reminderPreferences,
    backupPreferences = backupPreferences,
    automaticBackupPreferences = automaticBackupPreferences,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun UserSettings.toEntity(): UserSettingsEntity = UserSettingsEntity(
    id = id,
    themePreference = themePreference,
    defaultTimezone = defaultTimezone,
    globalCarryOverEnabled = globalCarryOverEnabled,
    globalCarryOverExpirationHours = globalCarryOverExpirationHours,
    globalCarryOverDestinationPolicy = globalCarryOverDestinationPolicy,
    defaultScoringConfiguration = defaultScoringConfiguration,
    reminderPreferences = reminderPreferences,
    backupPreferences = backupPreferences,
    automaticBackupPreferences = automaticBackupPreferences,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun StreakRecordEntity.toDomain(): StreakRecord = StreakRecord(
    id = id,
    scopeType = scopeType,
    scopeId = scopeId,
    currentStreak = currentStreak,
    longestStreak = longestStreak,
    lastEvaluatedOccurrenceId = lastEvaluatedOccurrenceId,
    lastEvaluatedDate = lastEvaluatedDate,
    updatedAt = updatedAt,
)

fun StreakRecord.toEntity(): StreakRecordEntity = StreakRecordEntity(
    id = id,
    scopeType = scopeType,
    scopeId = scopeId,
    currentStreak = currentStreak,
    longestStreak = longestStreak,
    lastEvaluatedOccurrenceId = lastEvaluatedOccurrenceId,
    lastEvaluatedDate = lastEvaluatedDate,
    updatedAt = updatedAt,
)

fun RankProgressEntity.toDomain(): RankProgress = RankProgress(
    id = id,
    scopeType = scopeType,
    scopeId = scopeId,
    totalPoints = totalPoints,
    rankLevel = rankLevel,
    rankTitle = rankTitle,
    updatedAt = updatedAt,
)

fun RankProgress.toEntity(): RankProgressEntity = RankProgressEntity(
    id = id,
    scopeType = scopeType,
    scopeId = scopeId,
    totalPoints = totalPoints,
    rankLevel = rankLevel,
    rankTitle = rankTitle,
    updatedAt = updatedAt,
)

fun AchievementEntity.toDomain(): Achievement = Achievement(
    id = id,
    code = code,
    title = title,
    description = description,
    scopeType = scopeType,
    scopeId = scopeId,
    targetValue = targetValue,
    currentProgress = currentProgress,
    isUnlocked = isUnlocked,
    unlockedAt = unlockedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Achievement.toEntity(): AchievementEntity = AchievementEntity(
    id = id,
    code = code,
    title = title,
    description = description,
    scopeType = scopeType,
    scopeId = scopeId,
    targetValue = targetValue,
    currentProgress = currentProgress,
    isUnlocked = isUnlocked,
    unlockedAt = unlockedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun BackupMetadataEntity.toDomain(): BackupMetadata = BackupMetadata(
    id = id,
    backupType = backupType,
    destinationType = destinationType,
    fileName = fileName,
    destinationUri = destinationUri,
    formatVersion = formatVersion,
    sizeBytes = sizeBytes,
    checksumSha256 = checksumSha256,
    isEncrypted = isEncrypted,
    status = status,
    errorMessage = errorMessage,
    createdAt = createdAt,
)

fun BackupMetadata.toEntity(): BackupMetadataEntity = BackupMetadataEntity(
    id = id,
    backupType = backupType,
    destinationType = destinationType,
    fileName = fileName,
    destinationUri = destinationUri,
    formatVersion = formatVersion,
    sizeBytes = sizeBytes,
    checksumSha256 = checksumSha256,
    isEncrypted = isEncrypted,
    status = status,
    errorMessage = errorMessage,
    createdAt = createdAt,
)
