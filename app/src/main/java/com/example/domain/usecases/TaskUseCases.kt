package com.example.domain.usecases

import com.example.core.common.ScheduleDateHelper
import com.example.core.common.TimeProvider
import com.example.domain.engines.DefaultRecurrenceEngine
import com.example.domain.engines.RecurrenceEngine
import com.example.domain.models.CarryOverDestinationOverride
import com.example.domain.models.CarryOverOverride
import com.example.domain.models.Category
import com.example.domain.models.CompletionPolicy
import com.example.domain.models.MeasurementType
import com.example.domain.models.MonthlyMissingDayPolicy
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.RecurrenceType
import com.example.domain.models.ReminderPreferences
import com.example.domain.models.ScoringConfiguration
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskPriority
import com.example.domain.models.TaskTemplate
import com.example.domain.models.YearlyLeapDayPolicy
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.TaskRepository
import java.time.Month
import java.util.UUID

data class TaskDraft(
    val templateId: String? = null,
    val title: String = "",
    val description: String = "",
    val categoryId: String = "",
    val sectionId: String? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val measurementType: MeasurementType = MeasurementType.YES_NO,
    val measurementTargetInput: String = "",
    val measurementUnit: String = "",
    val measurementUnitId: String? = null,
    val completionPolicy: CompletionPolicy = CompletionPolicy.STRICT,
    val scheduledDate: String = "", // Optional YYYY-MM-DD (used for one-time tasks)
    val scheduledStartTime: String = "", // Optional HH:mm
    val scheduledEndTime: String = "", // Optional HH:mm
    val timezoneId: String = "",
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val recurrenceStartDate: String = "", // Optional YYYY-MM-DD
    val recurrenceEndDate: String = "", // Optional YYYY-MM-DD
    val recurrenceIntervalInput: String = "1",
    val recurrenceDaysOfWeek: Set<Int> = emptySet(), // ISO-8601: 1 (Mon) .. 7 (Sun)
    val recurrenceDayOfMonthInput: String = "",
    val recurrenceLastDayOfMonth: Boolean = false,
    val recurrenceMonthOfYear: Int = 1, // 1..12
    val monthlyMissingDayPolicy: MonthlyMissingDayPolicy = MonthlyMissingDayPolicy.CLAMP_TO_LAST_DAY,
    val yearlyLeapDayPolicy: YearlyLeapDayPolicy = YearlyLeapDayPolicy.FEBRUARY_28,
    val recurrenceMaxOccurrencesInput: String = "",
    val carryOverOverride: CarryOverOverride = CarryOverOverride.INHERIT_GLOBAL,
    val carryOverDestinationOverride: CarryOverDestinationOverride = CarryOverDestinationOverride.INHERIT_GLOBAL,
    val carryOverExpirationHoursInput: String = "",
    val customScoringEnabled: Boolean = false,
    val onTimePointsInput: String = "100",
    val latePointsInput: String = "60",
    val sameDayPointsInput: String = "40",
    val missedPenaltyInput: String = "0",
    val customReminderEnabled: Boolean = false,
    val remindersEnabled: Boolean = true,
    val startReminderMinutesInput: String = "15",
    val deadlineReminderMinutesInput: String = "30",
)

enum class TaskArchiveFilter {
    ACTIVE,
    ARCHIVED,
    ALL,
}

enum class TaskSortOption {
    CREATED_DESC,
    UPDATED_DESC,
    PRIORITY_DESC,
    TITLE_ASC,
}

data class DashboardSnapshot(
    val todayDate: String,
    val todayOccurrences: List<TaskOccurrence>,
    val completedTodayOccurrences: List<TaskOccurrence>,
    val pendingTodayOccurrences: List<TaskOccurrence>,
    val overdueOccurrences: List<TaskOccurrence>,
    val activeCategoryCount: Int,
    val activeTemplateCount: Int,
    val activeCategoriesWithTaskCounts: List<Pair<Category, Int>>,
)

