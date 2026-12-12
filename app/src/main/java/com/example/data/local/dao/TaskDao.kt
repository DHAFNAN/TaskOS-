package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.MeasurementUnitEntity
import com.example.data.local.entity.TaskCompletionEntity
import com.example.data.local.entity.TaskCompletionEventEntity
import com.example.data.local.entity.TaskOccurrenceEntity
import com.example.data.local.entity.TaskProgressLogEntity
import com.example.data.local.entity.TaskTemplateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    // --- Measurement Units ---

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMeasurementUnit(unit: MeasurementUnitEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMeasurementUnitsIfAbsent(units: List<MeasurementUnitEntity>)

    @Query("SELECT * FROM measurement_units ORDER BY isBuiltIn DESC, name ASC")
    fun observeMeasurementUnits(): Flow<List<MeasurementUnitEntity>>

    @Query("SELECT * FROM measurement_units WHERE id = :id LIMIT 1")
    suspend fun getMeasurementUnitById(id: String): MeasurementUnitEntity?

    // --- Task Templates ---

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTemplate(template: TaskTemplateEntity)

    @Update
    suspend fun updateTemplate(template: TaskTemplateEntity)

    @Query("SELECT * FROM task_templates WHERE id = :id LIMIT 1")
    suspend fun getTemplateById(id: String): TaskTemplateEntity?

    @Query("SELECT * FROM task_templates ORDER BY createdAt DESC")
    fun observeAllTemplates(): Flow<List<TaskTemplateEntity>>

    @Query("SELECT * FROM task_templates WHERE archivedAt IS NULL ORDER BY createdAt DESC")
    fun observeActiveTemplates(): Flow<List<TaskTemplateEntity>>

    @Query("SELECT * FROM task_templates WHERE isActive = 1 AND archivedAt IS NULL ORDER BY createdAt DESC")
    suspend fun getActiveTemplates(): List<TaskTemplateEntity>

    @Query("SELECT * FROM task_templates WHERE archivedAt IS NOT NULL ORDER BY archivedAt DESC")
    fun observeArchivedTemplates(): Flow<List<TaskTemplateEntity>>

    @Query("SELECT * FROM task_templates WHERE categoryId = :categoryId AND archivedAt IS NULL ORDER BY title ASC")
    fun observeActiveTemplatesByCategory(categoryId: String): Flow<List<TaskTemplateEntity>>

    @Query("UPDATE task_templates SET isActive = :isActive, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setTemplateActive(id: String, isActive: Boolean, updatedAt: Long): Int

    @Query("UPDATE task_templates SET priority = :priority, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateTemplatePriority(
        id: String,
        priority: com.example.domain.models.TaskPriority,
        updatedAt: Long,
    ): Int

    @Query("UPDATE task_templates SET archivedAt = :archivedAt, isActive = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun archiveTemplate(id: String, archivedAt: Long, updatedAt: Long): Int

    @Query("UPDATE task_templates SET archivedAt = NULL, isActive = 1, updatedAt = :updatedAt WHERE id = :id")
    suspend fun restoreTemplate(id: String, updatedAt: Long): Int

    @Query("DELETE FROM task_templates WHERE id = :id")
    suspend fun deleteTemplateById(id: String): Int

    // --- Task Occurrences ---

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOccurrence(occurrence: TaskOccurrenceEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOccurrencesIgnore(occurrences: List<TaskOccurrenceEntity>): List<Long>

    @Update
    suspend fun updateOccurrence(occurrence: TaskOccurrenceEntity)

    @Update
    suspend fun updateOccurrences(occurrences: List<TaskOccurrenceEntity>)

    @Query("SELECT * FROM task_occurrences WHERE id = :id LIMIT 1")
    suspend fun getOccurrenceById(id: String): TaskOccurrenceEntity?

    @Query("SELECT * FROM task_occurrences ORDER BY scheduledDate ASC, scheduledStartAt ASC, createdAt ASC")
    fun observeAllOccurrences(): Flow<List<TaskOccurrenceEntity>>

    @Query("SELECT * FROM task_occurrences WHERE taskTemplateId = :templateId ORDER BY scheduledDate ASC, createdAt ASC")
    fun observeOccurrencesForTemplate(templateId: String): Flow<List<TaskOccurrenceEntity>>

    @Query("SELECT * FROM task_occurrences WHERE taskTemplateId = :templateId ORDER BY scheduledDate ASC, createdAt ASC")
    suspend fun getOccurrencesForTemplate(templateId: String): List<TaskOccurrenceEntity>

    @Query("SELECT * FROM task_occurrences WHERE scheduledDate = :scheduledDate ORDER BY scheduledStartAt ASC, createdAt ASC")
    fun observeOccurrencesForDate(scheduledDate: String): Flow<List<TaskOccurrenceEntity>>

    @Query("DELETE FROM task_occurrences WHERE id = :id")
    suspend fun deleteOccurrenceById(id: String): Int

    // --- Task Completions ---

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCompletion(completion: TaskCompletionEntity)

    @Query("SELECT * FROM task_completions WHERE occurrenceId = :occurrenceId LIMIT 1")
    suspend fun getCompletionForOccurrence(occurrenceId: String): TaskCompletionEntity?

    @Query("SELECT * FROM task_completions ORDER BY completedAt DESC")
    fun observeAllCompletions(): Flow<List<TaskCompletionEntity>>

    // --- Task Progress Logs ---

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProgressLog(log: TaskProgressLogEntity)

    @Query("SELECT * FROM task_progress_logs WHERE occurrenceId = :occurrenceId ORDER BY loggedAt ASC")
    fun observeProgressLogsForOccurrence(occurrenceId: String): Flow<List<TaskProgressLogEntity>>

    @Query("SELECT * FROM task_progress_logs WHERE occurrenceId = :occurrenceId ORDER BY loggedAt ASC")
    suspend fun getProgressLogsForOccurrence(occurrenceId: String): List<TaskProgressLogEntity>

    @Query("DELETE FROM task_completions WHERE occurrenceId = :occurrenceId")
    suspend fun deleteCompletionForOccurrence(occurrenceId: String): Int

    // --- Immutable Task Completion Events (Append-Only) ---

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCompletionEventIgnore(event: TaskCompletionEventEntity): Long

    @Query("SELECT * FROM task_completion_events WHERE occurrenceId = :occurrenceId ORDER BY recordedAt ASC, createdAt ASC, rowid ASC")
    suspend fun getCompletionEventsForOccurrence(occurrenceId: String): List<TaskCompletionEventEntity>

    @Query("SELECT * FROM task_completion_events WHERE occurrenceId = :occurrenceId ORDER BY recordedAt ASC, createdAt ASC, rowid ASC")
    fun observeCompletionEventsForOccurrence(occurrenceId: String): Flow<List<TaskCompletionEventEntity>>

    @Query(
        """
        SELECT e.* FROM task_completion_events e
        INNER JOIN task_occurrences o ON e.occurrenceId = o.id
        WHERE o.taskTemplateId = :templateId
        ORDER BY e.recordedAt ASC, e.createdAt ASC, e.rowid ASC
        """,
    )
    fun observeCompletionEventsForTemplate(templateId: String): Flow<List<TaskCompletionEventEntity>>
}
