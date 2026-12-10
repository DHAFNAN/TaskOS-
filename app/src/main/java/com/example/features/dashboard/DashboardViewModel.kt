package com.example.features.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.usecases.BuildDashboardSnapshotUseCase
import com.example.domain.usecases.DashboardSnapshot
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DashboardUiState(
    val isLoading: Boolean = true,
    val snapshot: DashboardSnapshot? = null,
)

class DashboardViewModel(
    categoryRepository: CategoryRepository,
    taskRepository: TaskRepository,
    buildDashboardSnapshotUseCase: BuildDashboardSnapshotUseCase,
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        categoryRepository.observeAllCategories(),
        taskRepository.observeAllTemplates(),
        taskRepository.observeAllOccurrences(),
    ) { categories, templates, occurrences ->
        DashboardUiState(
            isLoading = false,
            snapshot = buildDashboardSnapshotUseCase(
                categories = categories,
                templates = templates,
                occurrences = occurrences,
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(isLoading = true),
    )

    companion object {
        fun provideFactory(
            categoryRepository: CategoryRepository,
            taskRepository: TaskRepository,
            buildDashboardSnapshotUseCase: BuildDashboardSnapshotUseCase,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DashboardViewModel(
                    categoryRepository = categoryRepository,
                    taskRepository = taskRepository,
                    buildDashboardSnapshotUseCase = buildDashboardSnapshotUseCase,
                ) as T
            }
        }
    }
}
