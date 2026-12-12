package com.example.features.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.ScheduleDateHelper
import com.example.core.common.TimeProvider
import com.example.domain.engines.DefaultRecurrenceEngine
import com.example.domain.models.CarryOverDestinationPolicy
import com.example.domain.models.Category
import com.example.domain.models.MeasurementType
import com.example.domain.models.MeasurementUnit
import com.example.domain.models.RecurrenceType
import com.example.domain.models.Section
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.repository.UserSettingsRepository
import com.example.domain.usecases.DomainResult
import com.example.domain.usecases.PreviewRecurrenceDatesUseCase
import com.example.domain.usecases.SaveTaskUseCase
import com.example.domain.usecases.TaskDraft
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class TaskEditorUiState(
    val isLoading: Boolean = true,
    val isEditMode: Boolean = false,
    val draft: TaskDraft = TaskDraft(),
    val todayDate: LocalDate = LocalDate.EPOCH,
    val upcomingPreviewDates: List<LocalDate> = emptyList(),
    val categories: List<Category> = emptyList(),
    val availableSections: List<Section> = emptyList(),
    val measurementUnits: List<MeasurementUnit> = emptyList(),
    val globalCarryOverDestinationPolicy: CarryOverDestinationPolicy = CarryOverDestinationPolicy.NEXT_DAY,
    val fieldErrors: Map<String, String> = emptyMap(),
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
)

