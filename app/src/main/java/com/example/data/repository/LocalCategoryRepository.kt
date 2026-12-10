package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.common.AppDispatchers
import com.example.core.common.TimeProvider
import com.example.data.local.dao.CategoryDao
import com.example.data.local.db.TaskOsDatabase
import com.example.data.local.mapper.toDomain
import com.example.data.local.mapper.toEntity
import com.example.domain.models.Category
import com.example.domain.models.CategoryScoringConfig
import com.example.domain.models.Section
import com.example.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LocalCategoryRepository(
    private val categoryDao: CategoryDao,
    private val dispatchers: AppDispatchers,
    private val timeProvider: TimeProvider,
    private val database: TaskOsDatabase? = null,
) : CategoryRepository {

    override fun observeActiveCategories(): Flow<List<Category>> =
        categoryDao.observeActiveCategories().map { list -> list.map { it.toDomain() } }

    override fun observeAllCategories(): Flow<List<Category>> =
        categoryDao.observeAllCategories().map { list -> list.map { it.toDomain() } }

    override suspend fun getCategoryById(id: String): Category? = withContext(dispatchers.io) {
        categoryDao.getCategoryById(id)?.toDomain()
    }

    override suspend fun getCategoryByNormalizedName(name: String): Category? =
        withContext(dispatchers.io) {
            categoryDao.getCategoryByNormalizedName(name)?.toDomain()
        }

    override suspend fun createCategory(category: Category) = withContext(dispatchers.io) {
        categoryDao.insertCategory(category.toEntity())
    }

    override suspend fun updateCategory(category: Category) = withContext(dispatchers.io) {
        categoryDao.updateCategory(category.toEntity())
    }

    override suspend fun archiveCategory(id: String) = withContext(dispatchers.io) {
        val now = timeProvider.currentTimeMillis()
        categoryDao.archiveCategory(id = id, archivedAt = now, updatedAt = now)
        Unit
    }

    override suspend fun unarchiveCategory(id: String) = withContext(dispatchers.io) {
        val now = timeProvider.currentTimeMillis()
        categoryDao.unarchiveCategory(id = id, updatedAt = now)
        Unit
    }

    override fun observeActiveSections(categoryId: String): Flow<List<Section>> =
        categoryDao.observeActiveSectionsForCategory(categoryId).map { list ->
            list.map { it.toDomain() }
        }

    override fun observeAllActiveSections(): Flow<List<Section>> =
        categoryDao.observeAllActiveSections().map { list ->
            list.map { it.toDomain() }
        }

    override suspend fun getSectionById(id: String): Section? = withContext(dispatchers.io) {
        categoryDao.getSectionById(id)?.toDomain()
    }

    override suspend fun getSectionByNormalizedName(categoryId: String, name: String): Section? =
        withContext(dispatchers.io) {
            categoryDao.getSectionByNormalizedName(categoryId, name)?.toDomain()
        }

    override suspend fun createSection(section: Section) = withContext(dispatchers.io) {
        categoryDao.insertSection(section.toEntity())
    }

    override suspend fun updateSection(section: Section) = withContext(dispatchers.io) {
        categoryDao.updateSection(section.toEntity())
    }

    override suspend fun reorderSections(orderedSections: List<Section>) =
        withContext(dispatchers.io) {
            val now = timeProvider.currentTimeMillis()
            val entities = orderedSections.mapIndexed { index, section ->
                section.copy(sortOrder = index, updatedAt = now).toEntity()
            }
            if (database != null) {
                database.withTransaction {
                    categoryDao.updateSections(entities)
                }
            } else {
                categoryDao.updateSections(entities)
            }
        }

    override suspend fun archiveSection(id: String) = withContext(dispatchers.io) {
        val now = timeProvider.currentTimeMillis()
        categoryDao.archiveSection(id = id, archivedAt = now, updatedAt = now)
        Unit
    }

    override suspend fun unarchiveSection(id: String) = withContext(dispatchers.io) {
        val now = timeProvider.currentTimeMillis()
        categoryDao.unarchiveSection(id = id, updatedAt = now)
        Unit
    }

    override suspend fun upsertCategoryScoringConfig(config: CategoryScoringConfig) =
        withContext(dispatchers.io) {
            categoryDao.upsertCategoryScoringConfig(config.toEntity())
        }

    override suspend fun getCategoryScoringConfig(categoryId: String): CategoryScoringConfig? =
        withContext(dispatchers.io) {
            categoryDao.getCategoryScoringConfig(categoryId)?.toDomain()
        }
}
