package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.common.AppDispatchers
import com.example.core.common.TimeProvider
import com.example.data.local.dao.LedgerDao
import com.example.data.local.dao.TaskDao
import com.example.data.local.db.TaskOsDatabase
import com.example.data.local.entity.MeasurementUnitEntity
import com.example.data.local.entity.TaskCompletionEventEntity
import com.example.data.local.mapper.toDomain
import com.example.data.local.mapper.toEntity
import com.example.domain.models.CompletionEventType
import com.example.domain.models.MeasurementType
import com.example.domain.models.MeasurementUnit
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.PointTransaction
import com.example.domain.models.TaskCompletion
import com.example.domain.models.TaskCompletionEvent
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskProgressLog
import com.example.domain.models.TaskTemplate
import com.example.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LocalTaskRepository(
    private val database: TaskOsDatabase,
    private val taskDao: TaskDao,
    private val ledgerDao: LedgerDao,
    private val dispatchers: AppDispatchers,
    private val timeProvider: TimeProvider,
) : TaskRepository {

    override fun observeMeasurementUnits(): Flow<List<MeasurementUnit>> =
        taskDao.observeMeasurementUnits().map { list -> list.map { it.toDomain() } }

    override suspend fun ensureBuiltInMeasurementUnits() = withContext(dispatchers.io) {
        val now = timeProvider.currentTimeMillis()
        val builtIns = listOf(
            MeasurementUnitEntity("unit_litre", "Litre", "L", MeasurementType.QUANTITY, true, now),
            MeasurementUnitEntity("unit_km", "Kilometre", "km", MeasurementType.QUANTITY, true, now),
            MeasurementUnitEntity("unit_page", "Page", "pages", MeasurementType.QUANTITY, true, now),
            MeasurementUnitEntity("unit_minute", "Minute", "min", MeasurementType.QUANTITY, true, now),
            MeasurementUnitEntity("unit_rep", "Repetition", "reps", MeasurementType.QUANTITY, true, now),
            MeasurementUnitEntity("unit_glass", "Glass", "glasses", MeasurementType.QUANTITY, true, now),
        )
        taskDao.insertMeasurementUnitsIfAbsent(builtIns)
    }

    override suspend fun createMeasurementUnit(unit: MeasurementUnit) = withContext(dispatchers.io) {
        taskDao.insertMeasurementUnit(unit.toEntity())
    }

    override suspend fun getMeasurementUnitById(id: String): MeasurementUnit? =
        withContext(dispatchers.io) {
            taskDao.getMeasurementUnitById(id)?.toDomain()
        }

    override fun observeAllTemplates(): Flow<List<TaskTemplate>> =
        taskDao.observeAllTemplates().map { list -> list.map { it.toDomain() } }

    override fun observeActiveTemplates(): Flow<List<TaskTemplate>> =
        taskDao.observeActiveTemplates().map { list -> list.map { it.toDomain() } }

    override fun observeArchivedTemplates(): Flow<List<TaskTemplate>> =
        taskDao.observeArchivedTemplates().map { list -> list.map { it.toDomain() } }

    override fun observeActiveTemplatesByCategory(categoryId: String): Flow<List<TaskTemplate>> =
        taskDao.observeActiveTemplatesByCategory(categoryId).map { list ->
            list.map { it.toDomain() }
        }

    override suspend fun getTemplateById(id: String): TaskTemplate? = withContext(dispatchers.io) {
        taskDao.getTemplateById(id)?.toDomain()
    }

    override suspend fun getActiveTemplates(): List<TaskTemplate> = withContext(dispatchers.io) {
        taskDao.getActiveTemplates().map { it.toDomain() }
    }

    override suspend fun createTemplate(template: TaskTemplate) = withContext(dispatchers.io) {
        taskDao.insertTemplate(template.toEntity())
    }

    override suspend fun createTemplateWithOptionalOccurrence(
        template: TaskTemplate,
        initialOccurrence: TaskOccurrence?,
    ) = createTemplateWithOccurrences(
        template = template,
        occurrences = listOfNotNull(initialOccurrence),
    )

    override suspend fun createTemplateWithOccurrences(
        template: TaskTemplate,
        occurrences: List<TaskOccurrence>,
    ) = withContext(dispatchers.io) {
        database.withTransaction {
            taskDao.insertTemplate(template.toEntity())
            if (occurrences.isNotEmpty()) {
                taskDao.insertOccurrencesIgnore(occurrences.map { it.toEntity() })
            }
        }
    }

    override suspend fun updateTemplate(template: TaskTemplate) = withContext(dispatchers.io) {
        taskDao.updateTemplate(template.toEntity())
    }

    override suspend fun updateTemplateAndReconcileOccurrences(
        template: TaskTemplate,
        toUpdate: List<TaskOccurrence>,
        toInsert: List<TaskOccurrence>,
    ) = withContext(dispatchers.io) {
        database.withTransaction {
            taskDao.updateTemplate(template.toEntity())
            if (toUpdate.isNotEmpty()) {
                taskDao.updateOccurrences(toUpdate.map { it.toEntity() })
            }
            if (toInsert.isNotEmpty()) {
                taskDao.insertOccurrencesIgnore(toInsert.map { it.toEntity() })
            }
        }
    }

    override suspend fun setTemplateActive(id: String, isActive: Boolean) =
        withContext(dispatchers.io) {
            taskDao.setTemplateActive(id, isActive, timeProvider.currentTimeMillis())
            Unit
        }

    override suspend fun updateTemplatePriority(
        id: String,
        priority: com.example.domain.models.TaskPriority,
    ) = withContext(dispatchers.io) {
        taskDao.updateTemplatePriority(id, priority, timeProvider.currentTimeMillis())
        Unit
    }

    override suspend fun archiveTemplate(id: String) = withContext(dispatchers.io) {
        val now = timeProvider.currentTimeMillis()
        taskDao.archiveTemplate(id = id, archivedAt = now, updatedAt = now)
        Unit
    }

    override suspend fun archiveTemplateAndReconcileOccurrences(
        id: String,
        toUpdate: List<TaskOccurrence>,
    ) = withContext(dispatchers.io) {
        val now = timeProvider.currentTimeMillis()
        database.withTransaction {
            taskDao.archiveTemplate(id = id, archivedAt = now, updatedAt = now)
            if (toUpdate.isNotEmpty()) {
                taskDao.updateOccurrences(toUpdate.map { it.toEntity() })
            }
        }
    }

    override suspend fun restoreTemplate(id: String) = withContext(dispatchers.io) {
        val now = timeProvider.currentTimeMillis()
        taskDao.restoreTemplate(id = id, updatedAt = now)
        Unit
    }

    override suspend fun restoreTemplateAndReconcileOccurrences(
        id: String,
        toUpdate: List<TaskOccurrence>,
        toInsert: List<TaskOccurrence>,
    ) = withContext(dispatchers.io) {
        val now = timeProvider.currentTimeMillis()
        database.withTransaction {
            taskDao.restoreTemplate(id = id, updatedAt = now)
            if (toUpdate.isNotEmpty()) {
                taskDao.updateOccurrences(toUpdate.map { it.toEntity() })
            }
            if (toInsert.isNotEmpty()) {
                taskDao.insertOccurrencesIgnore(toInsert.map { it.toEntity() })
            }
        }
    }

    override fun observeAllOccurrences(): Flow<List<TaskOccurrence>> =
        taskDao.observeAllOccurrences().map { list -> list.map { it.toDomain() } }

    override fun observeOccurrencesForTemplate(templateId: String): Flow<List<TaskOccurrence>> =
        taskDao.observeOccurrencesForTemplate(templateId).map { list -> list.map { it.toDomain() } }

    override fun observeOccurrencesForDate(scheduledDate: String): Flow<List<TaskOccurrence>> =
        taskDao.observeOccurrencesForDate(scheduledDate).map { list -> list.map { it.toDomain() } }

    override suspend fun getOccurrencesForTemplate(templateId: String): List<TaskOccurrence> =
        withContext(dispatchers.io) {
            taskDao.getOccurrencesForTemplate(templateId).map { it.toDomain() }
        }

    override suspend fun getOccurrenceById(id: String): TaskOccurrence? =
        withContext(dispatchers.io) {
            taskDao.getOccurrenceById(id)?.toDomain()
        }

    override suspend fun createOccurrence(occurrence: TaskOccurrence) =
        withContext(dispatchers.io) {
            taskDao.insertOccurrence(occurrence.toEntity())
        }

    override suspend fun insertOccurrencesIgnore(occurrences: List<TaskOccurrence>): Int =
        withContext(dispatchers.io) {
            if (occurrences.isEmpty()) return@withContext 0
            taskDao.insertOccurrencesIgnore(occurrences.map { it.toEntity() })
                .count { rowId -> rowId != -1L }
        }

    override suspend fun updateOccurrence(occurrence: TaskOccurrence) =
        withContext(dispatchers.io) {
            taskDao.updateOccurrence(occurrence.toEntity())
        }

    override suspend fun getCompletionForOccurrence(occurrenceId: String): TaskCompletion? =
        withContext(dispatchers.io) {
            taskDao.getCompletionForOccurrence(occurrenceId)?.toDomain()
        }

    override suspend fun recordCompletionAndLedgerAtomic(
        updatedOccurrence: TaskOccurrence,
        completion: TaskCompletion,
        pointTransaction: PointTransaction?,
    ) = withContext(dispatchers.io) {
        database.withTransaction {
            val existingCompletion = taskDao.getCompletionForOccurrence(completion.occurrenceId)
            if (existingCompletion != null) {
                return@withTransaction
            }
            taskDao.updateOccurrence(updatedOccurrence.toEntity())
            taskDao.insertCompletion(completion.toEntity())
            taskDao.insertCompletionEventIgnore(
                TaskCompletionEventEntity(
                    id = "evt_comp_${completion.id}",
                    occurrenceId = completion.occurrenceId,
                    completionId = completion.id,
                    eventType = CompletionEventType.COMPLETED,
                    completionStatus = completion.completionStatus,
                    measurementValue = completion.measurementValue,
                    completionSource = completion.completionSource,
                    recordedAt = completion.completedAt,
                    idempotencyKey = "completed:${completion.id}",
                    createdAt = completion.createdAt,
                ),
            )
            if (pointTransaction != null) {
                ledgerDao.insertTransaction(pointTransaction.toEntity())
            }
        }
    }

    override suspend fun recordProgressAndExecutionAtomic(
        occurrence: TaskOccurrence,
        progressLog: TaskProgressLog,
        completion: TaskCompletion?,
    ) = withContext(dispatchers.io) {
        database.withTransaction {
            val existingCompletion = taskDao.getCompletionForOccurrence(occurrence.id)
            taskDao.updateOccurrence(occurrence.toEntity())
            taskDao.insertProgressLog(progressLog.toEntity())
            if (completion != null && existingCompletion == null) {
                taskDao.insertCompletion(completion.toEntity())
                taskDao.insertCompletionEventIgnore(
                    TaskCompletionEventEntity(
                        id = "evt_comp_${completion.id}",
                        occurrenceId = completion.occurrenceId,
                        completionId = completion.id,
                        eventType = CompletionEventType.COMPLETED,
                        completionStatus = completion.completionStatus,
                        measurementValue = completion.measurementValue,
                        completionSource = completion.completionSource,
                        recordedAt = completion.completedAt,
                        idempotencyKey = "completed:${completion.id}",
                        createdAt = completion.createdAt,
                    ),
                )
            }
        }
    }

    override suspend fun undoCompletionAtomic(
        occurrence: TaskOccurrence,
        occurrenceId: String,
    ) = withContext(dispatchers.io) {
        database.withTransaction {
            val latestOccurrence = taskDao.getOccurrenceById(occurrenceId)
            val activeCompletion = taskDao.getCompletionForOccurrence(occurrenceId)
            if (latestOccurrence == null ||
                latestOccurrence.status != OccurrenceStatus.COMPLETED ||
                activeCompletion == null
            ) {
                return@withTransaction
            }
            taskDao.insertCompletionEventIgnore(
                TaskCompletionEventEntity(
                    id = "evt_undo_${activeCompletion.id}",
                    occurrenceId = occurrenceId,
                    completionId = activeCompletion.id,
                    eventType = CompletionEventType.UNDONE,
                    completionStatus = activeCompletion.completionStatus,
                    measurementValue = activeCompletion.measurementValue,
                    completionSource = activeCompletion.completionSource,
                    recordedAt = occurrence.updatedAt,
                    idempotencyKey = "undone:${activeCompletion.id}",
                    createdAt = occurrence.updatedAt,
                ),
            )
            taskDao.deleteCompletionForOccurrence(occurrenceId)
            taskDao.updateOccurrence(occurrence.toEntity())
            Unit
        }
    }

    override suspend fun applyCarryOverPlan(
        toUpdate: List<TaskOccurrence>,
        toInsert: List<TaskOccurrence>,
    ) = withContext(dispatchers.io) {
        database.withTransaction {
            if (toUpdate.isNotEmpty()) {
                taskDao.updateOccurrences(toUpdate.map { it.toEntity() })
            }
            if (toInsert.isNotEmpty()) {
                taskDao.insertOccurrencesIgnore(toInsert.map { it.toEntity() })
            }
        }
    }

    override fun observeProgressLogsForOccurrence(occurrenceId: String): Flow<List<TaskProgressLog>> =
        taskDao.observeProgressLogsForOccurrence(occurrenceId).map { list -> list.map { it.toDomain() } }

    override suspend fun getProgressLogsForOccurrence(occurrenceId: String): List<TaskProgressLog> =
        withContext(dispatchers.io) {
            taskDao.getProgressLogsForOccurrence(occurrenceId).map { it.toDomain() }
        }

    override suspend fun getCompletionEventsForOccurrence(occurrenceId: String): List<TaskCompletionEvent> =
        withContext(dispatchers.io) {
            taskDao.getCompletionEventsForOccurrence(occurrenceId).map { it.toDomain() }
        }

    override fun observeCompletionEventsForOccurrence(occurrenceId: String): Flow<List<TaskCompletionEvent>> =
        taskDao.observeCompletionEventsForOccurrence(occurrenceId).map { list -> list.map { it.toDomain() } }

    override fun observeCompletionEventsForTemplate(templateId: String): Flow<List<TaskCompletionEvent>> =
        taskDao.observeCompletionEventsForTemplate(templateId).map { list -> list.map { it.toDomain() } }
}