class TaskEditorViewModel(
    private val templateId: String?,
    private val initialCategoryId: String?,
    private val taskRepository: TaskRepository,
    categoryRepository: CategoryRepository,
    private val saveTaskUseCase: SaveTaskUseCase,
    private val previewRecurrenceDatesUseCase: PreviewRecurrenceDatesUseCase,
    private val timeProvider: TimeProvider,
    userSettingsRepository: UserSettingsRepository? = null,
) : ViewModel() {

    private val draftState = MutableStateFlow(
        TaskDraft(
            templateId = templateId,
            categoryId = initialCategoryId.orEmpty(),
            timezoneId = timeProvider.currentTimeZoneId(),
        ),
    )
    private val errorsState = MutableStateFlow<Map<String, String>>(emptyMap())
    private val statusState = MutableStateFlow(Triple(true, false, false)) // loading, saving, saved

    init {
        viewModelScope.launch {
            taskRepository.ensureBuiltInMeasurementUnits()
            if (templateId != null) {
                val existing = taskRepository.getTemplateById(templateId)
                if (existing != null) {
                    val recConfig = existing.recurrenceConfiguration
                    draftState.value = TaskDraft(
                        templateId = existing.id,
                        title = existing.title,
                        description = existing.description,
                        categoryId = existing.categoryId,
                        sectionId = existing.sectionId,
                        priority = existing.priority,
                        measurementType = existing.measurementType,
                        measurementTargetInput = existing.measurementTarget?.let {
                            if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
                        }.orEmpty(),
                        measurementUnit = existing.measurementUnit.orEmpty(),
                        measurementUnitId = existing.measurementUnitId,
                        completionPolicy = existing.completionPolicy,
                        scheduledDate = if (existing.recurrenceType == RecurrenceType.NONE) {
                            recConfig.startDate.orEmpty()
                        } else {
                            ""
                        },
                        scheduledStartTime = existing.scheduledStartTime.orEmpty(),
                        scheduledEndTime = existing.scheduledEndTime.orEmpty(),
                        timezoneId = existing.timezoneId,
                        recurrenceType = existing.recurrenceType,
                        recurrenceStartDate = if (existing.recurrenceType == RecurrenceType.NONE) {
                            ""
                        } else {
                            recConfig.startDate.orEmpty()
                        },
                        recurrenceEndDate = recConfig.endDate.orEmpty(),
                        recurrenceIntervalInput = recConfig.interval.coerceAtLeast(1).toString(),
                        recurrenceDaysOfWeek = recConfig.daysOfWeek,
                        recurrenceDayOfMonthInput = recConfig.dayOfMonth?.toString().orEmpty(),
                        recurrenceLastDayOfMonth = recConfig.lastDayOfMonth,
                        recurrenceMonthOfYear = recConfig.monthOfYear ?: 1,
                        monthlyMissingDayPolicy = recConfig.missingDayPolicy,
                        yearlyLeapDayPolicy = recConfig.yearlyLeapDayPolicy,
                        recurrenceMaxOccurrencesInput = recConfig.maxOccurrences?.toString().orEmpty(),
                        carryOverOverride = existing.carryOverOverride,
                        carryOverDestinationOverride = existing.carryOverDestinationOverride,
                        carryOverExpirationHoursInput = existing.carryOverExpirationHours?.toString().orEmpty(),
                        customScoringEnabled = existing.customScoringConfiguration != null,
                        onTimePointsInput = (existing.customScoringConfiguration?.onTimePoints ?: 100).toString(),
                        latePointsInput = (existing.customScoringConfiguration?.lateCompletionPoints ?: 60).toString(),
                        sameDayPointsInput = (existing.customScoringConfiguration?.sameDayPoints ?: 40).toString(),
                        missedPenaltyInput = (existing.customScoringConfiguration?.missedPenaltyPoints ?: 0).toString(),
                        customReminderEnabled = existing.customReminderPreferences != null,
                        remindersEnabled = existing.customReminderPreferences?.remindersEnabled ?: true,
                        startReminderMinutesInput = (existing.customReminderPreferences?.defaultStartReminderMinutesBefore ?: 15).toString(),
                        deadlineReminderMinutesInput = (existing.customReminderPreferences?.defaultDeadlineReminderMinutesBefore ?: 30).toString(),
                    )
                }
            }
            statusState.update { Triple(false, it.second, it.third) }
        }
    }

    private val settingsFlow = userSettingsRepository?.observeSettings()
        ?: flowOf(
            com.example.domain.models.UserSettings(
                defaultTimezone = timeProvider.currentTimeZoneId(),
                createdAt = 0L,
                updatedAt = 0L,
            ),
        )

    val uiState: StateFlow<TaskEditorUiState> = combine(
        combine(
            categoryRepository.observeActiveCategories(),
            categoryRepository.observeAllActiveSections(),
            taskRepository.observeMeasurementUnits(),
        ) { categories, sections, units -> Triple(categories, sections, units) },
        draftState,
        settingsFlow,
        errorsState,
        statusState,
    ) { (categories, sections, units), draft, settings, errors, status ->
        val resolvedCategoryId = when {
            draft.categoryId.isNotBlank() -> draft.categoryId
            categories.size == 1 && templateId == null -> categories.first().id
            else -> draft.categoryId
        }
        val activeDraft = if (resolvedCategoryId != draft.categoryId) {
            draft.copy(categoryId = resolvedCategoryId)
        } else {
            draft
        }
        val resolvedZone = activeDraft.timezoneId.trim()
            .takeIf { ScheduleDateHelper.isValidTimezoneId(it) }
            ?: timeProvider.currentTimeZoneId()
        val today = ScheduleDateHelper.todayLocalDate(timeProvider.currentTimeMillis(), resolvedZone)
        val previewDates = previewRecurrenceDatesUseCase(activeDraft, count = 6)

        TaskEditorUiState(
            isLoading = status.first,
            isEditMode = templateId != null,
            draft = activeDraft,
            todayDate = today,
            upcomingPreviewDates = previewDates,
            categories = categories,
            availableSections = sections.filter { it.categoryId == activeDraft.categoryId },
            measurementUnits = units,
            globalCarryOverDestinationPolicy = settings.globalCarryOverDestinationPolicy,
            fieldErrors = errors,
            isSaving = status.second,
            isSaved = status.third,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TaskEditorUiState(
            isLoading = true,
            isEditMode = templateId != null,
            todayDate = timeProvider.currentLocalDate(),
        ),
    )

    fun updateDraft(transform: (TaskDraft) -> TaskDraft) {
        draftState.update(transform)
        errorsState.value = emptyMap()
    }

    fun selectRecurrenceType(type: RecurrenceType) {
        draftState.update { current ->
            val zone = current.timezoneId.trim()
                .takeIf { ScheduleDateHelper.isValidTimezoneId(it) }
                ?: timeProvider.currentTimeZoneId()
            val today = ScheduleDateHelper.todayLocalDate(timeProvider.currentTimeMillis(), zone)
            val anchorDate = current.recurrenceStartDate.trim()
                .ifEmpty { current.scheduledDate.trim() }
                .let { ScheduleDateHelper.parseIsoDate(it) ?: today }

            val defaultScheduledDate = if (type == RecurrenceType.NONE) {
                current.scheduledDate.ifBlank { current.recurrenceStartDate }
            } else {
                current.scheduledDate
            }
            val defaultStart = when {
                type == RecurrenceType.NONE -> ""
                current.recurrenceStartDate.isBlank() -> anchorDate.toString()
                else -> current.recurrenceStartDate
            }
            val defaultDays = if (type == RecurrenceType.WEEKLY && current.recurrenceDaysOfWeek.isEmpty()) {
                setOf(anchorDate.dayOfWeek.value)
            } else {
                current.recurrenceDaysOfWeek
            }
            val defaultDom = if (
                (type == RecurrenceType.MONTHLY || type == RecurrenceType.YEARLY) &&
                current.recurrenceDayOfMonthInput.isBlank() &&
                !current.recurrenceLastDayOfMonth
            ) {
                anchorDate.dayOfMonth.toString()
            } else {
                current.recurrenceDayOfMonthInput
            }
            val defaultMonth = if (type == RecurrenceType.YEARLY && current.recurrenceType != RecurrenceType.YEARLY) {
                anchorDate.monthValue
            } else {
                current.recurrenceMonthOfYear
            }

            current.copy(
                recurrenceType = type,
                scheduledDate = defaultScheduledDate,
                recurrenceStartDate = defaultStart,
                recurrenceDaysOfWeek = defaultDays,
                recurrenceDayOfMonthInput = defaultDom,
                recurrenceMonthOfYear = defaultMonth,
            )
        }
        errorsState.value = emptyMap()
    }

    fun toggleWeekday(isoDay: Int) {
        draftState.update { current ->
            val updated = if (isoDay in current.recurrenceDaysOfWeek) {
                current.recurrenceDaysOfWeek - isoDay
            } else {
                current.recurrenceDaysOfWeek + isoDay
            }
            current.copy(recurrenceDaysOfWeek = updated)
        }
        errorsState.value = emptyMap()
    }

    fun selectCategory(categoryId: String) {
        draftState.update {
            val sectionStillValid = it.categoryId == categoryId
            it.copy(
                categoryId = categoryId,
                sectionId = if (sectionStillValid) it.sectionId else null,
            )
        }
        errorsState.value = emptyMap()
    }

    fun createCustomUnit(name: String, symbol: String) {
        val cleanName = name.trim()
        val cleanSymbol = symbol.trim().ifEmpty { cleanName }
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val unit = MeasurementUnit(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                symbol = cleanSymbol,
                measurementType = MeasurementType.QUANTITY,
                isBuiltIn = false,
                createdAt = timeProvider.currentTimeMillis(),
            )
            runCatching {
                taskRepository.createMeasurementUnit(unit)
            }.onSuccess {
                draftState.update {
                    it.copy(
                        measurementUnit = unit.symbol,
                        measurementUnitId = unit.id,
                    )
                }
            }
        }
    }

    fun saveTask() {
        val currentDraft = uiState.value.draft
        if (statusState.value.second) return
        statusState.update { Triple(it.first, true, false) }
        viewModelScope.launch {
            when (val result = saveTaskUseCase(currentDraft)) {
                is DomainResult.Success -> {
                    errorsState.value = emptyMap()
                    statusState.update { Triple(false, false, true) }
                }
                is DomainResult.ValidationError -> {
                    errorsState.value = result.errors
                    statusState.update { Triple(false, false, false) }
                }
            }
        }
    }

    companion object {
        fun provideFactory(
            templateId: String?,
            initialCategoryId: String?,
            taskRepository: TaskRepository,
            categoryRepository: CategoryRepository,
            saveTaskUseCase: SaveTaskUseCase,
            previewRecurrenceDatesUseCase: PreviewRecurrenceDatesUseCase? = null,
            timeProvider: TimeProvider,
            userSettingsRepository: UserSettingsRepository? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val previewUseCase = previewRecurrenceDatesUseCase
                    ?: PreviewRecurrenceDatesUseCase(DefaultRecurrenceEngine(), timeProvider)
                return TaskEditorViewModel(
                    templateId = templateId,
                    initialCategoryId = initialCategoryId,
                    taskRepository = taskRepository,
                    categoryRepository = categoryRepository,
                    saveTaskUseCase = saveTaskUseCase,
                    previewRecurrenceDatesUseCase = previewUseCase,
                    timeProvider = timeProvider,
                    userSettingsRepository = userSettingsRepository,
                ) as T
            }
        }
    }
}
