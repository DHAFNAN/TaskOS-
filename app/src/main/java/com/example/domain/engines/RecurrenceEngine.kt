package com.example.domain.engines

import com.example.core.common.ScheduleDateHelper
import com.example.domain.models.MonthlyMissingDayPolicy
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.RecurrenceType
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskTemplate
import com.example.domain.models.YearlyLeapDayPolicy
import java.nio.charset.StandardCharsets
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.Year
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.UUID

data class OccurrenceReconciliationPlan(
    val toUpdate: List<TaskOccurrence>,
    val toInsert: List<TaskOccurrence>,
)

interface RecurrenceEngine {
    fun resolveAnchorStartDate(template: TaskTemplate): LocalDate

    fun generateEligibleDates(
        template: TaskTemplate,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
    ): List<LocalDate>

    fun findNextEligibleDate(
        template: TaskTemplate,
        afterDate: LocalDate,
        maxHorizonDays: Long = DEFAULT_NEXT_ELIGIBLE_HORIZON_DAYS,
    ): LocalDate?

    fun previewOccurrenceDates(
        template: TaskTemplate,
        fromDate: LocalDate,
        count: Int = DEFAULT_PREVIEW_COUNT,
    ): List<LocalDate>

    fun generateOccurrencesForRange(
        template: TaskTemplate,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
        nowMillis: Long,
    ): List<TaskOccurrence>

    fun generateOccurrencesForHorizon(
        template: TaskTemplate,
        fromDate: LocalDate,
        horizonDays: Int = DEFAULT_HORIZON_DAYS,
        nowMillis: Long,
    ): List<TaskOccurrence>

    fun buildOccurrence(
        template: TaskTemplate,
        scheduledDate: LocalDate,
        nowMillis: Long,
    ): TaskOccurrence

    fun reconcileOccurrences(
        template: TaskTemplate,
        existingOccurrences: List<TaskOccurrence>,
        todayInTaskZone: LocalDate,
        horizonDays: Int = DEFAULT_HORIZON_DAYS,
        nowMillis: Long,
    ): OccurrenceReconciliationPlan

    companion object {
        const val DEFAULT_HORIZON_DAYS = 30
        const val DEFAULT_PREVIEW_COUNT = 6
        const val DEFAULT_NEXT_ELIGIBLE_HORIZON_DAYS = 1465L
        const val PRIMARY_SLOT_KEY = "PRIMARY"

        fun deterministicOccurrenceId(
            taskTemplateId: String,
            scheduledDate: String,
            slotKey: String = PRIMARY_SLOT_KEY,
        ): String {
            val seed = "$taskTemplateId|$scheduledDate|$slotKey".toByteArray(StandardCharsets.UTF_8)
            return UUID.nameUUIDFromBytes(seed).toString()
        }
    }
}

class DefaultRecurrenceEngine : RecurrenceEngine {

    override fun resolveAnchorStartDate(template: TaskTemplate): LocalDate {
        val parsedStart = template.recurrenceConfiguration.startDate
            ?.let(ScheduleDateHelper::parseIsoDate)
        if (parsedStart != null) return parsedStart
        return ScheduleDateHelper.todayLocalDate(template.createdAt, template.timezoneId)
    }

    override fun generateEligibleDates(
        template: TaskTemplate,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
    ): List<LocalDate> = collectEligibleDates(
        template = template,
        rangeStart = rangeStart,
        rangeEnd = rangeEnd,
        maxResults = null,
    )

    override fun findNextEligibleDate(
        template: TaskTemplate,
        afterDate: LocalDate,
        maxHorizonDays: Long,
    ): LocalDate? {
        if (maxHorizonDays <= 0L) return null
        if (!template.isActive || template.archivedAt != null) return null
        val rangeStart = afterDate.plusDays(1)
        val rangeEnd = afterDate.plusDays(maxHorizonDays)
        return collectEligibleDates(
            template = template,
            rangeStart = rangeStart,
            rangeEnd = rangeEnd,
            maxResults = 1,
        ).firstOrNull()
    }