object TaskValidation {
    const val FIELD_TITLE = "title"
    const val FIELD_CATEGORY = "category"
    const val FIELD_TARGET = "measurementTarget"
    const val FIELD_UNIT = "measurementUnit"
    const val FIELD_DATE = "scheduledDate"
    const val FIELD_START_TIME = "scheduledStartTime"
    const val FIELD_END_TIME = "scheduledEndTime"
    const val FIELD_TIMEZONE = "timezoneId"
    const val FIELD_RECURRENCE_INTERVAL = "recurrenceInterval"
    const val FIELD_RECURRENCE_DAYS = "recurrenceDaysOfWeek"
    const val FIELD_RECURRENCE_DAY_OF_MONTH = "recurrenceDayOfMonth"
    const val FIELD_RECURRENCE_MONTH = "recurrenceMonthOfYear"
    const val FIELD_RECURRENCE_START_DATE = "recurrenceStartDate"
    const val FIELD_RECURRENCE_END_DATE = "recurrenceEndDate"
    const val FIELD_RECURRENCE_MAX_OCCURRENCES = "recurrenceMaxOccurrences"
    const val FIELD_CARRY_OVER_HOURS = "carryOverExpirationHours"
    const val FIELD_SCORING = "customScoring"
    const val FIELD_REMINDERS = "customReminders"

    fun validate(draft: TaskDraft): Map<String, String> {
        val errors = mutableMapOf<String, String>()

        if (draft.title.trim().isEmpty()) {
            errors[FIELD_TITLE] = "Task title cannot be empty."
        } else if (draft.title.trim().length > 120) {
            errors[FIELD_TITLE] = "Task title must be 120 characters or fewer."
        }

        if (draft.categoryId.isBlank()) {
            errors[FIELD_CATEGORY] = "Please select a category."
        }

        if (draft.measurementType == MeasurementType.QUANTITY) {
            val target = draft.measurementTargetInput.trim().toDoubleOrNull()
            if (target == null || target <= 0.0 || target.isNaN() || target.isInfinite()) {
                errors[FIELD_TARGET] = "Enter a valid target greater than 0."
            }
            if (draft.measurementUnit.trim().isEmpty()) {
                errors[FIELD_UNIT] = "Select or enter a measurement unit."
            }
        }

        if (draft.scheduledDate.trim().isNotEmpty() &&
            !ScheduleDateHelper.isValidIsoDate(draft.scheduledDate)
        ) {
            errors[FIELD_DATE] = "Date must use YYYY-MM-DD format."
        }

        if (draft.scheduledStartTime.trim().isNotEmpty() &&
            !ScheduleDateHelper.isValidTime(draft.scheduledStartTime)
        ) {
            errors[FIELD_START_TIME] = "Start time must use 24-hour HH:mm format."
        }

        if (draft.scheduledEndTime.trim().isNotEmpty() &&
            !ScheduleDateHelper.isValidTime(draft.scheduledEndTime)
        ) {
            errors[FIELD_END_TIME] = "End time must use 24-hour HH:mm format."
        }

        if (draft.timezoneId.trim().isNotEmpty() &&
            !ScheduleDateHelper.isValidTimezoneId(draft.timezoneId)
        ) {
            errors[FIELD_TIMEZONE] = "Enter a valid timezone ID (e.g., UTC or America/New_York)."
        }

        errors.putAll(validateRecurrence(draft))

        if (draft.carryOverExpirationHoursInput.trim().isNotEmpty()) {
            val hours = draft.carryOverExpirationHoursInput.trim().toIntOrNull()
            if (hours == null || hours <= 0) {
                errors[FIELD_CARRY_OVER_HOURS] = "Expiration hours must be a positive whole number."
            }
        }

        if (draft.customScoringEnabled) {
            val onTime = draft.onTimePointsInput.trim().toIntOrNull()
            val late = draft.latePointsInput.trim().toIntOrNull()
            val sameDay = draft.sameDayPointsInput.trim().toIntOrNull()
            val missed = draft.missedPenaltyInput.trim().toIntOrNull()
            if (onTime == null || late == null || sameDay == null || missed == null) {
                errors[FIELD_SCORING] = "All custom scoring fields must be valid whole numbers."
            }
        }

        if (draft.customReminderEnabled) {
            val startMin = draft.startReminderMinutesInput.trim().toIntOrNull()
            val endMin = draft.deadlineReminderMinutesInput.trim().toIntOrNull()
            if (startMin == null || startMin < 0 || endMin == null || endMin < 0) {
                errors[FIELD_REMINDERS] = "Reminder offsets must be 0 or greater."
            }
        }

        return errors
    }

