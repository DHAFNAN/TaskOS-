package com.example.features.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.Category
import com.example.domain.models.TaskTemplate
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.usecases.RestoreCategoryUseCase
import com.example.domain.usecases.RestoreTaskUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ArchiveUiState(
    val isLoading: Boolean = true,
    val archivedCategories: List<Category> = emptyList(),
    val archivedTasks: List<TaskTemplate> = emptyList(),
    val categoriesById: Map<String, Category> = emptyMap(),
)

class ArchiveViewModel(
    categoryRepository: CategoryRepository,
    taskRepository: TaskRepository,
    private val restoreCategoryUseCase: RestoreCategoryUseCase,
    private val restoreTaskUseCase: RestoreTaskUseCase,
) : ViewModel() {

    val uiState: StateFlow<ArchiveUiState> = combine(
        categoryRepository.observeAllCategories(),
        taskRepository.observeArchivedTemplates(),
    ) { allCategories, archivedTemplates ->
        ArchiveUiState(
            isLoading = false,
            archivedCategories = allCategories.filter { it.archivedAt != null },
            archivedTasks = archivedTemplates,
            categoriesById = allCategories.associateBy { it.id },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ArchiveUiState(isLoading = true),
    )

    fun restoreCategory(categoryId: String) {
        viewModelScope.launch { restoreCategoryUseCase(categoryId) }
    }

    fun restoreTask(templateId: String) {
        viewModelScope.launch { restoreTaskUseCase(templateId) }
    }

    companion object {
        fun provideFactory(
            categoryRepository: CategoryRepository,
            taskRepository: TaskRepository,
            restoreCategoryUseCase: RestoreCategoryUseCase,
            restoreTaskUseCase: RestoreTaskUseCase,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ArchiveViewModel(
                    categoryRepository = categoryRepository,
                    taskRepository = taskRepository,
                    restoreCategoryUseCase = restoreCategoryUseCase,
                    restoreTaskUseCase = restoreTaskUseCase,
                ) as T
            }
        }
    }
}
