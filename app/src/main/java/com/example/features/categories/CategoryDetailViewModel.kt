package com.example.features.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.models.Category
import com.example.domain.models.Section
import com.example.domain.models.TaskTemplate
import com.example.domain.repository.CategoryRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.usecases.ArchiveCategoryUseCase
import com.example.domain.usecases.ArchiveSectionUseCase
import com.example.domain.usecases.CategoryValidation
import com.example.domain.usecases.DomainResult
import com.example.domain.usecases.ReorderSectionsUseCase
import com.example.domain.usecases.RestoreCategoryUseCase
import com.example.domain.usecases.SaveSectionUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SectionEditorState(
    val isOpen: Boolean = false,
    val editingSectionId: String? = null,
    val name: String = "",
    val error: String? = null,
)

data class CategoryDetailUiState(
    val isLoading: Boolean = true,
    val category: Category? = null,
    val sections: List<Section> = emptyList(),
    val tasks: List<TaskTemplate> = emptyList(),
    val sectionEditor: SectionEditorState = SectionEditorState(),
)

class CategoryDetailViewModel(
    private val categoryId: String,
    categoryRepository: CategoryRepository,
    taskRepository: TaskRepository,
    private val saveSectionUseCase: SaveSectionUseCase,
    private val reorderSectionsUseCase: ReorderSectionsUseCase,
    private val archiveSectionUseCase: ArchiveSectionUseCase,
    private val archiveCategoryUseCase: ArchiveCategoryUseCase,
    private val restoreCategoryUseCase: RestoreCategoryUseCase,
) : ViewModel() {

    private val sectionEditor = MutableStateFlow(SectionEditorState())

    val uiState: StateFlow<CategoryDetailUiState> = combine(
        categoryRepository.observeAllCategories().map { list ->
            list.firstOrNull { it.id == categoryId }
        },
        categoryRepository.observeActiveSections(categoryId),
        taskRepository.observeActiveTemplatesByCategory(categoryId),
        sectionEditor,
    ) { category, sections, tasks, editor ->
        CategoryDetailUiState(
            isLoading = false,
            category = category,
            sections = sections,
            tasks = tasks,
            sectionEditor = editor,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CategoryDetailUiState(isLoading = true),
    )

    fun openCreateSectionDialog() {
        sectionEditor.value = SectionEditorState(isOpen = true)
    }

    fun openRenameSectionDialog(section: Section) {
        sectionEditor.value = SectionEditorState(
            isOpen = true,
            editingSectionId = section.id,
            name = section.name,
        )
    }

    fun dismissSectionDialog() {
        sectionEditor.value = SectionEditorState(isOpen = false)
    }

    fun onSectionNameChange(name: String) {
        sectionEditor.update { it.copy(name = name, error = null) }
    }

    fun saveSection() {
        val editor = sectionEditor.value
        val nextSortOrder = uiState.value.sections.size
        viewModelScope.launch {
            when (
                val result = saveSectionUseCase(
                    categoryId = categoryId,
                    sectionId = editor.editingSectionId,
                    name = editor.name,
                    nextSortOrder = nextSortOrder,
                )
            ) {
                is DomainResult.Success -> {
                    sectionEditor.value = SectionEditorState(isOpen = false)
                }
                is DomainResult.ValidationError -> {
                    sectionEditor.update {
                        it.copy(error = result.errors[CategoryValidation.FIELD_SECTION_NAME])
                    }
                }
            }
        }
    }

    fun moveSectionUp(index: Int) {
        val current = uiState.value.sections.toMutableList()
        if (index <= 0 || index >= current.size) return
        val item = current.removeAt(index)
        current.add(index - 1, item)
        viewModelScope.launch { reorderSectionsUseCase(current) }
    }

    fun moveSectionDown(index: Int) {
        val current = uiState.value.sections.toMutableList()
        if (index < 0 || index >= current.lastIndex) return
        val item = current.removeAt(index)
        current.add(index + 1, item)
        viewModelScope.launch { reorderSectionsUseCase(current) }
    }

    fun archiveSection(sectionId: String) {
        viewModelScope.launch { archiveSectionUseCase(sectionId) }
    }

    fun archiveCategory() {
        viewModelScope.launch { archiveCategoryUseCase(categoryId) }
    }

    fun restoreCategory() {
        viewModelScope.launch { restoreCategoryUseCase(categoryId) }
    }

    companion object {
        fun provideFactory(
            categoryId: String,
            categoryRepository: CategoryRepository,
            taskRepository: TaskRepository,
            saveSectionUseCase: SaveSectionUseCase,
            reorderSectionsUseCase: ReorderSectionsUseCase,
            archiveSectionUseCase: ArchiveSectionUseCase,
            archiveCategoryUseCase: ArchiveCategoryUseCase,
            restoreCategoryUseCase: RestoreCategoryUseCase,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CategoryDetailViewModel(
                    categoryId = categoryId,
                    categoryRepository = categoryRepository,
                    taskRepository = taskRepository,
                    saveSectionUseCase = saveSectionUseCase,
                    reorderSectionsUseCase = reorderSectionsUseCase,
                    archiveSectionUseCase = archiveSectionUseCase,
                    archiveCategoryUseCase = archiveCategoryUseCase,
                    restoreCategoryUseCase = restoreCategoryUseCase,
                ) as T
            }
        }
    }
}