    fun validateRecurrence(draft: TaskDraft): Map<String, String> {
        if (draft.recurrenceType == RecurrenceType.NONE) return emptyMap()
        val errors = mutableMapOf<String, String>()

        val interval = draft.recurrenceIntervalInput.trim().toIntOrNull()
        if (interval == null || interval < 1) {
            errors[FIELD_RECURRENCE_INTERVAL] = "Interval must be 1 or greater."
        }

        val startRaw = draft.recurrenceStartDate.trim()
        val parsedStart = if (startRaw.isNotEmpty()) {
            ScheduleDateHelper.parseIsoDate(startRaw).also { parsed ->
                if (parsed == null) {
                    errors[FIELD_RECURRENCE_START_DATE] = "Start date must use YYYY-MM-DD format."
                }
            }
        } else {
            draft.scheduledDate.trim().takeIf { it.isNotEmpty() }
                ?.let(ScheduleDateHelper::parseIsoDate)
        }

        val endRaw = draft.recurrenceEndDate.trim()
        if (endRaw.isNotEmpty()) {
            val parsedEnd = ScheduleDateHelper.parseIsoDate(endRaw)
            if (parsedEnd == null) {
                errors[FIELD_RECURRENCE_END_DATE] = "End date must use YYYY-MM-DD format."
            } else if (parsedStart != null && parsedEnd.isBefore(parsedStart)) {
                errors[FIELD_RECURRENCE_END_DATE] = "End date cannot be before start date."
            }
        }

        val maxOccRaw = draft.recurrenceMaxOccurrencesInput.trim()
        if (maxOccRaw.isNotEmpty()) {
            val maxOcc = maxOccRaw.toIntOrNull()
            if (maxOcc == null || maxOcc < 1) {
                errors[FIELD_RECURRENCE_MAX_OCCURRENCES] = "Max occurrences must be 1 or greater."
            }
        }

        when (draft.recurrenceType) {
            RecurrenceType.NONE, RecurrenceType.DAILY -> Unit
            RecurrenceType.WEEKLY -> {
                if (draft.recurrenceDaysOfWeek.none { it in 1..7 }) {
                    errors[FIELD_RECURRENCE_DAYS] = "Select at least one weekday."
                }
            }
            RecurrenceType.MONTHLY -> {
                if (!draft.recurrenceLastDayOfMonth && draft.recurrenceDayOfMonthInput.trim().isNotEmpty()) {
                    val dom = draft.recurrenceDayOfMonthInput.trim().toIntOrNull()
                    if (dom == null || dom !in 1..31) {
                        errors[FIELD_RECURRENCE_DAY_OF_MONTH] = "Day of month must be between 1 and 31."
                    }
                }
            }
            RecurrenceType.YEARLY -> {
                val month = draft.recurrenceMonthOfYear
                if (month !in 1..12) {
                    errors[FIELD_RECURRENCE_MONTH] = "Month must be between 1 and 12."
                }
                if (draft.recurrenceDayOfMonthInput.trim().isNotEmpty()) {
                    val dom = draft.recurrenceDayOfMonthInput.trim().toIntOrNull()
                    val maxLen = if (month in 1..12) Month.of(month).maxLength() else 31
                    if (dom == null || dom !in 1..maxLen) {
                        errors[FIELD_RECURRENCE_DAY_OF_MONTH] =
                            "Day must be between 1 and $maxLen for selected month."
                    }
                }
            }
        }

        return errors
    }
}