    private fun collectEligibleDates(
        template: TaskTemplate,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
        maxResults: Int?,
    ): List<LocalDate> {
        if (rangeEnd.isBefore(rangeStart)) return emptyList()
        if (!template.isActive || template.archivedAt != null) return emptyList()
        if (maxResults != null && maxResults <= 0) return emptyList()

        val config = template.recurrenceConfiguration
        val anchorStart = resolveAnchorStartDate(template)
        val parsedEnd = config.endDate?.let(ScheduleDateHelper::parseIsoDate)
        if (parsedEnd != null && parsedEnd.isBefore(anchorStart)) return emptyList()

        val effectiveEnd = if (parsedEnd != null && parsedEnd.isBefore(rangeEnd)) {
            parsedEnd
        } else {
            rangeEnd
        }
        if (effectiveEnd.isBefore(anchorStart) || effectiveEnd.isBefore(rangeStart)) {
            return emptyList()
        }

        val maxOcc = config.maxOccurrences?.takeIf { it > 0 }

        if (template.recurrenceType == RecurrenceType.NONE) {
            val singleDate = config.startDate?.let(ScheduleDateHelper::parseIsoDate) ?: return emptyList()
            if (parsedEnd != null && singleDate.isAfter(parsedEnd)) return emptyList()
            return if (!singleDate.isBefore(rangeStart) && !singleDate.isAfter(effectiveEnd)) {
                listOf(singleDate)
            } else {
                emptyList()
            }
        }

        val collected = mutableListOf<LocalDate>()
        var totalEmittedFromAnchor = 0
        val interval = config.interval.coerceAtLeast(1)

        when (template.recurrenceType) {
            RecurrenceType.NONE -> Unit
            RecurrenceType.DAILY -> {
                var current = anchorStart
                while (!current.isAfter(effectiveEnd)) {
                    totalEmittedFromAnchor++
                    if (maxOcc != null && totalEmittedFromAnchor > maxOcc) break
                    if (!current.isBefore(rangeStart)) {
                        collected.add(current)
                        if (maxResults != null && collected.size >= maxResults) break
                    }
                    current = current.plusDays(interval.toLong())
                }
            }

            RecurrenceType.WEEKLY -> {
                val allowedDays = config.daysOfWeek
                    .filter { it in 1..7 }
                    .toSet()
                    .ifEmpty { setOf(anchorStart.dayOfWeek.value) }
                val sortedDays = allowedDays.sorted()

                var weekMonday = anchorStart.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val endMonday = effectiveEnd.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

                loop@ while (!weekMonday.isAfter(endMonday)) {
                    for (isoDay in sortedDays) {
                        val candidate = weekMonday.plusDays((isoDay - 1).toLong())
                        if (candidate.isBefore(anchorStart)) continue
                        if (candidate.isAfter(effectiveEnd)) break@loop

                        totalEmittedFromAnchor++
                        if (maxOcc != null && totalEmittedFromAnchor > maxOcc) break@loop
                        if (!candidate.isBefore(rangeStart)) {
                            collected.add(candidate)
                            if (maxResults != null && collected.size >= maxResults) break@loop
                        }
                    }
                    weekMonday = weekMonday.plusWeeks(interval.toLong())
                }
            }

            RecurrenceType.MONTHLY -> {
                val targetDay = (config.dayOfMonth ?: anchorStart.dayOfMonth).coerceIn(1, 31)
                var currentYm = YearMonth.from(anchorStart)
                val endYm = YearMonth.from(effectiveEnd)

                while (!currentYm.isAfter(endYm)) {
                    val candidate = resolveMonthlyDate(
                        ym = currentYm,
                        targetDay = targetDay,
                        lastDayOfMonth = config.lastDayOfMonth,
                        missingDayPolicy = config.missingDayPolicy,
                    )
                    if (candidate != null && !candidate.isBefore(anchorStart)) {
                        if (candidate.isAfter(effectiveEnd)) break
                        totalEmittedFromAnchor++
                        if (maxOcc != null && totalEmittedFromAnchor > maxOcc) break
                        if (!candidate.isBefore(rangeStart)) {
                            collected.add(candidate)
                            if (maxResults != null && collected.size >= maxResults) break
                        }
                    }
                    currentYm = currentYm.plusMonths(interval.toLong())
                }
            }

            RecurrenceType.YEARLY -> {
                val targetMonth = Month.of((config.monthOfYear ?: anchorStart.monthValue).coerceIn(1, 12))
                val targetDay = (config.dayOfMonth ?: anchorStart.dayOfMonth).coerceIn(1, 31)
                var currentYear = anchorStart.year
                val endYear = effectiveEnd.year

                while (currentYear <= endYear) {
                    val candidate = resolveYearlyDate(
                        year = currentYear,
                        month = targetMonth,
                        day = targetDay,
                        leapDayPolicy = config.yearlyLeapDayPolicy,
                    )
                    if (candidate != null && !candidate.isBefore(anchorStart)) {
                        if (candidate.isAfter(effectiveEnd)) break
                        totalEmittedFromAnchor++
                        if (maxOcc != null && totalEmittedFromAnchor > maxOcc) break
                        if (!candidate.isBefore(rangeStart)) {
                            collected.add(candidate)
                            if (maxResults != null && collected.size >= maxResults) break
                        }
                    }
                    currentYear += interval
                }
            }
        }

        return collected
    }

