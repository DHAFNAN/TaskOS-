package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.models.ScoringConfiguration

@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["name"]),
        Index(value = ["archivedAt"]),
    ],
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val color: Long,
    val icon: String,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long? = null,
)

@Entity(
    tableName = "sections",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["categoryId", "name"], unique = true),
    ],
)
data class SectionEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val name: String,
    val sortOrder: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long? = null,
)

@Entity(
    tableName = "category_scoring_configs",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class CategoryScoringConfigEntity(
    @PrimaryKey val categoryId: String,
    val scoringConfiguration: ScoringConfiguration,
    val updatedAt: Long,
)
