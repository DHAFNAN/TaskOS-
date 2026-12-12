package com.example.features.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.CarryOverDestinationPolicy
import com.example.domain.models.Category
import com.example.domain.models.Section
import com.example.domain.models.TaskCompletionEvent
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskPriority
import com.example.domain.models.TaskTemplate
import com.example.domain.models.UserSettings
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.repository.UserSettingsRepository
import com.example.domain.usecases.ArchiveTaskUseCase
import com.example.domain.usecases.CompleteTaskOccurrenceUseCase
import com.example.domain.usecases.DomainResult
import com.example.domain.usecases.RecordTaskProgressUseCase
import com.example.domain.usecases.RestoreTaskUseCase
import com.example.domain.usecases.StartTaskOccurrenceUseCase
import com.example.domain.usecases.UndoTaskCompletionUseCase
import com.example.domain.usecases.UpdateTaskPriorityUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TaskDetailUiState(
    val isLoading: Boolean = true,
    val template: TaskTemplate? = null,
    val category: Category? = null,
    val section: Section? = null,
    val occurrences: List<TaskOccurrence> = emptyList(),
    val completionEventsByOccurrenceId: Map<String, List<TaskCompletionEvent>> = emptyMap(),
    val globalCarryOverDestinationPolicy: CarryOverDestinationPolicy = CarryOverDestinationPolicy.NEXT_DAY,
    val errorMessage: String? = null,
)

class TaskDetailViewModel(
    private val templateId: String,
    taskRepository: TaskRepository,
    categoryRepository: CategoryRepository,
    private val updateTaskPriorityUseCase: UpdateTaskPriorityUseCase,
    private val archiveTaskUseCase: ArchiveTaskUseCase,
    private val restoreTaskUseCase: RestoreTaskUseCase,
    private val startTaskOccurrenceUseCase: StartTaskOccurrenceUseCase,
    private val recordTaskProgressUseCase: RecordTaskProgressUseCase,
    private val completeTaskOccurrenceUseCase: CompleteTaskOccurrenceUseCase,
    private val undoTaskCompletionUseCase: UndoTaskCompletionUseCase,
    userSettingsRepository: UserSettingsRepository? = null,
) : ViewModel() {

    private val _errorMessage = MutableStateFlow<String?>(null)

    private val settingsFlow = userSettingsRepository?.observeSettings()
        ?: flowOf(
            UserSettings(
                defaultTimezone = "UTC",
                createdAt = 0L,
                updatedAt = 0L,
            ),
        )

    val uiState: StateFlow<TaskDetailUiState> = combine(
        combine(
            taskRepository.observeAllTemplates().map { list ->
                list.firstOrNull { it.id == templateId }
            },
            categoryRepository.observeAllCategories(),
            categoryRepository.observeAllActiveSections(),
        ) { template, categories, sections -> Triple(template, categories, sections) },
        taskRepository.observeOccurrencesForTemplate(templateId),
        taskRepository.observeCompletionEventsForTemplate(templateId),
        settingsFlow,
        _errorMessage,
    ) { (template, categories, sections), occurrences, completionEvents, settings, errorMsg ->
        val category = template?.let { tpl -> categories.firstOrNull { it.id == tpl.categoryId } }
        val section = template?.sectionId?.let { sid -> sections.firstOrNull { it.id == sid } }
        val eventsByOccurrence = completionEvents.groupBy { it.occurrenceId }
        TaskDetailUiState(
            isLoading = false,
            template = template,
            category = category,
            section = section,
            occurrences = occurrences,
            completionEventsByOccurrenceId = eventsByOccurrence,
            globalCarryOverDestinationPolicy = settings.globalCarryOverDestinationPolicy,
            errorMessage = errorMsg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TaskDetailUiState(isLoading = true),
    )

    fun updatePriority(priority: TaskPriority) {
        viewModelScope.launch { updateTaskPriorityUseCase(templateId, priority) }
    }

    fun archiveTask() {
        viewModelScope.launch { archiveTaskUseCase(templateId) }
    }

    fun restoreTask() {
        viewModelScope.launch { restoreTaskUseCase(templateId) }
    }

    fun startOccurrence(occurrenceId: String) {
        viewModelScope.launch {
            when (val result = startTaskOccurrenceUseCase(occurrenceId)) {
                is DomainResult.Success -> _errorMessage.value = null
                is DomainResult.ValidationError -> _errorMessage.value = result.errors.values.firstOrNull() ?: "Cannot start task."
            }
        }
    }

    fun completeOccurrence(occurrenceId: String, finalValue: Double? = null) {
        viewModelScope.launch {
            when (val result = completeTaskOccurrenceUseCase(occurrenceId, finalValue)) {
                is DomainResult.Success -> _errorMessage.value = null
                is DomainResult.ValidationError -> _errorMessage.value = result.errors.values.firstOrNull() ?: "Cannot complete task."
            }
        }
    }

    fun recordProgress(occurrenceId: String, progressValue: Double) {
        viewModelScope.launch {
            when (val result = recordTaskProgressUseCase(occurrenceId, progressValue)) {
                is DomainResult.Success -> _errorMessage.value = null
                is DomainResult.ValidationError -> _errorMessage.value = result.errors.values.firstOrNull() ?: "Invalid progress value."
            }
        }
    }

    fun undoCompletion(occurrenceId: String) {
        viewModelScope.launch {
            when (val result = undoTaskCompletionUseCase(occurrenceId)) {
                is DomainResult.Success -> _errorMessage.value = null
                is DomainResult.ValidationError -> _errorMessage.value = result.errors.values.firstOrNull() ?: "Cannot undo completion."
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    companion object {
        fun provideFactory(
            templateId: String,
            taskRepository: TaskRepository,
            categoryRepository: CategoryRepository,
            updateTaskPriorityUseCase: UpdateTaskPriorityUseCase,
            archiveTaskUseCase: ArchiveTaskUseCase,
            restoreTaskUseCase: RestoreTaskUseCase,
            startTaskOccurrenceUseCase: StartTaskOccurrenceUseCase,
            recordTaskProgressUseCase: RecordTaskProgressUseCase,
            completeTaskOccurrenceUseCase: CompleteTaskOccurrenceUseCase,
            undoTaskCompletionUseCase: UndoTaskCompletionUseCase,
            userSettingsRepository: UserSettingsRepository? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return TaskDetailViewModel(
                    templateId = templateId,
                    taskRepository = taskRepository,
                    categoryRepository = categoryRepository,
                    updateTaskPriorityUseCase = updateTaskPriorityUseCase,
                    archiveTaskUseCase = archiveTaskUseCase,
                    restoreTaskUseCase = restoreTaskUseCase,
                    startTaskOccurrenceUseCase = startTaskOccurrenceUseCase,
                    recordTaskProgressUseCase = recordTaskProgressUseCase,
                    completeTaskOccurrenceUseCase = completeTaskOccurrenceUseCase,
                    undoTaskCompletionUseCase = undoTaskCompletionUseCase,
                    userSettingsRepository = userSettingsRepository,
                ) as T
            }
        }
    }
}
