package com.example.domain.engines

import com.example.domain.models.CarryOverDestinationOverride
import com.example.domain.models.CarryOverDestinationPolicy
import com.example.domain.models.CarryOverOverride
import com.example.domain.models.MonthlyMissingDayPolicy
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.RecurrenceConfiguration
import com.example.domain.models.RecurrenceType
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskTemplate
import com.example.domain.models.UserSettings
import com.example.domain.models.YearlyLeapDayPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CarryOverEngineTest {

    private val engine = DefaultCarryOverEngine()

    private val sampleSettings = UserSettings(
        id = "default",
        defaultTimezone = "UTC",
        globalCarryOverEnabled = true,
        globalCarryOverExpirationHours = 24,
        createdAt = 1000L,
        updatedAt = 1000L,
    )

    private fun sampleTemplate(
        id: String = "tpl-1",
        carryOverOverride: CarryOverOverride = CarryOverOverride.INHERIT_GLOBAL,
        carryOverExpirationHours: Int? = null,
    ): TaskTemplate = TaskTemplate(
        id = id,
        categoryId = "cat-1",
        title = "CarryOver Task",
        scheduledStartTime = "09:00",
        scheduledEndTime = "10:00",
        timezoneId = "UTC",
        recurrenceType = RecurrenceType.DAILY,
        recurrenceConfiguration = RecurrenceConfiguration(startDate = "2026-03-01"),
        carryOverOverride = carryOverOverride,
        carryOverExpirationHours = carryOverExpirationHours,
        isActive = true,
        createdAt = 1000L,
        updatedAt = 1000L,
    )

    @Test
    fun `carry-over engine respects global enabled settings and generates idempotent carry-over occurrence`() {
        val template = sampleTemplate()
        val nowMillis = LocalDate.of(2026, 3, 10).atStartOfDay().toEpochSecond(java.time.ZoneOffset.UTC) * 1000L
        val yesterdayOccurrence = TaskOccurrence(
            id = "occ-yesterday",
            taskTemplateId = template.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "CarryOver Task",
            measurementTypeSnapshot = template.measurementType,
            scheduledDate = "2026-03-09",
            timezoneId = "UTC",
            status = OccurrenceStatus.PENDING,
            createdAt = nowMillis - 3600_000L,
            updatedAt = nowMillis - 3600_000L,
        )

        val plan = engine.processCarryOver(
            template = template,
            existingOccurrences = listOf(yesterdayOccurrence),
            userSettings = sampleSettings,
            todayInTaskZone = LocalDate.of(2026, 3, 10),
            nowMillis = nowMillis,
        )

        assertEquals(1, plan.updatedSourceOccurrences.size)
        assertEquals(OccurrenceStatus.CARRIED_OVER, plan.updatedSourceOccurrences.single().status)
        assertEquals(1, plan.newCarryOverOccurrences.size)
        val newOcc = plan.newCarryOverOccurrences.single()
        assertEquals("2026-03-10", newOcc.scheduledDate)
        assertTrue(newOcc.isCarryOver)
        assertEquals("occ-yesterday", newOcc.originalOccurrenceId)
    }

    @Test
    fun `carry-over engine respects explicit disabled override`() {
        val template = sampleTemplate(carryOverOverride = CarryOverOverride.DISABLED)
        val nowMillis = LocalDate.of(2026, 3, 10).atStartOfDay().toEpochSecond(java.time.ZoneOffset.UTC) * 1000L
        val yesterdayOccurrence = TaskOccurrence(
            id = "occ-yesterday",
            taskTemplateId = template.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "CarryOver Task",
            measurementTypeSnapshot = template.measurementType,
            scheduledDate = "2026-03-09",
            timezoneId = "UTC",
            status = OccurrenceStatus.PENDING,
            createdAt = nowMillis - 3600_000L,
            updatedAt = nowMillis - 3600_000L,
        )

        val plan = engine.processCarryOver(
            template = template,
            existingOccurrences = listOf(yesterdayOccurrence),
            userSettings = sampleSettings,
            todayInTaskZone = LocalDate.of(2026, 3, 10),
            nowMillis = nowMillis,
        )

        assertTrue(plan.updatedSourceOccurrences.isEmpty())
        assertTrue(plan.newCarryOverOccurrences.isEmpty())
    }

    @Test
    fun `partial occurrence carries over with preserved progress, started timestamp, and partial status`() {
        val template = sampleTemplate()
        val nowMillis = LocalDate.of(2026, 3, 10).atStartOfDay().toEpochSecond(java.time.ZoneOffset.UTC) * 1000L
        val partialOccurrence = TaskOccurrence(
            id = "occ-partial",
            taskTemplateId = template.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "CarryOver Task",
            measurementTypeSnapshot = com.example.domain.models.MeasurementType.QUANTITY,
            measurementTargetSnapshot = 10.0,
            measurementUnitSnapshot = "km",
            measurementValue = 4.5,
            scheduledDate = "2026-03-09",
            timezoneId = "UTC",
            status = OccurrenceStatus.PARTIAL,
            actualStartedAt = nowMillis - 12 * 3_600_000L,
            createdAt = nowMillis - 24 * 3_600_000L,
            updatedAt = nowMillis - 10 * 3_600_000L,
        )

        val plan = engine.processCarryOver(
            template = template,
            existingOccurrences = listOf(partialOccurrence),
            userSettings = sampleSettings,
            todayInTaskZone = LocalDate.of(2026, 3, 10),
            nowMillis = nowMillis,
        )

        assertEquals(1, plan.updatedSourceOccurrences.size)
        assertEquals(OccurrenceStatus.CARRIED_OVER, plan.updatedSourceOccurrences.single().status)
        assertEquals(1, plan.newCarryOverOccurrences.size)
        val carried = plan.newCarryOverOccurrences.single()
        assertEquals(OccurrenceStatus.PARTIAL, carried.status)
        assertEquals(4.5, carried.measurementValue ?: 0.0, 0.001)
        assertEquals(partialOccurrence.actualStartedAt, carried.actualStartedAt)
        assertTrue((carried.carryOverExpiresAt ?: 0L) > nowMillis)
    }

    @Test
    fun `timed occurrence respects expiration window relative to scheduledEndAt`() {
        val template = sampleTemplate(carryOverExpirationHours = 24)
        val occStart = java.time.Instant.parse("2026-03-09T09:00:00Z").toEpochMilli()
        val occEnd = java.time.Instant.parse("2026-03-09T10:00:00Z").toEpochMilli()
        val timedOccurrence = TaskOccurrence(
            id = "occ-timed",
            taskTemplateId = template.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "CarryOver Task",
            measurementTypeSnapshot = template.measurementType,
            scheduledDate = "2026-03-09",
            scheduledStartAt = occStart,
            scheduledEndAt = occEnd,
            timezoneId = "UTC",
            status = OccurrenceStatus.PENDING,
            createdAt = occStart - 7 * 86_400_000L, // generated 7 days ago via 30-day horizon
            updatedAt = occStart - 7 * 86_400_000L,
        )

        // At 2026-03-10T08:00:00Z (22h after scheduledEndAt): within 24h window -> carries over
        val beforeExpiryNow = java.time.Instant.parse("2026-03-10T08:00:00Z").toEpochMilli()
        val validPlan = engine.processCarryOver(
            template = template,
            existingOccurrences = listOf(timedOccurrence),
            userSettings = sampleSettings,
            todayInTaskZone = LocalDate.of(2026, 3, 10),
            nowMillis = beforeExpiryNow,
        )
        assertEquals(1, validPlan.newCarryOverOccurrences.size)

        // At 2026-03-10T11:00:00Z (25h after scheduledEndAt): expired -> skipped
        val afterExpiryNow = java.time.Instant.parse("2026-03-10T11:00:00Z").toEpochMilli()
        val expiredPlan = engine.processCarryOver(
            template = template,
            existingOccurrences = listOf(timedOccurrence),
            userSettings = sampleSettings,
            todayInTaskZone = LocalDate.of(2026, 3, 10),
            nowMillis = afterExpiryNow,
        )
        assertTrue(expiredPlan.newCarryOverOccurrences.isEmpty())
    }

    @Test
    fun `overnight occurrence is not carried over before its scheduledEndAt finishes`() {
        val template = sampleTemplate().copy(
            scheduledStartTime = "22:00",
            scheduledEndTime = "06:00",
        )
        val occStart = java.time.Instant.parse("2026-03-09T22:00:00Z").toEpochMilli()
        val occEnd = java.time.Instant.parse("2026-03-10T06:00:00Z").toEpochMilli()
        val overnightOccurrence = TaskOccurrence(
            id = "occ-overnight",
            taskTemplateId = template.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "Overnight Task",
            measurementTypeSnapshot = template.measurementType,
            scheduledDate = "2026-03-09",
            scheduledStartAt = occStart,
            scheduledEndAt = occEnd,
            timezoneId = "UTC",
            status = OccurrenceStatus.IN_PROGRESS,
            createdAt = occStart - 3600_000L,
            updatedAt = occStart - 3600_000L,
        )

        // At 02:00 UTC on 2026-03-10: still inside 22:00-06:00 window
        val stillActivePlan = engine.processCarryOver(
            template = template,
            existingOccurrences = listOf(overnightOccurrence),
            userSettings = sampleSettings,
            todayInTaskZone = LocalDate.of(2026, 3, 10),
            nowMillis = java.time.Instant.parse("2026-03-10T02:00:00Z").toEpochMilli(),
        )
        assertTrue(stillActivePlan.newCarryOverOccurrences.isEmpty())

        // At 07:00 UTC on 2026-03-10: window has ended, eligible to carry over
        val finishedPlan = engine.processCarryOver(
            template = template,
            existingOccurrences = listOf(overnightOccurrence),
            userSettings = sampleSettings,
            todayInTaskZone = LocalDate.of(2026, 3, 10),
            nowMillis = java.time.Instant.parse("2026-03-10T07:00:00Z").toEpochMilli(),
        )
        assertEquals(1, finishedPlan.newCarryOverOccurrences.size)
    }

    @Test
    fun `explicit ENABLED override carries over even when global carry-over is disabled`() {
        val template = sampleTemplate(carryOverOverride = CarryOverOverride.ENABLED)
        val disabledGlobalSettings = sampleSettings.copy(globalCarryOverEnabled = false)
        val nowMillis = java.time.Instant.parse("2026-03-10T08:00:00Z").toEpochMilli()
        val yesterdayOccurrence = TaskOccurrence(
            id = "occ-override-enabled",
            taskTemplateId = template.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "CarryOver Task",
            measurementTypeSnapshot = template.measurementType,
            scheduledDate = "2026-03-09",
            timezoneId = "UTC",
            status = OccurrenceStatus.PENDING,
            createdAt = nowMillis - 36_000_000L,
            updatedAt = nowMillis - 36_000_000L,
        )

        val plan = engine.processCarryOver(
            template = template,
            existingOccurrences = listOf(yesterdayOccurrence),
            userSettings = disabledGlobalSettings,
            todayInTaskZone = LocalDate.of(2026, 3, 10),
            nowMillis = nowMillis,
        )

        assertEquals(1, plan.newCarryOverOccurrences.size)
        assertEquals("2026-03-10", plan.newCarryOverOccurrences.single().scheduledDate)
    }

    @Test
    fun `timezone boundary uses task local date for carry-over evaluation`() {
        val template = sampleTemplate().copy(timezoneId = "Asia/Tokyo")
        // 2026-03-09T16:00:00Z is 2026-03-10T01:00:00+09:00 in Tokyo
        val nowMillis = java.time.Instant.parse("2026-03-09T16:00:00Z").toEpochMilli()
        val tokyoYesterday = TaskOccurrence(
            id = "occ-tokyo",
            taskTemplateId = template.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "Tokyo Task",
            measurementTypeSnapshot = template.measurementType,
            scheduledDate = "2026-03-09",
            timezoneId = "Asia/Tokyo",
            status = OccurrenceStatus.PENDING,
            createdAt = nowMillis - 36_000_000L,
            updatedAt = nowMillis - 36_000_000L,
        )

        val plan = engine.processCarryOver(
            template = template,
            existingOccurrences = listOf(tokyoYesterday),
            userSettings = sampleSettings,
            todayInTaskZone = LocalDate.of(2026, 3, 10),
            nowMillis = nowMillis,
        )

        assertEquals(1, plan.newCarryOverOccurrences.size)
        assertEquals("2026-03-10", plan.newCarryOverOccurrences.single().scheduledDate)
        assertEquals("Asia/Tokyo", plan.newCarryOverOccurrences.single().timezoneId)
    }

    @Test
    fun `NEXT_AVAILABLE_DAY carries weekly Mon-Wed-Fri task from Monday to Wednesday skipping Tuesday`() {
        val template = sampleTemplate(
            carryOverOverride = CarryOverOverride.INHERIT_GLOBAL,
        ).copy(
            recurrenceType = RecurrenceType.WEEKLY,
            recurrenceConfiguration = RecurrenceConfiguration(
                interval = 1,
                daysOfWeek = setOf(1, 3, 5), // Mon, Wed, Fri
                startDate = "2026-03-02",
            ),
            carryOverDestinationOverride = CarryOverDestinationOverride.NEXT_AVAILABLE_DAY,
        )
        val settings = sampleSettings.copy(
            globalCarryOverExpirationHours = 72,
            globalCarryOverDestinationPolicy = CarryOverDestinationPolicy.NEXT_DAY,
        )
        val mondayMillis = java.time.Instant.parse("2026-03-09T12:00:00Z").toEpochMilli()
        val tuesdayNow = java.time.Instant.parse("2026-03-10T08:00:00Z").toEpochMilli()
        val mondayOcc = TaskOccurrence(
            id = "occ-mon",
            taskTemplateId = template.id,
            categoryId = "cat-1",
            templateTitleSnapshot = template.title,
            measurementTypeSnapshot = template.measurementType,
            scheduledDate = "2026-03-09",
            timezoneId = "UTC",
            status = OccurrenceStatus.PENDING,
            createdAt = mondayMillis,
            updatedAt = mondayMillis,
        )

        val plan = engine.processCarryOver(
            template = template,
            existingOccurrences = listOf(mondayOcc),
            userSettings = settings,
            todayInTaskZone = LocalDate.of(2026, 3, 10),
            nowMillis = tuesdayNow,
        )

        assertEquals(1, plan.updatedSourceOccurrences.size)
        assertEquals(OccurrenceStatus.CARRIED_OVER, plan.updatedSourceOccurrences.single().status)
        assertEquals(1, plan.newCarryOverOccurrences.size)
        val carried = plan.newCarryOverOccurrences.single()
        assertEquals("2026-03-11", carried.scheduledDate) // Wednesday, NOT Tuesday 2026-03-10
        assertEquals("occ-mon", carried.originalOccurrenceId)
        assertTrue(carried.isCarryOver)
    }

    @Test
    fun `global NEXT_AVAILABLE_DAY respects per-task NEXT_DAY override and eligibility separation`() {
        val globalNextAvailable = sampleSettings.copy(
            globalCarryOverEnabled = true,
            globalCarryOverExpirationHours = 96,
            globalCarryOverDestinationPolicy = CarryOverDestinationPolicy.NEXT_AVAILABLE_DAY,
        )

        // Task 1 inherits global NEXT_AVAILABLE_DAY with daily interval = 3 (Mar 9 -> Mar 12)
        val inheritTemplate = sampleTemplate(id = "tpl-inherit").copy(
            recurrenceType = RecurrenceType.DAILY,
            recurrenceConfiguration = RecurrenceConfiguration(interval = 3, startDate = "2026-03-09"),
            carryOverDestinationOverride = CarryOverDestinationOverride.INHERIT_GLOBAL,
        )
        // Task 2 overrides destination to NEXT_DAY (Mar 9 -> Mar 10 even though recurrence is Mon/Fri)
        val nextDayOverrideTemplate = sampleTemplate(id = "tpl-next-day").copy(
            recurrenceType = RecurrenceType.WEEKLY,
            recurrenceConfiguration = RecurrenceConfiguration(daysOfWeek = setOf(1, 5), startDate = "2026-03-09"),
            carryOverDestinationOverride = CarryOverDestinationOverride.NEXT_DAY,
        )
        // Task 3 disables carry-over eligibility while setting destination override -> must NOT carry over
        val disabledEligibilityTemplate = sampleTemplate(
            id = "tpl-disabled",
            carryOverOverride = CarryOverOverride.DISABLED,
        ).copy(
            carryOverDestinationOverride = CarryOverDestinationOverride.NEXT_AVAILABLE_DAY,
        )

        val now = java.time.Instant.parse("2026-03-10T09:00:00Z").toEpochMilli()
        fun makeOcc(id: String, tpl: TaskTemplate) = TaskOccurrence(
            id = id,
            taskTemplateId = tpl.id,
            categoryId = tpl.categoryId,
            templateTitleSnapshot = tpl.title,
            measurementTypeSnapshot = tpl.measurementType,
            scheduledDate = "2026-03-09",
            timezoneId = "UTC",
            status = OccurrenceStatus.PENDING,
            createdAt = now - 86_400_000L,
            updatedAt = now - 86_400_000L,
        )

        val inheritPlan = engine.processCarryOver(
            inheritTemplate,
            listOf(makeOcc("occ-inh", inheritTemplate)),
            globalNextAvailable,
            LocalDate.of(2026, 3, 10),
            now,
        )
        assertEquals("2026-03-12", inheritPlan.newCarryOverOccurrences.single().scheduledDate)

        val overridePlan = engine.processCarryOver(
            nextDayOverrideTemplate,
            listOf(makeOcc("occ-ovr", nextDayOverrideTemplate)),
            globalNextAvailable,
            LocalDate.of(2026, 3, 10),
            now,
        )
        assertEquals("2026-03-10", overridePlan.newCarryOverOccurrences.single().scheduledDate)

        val disabledPlan = engine.processCarryOver(
            disabledEligibilityTemplate,
            listOf(makeOcc("occ-dis", disabledEligibilityTemplate)),
            globalNextAvailable,
            LocalDate.of(2026, 3, 10),
            now,
        )
        assertTrue(disabledPlan.updatedSourceOccurrences.isEmpty())
        assertTrue(disabledPlan.newCarryOverOccurrences.isEmpty())
    }

    @Test
    fun `NEXT_AVAILABLE_DAY handles monthly SKIP_MONTH, yearly Feb 29 SKIP_YEAR, and NONE fallback`() {
        val longWindowSettings = sampleSettings.copy(
            globalCarryOverExpirationHours = 24 * 365 * 5,
            globalCarryOverDestinationPolicy = CarryOverDestinationPolicy.NEXT_AVAILABLE_DAY,
        )

        // Monthly day 31 with SKIP_MONTH: Jan 31 -> skips Feb -> Mar 31
        val monthlySkipTemplate = sampleTemplate(id = "tpl-m-skip").copy(
            recurrenceType = RecurrenceType.MONTHLY,
            recurrenceConfiguration = RecurrenceConfiguration(
                interval = 1,
                dayOfMonth = 31,
                missingDayPolicy = MonthlyMissingDayPolicy.SKIP_MONTH,
                startDate = "2026-01-31",
            ),
        )
        val janOcc = TaskOccurrence(
            id = "occ-jan31",
            taskTemplateId = monthlySkipTemplate.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "Monthly 31",
            measurementTypeSnapshot = monthlySkipTemplate.measurementType,
            scheduledDate = "2026-01-31",
            timezoneId = "UTC",
            status = OccurrenceStatus.PENDING,
            createdAt = 1000L,
            updatedAt = 1000L,
        )
        val monthlyPlan = engine.processCarryOver(
            monthlySkipTemplate,
            listOf(janOcc),
            longWindowSettings,
            LocalDate.of(2026, 2, 1),
            java.time.Instant.parse("2026-02-01T08:00:00Z").toEpochMilli(),
        )
        assertEquals("2026-03-31", monthlyPlan.newCarryOverOccurrences.single().scheduledDate)

        // Yearly Feb 29 with SKIP_YEAR: 2024-02-29 -> 2028-02-29
        val yearlyLeapTemplate = sampleTemplate(id = "tpl-y-leap").copy(
            recurrenceType = RecurrenceType.YEARLY,
            recurrenceConfiguration = RecurrenceConfiguration(
                interval = 1,
                monthOfYear = 2,
                dayOfMonth = 29,
                yearlyLeapDayPolicy = YearlyLeapDayPolicy.SKIP_YEAR,
                startDate = "2024-02-29",
            ),
        )
        val leapOcc = TaskOccurrence(
            id = "occ-leap",
            taskTemplateId = yearlyLeapTemplate.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "Leap Task",
            measurementTypeSnapshot = yearlyLeapTemplate.measurementType,
            scheduledDate = "2024-02-29",
            timezoneId = "UTC",
            status = OccurrenceStatus.PENDING,
            createdAt = 1000L,
            updatedAt = 1000L,
        )
        val leapPlan = engine.processCarryOver(
            yearlyLeapTemplate,
            listOf(leapOcc),
            longWindowSettings,
            LocalDate.of(2024, 3, 1),
            java.time.Instant.parse("2024-03-01T08:00:00Z").toEpochMilli(),
        )
        assertEquals("2028-02-29", leapPlan.newCarryOverOccurrences.single().scheduledDate)

        // One-time task (RecurrenceType.NONE) falls back cleanly to sourceDate.plusDays(1)
        val oneTimeTemplate = sampleTemplate(id = "tpl-none").copy(
            recurrenceType = RecurrenceType.NONE,
            recurrenceConfiguration = RecurrenceConfiguration(startDate = "2026-03-09"),
        )
        val noneOcc = TaskOccurrence(
            id = "occ-none",
            taskTemplateId = oneTimeTemplate.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "One Time",
            measurementTypeSnapshot = oneTimeTemplate.measurementType,
            scheduledDate = "2026-03-09",
            timezoneId = "UTC",
            status = OccurrenceStatus.PENDING,
            createdAt = 1000L,
            updatedAt = 1000L,
        )
        val nonePlan = engine.processCarryOver(
            oneTimeTemplate,
            listOf(noneOcc),
            sampleSettings.copy(globalCarryOverDestinationPolicy = CarryOverDestinationPolicy.NEXT_AVAILABLE_DAY),
            LocalDate.of(2026, 3, 10),
            java.time.Instant.parse("2026-03-10T08:00:00Z").toEpochMilli(),
        )
        assertEquals("2026-03-10", nonePlan.newCarryOverOccurrences.single().scheduledDate)
    }

    @Test
    fun `NEXT_AVAILABLE_DAY defers safely when endDate or maxOccurrences or bounded horizon has no eligible date`() {
        val settings = sampleSettings.copy(
            globalCarryOverExpirationHours = 96,
            globalCarryOverDestinationPolicy = CarryOverDestinationPolicy.NEXT_AVAILABLE_DAY,
        )
        val boundedTemplate = sampleTemplate(id = "tpl-bounded").copy(
            recurrenceType = RecurrenceType.DAILY,
            recurrenceConfiguration = RecurrenceConfiguration(
                interval = 1,
                startDate = "2026-03-08",
                endDate = "2026-03-09",
                maxOccurrences = 2,
            ),
        )
        val finalOcc = TaskOccurrence(
            id = "occ-final",
            taskTemplateId = boundedTemplate.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "Final",
            measurementTypeSnapshot = boundedTemplate.measurementType,
            scheduledDate = "2026-03-09",
            timezoneId = "UTC",
            status = OccurrenceStatus.PENDING,
            createdAt = 1000L,
            updatedAt = 1000L,
        )

        val endReachedPlan = engine.processCarryOver(
            boundedTemplate,
            listOf(finalOcc),
            settings,
            LocalDate.of(2026, 3, 10),
            java.time.Instant.parse("2026-03-10T08:00:00Z").toEpochMilli(),
        )
        assertTrue(endReachedPlan.updatedSourceOccurrences.isEmpty())
        assertTrue(endReachedPlan.newCarryOverOccurrences.isEmpty())

        // Short search horizon (e.g., 2 days) when next recurrence is 7 days away -> defers safely
        val shortHorizonEngine = DefaultCarryOverEngine(maxNextAvailableSearchDays = 2L)
        val weeklyTemplate = sampleTemplate(id = "tpl-w-short").copy(
            recurrenceType = RecurrenceType.WEEKLY,
            recurrenceConfiguration = RecurrenceConfiguration(daysOfWeek = setOf(1), startDate = "2026-03-09"),
        )
        val shortHorizonPlan = shortHorizonEngine.processCarryOver(
            weeklyTemplate,
            listOf(finalOcc.copy(taskTemplateId = weeklyTemplate.id)),
            settings,
            LocalDate.of(2026, 3, 10),
            java.time.Instant.parse("2026-03-10T08:00:00Z").toEpochMilli(),
        )
        assertTrue(shortHorizonPlan.updatedSourceOccurrences.isEmpty())
        assertTrue(shortHorizonPlan.newCarryOverOccurrences.isEmpty())
    }

    @Test
    fun `carried-over occurrence coexists with existing PRIMARY occurrence on destination date and handles DST transition`() {
        val template = sampleTemplate(id = "tpl-coexist").copy(
            timezoneId = "America/Los_Angeles",
            scheduledStartTime = "09:00",
            scheduledEndTime = "10:00",
            recurrenceType = RecurrenceType.WEEKLY,
            recurrenceConfiguration = RecurrenceConfiguration(daysOfWeek = setOf(6, 7), startDate = "2026-03-07"),
            carryOverDestinationOverride = CarryOverDestinationOverride.NEXT_AVAILABLE_DAY,
        )
        val saturdayOcc = TaskOccurrence(
            id = "occ-sat",
            taskTemplateId = template.id,
            categoryId = "cat-1",
            templateTitleSnapshot = template.title,
            measurementTypeSnapshot = template.measurementType,
            scheduledDate = "2026-03-07",
            timezoneId = "America/Los_Angeles",
            status = OccurrenceStatus.PENDING,
            createdAt = 1000L,
            updatedAt = 1000L,
        )
        // Sunday 2026-03-08 (US spring-forward DST day) already has a PRIMARY occurrence
        val sundayPrimary = TaskOccurrence(
            id = "occ-sun-primary",
            taskTemplateId = template.id,
            categoryId = "cat-1",
            templateTitleSnapshot = template.title,
            measurementTypeSnapshot = template.measurementType,
            scheduledDate = "2026-03-08",
            timezoneId = "America/Los_Angeles",
            status = OccurrenceStatus.PENDING,
            isCarryOver = false,
            createdAt = 1000L,
            updatedAt = 1000L,
        )

        val now = java.time.Instant.parse("2026-03-08T16:00:00Z").toEpochMilli() // 09:00 PDT on 2026-03-08
        val plan = engine.processCarryOver(
            template = template,
            existingOccurrences = listOf(saturdayOcc, sundayPrimary),
            userSettings = sampleSettings,
            todayInTaskZone = LocalDate.of(2026, 3, 8),
            nowMillis = now,
        )

        assertEquals(1, plan.newCarryOverOccurrences.size)
        val carried = plan.newCarryOverOccurrences.single()
        assertEquals("2026-03-08", carried.scheduledDate)
        assertEquals("CARRYOVER_occ-sat", carried.occurrenceSlotKey)
        assertEquals("PRIMARY", sundayPrimary.occurrenceSlotKey)
        assertTrue(carried.id != sundayPrimary.id)
        // Verify 09:00 PDT (-07:00) on 2026-03-08 = 16:00Z
        assertEquals(java.time.Instant.parse("2026-03-08T16:00:00Z").toEpochMilli(), carried.scheduledStartAt)
        assertEquals(java.time.Instant.parse("2026-03-08T17:00:00Z").toEpochMilli(), carried.scheduledEndAt)

        // Running again with all occurrences present yields 0 duplicates
        val secondPlan = engine.processCarryOver(
            template = template,
            existingOccurrences = listOf(plan.updatedSourceOccurrences.single(), sundayPrimary, carried),
            userSettings = sampleSettings,
            todayInTaskZone = LocalDate.of(2026, 3, 8),
            nowMillis = now,
        )
        assertTrue(secondPlan.newCarryOverOccurrences.isEmpty())
        assertTrue(secondPlan.updatedSourceOccurrences.isEmpty())
    }
}

