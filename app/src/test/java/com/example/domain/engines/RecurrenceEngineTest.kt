package com.example.domain.engines

import com.example.core.common.ScheduleDateHelper
import com.example.domain.models.MonthlyMissingDayPolicy
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.RecurrenceConfiguration
import com.example.domain.models.RecurrenceType
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskTemplate
import com.example.domain.models.YearlyLeapDayPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class RecurrenceEngineTest {

    private val engine = DefaultRecurrenceEngine()

    private fun sampleTemplate(
        id: String = "tpl-1",
        recurrenceType: RecurrenceType = RecurrenceType.DAILY,
        config: RecurrenceConfiguration = RecurrenceConfiguration(),
        startTime: String? = "09:00",
        endTime: String? = "10:00",
        timezoneId: String = "UTC",
        createdAt: Long = Instant.parse("2026-01-01T00:00:00Z").toEpochMilli(),
        isActive: Boolean = true,
        archivedAt: Long? = null,
    ): TaskTemplate = TaskTemplate(
        id = id,
        categoryId = "cat-1",
        title = "Sample Task",
        scheduledStartTime = startTime,
        scheduledEndTime = endTime,
        timezoneId = timezoneId,
        recurrenceType = recurrenceType,
        recurrenceConfiguration = config,
        isActive = isActive,
        createdAt = createdAt,
        updatedAt = createdAt,
        archivedAt = archivedAt,
    )

    @Test
    fun `one-time NONE rule respects optional startDate`() {
        val noDate = sampleTemplate(recurrenceType = RecurrenceType.NONE)
        assertTrue(
            engine.generateEligibleDates(
                noDate,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 31),
            ).isEmpty(),
        )

        val singleDate = sampleTemplate(
            recurrenceType = RecurrenceType.NONE,
            config = RecurrenceConfiguration(startDate = "2026-01-15"),
        )
        assertEquals(
            listOf(LocalDate.of(2026, 1, 15)),
            engine.generateEligibleDates(
                singleDate,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 31),
            ),
        )
    }

    @Test
    fun `daily recurrence handles interval, endDate, and global maxOccurrences across rolling windows`() {
        val tpl = sampleTemplate(
            recurrenceType = RecurrenceType.DAILY,
            config = RecurrenceConfiguration(
                interval = 2,
                startDate = "2026-01-01",
                maxOccurrences = 4, // 2026-01-01, 01-03, 01-05, 01-07
            ),
        )

        // Rolling window starting at 01-04 must only emit #3 (01-05) and #4 (01-07), NOT 4 more
        val dates = engine.generateEligibleDates(
            tpl,
            LocalDate.of(2026, 1, 4),
            LocalDate.of(2026, 2, 1),
        )
        assertEquals(
            listOf(LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 7)),
            dates,
        )

        val boundedByEndDate = sampleTemplate(
            recurrenceType = RecurrenceType.DAILY,
            config = RecurrenceConfiguration(
                interval = 1,
                startDate = "2026-01-10",
                endDate = "2026-01-12",
            ),
        )
        assertEquals(
            listOf(
                LocalDate.of(2026, 1, 10),
                LocalDate.of(2026, 1, 11),
                LocalDate.of(2026, 1, 12),
            ),
            engine.generateEligibleDates(
                boundedByEndDate,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 31),
            ),
        )
    }

    @Test
    fun `weekly recurrence handles selected weekdays, interval across year boundary, and anchor weekday`() {
        // 2025-12-24 is Wednesday; selected Mon(1), Wed(3), Fri(5) with interval = 2 weeks
        val tpl = sampleTemplate(
            recurrenceType = RecurrenceType.WEEKLY,
            config = RecurrenceConfiguration(
                interval = 2,
                daysOfWeek = setOf(1, 3, 5),
                startDate = "2025-12-24",
            ),
        )

        val dates = engine.generateEligibleDates(
            tpl,
            LocalDate.of(2025, 12, 24),
            LocalDate.of(2026, 1, 18),
        )
        assertEquals(
            listOf(
                LocalDate.of(2025, 12, 24), // Wed (week 0)
                LocalDate.of(2025, 12, 26), // Fri (week 0)
                LocalDate.of(2026, 1, 5),   // Mon (week 2 across year boundary)
                LocalDate.of(2026, 1, 7),   // Wed (week 2)
                LocalDate.of(2026, 1, 9),   // Fri (week 2)
            ),
            dates,
        )
    }

    @Test
    fun `monthly recurrence handles clamping, skipping missing days, and last day of month`() {
        // Day 31 with CLAMP_TO_LAST_DAY across leap year 2024 vs non-leap 2025
        val clamped = sampleTemplate(
            recurrenceType = RecurrenceType.MONTHLY,
            config = RecurrenceConfiguration(
                interval = 1,
                dayOfMonth = 31,
                startDate = "2024-01-31",
                missingDayPolicy = MonthlyMissingDayPolicy.CLAMP_TO_LAST_DAY,
            ),
        )
        assertEquals(
            listOf(
                LocalDate.of(2024, 1, 31),
                LocalDate.of(2024, 2, 29),
                LocalDate.of(2024, 3, 31),
                LocalDate.of(2024, 4, 30),
            ),
            engine.generateEligibleDates(
                clamped,
                LocalDate.of(2024, 1, 1),
                LocalDate.of(2024, 4, 30),
            ),
        )

        // Day 31 with SKIP_MONTH skips Feb and Apr
        val skipped = sampleTemplate(
            recurrenceType = RecurrenceType.MONTHLY,
            config = RecurrenceConfiguration(
                interval = 1,
                dayOfMonth = 31,
                startDate = "2025-01-31",
                missingDayPolicy = MonthlyMissingDayPolicy.SKIP_MONTH,
            ),
        )
        assertEquals(
            listOf(
                LocalDate.of(2025, 1, 31),
                LocalDate.of(2025, 3, 31),
                LocalDate.of(2025, 5, 31),
            ),
            engine.generateEligibleDates(
                skipped,
                LocalDate.of(2025, 1, 1),
                LocalDate.of(2025, 5, 31),
            ),
        )

        // lastDayOfMonth = true across non-leap Feb -> Mar -> Apr
        val lastDay = sampleTemplate(
            recurrenceType = RecurrenceType.MONTHLY,
            config = RecurrenceConfiguration(
                interval = 1,
                lastDayOfMonth = true,
                startDate = "2025-01-10",
            ),
        )
        assertEquals(
            listOf(
                LocalDate.of(2025, 1, 31),
                LocalDate.of(2025, 2, 28),
                LocalDate.of(2025, 3, 31),
                LocalDate.of(2025, 4, 30),
            ),
            engine.generateEligibleDates(
                lastDay,
                LocalDate.of(2025, 1, 1),
                LocalDate.of(2025, 4, 30),
            ),
        )
    }

    @Test
    fun `yearly recurrence handles Feb 29 leap year policies`() {
        val feb28Policy = sampleTemplate(
            recurrenceType = RecurrenceType.YEARLY,
            config = RecurrenceConfiguration(
                monthOfYear = 2,
                dayOfMonth = 29,
                startDate = "2024-02-29",
                yearlyLeapDayPolicy = YearlyLeapDayPolicy.FEBRUARY_28,
            ),
        )
        assertEquals(
            listOf(
                LocalDate.of(2024, 2, 29),
                LocalDate.of(2025, 2, 28),
                LocalDate.of(2026, 2, 28),
                LocalDate.of(2027, 2, 28),
                LocalDate.of(2028, 2, 29),
            ),
            engine.previewOccurrenceDates(feb28Policy, LocalDate.of(2024, 2, 29), count = 5),
        )

        val mar1Policy = feb28Policy.copy(
            recurrenceConfiguration = feb28Policy.recurrenceConfiguration.copy(
                yearlyLeapDayPolicy = YearlyLeapDayPolicy.MARCH_1,
            ),
        )
        assertEquals(
            listOf(
                LocalDate.of(2024, 2, 29),
                LocalDate.of(2025, 3, 1),
                LocalDate.of(2026, 3, 1),
                LocalDate.of(2027, 3, 1),
                LocalDate.of(2028, 2, 29),
            ),
            engine.previewOccurrenceDates(mar1Policy, LocalDate.of(2024, 2, 29), count = 5),
        )

        val skipPolicy = feb28Policy.copy(
            recurrenceConfiguration = feb28Policy.recurrenceConfiguration.copy(
                yearlyLeapDayPolicy = YearlyLeapDayPolicy.SKIP_YEAR,
            ),
        )
        assertEquals(
            listOf(
                LocalDate.of(2024, 2, 29),
                LocalDate.of(2028, 2, 29),
                LocalDate.of(2032, 2, 29),
            ),
            engine.previewOccurrenceDates(skipPolicy, LocalDate.of(2024, 2, 29), count = 3),
        )
    }

    @Test
    fun `timezone, overnight window, and DST spring-forward and fall-back resolve deterministically`() {
        // Overnight schedule in Asia/Tokyo: 23:00 on 2026-06-10 -> 01:30 on 2026-06-11
        val tokyoTpl = sampleTemplate(
            startTime = "23:00",
            endTime = "01:30",
            timezoneId = "Asia/Tokyo",
            config = RecurrenceConfiguration(startDate = "2026-06-10"),
        )
        val occ = engine.buildOccurrence(tokyoTpl, LocalDate.of(2026, 6, 10), 1_000L)
        val tokyoZone = ZoneId.of("Asia/Tokyo")
        assertEquals("2026-06-10", occ.scheduledDate)
        assertEquals(
            LocalDate.of(2026, 6, 10).atTime(23, 0).atZone(tokyoZone).toInstant().toEpochMilli(),
            occ.scheduledStartAt,
        )
        assertEquals(
            LocalDate.of(2026, 6, 11).atTime(1, 30).atZone(tokyoZone).toInstant().toEpochMilli(),
            occ.scheduledEndAt,
        )
        assertTrue((occ.scheduledEndAt ?: 0L) > (occ.scheduledStartAt ?: 0L))

        // DST Spring-forward gap in America/New_York: 2026-03-08 skips 02:00..02:59 -> 02:30 shifts to 03:30 EDT (-04:00)
        val (gapStart, gapEnd) = ScheduleDateHelper.resolveWindowEpochMillis(
            scheduledDate = LocalDate.of(2026, 3, 8),
            startTime = "02:30",
            endTime = "03:15",
            timezoneId = "America/New_York",
        )
        val nyZone = ZoneId.of("America/New_York")
        val expectedShiftedStart = LocalDate.of(2026, 3, 8).atTime(3, 30).atZone(nyZone).toInstant().toEpochMilli()
        assertEquals(expectedShiftedStart, gapStart)
        assertTrue((gapEnd ?: 0L) >= (gapStart ?: 0L))

        // DST Fall-back overlap in America/New_York: 2026-11-01 repeats 01:00..01:59 -> selects earlier offset (-04:00)
        val (overlapStart, _) = ScheduleDateHelper.resolveWindowEpochMillis(
            scheduledDate = LocalDate.of(2026, 11, 1),
            startTime = "01:30",
            endTime = "02:30",
            timezoneId = "America/New_York",
        )
        val expectedEarlierOverlap = Instant.parse("2026-11-01T05:30:00Z").toEpochMilli() // 01:30 EDT (-04:00)
        assertEquals(expectedEarlierOverlap, overlapStart)
    }

    @Test
    fun `deterministic occurrence IDs are stable and reconciliation protects completed and past rows`() {
        val idA1 = RecurrenceEngine.deterministicOccurrenceId("tpl-1", "2026-03-01")
        val idA2 = RecurrenceEngine.deterministicOccurrenceId("tpl-1", "2026-03-01")
        val idB = RecurrenceEngine.deterministicOccurrenceId("tpl-1", "2026-03-02")
        assertEquals(idA1, idA2)
        assertNotEquals(idA1, idB)

        val today = LocalDate.of(2026, 3, 10)
        val nowMillis = today.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

        // Updated template only allows Mon(1) and Fri(5); 2026-03-10 is Tuesday, 2026-03-11 is Wednesday, 2026-03-13 is Friday
        val updatedTpl = sampleTemplate(
            recurrenceType = RecurrenceType.WEEKLY,
            config = RecurrenceConfiguration(
                interval = 1,
                daysOfWeek = setOf(1, 5),
                startDate = "2026-03-01",
            ),
            startTime = "18:00",
            endTime = "19:00",
        )

        val pastCompleted = TaskOccurrence(
            id = "past-completed",
            taskTemplateId = updatedTpl.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "Old Title",
            measurementTypeSnapshot = updatedTpl.measurementType,
            scheduledDate = "2026-03-09",
            timezoneId = "UTC",
            status = OccurrenceStatus.COMPLETED,
            completedAt = nowMillis - 86_400_000L,
            createdAt = 100L,
            updatedAt = 100L,
        )
        val futureCompleted = TaskOccurrence(
            id = "future-completed",
            taskTemplateId = updatedTpl.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "Early Completed",
            measurementTypeSnapshot = updatedTpl.measurementType,
            scheduledDate = "2026-03-11", // Wed (removed in new rule, but already COMPLETED!)
            timezoneId = "UTC",
            status = OccurrenceStatus.COMPLETED,
            completedAt = nowMillis,
            createdAt = 100L,
            updatedAt = 100L,
        )
        val futureWedPending = TaskOccurrence(
            id = "future-wed-pending",
            taskTemplateId = updatedTpl.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "Old Title",
            measurementTypeSnapshot = updatedTpl.measurementType,
            scheduledDate = "2026-03-18", // Wed -> should be CANCELLED
            timezoneId = "UTC",
            status = OccurrenceStatus.PENDING,
            createdAt = 100L,
            updatedAt = 100L,
        )
        val futureFriPending = TaskOccurrence(
            id = "future-fri-pending",
            taskTemplateId = updatedTpl.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "Old Title",
            measurementTypeSnapshot = updatedTpl.measurementType,
            scheduledDate = "2026-03-13", // Fri -> still eligible, snapshot & time updated
            timezoneId = "UTC",
            status = OccurrenceStatus.PENDING,
            createdAt = 100L,
            updatedAt = 100L,
        )

        val plan = engine.reconcileOccurrences(
            template = updatedTpl,
            existingOccurrences = listOf(pastCompleted, futureCompleted, futureWedPending, futureFriPending),
            todayInTaskZone = today,
            horizonDays = 14,
            nowMillis = nowMillis,
        )

        val updatedById = plan.toUpdate.associateBy { it.id }
        assertTrue("pastCompleted must not be touched", !updatedById.containsKey("past-completed"))
        assertTrue("futureCompleted must not be touched", !updatedById.containsKey("future-completed"))
        assertEquals(OccurrenceStatus.CANCELLED, updatedById["future-wed-pending"]?.status)
        assertEquals(OccurrenceStatus.PENDING, updatedById["future-fri-pending"]?.status)
        assertEquals("Sample Task", updatedById["future-fri-pending"]?.templateTitleSnapshot)
        // New Mon/Fri occurrences (2026-03-16 Mon, 2026-03-20 Fri, 2026-03-23 Mon) inserted without duplicating 03-13
        val insertedDates = plan.toInsert.map { it.scheduledDate }
        assertTrue("2026-03-13" !in insertedDates)
        assertEquals(listOf("2026-03-16", "2026-03-20", "2026-03-23"), insertedDates)
    }

    @Test
    fun `reconciliation reactivates same-day untimed CANCELLED row while preserving same-day untimed PENDING snapshot`() {
        val today = LocalDate.of(2026, 4, 1)
        val nowMillis = today.atTime(14, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val tpl = sampleTemplate(
            recurrenceType = RecurrenceType.DAILY,
            startTime = null,
            endTime = null,
            config = RecurrenceConfiguration(startDate = "2026-04-01"),
        )

        val sameDayPending = TaskOccurrence(
            id = "same-day-pending",
            taskTemplateId = tpl.id,
            categoryId = "cat-1",
            templateTitleSnapshot = "Original Snapshot",
            measurementTypeSnapshot = tpl.measurementType,
            scheduledDate = "2026-04-01",
            timezoneId = "UTC",
            status = OccurrenceStatus.PENDING,
            createdAt = 100L,
            updatedAt = 100L,
        )
        val pendingPlan = engine.reconcileOccurrences(
            template = tpl,
            existingOccurrences = listOf(sameDayPending),
            todayInTaskZone = today,
            horizonDays = 1,
            nowMillis = nowMillis,
        )
        assertTrue("Same-day untimed PENDING snapshot must stay untouched", pendingPlan.toUpdate.isEmpty())

        val sameDayCancelled = sameDayPending.copy(
            id = "same-day-cancelled",
            status = OccurrenceStatus.CANCELLED,
        )
        val cancelledPlan = engine.reconcileOccurrences(
            template = tpl,
            existingOccurrences = listOf(sameDayCancelled),
            todayInTaskZone = today,
            horizonDays = 1,
            nowMillis = nowMillis,
        )
        assertEquals(1, cancelledPlan.toUpdate.size)
        assertEquals(OccurrenceStatus.PENDING, cancelledPlan.toUpdate.single().status)
    }
}
