package com.example.domain.usecases

import com.example.core.common.ScheduleDateHelper
import com.example.core.common.TimeProvider
import com.example.domain.engines.CarryOverEngine
import com.example.domain.models.CompletionPolicy
import com.example.domain.models.CompletionSource
import com.example.domain.models.CompletionStatus
import com.example.domain.models.MeasurementType
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.TaskCompletion
import com.example.domain.models.TaskProgressLog
import com.example.domain.models.TaskOccurrence
import com.example.domain.repository.TaskRepository
import com.example.domain.repository.UserSettingsRepository
import java.util.UUID

class StartTaskOccurrenceUseCase(
    private val taskRepository: TaskRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(occurrenceId: String): DomainResult<TaskOccurrence> {
        val occurrence = taskRepository.getOccurrenceById(occurrenceId)
            ?: return DomainResult.ValidationError(mapOf("occurrence" to "Occurrence not found."))

        if (occurrence.status == OccurrenceStatus.COMPLETED ||
            occurrence.status == OccurrenceStatus.CANCELLED ||
            occurrence.status == OccurrenceStatus.CARRIED_OVER ||
            occurrence.status == OccurrenceStatus.MISSED ||
            occurrence.status == OccurrenceStatus.SKIPPED
        ) {
            return DomainResult.ValidationError(mapOf("occurrence" to "Cannot start an occurrence in ${occurrence.status.name} state."))
        }

        if (occurrence.status == OccurrenceStatus.PARTIAL) {
            return DomainResult.Success(occurrence)
        }

        val now = timeProvider.currentTimeMillis()
        val startedAt = occurrence.actualStartedAt ?: now
        val updated = occurrence.copy(
            status = OccurrenceStatus.IN_PROGRESS,
            actualStartedAt = startedAt,
            updatedAt = now,
        )
        taskRepository.updateOccurrence(updated)
        return DomainResult.Success(updated)
    }
}

class RecordTaskProgressUseCase(
    private val taskRepository: TaskRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(occurrenceId: String, progressValue: Double): DomainResult<TaskOccurrence> {
        if (progressValue <= 0.0 || progressValue.isNaN() || progressValue.isInfinite()) {
            return DomainResult.ValidationError(mapOf("progress" to "Enter a valid number greater than 0 for progress."))
        }

        val occurrence = taskRepository.getOccurrenceById(occurrenceId)
            ?: return DomainResult.ValidationError(mapOf("occurrence" to "Occurrence not found."))

        if (occurrence.status == OccurrenceStatus.COMPLETED ||
            occurrence.status == OccurrenceStatus.CANCELLED ||
            occurrence.status == OccurrenceStatus.CARRIED_OVER ||
            occurrence.status == OccurrenceStatus.MISSED ||
            occurrence.status == OccurrenceStatus.SKIPPED
        ) {
            return DomainResult.ValidationError(mapOf("occurrence" to "Cannot log progress for an occurrence in ${occurrence.status.name} state."))
        }

        if (occurrence.measurementTypeSnapshot != MeasurementType.QUANTITY) {
            return DomainResult.ValidationError(mapOf("measurement" to "Task is not quantity-based."))
        }

        val now = timeProvider.currentTimeMillis()
        val target = occurrence.measurementTargetSnapshot ?: 0.0
        val currentProgress = occurrence.measurementValue ?: 0.0
        val newTotalProgress = currentProgress + progressValue
        val isComplete = newTotalProgress >= target && target > 0.0
        val isPartial = newTotalProgress > 0.0 && (target <= 0.0 || newTotalProgress < target)

        val newStatus = when {
            isComplete -> OccurrenceStatus.COMPLETED
            isPartial -> OccurrenceStatus.PARTIAL
            else -> OccurrenceStatus.IN_PROGRESS
        }

        val progressLog = TaskProgressLog(
            id = UUID.randomUUID().toString(),
            occurrenceId = occurrenceId,
            measurementValue = progressValue,
            loggedAt = now,
            createdAt = now,
        )

        val startedAt = occurrence.actualStartedAt ?: now
        val updatedOccurrence = occurrence.copy(
            measurementValue = newTotalProgress,
            actualStartedAt = startedAt,
            status = newStatus,
            completedAt = if (isComplete && occurrence.completedAt == null) now else occurrence.completedAt,
            updatedAt = now,
        )

        val completion = if (isComplete && taskRepository.getCompletionForOccurrence(occurrenceId) == null) {
            TaskCompletion(
                id = UUID.randomUUID().toString(),
                occurrenceId = occurrenceId,
                completionStatus = CompletionStatus.COMPLETED_SAME_DAY,
                actualStartedAt = startedAt,
                completedAt = now,
                measurementValue = newTotalProgress,
                completionSource = CompletionSource.USER_MANUAL,
                createdAt = now,
            )
        } else {
            null
        }

        taskRepository.recordProgressAndExecutionAtomic(
            occurrence = updatedOccurrence,
            progressLog = progressLog,
            completion = completion,
        )

        return DomainResult.Success(updatedOccurrence)
    }
}

