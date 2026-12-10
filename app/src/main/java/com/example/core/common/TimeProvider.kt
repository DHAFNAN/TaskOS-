package com.example.core.common

import java.util.TimeZone

/**
 * Abstraction over system time and time zone so domain engines can enforce
 * consistent offline-event timestamp policies and deterministic unit tests.
 */
interface TimeProvider {
    fun currentTimeMillis(): Long
    fun currentTimeZoneId(): String
}

class SystemTimeProvider : TimeProvider {
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
    override fun currentTimeZoneId(): String = TimeZone.getDefault().id
}