    override fun previewOccurrenceDates(
        template: TaskTemplate,
        fromDate: LocalDate,
        count: Int,
    ): List<LocalDate> {
        if (count <= 0) return emptyList()
        if (!template.isActive || template.archivedAt != null) return emptyList()

        val config = template.recurrenceConfiguration
        val anchorStart = resolveAnchorStartDate(template)
        val effectiveFrom = if (fromDate.isBefore(anchorStart)) anchorStart else fromDate
        val parsedEnd = config.endDate?.let(ScheduleDateHelper::parseIsoDate)
        if (parsedEnd != null && parsedEnd.isBefore(effectiveFrom)) return emptyList()

        // Cap lookahead safely so yearly/leap-year skip rules still find upcoming dates without unbounded loops.
        val maxLookaheadYears = when (template.recurrenceType) {
            RecurrenceType.YEARLY -> (config.interval.coerceAtLeast(1) * count * 4 + 16).coerceAtMost(200)
            RecurrenceType.MONTHLY -> ((config.interval.coerceAtLeast(1) * count) / 12 + 12).coerceAtMost(100)
            else -> 25
        }
        val lookaheadLimit = effectiveFrom.plusYears(maxLookaheadYears.toLong())
        val rangeEnd = if (parsedEnd != null && parsedEnd.isBefore(lookaheadLimit)) parsedEnd else lookaheadLimit

        return generateEligibleDates(
            template = template,
            rangeStart = effectiveFrom,
            rangeEnd = rangeEnd,
        ).take(count)
    }

    override fun generateOccurrencesForRange(
        template: TaskTemplate,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
        nowMillis: Long,
    ): List<TaskOccurrence> {
        val dates = generateEligibleDates(template, rangeStart, rangeEnd)
        return dates.map { date -> buildOccurrence(template, date, nowMillis) }
    }

    override fun generateOccurrencesForHorizon(
        template: TaskTemplate,
        fromDate: LocalDate,
        horizonDays: Int,
        nowMillis: Long,
    ): List<TaskOccurrence> {
        val safeHorizon = horizonDays.coerceAtLeast(1)
        val rangeEnd = fromDate.plusDays((safeHorizon - 1).toLong())
        return generateOccurrencesForRange(template, fromDate, rangeEnd, nowMillis)
    }

    override fun buildOccurrence(
        template: TaskTemplate,
        scheduledDate: LocalDate,
        nowMillis: Long,
    ): TaskOccurrence {
        val isoDate = scheduledDate.toString()
        val (startAt, endAt) = ScheduleDateHelper.resolveWindowEpochMillis(
            scheduledDate = scheduledDate,
            startTime = template.scheduledStartTime,
            endTime = template.scheduledEndTime,
            timezoneId = template.timezoneId,
        )
        val stableId = RecurrenceEngine.deterministicOccurrenceId(
            taskTemplateId = template.id,
            scheduledDate = isoDate,
            slotKey = RecurrenceEngine.PRIMARY_SLOT_KEY,
        )
        return TaskOccurrence(
            id = stableId,
            taskTemplateId = template.id,
            categoryId = template.categoryId,
            templateTitleSnapshot = template.title,
            measurementTypeSnapshot = template.measurementType,
            measurementTargetSnapshot = template.measurementTarget,
            measurementUnitSnapshot = template.measurementUnit,
            completionPolicySnapshot = template.completionPolicy,
            scheduledDate = isoDate,
            scheduledStartAt = startAt,
            scheduledEndAt = endAt,
            timezoneId = template.timezoneId,
            status = OccurrenceStatus.PENDING,
            isCarryOver = false,
            createdAt = nowMillis,
            updatedAt = nowMillis,
        )
    }

