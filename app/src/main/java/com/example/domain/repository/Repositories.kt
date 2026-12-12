package com.example.domain.repository

import com.example.core.theme.ThemeMode
import com.example.data.repository.TaskOsRepository
import com.example.domain.models.Achievement
import com.example.domain.models.BackupMetadata
import com.example.domain.models.Category
import com.example.domain.models.CategoryScoringConfig
import com.example.domain.models.DEFAULT_LOCAL_PROFILE_ID
import com.example.domain.models.GamificationScopeType
import com.example.domain.models.MeasurementUnit
import com.example.domain.models.PointTransaction
import com.example.domain.models.RankProgress
import com.example.domain.models.Section
import com.example.domain.models.StreakRecord
import com.example.domain.models.TaskCompletion
import com.example.domain.models.TaskCompletionEvent
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskTemplate
import com.example.domain.models.UserSettings
import kotlinx.coroutines.flow.Flow

interface CategoryRepository : TaskOsRepository {
    fun observeActiveCategories(): Flow<List<Category>>
    fun observeAllCategories(): Flow<List<Category>>
    suspend fun getCategoryById(id: String): Category?
    suspend fun getCategoryByNormalizedName(name: String): Category?
    suspend fun createCategory(category: Category)
    suspend fun updateCategory(category: Category)
    suspend fun archiveCategory(id: String)
    suspend fun unarchiveCategory(id: String)

    fun observeActiveSections(categoryId: String): Flow<List<Section>>
    fun observeAllActiveSections(): Flow<List<Section>>
    suspend fun getSectionById(id: String): Section?
    suspend fun getSectionByNormalizedName(categoryId: String, name: String): Section?
    suspend fun createSection(section: Section)
    suspend fun updateSection(section: Section)
    suspend fun reorderSections(orderedSections: List<Section>)
    suspend fun archiveSection(id: String)
    suspend fun unarchiveSection(id: String)

    suspend fun upsertCategoryScoringConfig(config: CategoryScoringConfig)
    suspend fun getCategoryScoringConfig(categoryId: String): CategoryScoringConfig?
}

interface TaskRepository : TaskOsRepository {
    fun observeMeasurementUnits(): Flow<List<MeasurementUnit>>
    suspend fun ensureBuiltInMeasurementUnits()
    suspend fun createMeasurementUnit(unit: MeasurementUnit)
    suspend fun getMeasurementUnitById(id: String): MeasurementUnit?

    fun observeAllTemplates(): Flow<List<TaskTemplate>>
    fun observeActiveTemplates(): Flow<List<TaskTemplate>>
    fun observeArchivedTemplates(): Flow<List<TaskTemplate>>
    fun observeActiveTemplatesByCategory(categoryId: String): Flow<List<TaskTemplate>>
    suspend fun getTemplateById(id: String): TaskTemplate?
    suspend fun getActiveTemplates(): List<TaskTemplate>
    suspend fun createTemplate(template: TaskTemplate)
    suspend fun createTemplateWithOptionalOccurrence(
        template: TaskTemplate,
        initialOccurrence: TaskOccurrence?,
    )
    suspend fun createTemplateWithOccurrences(
        template: TaskTemplate,
        occurrences: List<TaskOccurrence>,
    )
    suspend fun updateTemplate(template: TaskTemplate)
    suspend fun updateTemplateAndReconcileOccurrences(
        template: TaskTemplate,
        toUpdate: List<TaskOccurrence>,
        toInsert: List<TaskOccurrence>,
    )
    suspend fun setTemplateActive(id: String, isActive: Boolean)
    suspend fun updateTemplatePriority(
        id: String,
        priority: com.example.domain.models.TaskPriority,
    )
    suspend fun archiveTemplate(id: String)
    suspend fun archiveTemplateAndReconcileOccurrences(
        id: String,
        toUpdate: List<TaskOccurrence>,
    )
    suspend fun restoreTemplate(id: String)
    suspend fun restoreTemplateAndReconcileOccurrences(
        id: String,
        toUpdate: List<TaskOccurrence>,
        toInsert: List<TaskOccurrence>,
    )

