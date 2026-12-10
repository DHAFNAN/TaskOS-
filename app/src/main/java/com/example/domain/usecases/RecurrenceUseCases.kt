package com.example.domain.usecases

import com.example.core.common.ScheduleDateHelper
import com.example.core.common.TimeProvider
import com.example.domain.engines.OccurrenceReconciliationPlan
import com.example.domain.engines.RecurrenceEngine
import com.example.domain.models.RecurrenceConfiguration
import com.example.domain.models.RecurrenceType
import com.example.domain.models.TaskTemplate
import com.example.domain.repository.TaskRepository
import java.time.LocalDate
import java.time.Month

class GenerateMissingOccurrencesUseCase(
    private val taskRepository: TaskRepository,
    private val recurrenceEngine: RecurrenceEngine,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        horizonDays: Int = RecurrenceEngine.DEFAULT_HORIZON_DAYS,
    ): Int {
        val activeTemplates = taskRepository.getActiveTemplates()
        var insertedCount = 0
        for (template in activeTemplates) {
            if (template.recurrenceType == RecurrenceType.NONE) continue
            insertedCount += generateForTemplateInternal(template, horizonDays)
        }
        return insertedCount
    }

    suspend fun generateForTemplate(
        templateId: String,
        horizonDays: Int = RecurrenceEngine.DEFAULT_HORIZON_DAYS,
    ): Int {
        val template = taskRepository.getTemplateById(templateId) ?: return 0
        if (!template.isActive || template.archivedAt != null || template.recurrenceType == RecurrenceType.NONE) {
            return 0
        }
        return generateForTemplateInternal(template, horizonDays)
    }

    private suspend fun generateForTemplateInternal(
        template: TaskTemplate,
        horizonDays: Int,
    ): Int {
        val now = timeProvider.currentTimeMillis()
        val todayInTaskZone = ScheduleDateHelper.todayLocalDate(now, template.timezoneId)
        val candidates = recurrenceEngine.generateOccurrencesForHorizon(
            template = template,
            fromDate = todayInTaskZone,
            horizonDays = horizonDays,
            nowMillis = now,
        )
        return taskRepository.insertOccurrencesIgnore(candidates)
    }
}

class ReconcileTemplateOccurrencesUseCase(
    private val taskRepository: TaskRepository,
    private val recurrenceEngine: RecurrenceEngine,
    private val timeProvider: TimeProvider,
) {
    suspend fun buildPlan(
        template: TaskTemplate,
        horizonDays: Int = RecurrenceEngine.DEFAULT_HORIZON_DAYS,
        nowMillis: Long = timeProvider.currentTimeMillis(),
    ): OccurrenceReconciliationPlan {
        val existingOccurrences = taskRepository.getOccurrencesForTemplate(template.id)
        val todayInTaskZone = ScheduleDateHelper.todayLocalDate(nowMillis, template.timezoneId)
        return recurrenceEngine.reconcileOccurrences(
            template = template,
            existingOccurrences = existingOccurrences,
            todayInTaskZone = todayInTaskZone,
            horizonDays = horizonDays,
            nowMillis = nowMillis,
        )
    }
}

