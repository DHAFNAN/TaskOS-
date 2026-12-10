package com.example.domain.engines

import com.example.core.common.ScheduleDateHelper
import com.example.domain.models.CarryOverOverride
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskTemplate
import com.example.domain.models.UserSettings
import java.time.LocalDate

data class CarryOverPlan(
    val updatedSourceOccurrences: List<TaskOccurrence>,
    val newCarryOverOccurrences: List<TaskOccurrence>,
)

interface CarryOverEngine {
    fun processCarryOver(
        template: TaskTemplate,
        existingOccurrences: List<TaskOccurrence>,
        userSettings: UserSettings,
        todayInTaskZone: LocalDate,
        nowMillis: Long,
    ): CarryOverPlan
}

class DefaultCarryOverEngine : CarryOverEngine {
    override fun processCarryOver(
        template: TaskTemplate,
        existingOccurrences: List<TaskOccurrence>,
        userSettings: UserSettings,
        todayInTaskZone: LocalDate,
        nowMillis: Long,
    ): CarryOverPlan {
        val carryOverAllowed = when (template.carryOverOverride) {
            CarryOverOverride.ENABLED -> true
            CarryOverOverride.DISABLED -> false
            CarryOverOverride.INHERIT_GLOBAL -> userSettings.globalCarryOverEnabled
        }
        if (!carryOverAllowed || !template.isActive || template.archivedAt != null) {
            return CarryOverPlan(emptyList(), emptyList())
        }

        val expirationHours = template.carryOverExpirationHours
            ?.takeIf { it > 0 }
            ?: userSettings.globalCarryOverExpirationHours

        val existingPrimaryDates = existingOccurrences.map { it.scheduledDate }.toSet()
        val existingOriginalIds = existingOccurrences.mapNotNull { it.originalOccurrenceId }.toSet()

        val updatedSources = mutableListOf<TaskOccurrence>()
        val newCarries = mutableListOf<TaskOccurrence>()

        for (occ in existingOccurrences) {
            if (occ.isCarryOver) continue
            if (occ.status != OccurrenceStatus.PENDING && occ.status != OccurrenceStatus.IN_PROGRESS) {
                continue
            }
            val occDate = ScheduleDateHelper.parseIsoDate(occ.scheduledDate) ?: continue
            if (!occDate.isBefore(todayInTaskZone)) continue

            val expiryDeadline = occ.scheduledEndAt ?: (occ.createdAt + expirationHours * 3600_000L)
            if (nowMillis > expiryDeadline) {
                continue
            }

            if (occ.id in existingOriginalIds) continue

            val nextDate = occDate.plusDays(1)
            val nextDateIso = nextDate.toString()

            if (nextDateIso in existingPrimaryDates) continue

            val carryOverId = RecurrenceEngine.deterministicOccurrenceId(
                taskTemplateId = template.id,
                scheduledDate = nextDateIso,
                slotKey = "CARRYOVER_${occ.id}",
            )

            val (startAt, endAt) = ScheduleDateHelper.resolveWindowEpochMillis(
                scheduledDate = nextDate,
                startTime = template.scheduledStartTime,
                endTime = template.scheduledEndTime,
                timezoneId = template.timezoneId,
            )

            val carriedOccurrence = TaskOccurrence(
                id = carryOverId,
                taskTemplateId = template.id,
                categoryId = template.categoryId,
                templateTitleSnapshot = template.title,
                measurementTypeSnapshot = template.measurementType,
                measurementTargetSnapshot = template.measurementTarget,
                measurementUnitSnapshot = template.measurementUnit,
                completionPolicySnapshot = template.completionPolicy,
                scheduledDate = nextDateIso,
                scheduledStartAt = startAt,
                scheduledEndAt = endAt,
                timezoneId = template.timezoneId,
                status = OccurrenceStatus.PENDING,
                isCarryOver = true,
                originalOccurrenceId = occ.id,
                measurementValue = occ.measurementValue,
                createdAt = nowMillis,
                updatedAt = nowMillis,
            )

            updatedSources.add(
                occ.copy(
                    status = OccurrenceStatus.CARRIED_OVER,
                    updatedAt = nowMillis,
                ),
            )
            newCarries.add(carriedOccurrence)
        }

        return CarryOverPlan(
            updatedSourceOccurrences = updatedSources,
            newCarryOverOccurrences = newCarries,
        )
    }
}