class SaveTaskUseCase(
    private val taskRepository: TaskRepository,
    private val categoryRepository: CategoryRepository,
    private val timeProvider: TimeProvider,
    private val recurrenceEngine: RecurrenceEngine = DefaultRecurrenceEngine(),
) {
    suspend operator fun invoke(draft: TaskDraft): DomainResult<TaskTemplate> {
        val errors = TaskValidation.validate(draft).toMutableMap()
        if (draft.categoryId.isNotBlank()) {
            val category = categoryRepository.getCategoryById(draft.categoryId)
            if (category == null) {
                errors[TaskValidation.FIELD_CATEGORY] = "Selected category does not exist."
            } else if (draft.templateId == null && category.archivedAt != null) {
                errors[TaskValidation.FIELD_CATEGORY] = "Cannot create a task inside an archived category."
            }
        }
        if (errors.isNotEmpty()) {
            return DomainResult.ValidationError(errors)
        }

        val now = timeProvider.currentTimeMillis()
        val timezoneId = draft.timezoneId.trim().ifEmpty { timeProvider.currentTimeZoneId() }
        val startTime = draft.scheduledStartTime.trim().ifEmpty { null }
        val endTime = draft.scheduledEndTime.trim().ifEmpty { null }
        val target = if (draft.measurementType == MeasurementType.QUANTITY) {
            draft.measurementTargetInput.trim().toDoubleOrNull()
        } else {
            null
        }
        val unitLabel = if (draft.measurementType == MeasurementType.QUANTITY) {
            draft.measurementUnit.trim().ifEmpty { null }
        } else {
            null
        }
        val unitId = if (draft.measurementType == MeasurementType.QUANTITY) {
            draft.measurementUnitId
        } else {
            null
        }
        val carryOverHours = draft.carryOverExpirationHoursInput.trim().toIntOrNull()
        val customScoring = if (draft.customScoringEnabled) {
            ScoringConfiguration(
                onTimePoints = draft.onTimePointsInput.trim().toInt(),
                lateCompletionPoints = draft.latePointsInput.trim().toInt(),
                sameDayPoints = draft.sameDayPointsInput.trim().toInt(),
                missedPenaltyPoints = draft.missedPenaltyInput.trim().toInt(),
            )
        } else {
            null
        }
        val customReminders = if (draft.customReminderEnabled) {
            ReminderPreferences(
                remindersEnabled = draft.remindersEnabled,
                defaultStartReminderMinutesBefore = draft.startReminderMinutesInput.trim().toInt(),
                defaultDeadlineReminderMinutesBefore = draft.deadlineReminderMinutesInput.trim().toInt(),
            )
        } else {
            null
        }

        val recurrenceConfig = PreviewRecurrenceDatesUseCase.buildRecurrenceConfiguration(
            draft = draft,
            timezoneId = timezoneId,
            nowMillis = now,
        )
        val todayInTaskZone = ScheduleDateHelper.todayLocalDate(now, timezoneId)

        return if (draft.templateId == null) {
            val template = TaskTemplate(
                id = UUID.randomUUID().toString(),
                categoryId = draft.categoryId,
                sectionId = draft.sectionId,
                title = draft.title.trim(),
                description = draft.description.trim(),
                priority = draft.priority,
                measurementType = draft.measurementType,
                measurementTarget = target,
                measurementUnit = unitLabel,
                measurementUnitId = unitId,
                completionPolicy = draft.completionPolicy,
                scheduledStartTime = startTime,
                scheduledEndTime = endTime,
                timezoneId = timezoneId,
                recurrenceType = draft.recurrenceType,
                recurrenceConfiguration = recurrenceConfig,
                carryOverOverride = draft.carryOverOverride,
                carryOverDestinationOverride = draft.carryOverDestinationOverride,
                carryOverExpirationHours = carryOverHours,
                customScoringConfiguration = customScoring,
                customReminderPreferences = customReminders,
                isActive = true,
                createdAt = now,
                updatedAt = now,
                archivedAt = null,
            )

            val initialOccurrences = if (template.recurrenceType == RecurrenceType.NONE) {
                val parsedSingle = recurrenceConfig.startDate?.let(ScheduleDateHelper::parseIsoDate)
                if (parsedSingle != null) {
                    listOf(recurrenceEngine.buildOccurrence(template, parsedSingle, now))
                } else {
                    emptyList()
                }
            } else {
                recurrenceEngine.generateOccurrencesForHorizon(
                    template = template,
                    fromDate = todayInTaskZone,
                    horizonDays = RecurrenceEngine.DEFAULT_HORIZON_DAYS,
                    nowMillis = now,
                )
            }

            taskRepository.createTemplateWithOccurrences(template, initialOccurrences)
            DomainResult.Success(template)
        } else {
            val existing = taskRepository.getTemplateById(draft.templateId)
                ?: return DomainResult.ValidationError(
                    mapOf(TaskValidation.FIELD_TITLE to "Task no longer exists."),
                )
            val updated = existing.copy(
                categoryId = draft.categoryId,
                sectionId = draft.sectionId,
                title = draft.title.trim(),
                description = draft.description.trim(),
                priority = draft.priority,
                measurementType = draft.measurementType,
                measurementTarget = target,
                measurementUnit = unitLabel,
                measurementUnitId = unitId,
                completionPolicy = draft.completionPolicy,
                scheduledStartTime = startTime,
                scheduledEndTime = endTime,
                timezoneId = timezoneId,
                recurrenceType = draft.recurrenceType,
                recurrenceConfiguration = recurrenceConfig,
                carryOverOverride = draft.carryOverOverride,
                carryOverDestinationOverride = draft.carryOverDestinationOverride,
                carryOverExpirationHours = carryOverHours,
                customScoringConfiguration = customScoring,
                customReminderPreferences = customReminders,
                updatedAt = now,
            )
            val existingOccurrences = taskRepository.getOccurrencesForTemplate(updated.id)
            val plan = recurrenceEngine.reconcileOccurrences(
                template = updated,
                existingOccurrences = existingOccurrences,
                todayInTaskZone = todayInTaskZone,
                horizonDays = RecurrenceEngine.DEFAULT_HORIZON_DAYS,
                nowMillis = now,
            )
            taskRepository.updateTemplateAndReconcileOccurrences(
                template = updated,
                toUpdate = plan.toUpdate,
                toInsert = plan.toInsert,
            )
            DomainResult.Success(updated)
        }
    }
}