class PreviewRecurrenceDatesUseCase(
    private val recurrenceEngine: RecurrenceEngine,
    private val timeProvider: TimeProvider,
) {
    operator fun invoke(
        draft: TaskDraft,
        count: Int = RecurrenceEngine.DEFAULT_PREVIEW_COUNT,
    ): List<LocalDate> {
        if (TaskValidation.validateRecurrence(draft).isNotEmpty()) {
            return emptyList()
        }
        val now = timeProvider.currentTimeMillis()
        val timezoneId = draft.timezoneId.trim()
            .takeIf { ScheduleDateHelper.isValidTimezoneId(it) }
            ?: timeProvider.currentTimeZoneId()
        val todayInTaskZone = ScheduleDateHelper.todayLocalDate(now, timezoneId)
        val config = buildRecurrenceConfiguration(
            draft = draft,
            timezoneId = timezoneId,
            nowMillis = now,
        )
        val previewTemplate = TaskTemplate(
            id = draft.templateId ?: "__preview__",
            categoryId = draft.categoryId,
            sectionId = draft.sectionId,
            title = draft.title.ifBlank { "Preview" },
            description = draft.description,
            priority = draft.priority,
            measurementType = draft.measurementType,
            completionPolicy = draft.completionPolicy,
            scheduledStartTime = draft.scheduledStartTime.trim().ifEmpty { null },
            scheduledEndTime = draft.scheduledEndTime.trim().ifEmpty { null },
            timezoneId = timezoneId,
            recurrenceType = draft.recurrenceType,
            recurrenceConfiguration = config,
            isActive = true,
            createdAt = now,
            updatedAt = now,
            archivedAt = null,
        )
        return recurrenceEngine.previewOccurrenceDates(
            template = previewTemplate,
            fromDate = todayInTaskZone,
            count = count.coerceIn(1, 10),
        )
    }

    companion object {
        fun buildRecurrenceConfiguration(
            draft: TaskDraft,
            timezoneId: String,
            nowMillis: Long,
        ): RecurrenceConfiguration {
            val today = ScheduleDateHelper.todayLocalDate(nowMillis, timezoneId)
            val resolvedStart = when (draft.recurrenceType) {
                RecurrenceType.NONE -> {
                    draft.scheduledDate.trim()
                        .ifEmpty { draft.recurrenceStartDate.trim() }
                        .ifEmpty { null }
                }
                else -> {
                    draft.recurrenceStartDate.trim()
                        .ifEmpty { draft.scheduledDate.trim() }
                        .ifEmpty { today.toString() }
                }
            }
            val startLocal = resolvedStart?.let(ScheduleDateHelper::parseIsoDate) ?: today
            val interval = draft.recurrenceIntervalInput.trim().toIntOrNull()?.coerceAtLeast(1) ?: 1
            val daysOfWeek = if (draft.recurrenceType == RecurrenceType.WEEKLY) {
                draft.recurrenceDaysOfWeek.filter { it in 1..7 }.toSet()
            } else {
                emptySet()
            }
            val lastDayOfMonth =
                draft.recurrenceType == RecurrenceType.MONTHLY && draft.recurrenceLastDayOfMonth
            val parsedDom = draft.recurrenceDayOfMonthInput.trim().toIntOrNull()
            val dayOfMonth = when (draft.recurrenceType) {
                RecurrenceType.MONTHLY -> {
                    if (lastDayOfMonth) null else (parsedDom ?: startLocal.dayOfMonth).coerceIn(1, 31)
                }
                RecurrenceType.YEARLY -> {
                    val month = Month.of(draft.recurrenceMonthOfYear.coerceIn(1, 12))
                    (parsedDom ?: startLocal.dayOfMonth).coerceIn(1, month.maxLength())
                }
                else -> null
            }
            val monthOfYear = if (draft.recurrenceType == RecurrenceType.YEARLY) {
                draft.recurrenceMonthOfYear.coerceIn(1, 12)
            } else {
                null
            }
            val endDate = if (draft.recurrenceType != RecurrenceType.NONE) {
                draft.recurrenceEndDate.trim().ifEmpty { null }
            } else {
                null
            }
            val maxOccurrences = if (draft.recurrenceType != RecurrenceType.NONE) {
                draft.recurrenceMaxOccurrencesInput.trim().toIntOrNull()?.takeIf { it > 0 }
            } else {
                null
            }
            return RecurrenceConfiguration(
                interval = interval,
                daysOfWeek = daysOfWeek,
                dayOfMonth = dayOfMonth,
                lastDayOfMonth = lastDayOfMonth,
                monthOfYear = monthOfYear,
                startDate = resolvedStart,
                endDate = endDate,
                maxOccurrences = maxOccurrences,
                missingDayPolicy = draft.monthlyMissingDayPolicy,
                yearlyLeapDayPolicy = draft.yearlyLeapDayPolicy,
            )
        }
    }
}
