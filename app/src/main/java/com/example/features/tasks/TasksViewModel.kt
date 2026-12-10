package com.example.features.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.Category
import com.example.domain.models.TaskPriority
import com.example.domain.models.TaskTemplate
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.usecases.ArchiveTaskUseCase
import com.example.domain.usecases.FilterAndSortTasksUseCase
import com.example.domain.usecases.RestoreTaskUseCase
import com.example.domain.usecases.TaskArchiveFilter
import com.example.domain.usecases.TaskSortOption
import com.example.domain.usecases.UpdateTaskPriorityUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TasksUiState(
    val isLoading: Boolean = true,
    val tasks: List<TaskTemplate> = emptyList(),
    val categories: List<Category> = emptyList(),
    val categoriesById: Map<String, Category> = emptyMap(),
    val searchQuery: String = "",
    val selectedCategoryId: String? = null,
    val selectedPriority: TaskPriority? = null,
    val archiveFilter: TaskArchiveFilter = TaskArchiveFilter.ACTIVE,
    val sortOption: TaskSortOption = TaskSortOption.CREATED_DESC,
)

private data class TaskFilterParams(
    val searchQuery: String = "",
    val categoryId: String? = null,
    val priority: TaskPriority? = null,
    val archiveFilter: TaskArchiveFilter = TaskArchiveFilter.ACTIVE,
    val sortOption: TaskSortOption = TaskSortOption.CREATED_DESC,
)

class TasksViewModel(
    taskRepository: TaskRepository,
    categoryRepository: CategoryRepository,
    private val filterAndSortTasksUseCase: FilterAndSortTasksUseCase,
    private val archiveTaskUseCase: ArchiveTaskUseCase,
    private val restoreTaskUseCase: RestoreTaskUseCase,
    private val updateTaskPriorityUseCase: UpdateTaskPriorityUseCase,
) : ViewModel() {

    private val filterParams = MutableStateFlow(TaskFilterParams())

    val uiState: StateFlow<TasksUiState> = combine(
        taskRepository.observeAllTemplates(),
        categoryRepository.observeAllCategories(),
        filterParams,
    ) { templates, categories, params ->
        val filtered = filterAndSortTasksUseCase(
            templates = templates,
            searchQuery = params.searchQuery,
            categoryId = params.categoryId,
            priority = params.priority,
            archiveFilter = params.archiveFilter,
            sortOption = params.sortOption,
        )
        TasksUiState(
            isLoading = false,
            tasks = filtered,
            categories = categories.filter { it.archivedAt == null },
            categoriesById = categories.associateBy { it.id },
            searchQuery = params.searchQuery,
            selectedCategoryId = params.categoryId,
            selectedPriority = params.priority,
            archiveFilter = params.archiveFilter,
            sortOption = params.sortOption,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TasksUiState(isLoading = true),
    )

    fun onSearchQueryChange(query: String) {
        filterParams.update { it.copy(searchQuery = query) }
    }

    fun onCategoryFilterChange(categoryId: String?) {
        filterParams.update { it.copy(categoryId = categoryId) }
    }

    fun onPriorityFilterChange(priority: TaskPriority?) {
        filterParams.update { it.copy(priority = priority) }
    }

    fun onArchiveFilterChange(archiveFilter: TaskArchiveFilter) {
        filterParams.update { it.copy(archiveFilter = archiveFilter) }
    }

    fun onSortOptionChange(sortOption: TaskSortOption) {
        filterParams.update { it.copy(sortOption = sortOption) }
    }

    fun archiveTask(templateId: String) {
        viewModelScope.launch { archiveTaskUseCase(templateId) }
    }

    fun restoreTask(templateId: String) {
        viewModelScope.launch { restoreTaskUseCase(templateId) }
    }

    fun updatePriority(templateId: String, priority: TaskPriority) {
        viewModelScope.launch { updateTaskPriorityUseCase(templateId, priority) }
    }

    companion object {
        fun provideFactory(
            taskRepository: TaskRepository,
            categoryRepository: CategoryRepository,
            filterAndSortTasksUseCase: FilterAndSortTasksUseCase,
            archiveTaskUseCase: ArchiveTaskUseCase,
            restoreTaskUseCase: RestoreTaskUseCase,
            updateTaskPriorityUseCase: UpdateTaskPriorityUseCase,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return TasksViewModel(
                    taskRepository = taskRepository,
                    categoryRepository = categoryRepository,
                    filterAndSortTasksUseCase = filterAndSortTasksUseCase,
                    archiveTaskUseCase = archiveTaskUseCase,
                    restoreTaskUseCase = restoreTaskUseCase,
                    updateTaskPriorityUseCase = updateTaskPriorityUseCase,
                ) as T
            }
        }
    }
}