    override fun reconcileOccurrences(
        template: TaskTemplate,
        existingOccurrences: List<TaskOccurrence>,
        todayInTaskZone: LocalDate,
        horizonDays: Int,
        nowMillis: Long,
    ): OccurrenceReconciliationPlan {
        val safeHorizon = horizonDays.coerceAtLeast(1)
        val horizonEnd = todayInTaskZone.plusDays((safeHorizon - 1).toLong())

        val desiredDates: Set<LocalDate> = if (!template.isActive || template.archivedAt != null) {
            emptySet()
        } else {
            generateEligibleDates(template, todayInTaskZone, horizonEnd).toSet()
        }

        val toUpdate = mutableListOf<TaskOccurrence>()
        val existingPrimaryDates = mutableSetOf<String>()

        for (occ in existingOccurrences) {
            if (!occ.isCarryOver) {
                existingPrimaryDates.add(occ.scheduledDate)
            }
            if (!isMutableFutureOccurrence(occ, todayInTaskZone, nowMillis)) {
                continue
            }

            val occDate = ScheduleDateHelper.parseIsoDate(occ.scheduledDate)
            if (occDate == null || occDate !in desiredDates) {
                if (occ.status == OccurrenceStatus.PENDING) {
                    toUpdate.add(
                        occ.copy(
                            status = OccurrenceStatus.CANCELLED,
                            updatedAt = nowMillis,
                        ),
                    )
                }
            } else {
                val (newStartAt, newEndAt) = ScheduleDateHelper.resolveWindowEpochMillis(
                    scheduledDate = occDate,
                    startTime = template.scheduledStartTime,
                    endTime = template.scheduledEndTime,
                    timezoneId = template.timezoneId,
                )
                val reconciled = occ.copy(
                    categoryId = template.categoryId,
                    templateTitleSnapshot = template.title,
                    measurementTypeSnapshot = template.measurementType,
                    measurementTargetSnapshot = template.measurementTarget,
                    measurementUnitSnapshot = template.measurementUnit,
                    completionPolicySnapshot = template.completionPolicy,
                    scheduledStartAt = newStartAt,
                    scheduledEndAt = newEndAt,
                    timezoneId = template.timezoneId,
                    status = OccurrenceStatus.PENDING,
                    updatedAt = nowMillis,
                )
                if (reconciled.copy(updatedAt = occ.updatedAt) != occ) {
                    toUpdate.add(reconciled)
                }
            }
        }

        val toInsert = desiredDates
            .sorted()
            .filter { date -> date.toString() !in existingPrimaryDates }
            .map { date -> buildOccurrence(template, date, nowMillis) }

        return OccurrenceReconciliationPlan(
            toUpdate = toUpdate,
            toInsert = toInsert,
        )
    }

    private fun isMutableFutureOccurrence(
        occ: TaskOccurrence,
        todayInTaskZone: LocalDate,
        nowMillis: Long,
    ): Boolean {
        if (occ.isCarryOver) return false
        if (occ.actualStartedAt != null || occ.completedAt != null) return false
        if (occ.status != OccurrenceStatus.PENDING && occ.status != OccurrenceStatus.CANCELLED) {
            return false
        }
        val occDate = ScheduleDateHelper.parseIsoDate(occ.scheduledDate) ?: return false
        if (occDate.isBefore(todayInTaskZone)) return false
        if (occDate == todayInTaskZone) {
            val startAt = occ.scheduledStartAt
            if (startAt == null) {
                return occ.status == OccurrenceStatus.CANCELLED
            }
            if (startAt <= nowMillis) return false
        }
        return true
    }

    private fun resolveMonthlyDate(
        ym: YearMonth,
        targetDay: Int,
        lastDayOfMonth: Boolean,
        missingDayPolicy: MonthlyMissingDayPolicy,
    ): LocalDate? {
        if (lastDayOfMonth) return ym.atEndOfMonth()
        val length = ym.lengthOfMonth()
        return if (targetDay <= length) {
            ym.atDay(targetDay)
        } else {
            when (missingDayPolicy) {
                MonthlyMissingDayPolicy.CLAMP_TO_LAST_DAY -> ym.atEndOfMonth()
                MonthlyMissingDayPolicy.SKIP_MONTH -> null
            }
        }
    }

    private fun resolveYearlyDate(
        year: Int,
        month: Month,
        day: Int,
        leapDayPolicy: YearlyLeapDayPolicy,
    ): LocalDate? {
        val isLeap = Year.isLeap(year.toLong())
        if (month == Month.FEBRUARY && day == 29 && !isLeap) {
            return when (leapDayPolicy) {
                YearlyLeapDayPolicy.FEBRUARY_28 -> LocalDate.of(year, Month.FEBRUARY, 28)
                YearlyLeapDayPolicy.MARCH_1 -> LocalDate.of(year, Month.MARCH, 1)
                YearlyLeapDayPolicy.SKIP_YEAR -> null
            }
        }
        val maxDay = month.length(isLeap)
        return LocalDate.of(year, month, day.coerceAtMost(maxDay))
    }
}
