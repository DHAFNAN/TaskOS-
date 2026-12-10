package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CategoryScoringConfigEntity
import com.example.data.local.entity.SectionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategory(category: CategoryEntity)

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getCategoryById(id: String): CategoryEntity?

    @Query("SELECT * FROM categories WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun getCategoryByNormalizedName(name: String): CategoryEntity?

    @Query("SELECT * FROM categories WHERE archivedAt IS NULL ORDER BY name ASC")
    fun observeActiveCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY name ASC")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("UPDATE categories SET archivedAt = :archivedAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun archiveCategory(id: String, archivedAt: Long, updatedAt: Long): Int

    @Query("UPDATE categories SET archivedAt = NULL, updatedAt = :updatedAt WHERE id = :id")
    suspend fun unarchiveCategory(id: String, updatedAt: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSection(section: SectionEntity)

    @Update
    suspend fun updateSection(section: SectionEntity)

    @Update
    suspend fun updateSections(sections: List<SectionEntity>)

    @Query("SELECT * FROM sections WHERE categoryId = :categoryId AND archivedAt IS NULL ORDER BY sortOrder ASC, name ASC")
    fun observeActiveSectionsForCategory(categoryId: String): Flow<List<SectionEntity>>

    @Query("SELECT * FROM sections WHERE archivedAt IS NULL ORDER BY sortOrder ASC, name ASC")
    fun observeAllActiveSections(): Flow<List<SectionEntity>>

    @Query("SELECT * FROM sections WHERE id = :id LIMIT 1")
    suspend fun getSectionById(id: String): SectionEntity?

    @Query("SELECT * FROM sections WHERE categoryId = :categoryId AND LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun getSectionByNormalizedName(categoryId: String, name: String): SectionEntity?

    @Query("UPDATE sections SET archivedAt = :archivedAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun archiveSection(id: String, archivedAt: Long, updatedAt: Long): Int

    @Query("UPDATE sections SET archivedAt = NULL, updatedAt = :updatedAt WHERE id = :id")
    suspend fun unarchiveSection(id: String, updatedAt: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategoryScoringConfig(config: CategoryScoringConfigEntity)

    @Query("SELECT * FROM category_scoring_configs WHERE categoryId = :categoryId LIMIT 1")
    suspend fun getCategoryScoringConfig(categoryId: String): CategoryScoringConfigEntity?

    @Query("DELETE FROM category_scoring_configs WHERE categoryId = :categoryId")
    suspend fun deleteCategoryScoringConfig(categoryId: String)
}