class ArchiveTaskUseCase(
    private val taskRepository: TaskRepository,
    private val recurrenceEngine: RecurrenceEngine = DefaultRecurrenceEngine(),
    private val timeProvider: TimeProvider? = null,
) {
    suspend operator fun invoke(templateId: String) {
        val template = taskRepository.getTemplateById(templateId)
        if (template == null || timeProvider == null) {
            taskRepository.archiveTemplate(templateId)
            return
        }
        val now = timeProvider.currentTimeMillis()
        val todayInTaskZone = ScheduleDateHelper.todayLocalDate(now, template.timezoneId)
        val archivedPreview = template.copy(isActive = false, archivedAt = now, updatedAt = now)
        val existingOccurrences = taskRepository.getOccurrencesForTemplate(templateId)
        val plan = recurrenceEngine.reconcileOccurrences(
            template = archivedPreview,
            existingOccurrences = existingOccurrences,
            todayInTaskZone = todayInTaskZone,
            horizonDays = RecurrenceEngine.DEFAULT_HORIZON_DAYS,
            nowMillis = now,
        )
        taskRepository.archiveTemplateAndReconcileOccurrences(
            id = templateId,
            toUpdate = plan.toUpdate,
        )
    }
}

class RestoreTaskUseCase(
    private val taskRepository: TaskRepository,
    private val recurrenceEngine: RecurrenceEngine = DefaultRecurrenceEngine(),
    private val timeProvider: TimeProvider? = null,
) {
    suspend operator fun invoke(templateId: String) {
        val template = taskRepository.getTemplateById(templateId)
        if (template == null || timeProvider == null) {
            taskRepository.restoreTemplate(templateId)
            return
        }
        val now = timeProvider.currentTimeMillis()
        val todayInTaskZone = ScheduleDateHelper.todayLocalDate(now, template.timezoneId)
        val restoredPreview = template.copy(isActive = true, archivedAt = null, updatedAt = now)
        val existingOccurrences = taskRepository.getOccurrencesForTemplate(templateId)
        val plan = recurrenceEngine.reconcileOccurrences(
            template = restoredPreview,
            existingOccurrences = existingOccurrences,
            todayInTaskZone = todayInTaskZone,
            horizonDays = RecurrenceEngine.DEFAULT_HORIZON_DAYS,
            nowMillis = now,
        )
        taskRepository.restoreTemplateAndReconcileOccurrences(
            id = templateId,
            toUpdate = plan.toUpdate,
            toInsert = plan.toInsert,
        )
    }
}

