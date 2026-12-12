package com.example.domain.engines

import com.example.core.common.ScheduleDateHelper
import com.example.domain.models.CarryOverDestinationOverride
import com.example.domain.models.CarryOverDestinationPolicy
import com.example.domain.models.CarryOverOverride
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.RecurrenceType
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

class DefaultCarryOverEngine(
    private val recurrenceEngine: RecurrenceEngine = DefaultRecurrenceEngine(),
    private val maxNextAvailableSearchDays: Long = RecurrenceEngine.DEFAULT_NEXT_ELIGIBLE_HORIZON_DAYS,
) : CarryOverEngine {

    fun resolveEffectiveDestinationPolicy(
        template: TaskTemplate,
        userSettings: UserSettings,
    ): CarryOverDestinationPolicy = when (template.carryOverDestinationOverride) {
        CarryOverDestinationOverride.INHERIT_GLOBAL -> userSettings.globalCarryOverDestinationPolicy
        CarryOverDestinationOverride.NEXT_DAY -> CarryOverDestinationPolicy.NEXT_DAY
        CarryOverDestinationOverride.NEXT_AVAILABLE_DAY -> CarryOverDestinationPolicy.NEXT_AVAILABLE_DAY
    }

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

        val destinationPolicy = resolveEffectiveDestinationPolicy(template, userSettings)

        val expirationHours = template.carryOverExpirationHours
            ?.takeIf { it > 0 }
            ?: userSettings.globalCarryOverExpirationHours.coerceAtLeast(1)

        val existingOriginalIds = existingOccurrences.mapNotNull { it.originalOccurrenceId }.toSet()

        val updatedSources = mutableListOf<TaskOccurrence>()
        val newCarries = mutableListOf<TaskOccurrence>()

        for (occ in existingOccurrences) {
            if (occ.isCarryOver) continue
            if (occ.status != OccurrenceStatus.PENDING &&
                occ.status != OccurrenceStatus.IN_PROGRESS &&
                occ.status != OccurrenceStatus.PARTIAL
            ) {
                continue
            }
            val occDate = ScheduleDateHelper.parseIsoDate(occ.scheduledDate) ?: continue
            if (!occDate.isBefore(todayInTaskZone)) continue

            // Do not carry over an overnight occurrence whose scheduled window has not ended yet.
            if (occ.scheduledEndAt != null && nowMillis < occ.scheduledEndAt) {
                continue
            }

            val expiryDeadline = occ.carryOverExpiresAt ?: run {
                val occZone = ScheduleDateHelper.safeZoneId(occ.timezoneId)
                val anchorEndMillis = occ.scheduledEndAt
                    ?: ScheduleDateHelper.resolveZonedDateTime(
                        date = occDate.plusDays(1),
                        time = java.time.LocalTime.MIDNIGHT,
                        zoneId = occZone,
                    ).toInstant().toEpochMilli()
                anchorEndMillis + expirationHours * 3_600_000L
            }
            if (nowMillis > expiryDeadline) {
                continue
            }

            if (occ.id in existingOriginalIds) continue

            val nextDate: LocalDate = resolveDestinationDate(
                template = template,
                sourceDate = occDate,
                policy = destinationPolicy,
            ) ?: continue // Defer safely without inventing unscheduled dates or losing original state

            val nextDateIso = nextDate.toString()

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

            val carriedStatus = if ((occ.measurementValue ?: 0.0) > 0.0) {
                OccurrenceStatus.PARTIAL
            } else {
                OccurrenceStatus.PENDING
            }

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
                status = carriedStatus,
                actualStartedAt = occ.actualStartedAt,
                isCarryOver = true,
                originalOccurrenceId = occ.id,
                carryOverExpiresAt = expiryDeadline,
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

    private fun resolveDestinationDate(
        template: TaskTemplate,
        sourceDate: LocalDate,
        policy: CarryOverDestinationPolicy,
    ): LocalDate? = when (policy) {
        CarryOverDestinationPolicy.NEXT_DAY -> sourceDate.plusDays(1)
        CarryOverDestinationPolicy.NEXT_AVAILABLE_DAY -> {
            if (template.recurrenceType == RecurrenceType.NONE) {
                sourceDate.plusDays(1)
            } else {
                recurrenceEngine.findNextEligibleDate(
                    template = template,
                    afterDate = sourceDate,
                    maxHorizonDays = maxNextAvailableSearchDays,
                )
            }
        }
    }
}
