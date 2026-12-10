package com.example.core.common

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object ScheduleDateHelper {

    private val timeRegex = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$")
    private val dateRegex = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")

    fun todayIsoDate(nowMillis: Long, timezoneId: String): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone(timezoneId)
        }
        return formatter.format(Date(nowMillis))
    }

    fun formatTimestampDate(epochMillis: Long, timezoneId: String = TimeZone.getDefault().id): String {
        val formatter = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone(timezoneId)
        }
        return formatter.format(Date(epochMillis))
    }

    fun isValidTime(value: String): Boolean = timeRegex.matches(value.trim())

    fun isValidIsoDate(value: String): Boolean {
        val match = dateRegex.matchEntire(value.trim()) ?: return false
        val year = match.groupValues[1].toIntOrNull() ?: return false
        val month = match.groupValues[2].toIntOrNull() ?: return false
        val day = match.groupValues[3].toIntOrNull() ?: return false
        return try {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                isLenient = false
                set(year, month - 1, day, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis
            true
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    fun isOvernightWindow(startTime: String?, endTime: String?): Boolean {
        if (startTime.isNullOrBlank() || endTime.isNullOrBlank()) return false
        if (!isValidTime(startTime) || !isValidTime(endTime)) return false
        return endTime.trim() < startTime.trim()
    }

    fun resolveWindowEpochMillis(
        scheduledDate: String,
        startTime: String?,
        endTime: String?,
        timezoneId: String,
    ): Pair<Long?, Long?> {
        if (!isValidIsoDate(scheduledDate)) return null to null
        val tz = TimeZone.getTimeZone(timezoneId)

        val startMillis = startTime?.takeIf { isValidTime(it) }?.let {
            toEpochMillis(scheduledDate, it, tz, addDays = 0)
        }
        val endMillis = endTime?.takeIf { isValidTime(it) }?.let {
            val addDays = if (isOvernightWindow(startTime, endTime)) 1 else 0
            toEpochMillis(scheduledDate, it, tz, addDays = addDays)
        }
        return startMillis to endMillis
    }

    private fun toEpochMillis(
        isoDate: String,
        hhMm: String,
        timeZone: TimeZone,
        addDays: Int,
    ): Long {
        val dateParts = isoDate.trim().split("-")
        val timeParts = hhMm.trim().split(":")
        val cal = Calendar.getInstance(timeZone).apply {
            isLenient = false
            set(
                dateParts[0].toInt(),
                dateParts[1].toInt() - 1,
                dateParts[2].toInt(),
                timeParts[0].toInt(),
                timeParts[1].toInt(),
                0,
            )
            set(Calendar.MILLISECOND, 0)
            if (addDays != 0) {
                add(Calendar.DAY_OF_MONTH, addDays)
            }
        }
        return cal.timeInMillis
    }
}
