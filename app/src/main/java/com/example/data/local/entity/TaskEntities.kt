package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.models.CarryOverDestinationOverride
import com.example.domain.models.CarryOverOverride
import com.example.domain.models.CompletionEventType
import com.example.domain.models.CompletionPolicy
import com.example.domain.models.CompletionSource
import com.example.domain.models.CompletionStatus
import com.example.domain.models.MeasurementType
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.RecurrenceConfiguration
import com.example.domain.models.RecurrenceType
import com.example.domain.models.ScoringConfiguration
import com.example.domain.models.TaskPriority

@Entity(
    tableName = "measurement_units",
    indices = [
        Index(value = ["name"], unique = true),
    ],
)
data class MeasurementUnitEntity(
    @PrimaryKey val id: String,
    val name: String,
    val symbol: String,
    val measurementType: MeasurementType,
    val isBuiltIn: Boolean,
    val createdAt: Long,
)

@Entity(
    tableName = "task_templates",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = SectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sectionId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = MeasurementUnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["measurementUnitId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["sectionId"]),
        Index(value = ["measurementUnitId"]),
        Index(value = ["isActive"]),
        Index(value = ["archivedAt"]),
    ],
)
data class TaskTemplateEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val sectionId: String? = null,
    val title: String,
    val description: String,
    val priority: TaskPriority,
    val measurementType: MeasurementType,
    val measurementTarget: Double? = null,
    val measurementUnit: String? = null,
    val measurementUnitId: String? = null,
    val completionPolicy: CompletionPolicy,
    val scheduledStartTime: String? = null,
    val scheduledEndTime: String? = null,
    val timezoneId: String,
    val recurrenceType: RecurrenceType,
    val recurrenceConfiguration: RecurrenceConfiguration,
    val carryOverOverride: CarryOverOverride,
    val carryOverDestinationOverride: CarryOverDestinationOverride = CarryOverDestinationOverride.INHERIT_GLOBAL,
    val carryOverExpirationHours: Int? = null,
    val customScoringConfiguration: ScoringConfiguration? = null,
    val customReminderPreferences: com.example.domain.models.ReminderPreferences? = null,
    val isActive: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long? = null,
)

@Entity(
    tableName = "task_occurrences",
    foreignKeys = [
        ForeignKey(
            entity = TaskTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskTemplateId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = TaskOccurrenceEntity::class,
            parentColumns = ["id"],
            childColumns = ["originalOccurrenceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["taskTemplateId"]),
        Index(value = ["categoryId"]),
        Index(value = ["scheduledDate"]),
        Index(value = ["status"]),
        Index(value = ["originalOccurrenceId"]),
        Index(value = ["taskTemplateId", "scheduledDate", "occurrenceSlotKey"], unique = true),
    ],
)
data class TaskOccurrenceEntity(
    @PrimaryKey val id: String,
    val taskTemplateId: String,
    val categoryId: String,
    val templateTitleSnapshot: String,
    val measurementTypeSnapshot: MeasurementType,
    val measurementTargetSnapshot: Double? = null,
    val measurementUnitSnapshot: String? = null,
    val completionPolicySnapshot: CompletionPolicy,
    val scheduledDate: String,
    val scheduledStartAt: Long? = null,
    val scheduledEndAt: Long? = null,
    val timezoneId: String,
    val status: OccurrenceStatus,
    val actualStartedAt: Long? = null,
    val completedAt: Long? = null,
    val isCarryOver: Boolean,
    val originalOccurrenceId: String? = null,
    val carryOverExpiresAt: Long? = null,
    val measurementValue: Double? = null,
    val occurrenceSlotKey: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "task_completions",
    foreignKeys = [
        ForeignKey(
            entity = TaskOccurrenceEntity::class,
            parentColumns = ["id"],
            childColumns = ["occurrenceId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["occurrenceId"], unique = true),
        Index(value = ["completedAt"]),
    ],
)
data class TaskCompletionEntity(
    @PrimaryKey val id: String,
    val occurrenceId: String,
    val completionStatus: CompletionStatus,
    val actualStartedAt: Long? = null,
    val completedAt: Long,
    val measurementValue: Double? = null,
    val completionSource: CompletionSource,
    val createdAt: Long,
)

@Entity(
    tableName = "task_progress_logs",
    foreignKeys = [
        ForeignKey(
            entity = TaskOccurrenceEntity::class,
            parentColumns = ["id"],
            childColumns = ["occurrenceId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["occurrenceId"]),
        Index(value = ["loggedAt"]),
    ],
)
data class TaskProgressLogEntity(
    @PrimaryKey val id: String,
    val occurrenceId: String,
    val measurementValue: Double,
    val loggedAt: Long,
    val createdAt: Long,
)

@Entity(
    tableName = "task_completion_events",
    foreignKeys = [
        ForeignKey(
            entity = TaskOccurrenceEntity::class,
            parentColumns = ["id"],
            childColumns = ["occurrenceId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["occurrenceId"]),
        Index(value = ["recordedAt"]),
    ],
)
data class TaskCompletionEventEntity(
    @PrimaryKey val id: String,
    val occurrenceId: String,
    val completionId: String? = null,
    val eventType: CompletionEventType,
    val completionStatus: CompletionStatus,
    val measurementValue: Double? = null,
    val completionSource: CompletionSource,
    val recordedAt: Long,
    val idempotencyKey: String,
    val createdAt: Long,
)
