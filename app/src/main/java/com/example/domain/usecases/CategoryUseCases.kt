package com.example.domain.usecases

import com.example.core.common.TimeProvider
import com.example.domain.models.Category
import com.example.domain.models.Section
import com.example.domain.repository.CategoryRepository
import java.util.UUID

sealed interface DomainResult<out T> {
    data class Success<T>(val data: T) : DomainResult<T>
    data class ValidationError(val errors: Map<String, String>) : DomainResult<Nothing>
}

object CategoryValidation {
    const val FIELD_NAME = "name"
    const val FIELD_SECTION_NAME = "sectionName"
    const val MAX_NAME_LENGTH = 60

    fun validateName(rawName: String): String? {
        val trimmed = rawName.trim()
        return when {
            trimmed.isEmpty() -> "Category name cannot be empty."
            trimmed.length > MAX_NAME_LENGTH -> "Category name must be $MAX_NAME_LENGTH characters or fewer."
            else -> null
        }
    }

    fun validateSectionName(rawName: String): String? {
        val trimmed = rawName.trim()
        return when {
            trimmed.isEmpty() -> "Section name cannot be empty."
            trimmed.length > MAX_NAME_LENGTH -> "Section name must be $MAX_NAME_LENGTH characters or fewer."
            else -> null
        }
    }
}

class SaveCategoryUseCase(
    private val categoryRepository: CategoryRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        categoryId: String? = null,
        name: String,
        description: String,
        color: Long,
        icon: String,
    ): DomainResult<Category> {
        val trimmedName = name.trim()
        val nameError = CategoryValidation.validateName(trimmedName)
        if (nameError != null) {
            return DomainResult.ValidationError(mapOf(CategoryValidation.FIELD_NAME to nameError))
        }

        val duplicate = categoryRepository.getCategoryByNormalizedName(trimmedName)
        if (duplicate != null && duplicate.id != categoryId) {
            val archivedHint = if (duplicate.archivedAt != null) " (currently archived)" else ""
            return DomainResult.ValidationError(
                mapOf(
                    CategoryValidation.FIELD_NAME to
                        "A category named \"${duplicate.name}\" already exists$archivedHint.",
                ),
            )
        }

        val now = timeProvider.currentTimeMillis()
        val saved = if (categoryId == null) {
            val created = Category(
                id = UUID.randomUUID().toString(),
                name = trimmedName,
                description = description.trim(),
                color = color,
                icon = icon,
                createdAt = now,
                updatedAt = now,
                archivedAt = null,
            )
            categoryRepository.createCategory(created)
            created
        } else {
            val existing = categoryRepository.getCategoryById(categoryId)
                ?: return DomainResult.ValidationError(
                    mapOf(CategoryValidation.FIELD_NAME to "Category no longer exists."),
                )
            val updated = existing.copy(
                name = trimmedName,
                description = description.trim(),
                color = color,
                icon = icon,
                updatedAt = now,
            )
            categoryRepository.updateCategory(updated)
            updated
        }
        return DomainResult.Success(saved)
    }
}

class ArchiveCategoryUseCase(
    private val categoryRepository: CategoryRepository,
) {
    suspend operator fun invoke(categoryId: String) {
        categoryRepository.archiveCategory(categoryId)
    }
}

class RestoreCategoryUseCase(
    private val categoryRepository: CategoryRepository,
) {
    suspend operator fun invoke(categoryId: String) {
        categoryRepository.unarchiveCategory(categoryId)
    }
}

class SaveSectionUseCase(
    private val categoryRepository: CategoryRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        categoryId: String,
        sectionId: String? = null,
        name: String,
        nextSortOrder: Int = 0,
    ): DomainResult<Section> {
        val trimmedName = name.trim()
        val nameError = CategoryValidation.validateSectionName(trimmedName)
        if (nameError != null) {
            return DomainResult.ValidationError(
                mapOf(CategoryValidation.FIELD_SECTION_NAME to nameError),
            )
        }

        val duplicate = categoryRepository.getSectionByNormalizedName(categoryId, trimmedName)
        if (duplicate != null && duplicate.id != sectionId) {
            return DomainResult.ValidationError(
                mapOf(
                    CategoryValidation.FIELD_SECTION_NAME to
                        "A section named \"${duplicate.name}\" already exists in this category.",
                ),
            )
        }

        val now = timeProvider.currentTimeMillis()
        val saved = if (sectionId == null) {
            val created = Section(
                id = UUID.randomUUID().toString(),
                categoryId = categoryId,
                name = trimmedName,
                sortOrder = nextSortOrder,
                createdAt = now,
                updatedAt = now,
                archivedAt = null,
            )
            categoryRepository.createSection(created)
            created
        } else {
            val existing = categoryRepository.getSectionById(sectionId)
                ?: return DomainResult.ValidationError(
                    mapOf(CategoryValidation.FIELD_SECTION_NAME to "Section no longer exists."),
                )
            val updated = existing.copy(
                name = trimmedName,
                updatedAt = now,
            )
            categoryRepository.updateSection(updated)
            updated
        }
        return DomainResult.Success(saved)
    }
}

class ReorderSectionsUseCase(
    private val categoryRepository: CategoryRepository,
) {
    suspend operator fun invoke(orderedSections: List<Section>) {
        categoryRepository.reorderSections(orderedSections)
    }
}

class ArchiveSectionUseCase(
    private val categoryRepository: CategoryRepository,
) {
    suspend operator fun invoke(sectionId: String) {
        categoryRepository.archiveSection(sectionId)
    }
}