class CompleteTaskOccurrenceUseCase(
    private val taskRepository: TaskRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(occurrenceId: String, finalMeasurementValue: Double? = null): DomainResult<TaskOccurrence> {
        if (finalMeasurementValue != null &&
            (finalMeasurementValue < 0.0 || finalMeasurementValue.isNaN() || finalMeasurementValue.isInfinite())
        ) {
            return DomainResult.ValidationError(mapOf("completion" to "Final measurement value must be 0 or greater."))
        }

        val occurrence = taskRepository.getOccurrenceById(occurrenceId)
            ?: return DomainResult.ValidationError(mapOf("occurrence" to "Occurrence not found."))

        if (occurrence.status == OccurrenceStatus.COMPLETED) {
            return DomainResult.Success(occurrence)
        }

        if (occurrence.status == OccurrenceStatus.CANCELLED ||
            occurrence.status == OccurrenceStatus.CARRIED_OVER ||
            occurrence.status == OccurrenceStatus.MISSED ||
            occurrence.status == OccurrenceStatus.SKIPPED
        ) {
            return DomainResult.ValidationError(mapOf("occurrence" to "Cannot complete an occurrence in ${occurrence.status.name} state."))
        }

        val now = timeProvider.currentTimeMillis()
        val target = occurrence.measurementTargetSnapshot

        if (occurrence.measurementTypeSnapshot == MeasurementType.QUANTITY && target != null) {
            val value = finalMeasurementValue ?: occurrence.measurementValue ?: 0.0
            if (occurrence.completionPolicySnapshot == CompletionPolicy.STRICT && value < target) {
                return DomainResult.ValidationError(mapOf("completion" to "Strict completion requires reaching the target of $target."))
            }
        }

        val measuredVal = if (occurrence.measurementTypeSnapshot == MeasurementType.QUANTITY) {
            finalMeasurementValue ?: occurrence.measurementValue ?: 0.0
        } else {
            finalMeasurementValue ?: occurrence.measurementValue
        }
        val isProportionalPartial = occurrence.measurementTypeSnapshot == MeasurementType.QUANTITY &&
            occurrence.completionPolicySnapshot == CompletionPolicy.PROPORTIONAL &&
            target != null &&
            (measuredVal ?: 0.0) < target

        val startedAt = occurrence.actualStartedAt ?: now
        val updatedOccurrence = occurrence.copy(
            status = OccurrenceStatus.COMPLETED,
            actualStartedAt = startedAt,
            measurementValue = if (occurrence.measurementTypeSnapshot == MeasurementType.QUANTITY) measuredVal else occurrence.measurementValue,
            completedAt = now,
            updatedAt = now,
        )

        val existingCompletion = taskRepository.getCompletionForOccurrence(occurrenceId)
        val completion = existingCompletion ?: TaskCompletion(
            id = UUID.randomUUID().toString(),
            occurrenceId = occurrenceId,
            completionStatus = if (isProportionalPartial) CompletionStatus.PARTIAL else CompletionStatus.COMPLETED_SAME_DAY,
            actualStartedAt = startedAt,
            completedAt = now,
            measurementValue = measuredVal,
            completionSource = CompletionSource.USER_MANUAL,
            createdAt = now,
        )

        taskRepository.recordCompletionAndLedgerAtomic(
            updatedOccurrence = updatedOccurrence,
            completion = completion,
            pointTransaction = null,
        )

        return DomainResult.Success(updatedOccurrence)
    }
}

class UndoTaskCompletionUseCase(
    private val taskRepository: TaskRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(occurrenceId: String): DomainResult<TaskOccurrence> {
        val occurrence = taskRepository.getOccurrenceById(occurrenceId)
            ?: return DomainResult.ValidationError(mapOf("occurrence" to "Occurrence not found."))

        if (occurrence.status != OccurrenceStatus.COMPLETED) {
            return DomainResult.ValidationError(mapOf("occurrence" to "Only completed occurrences can be undone."))
        }

        val activeCompletion = taskRepository.getCompletionForOccurrence(occurrenceId)
            ?: return DomainResult.ValidationError(mapOf("occurrence" to "No active completion record found to undo."))

        val now = timeProvider.currentTimeMillis()
        val hasProgress = (occurrence.measurementValue ?: 0.0) > 0.0
        val resetStatus = when {
            hasProgress -> OccurrenceStatus.PARTIAL
            occurrence.actualStartedAt != null -> OccurrenceStatus.IN_PROGRESS
            else -> OccurrenceStatus.PENDING
        }

        val updatedOccurrence = occurrence.copy(
            status = resetStatus,
            completedAt = null,
            updatedAt = now,
        )

        taskRepository.undoCompletionAtomic(
            occurrence = updatedOccurrence,
            occurrenceId = occurrenceId,
        )

        return DomainResult.Success(updatedOccurrence)
    }
}

class ProcessCarryOverUseCase(
    private val taskRepository: TaskRepository,
    private val userSettingsRepository: UserSettingsRepository,
    private val carryOverEngine: CarryOverEngine,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(): Int {
        val settings = userSettingsRepository.getOrCreateDefaultSettings()
        val activeTemplates = taskRepository.getActiveTemplates()
        val now = timeProvider.currentTimeMillis()
        var carriedCount = 0

        for (template in activeTemplates) {
            val timezoneId = template.timezoneId
            val todayInTaskZone = ScheduleDateHelper.todayLocalDate(now, timezoneId)
            val existingOccurrences = taskRepository.getOccurrencesForTemplate(template.id)

            val plan = carryOverEngine.processCarryOver(
                template = template,
                existingOccurrences = existingOccurrences,
                userSettings = settings,
                todayInTaskZone = todayInTaskZone,
                nowMillis = now,
            )

            if (plan.newCarryOverOccurrences.isNotEmpty() || plan.updatedSourceOccurrences.isNotEmpty()) {
                taskRepository.applyCarryOverPlan(
                    toUpdate = plan.updatedSourceOccurrences,
                    toInsert = plan.newCarryOverOccurrences,
                )
                carriedCount += plan.newCarryOverOccurrences.size
            }
        }
        return carriedCount
    }
}
