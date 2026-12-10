package com.example.core.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Abstraction over system time and time zone so domain engines can enforce
 * consistent offline-event timestamp policies and deterministic unit tests.
 */
interface TimeProvider {
    fun currentTimeMillis(): Long
    fun currentTimeZoneId(): String

    fun currentZoneId(): ZoneId = ScheduleDateHelper.safeZoneId(currentTimeZoneId())

    fun currentLocalDate(zoneId: ZoneId = currentZoneId()): LocalDate =
        Instant.ofEpochMilli(currentTimeMillis()).atZone(zoneId).toLocalDate()
}

class SystemTimeProvider : TimeProvider {
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
    override fun currentTimeZoneId(): String = ZoneId.systemDefault().id
}
