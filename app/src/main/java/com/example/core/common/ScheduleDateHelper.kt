package com.example.core.common

import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

object ScheduleDateHelper {

    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.US).withResolverStyle(ResolverStyle.STRICT)

    private val isoDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ISO_LOCAL_DATE.withResolverStyle(ResolverStyle.STRICT)

    private val timestampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm", Locale.getDefault())

    private val shortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())

    fun safeZoneId(timezoneId: String?): ZoneId {
        val cleaned = timezoneId?.trim().orEmpty()
        if (cleaned.isEmpty()) return ZoneId.systemDefault()
        return try {
            ZoneId.of(cleaned)
        } catch (_: DateTimeException) {
            ZoneOffset.UTC
        }
    }

    fun isValidTimezoneId(timezoneId: String): Boolean {
        val cleaned = timezoneId.trim()
        if (cleaned.isEmpty()) return false
        return try {
            ZoneId.of(cleaned)
            true
        } catch (_: DateTimeException) {
            false
        }
    }

    fun parseIsoDate(value: String): LocalDate? {
        val cleaned = value.trim()
        if (cleaned.isEmpty()) return null
        return try {
            LocalDate.parse(cleaned, isoDateFormatter)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun parseTime(value: String): LocalTime? {
        val cleaned = value.trim()
        if (cleaned.isEmpty()) return null
        return try {
            LocalTime.parse(cleaned, timeFormatter)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun todayLocalDate(nowMillis: Long, timezoneId: String): LocalDate =
        Instant.ofEpochMilli(nowMillis).atZone(safeZoneId(timezoneId)).toLocalDate()

    fun todayIsoDate(nowMillis: Long, timezoneId: String): String =
        todayLocalDate(nowMillis, timezoneId).toString()

    fun plusDaysIsoDate(isoDate: String, days: Long): String {
        val date = parseIsoDate(isoDate) ?: return isoDate
        return date.plusDays(days).toString()
    }

    fun formatTimestampDate(
        epochMillis: Long,
        timezoneId: String = ZoneId.systemDefault().id,
    ): String {
        val zoned = Instant.ofEpochMilli(epochMillis).atZone(safeZoneId(timezoneId))
        return timestampFormatter.format(zoned)
    }

    fun formatTimeOfDay(
        epochMillis: Long,
        timezoneId: String = ZoneId.systemDefault().id,
    ): String {
        val zoned = Instant.ofEpochMilli(epochMillis).atZone(safeZoneId(timezoneId))
        return timeFormatter.format(zoned)
    }

    fun formatPreviewDate(date: LocalDate): String = shortDateFormatter.format(date)

    fun isValidTime(value: String): Boolean = parseTime(value) != null

    fun isValidIsoDate(value: String): Boolean = parseIsoDate(value) != null

    fun isOvernightWindow(startTime: String?, endTime: String?): Boolean {
        if (startTime.isNullOrBlank() || endTime.isNullOrBlank()) return false
        val start = parseTime(startTime) ?: return false
        val end = parseTime(endTime) ?: return false
        return end.isBefore(start)
    }

    /**
     * Resolves a local date + HH:mm time in [zoneId] with deterministic DST semantics:
     * - During spring-forward gaps (nonexistent local time), java.time shifts forward by the gap duration.
     * - During fall-back overlaps (ambiguous local time), java.time selects the earlier offset.
     */
    fun resolveZonedDateTime(
        date: LocalDate,
        time: LocalTime,
        zoneId: ZoneId,
    ): ZonedDateTime = LocalDateTime.of(date, time).atZone(zoneId).withEarlierOffsetAtOverlap()

    fun resolveWindowEpochMillis(
        scheduledDate: String,
        startTime: String?,
        endTime: String?,
        timezoneId: String,
    ): Pair<Long?, Long?> {
        val date = parseIsoDate(scheduledDate) ?: return null to null
        return resolveWindowEpochMillis(
            scheduledDate = date,
            startTime = startTime,
            endTime = endTime,
            timezoneId = timezoneId,
        )
    }

    fun resolveWindowEpochMillis(
        scheduledDate: LocalDate,
        startTime: String?,
        endTime: String?,
        timezoneId: String,
    ): Pair<Long?, Long?> {
        val zone = safeZoneId(timezoneId)
        val parsedStart = startTime?.let(::parseTime)
        val parsedEnd = endTime?.let(::parseTime)
        val overnight = parsedStart != null && parsedEnd != null && parsedEnd.isBefore(parsedStart)

        val startZoned = parsedStart?.let { resolveZonedDateTime(scheduledDate, it, zone) }
        val endDate = if (overnight) scheduledDate.plusDays(1) else scheduledDate
        val rawEndZoned = parsedEnd?.let { resolveZonedDateTime(endDate, it, zone) }

        val adjustedEndZoned = if (startZoned != null && rawEndZoned != null &&
            rawEndZoned.toInstant().isBefore(startZoned.toInstant())
        ) {
            // Only possible if both start and end fall around a DST spring-forward gap on the same day.
            val wallDuration = Duration.between(parsedStart, parsedEnd)
            startZoned.plus(if (wallDuration.isNegative) Duration.ZERO else wallDuration)
        } else {
            rawEndZoned
        }

        return startZoned?.toInstant()?.toEpochMilli() to adjustedEndZoned?.toInstant()?.toEpochMilli()
    }
}