class UpdateTaskPriorityUseCase(
    private val taskRepository: TaskRepository,
) {
    suspend operator fun invoke(templateId: String, priority: TaskPriority) {
        taskRepository.updateTemplatePriority(templateId, priority)
    }
}

class FilterAndSortTasksUseCase {
    operator fun invoke(
        templates: List<TaskTemplate>,
        searchQuery: String,
        categoryId: String?,
        priority: TaskPriority?,
        archiveFilter: TaskArchiveFilter,
        sortOption: TaskSortOption,
    ): List<TaskTemplate> {
        val query = searchQuery.trim().lowercase()
        val filtered = templates.filter { template ->
            val matchesArchive = when (archiveFilter) {
                TaskArchiveFilter.ACTIVE -> template.archivedAt == null
                TaskArchiveFilter.ARCHIVED -> template.archivedAt != null
                TaskArchiveFilter.ALL -> true
            }
            val matchesCategory = categoryId == null || template.categoryId == categoryId
            val matchesPriority = priority == null || template.priority == priority
            val matchesQuery = query.isEmpty() ||
                template.title.lowercase().contains(query) ||
                template.description.lowercase().contains(query)

            matchesArchive && matchesCategory && matchesPriority && matchesQuery
        }

        return when (sortOption) {
            TaskSortOption.CREATED_DESC -> filtered.sortedByDescending { it.createdAt }
            TaskSortOption.UPDATED_DESC -> filtered.sortedByDescending { it.updatedAt }
            TaskSortOption.PRIORITY_DESC -> filtered.sortedWith(
                compareByDescending<TaskTemplate> { it.priority.ordinal }
                    .thenBy { it.title.lowercase() },
            )
            TaskSortOption.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
        }
    }
}

class BuildDashboardSnapshotUseCase(
    private val timeProvider: TimeProvider,
) {
    operator fun invoke(
        categories: List<Category>,
        templates: List<TaskTemplate>,
        occurrences: List<TaskOccurrence>,
    ): DashboardSnapshot {
        val now = timeProvider.currentTimeMillis()
        val today = ScheduleDateHelper.todayIsoDate(now, timeProvider.currentTimeZoneId())

        val todayOccurrences = occurrences.filter {
            it.scheduledDate == today && it.status != OccurrenceStatus.CANCELLED
        }
        val completedToday = todayOccurrences.filter {
            it.status == OccurrenceStatus.COMPLETED
        }

        val overdue = occurrences.filter { occ ->
            val isUnfinished = occ.status == OccurrenceStatus.PENDING ||
                occ.status == OccurrenceStatus.IN_PROGRESS ||
                occ.status == OccurrenceStatus.PARTIAL
            if (!isUnfinished) {
                false
            } else {
                val occToday = ScheduleDateHelper.todayIsoDate(now, occ.timezoneId)
                occ.scheduledDate < occToday ||
                    (occ.scheduledEndAt != null && occ.scheduledEndAt < now)
            }
        }
        val overdueIds = overdue.map { it.id }.toSet()

        val pendingToday = todayOccurrences.filter { occ ->
            (occ.status == OccurrenceStatus.PENDING ||
                occ.status == OccurrenceStatus.IN_PROGRESS ||
                occ.status == OccurrenceStatus.PARTIAL) &&
                occ.id !in overdueIds
        }

        val activeTemplates = templates.filter { it.archivedAt == null }
        val activeCategories = categories.filter { it.archivedAt == null }
        val countsByCategory = activeTemplates.groupingBy { it.categoryId }.eachCount()

        return DashboardSnapshot(
            todayDate = today,
            todayOccurrences = todayOccurrences,
            completedTodayOccurrences = completedToday,
            pendingTodayOccurrences = pendingToday,
            overdueOccurrences = overdue,
            activeCategoryCount = activeCategories.size,
            activeTemplateCount = activeTemplates.size,
            activeCategoriesWithTaskCounts = activeCategories.map { category ->
                category to (countsByCategory[category.id] ?: 0)
            },
        )
    }
}
