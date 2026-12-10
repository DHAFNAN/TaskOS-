package com.example.features.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.Category
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.usecases.ArchiveCategoryUseCase
import com.example.domain.usecases.CategoryValidation
import com.example.domain.usecases.DomainResult
import com.example.domain.usecases.RestoreCategoryUseCase
import com.example.domain.usecases.SaveCategoryUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CategoryWithCount(
    val category: Category,
    val activeTaskCount: Int,
)

data class CategoryEditorState(
    val isOpen: Boolean = false,
    val editingCategoryId: String? = null,
    val name: String = "",
    val description: String = "",
    val color: Long = 0xFF2B4CE0L,
    val icon: String = "folder",
    val nameError: String? = null,
    val isSaving: Boolean = false,
)

data class CategoriesUiState(
    val isLoading: Boolean = true,
    val activeCategories: List<CategoryWithCount> = emptyList(),
    val archivedCategories: List<CategoryWithCount> = emptyList(),
    val editor: CategoryEditorState = CategoryEditorState(),
)

class CategoriesViewModel(
    categoryRepository: CategoryRepository,
    taskRepository: TaskRepository,
    private val saveCategoryUseCase: SaveCategoryUseCase,
    private val archiveCategoryUseCase: ArchiveCategoryUseCase,
    private val restoreCategoryUseCase: RestoreCategoryUseCase,
) : ViewModel() {

    private val editorState = MutableStateFlow(CategoryEditorState())

    val uiState: StateFlow<CategoriesUiState> = combine(
        categoryRepository.observeAllCategories(),
        taskRepository.observeActiveTemplates(),
        editorState,
    ) { categories, activeTemplates, editor ->
        val countByCategory = activeTemplates.groupingBy { it.categoryId }.eachCount()
        val withCounts = categories.map { category ->
            CategoryWithCount(
                category = category,
                activeTaskCount = countByCategory[category.id] ?: 0,
            )
        }
        CategoriesUiState(
            isLoading = false,
            activeCategories = withCounts.filter { it.category.archivedAt == null },
            archivedCategories = withCounts.filter { it.category.archivedAt != null },
            editor = editor,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CategoriesUiState(isLoading = true),
    )

    fun openCreateDialog() {
        editorState.value = CategoryEditorState(isOpen = true)
    }

    fun openEditDialog(category: Category) {
        editorState.value = CategoryEditorState(
            isOpen = true,
            editingCategoryId = category.id,
            name = category.name,
            description = category.description,
            color = category.color,
            icon = category.icon,
        )
    }

    fun dismissDialog() {
        editorState.value = CategoryEditorState(isOpen = false)
    }

    fun onNameChange(name: String) {
        editorState.update { it.copy(name = name, nameError = null) }
    }

    fun onDescriptionChange(description: String) {
        editorState.update { it.copy(description = description) }
    }

    fun onColorSelected(color: Long) {
        editorState.update { it.copy(color = color) }
    }

    fun onIconSelected(icon: String) {
        editorState.update { it.copy(icon = icon) }
    }

    fun saveCategory() {
        val current = editorState.value
        if (current.isSaving) return
        editorState.update { it.copy(isSaving = true, nameError = null) }
        viewModelScope.launch {
            when (
                val result = saveCategoryUseCase(
                    categoryId = current.editingCategoryId,
                    name = current.name,
                    description = current.description,
                    color = current.color,
                    icon = current.icon,
                )
            ) {
                is DomainResult.Success -> {
                    editorState.value = CategoryEditorState(isOpen = false)
                }
                is DomainResult.ValidationError -> {
                    editorState.update {
                        it.copy(
                            isSaving = false,
                            nameError = result.errors[CategoryValidation.FIELD_NAME],
                        )
                    }
                }
            }
        }
    }

    fun archiveCategory(categoryId: String) {
        viewModelScope.launch { archiveCategoryUseCase(categoryId) }
    }

    fun restoreCategory(categoryId: String) {
        viewModelScope.launch { restoreCategoryUseCase(categoryId) }
    }

    companion object {
        fun provideFactory(
            categoryRepository: CategoryRepository,
            taskRepository: TaskRepository,
            saveCategoryUseCase: SaveCategoryUseCase,
            archiveCategoryUseCase: ArchiveCategoryUseCase,
            restoreCategoryUseCase: RestoreCategoryUseCase,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CategoriesViewModel(
                    categoryRepository = categoryRepository,
                    taskRepository = taskRepository,
                    saveCategoryUseCase = saveCategoryUseCase,
                    archiveCategoryUseCase = archiveCategoryUseCase,
                    restoreCategoryUseCase = restoreCategoryUseCase,
                ) as T
            }
        }
    }
}