    fun observeAllOccurrences(): Flow<List<TaskOccurrence>>
    fun observeOccurrencesForTemplate(templateId: String): Flow<List<TaskOccurrence>>
    fun observeOccurrencesForDate(scheduledDate: String): Flow<List<TaskOccurrence>>
    suspend fun getOccurrencesForTemplate(templateId: String): List<TaskOccurrence>
    suspend fun getOccurrenceById(id: String): TaskOccurrence?
    suspend fun createOccurrence(occurrence: TaskOccurrence)
    suspend fun insertOccurrencesIgnore(occurrences: List<TaskOccurrence>): Int
    suspend fun updateOccurrence(occurrence: TaskOccurrence)

    suspend fun getCompletionForOccurrence(occurrenceId: String): TaskCompletion?
    suspend fun recordCompletionAndLedgerAtomic(
        updatedOccurrence: TaskOccurrence,
        completion: TaskCompletion,
        pointTransaction: PointTransaction?,
    )
    suspend fun recordProgressAndExecutionAtomic(
        occurrence: TaskOccurrence,
        progressLog: com.example.domain.models.TaskProgressLog,
        completion: TaskCompletion?,
    )
    suspend fun undoCompletionAtomic(
        occurrence: TaskOccurrence,
        occurrenceId: String,
    )
    suspend fun applyCarryOverPlan(
        toUpdate: List<TaskOccurrence>,
        toInsert: List<TaskOccurrence>,
    )
    fun observeProgressLogsForOccurrence(occurrenceId: String): Flow<List<com.example.domain.models.TaskProgressLog>>
    suspend fun getProgressLogsForOccurrence(occurrenceId: String): List<com.example.domain.models.TaskProgressLog>

    suspend fun getCompletionEventsForOccurrence(occurrenceId: String): List<TaskCompletionEvent>
    fun observeCompletionEventsForOccurrence(occurrenceId: String): Flow<List<TaskCompletionEvent>>
    fun observeCompletionEventsForTemplate(templateId: String): Flow<List<TaskCompletionEvent>>
}

interface LedgerRepository : TaskOsRepository {
    suspend fun appendTransaction(transaction: PointTransaction)
    suspend fun getTransactionByIdempotencyKey(key: String): PointTransaction?
    suspend fun getTransactionsForOccurrence(occurrenceId: String): List<PointTransaction>
    fun observeTotalPoints(profileId: String = DEFAULT_LOCAL_PROFILE_ID): Flow<Long>
    suspend fun getTotalPoints(profileId: String = DEFAULT_LOCAL_PROFILE_ID): Long
    fun observeTransactions(profileId: String = DEFAULT_LOCAL_PROFILE_ID): Flow<List<PointTransaction>>
}

interface GamificationRepository : TaskOsRepository {
    suspend fun upsertStreakRecord(record: StreakRecord)
    suspend fun getStreakRecord(scopeType: GamificationScopeType, scopeId: String): StreakRecord?
    fun observeAllStreakRecords(): Flow<List<StreakRecord>>

    suspend fun upsertRankProgress(progress: RankProgress)
    suspend fun getRankProgress(scopeType: GamificationScopeType, scopeId: String): RankProgress?
    fun observeAllRankProgress(): Flow<List<RankProgress>>

    suspend fun upsertAchievement(achievement: Achievement)
    suspend fun getAchievementByCode(code: String): Achievement?
    fun observeAchievements(): Flow<List<Achievement>>
}

interface UserSettingsRepository : TaskOsRepository {
    fun observeSettings(): Flow<UserSettings>
    suspend fun getOrCreateDefaultSettings(): UserSettings
    suspend fun saveSettings(settings: UserSettings)
    suspend fun updateThemeMode(themeMode: ThemeMode)
}

interface BackupMetadataRepository : TaskOsRepository {
    suspend fun insertMetadata(metadata: BackupMetadata)
    suspend fun updateMetadata(metadata: BackupMetadata)
    suspend fun getMetadataById(id: String): BackupMetadata?
    fun observeAllMetadata(): Flow<List<BackupMetadata>>
    suspend fun getLatestMetadata(limit: Int): List<BackupMetadata>
    suspend fun deleteMetadataById(id: String)
}
