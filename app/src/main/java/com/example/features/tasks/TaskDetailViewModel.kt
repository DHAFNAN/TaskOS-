package com.example.features.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.Category
import com.example.domain.models.Section
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskPriority
import com.example.domain.models.TaskTemplate
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.usecases.ArchiveTaskUseCase
import com.example.domain.usecases.RestoreTaskUseCase
import com.example.domain.usecases.UpdateTaskPriorityUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TaskDetailUiState(
    val isLoading: Boolean = true,
    val template: TaskTemplate? = null,
    val category: Category? = null,
    val section: Section? = null,
    val occurrences: List<TaskOccurrence> = emptyList(),
)

class TaskDetailViewModel(
    private val templateId: String,
    taskRepository: TaskRepository,
    categoryRepository: CategoryRepository,
    private val updateTaskPriorityUseCase: UpdateTaskPriorityUseCase,
    private val archiveTaskUseCase: ArchiveTaskUseCase,
    private val restoreTaskUseCase: RestoreTaskUseCase,
) : ViewModel() {

    val uiState: StateFlow<TaskDetailUiState> = combine(
        taskRepository.observeAllTemplates().map { list ->
            list.firstOrNull { it.id == templateId }
        },
        categoryRepository.observeAllCategories(),
        categoryRepository.observeAllActiveSections(),
        taskRepository.observeOccurrencesForTemplate(templateId),
    ) { template, categories, sections, occurrences ->
        val category = template?.let { tpl -> categories.firstOrNull { it.id == tpl.categoryId } }
        val section = template?.sectionId?.let { sid -> sections.firstOrNull { it.id == sid } }
        TaskDetailUiState(
            isLoading = false,
            template = template,
            category = category,
            section = section,
            occurrences = occurrences,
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

    companion object {
        fun provideFactory(
            templateId: String,
            taskRepository: TaskRepository,
            categoryRepository: CategoryRepository,
            updateTaskPriorityUseCase: UpdateTaskPriorityUseCase,
            archiveTaskUseCase: ArchiveTaskUseCase,
            restoreTaskUseCase: RestoreTaskUseCase,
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
                ) as T
            }
        }
    }
}
