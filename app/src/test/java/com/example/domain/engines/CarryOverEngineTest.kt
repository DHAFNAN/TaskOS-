package com.example.domain.engines

import com.example.domain.models.CarryOverOverride
import com.example.domain.models.OccurrenceStatus
import com.example.domain.models.RecurrenceConfiguration
import com.example.domain.models.RecurrenceType
import com.example.domain.models.TaskOccurrence
import com.example.domain.models.TaskTemplate
import com.example.domain.models.UserSettings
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
}

