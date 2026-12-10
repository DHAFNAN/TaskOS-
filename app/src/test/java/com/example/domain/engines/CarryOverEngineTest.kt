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
}
