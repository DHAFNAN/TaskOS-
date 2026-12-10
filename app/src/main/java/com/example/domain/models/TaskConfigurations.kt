package com.example.domain.models

data class RecurrenceConfiguration(
    val interval: Int = 1,
    val daysOfWeek: Set<Int> = emptySet(), // ISO-8601: 1 (Monday) .. 7 (Sunday)
    val dayOfMonth: Int? = null, // 1..31
    val lastDayOfMonth: Boolean = false,
    val monthOfYear: Int? = null, // 1..12
    val startDate: String? = null, // ISO-8601 YYYY-MM-DD
    val endDate: String? = null, // ISO-8601 YYYY-MM-DD
    val maxOccurrences: Int? = null,
    val missingDayPolicy: MonthlyMissingDayPolicy = MonthlyMissingDayPolicy.CLAMP_TO_LAST_DAY,
    val yearlyLeapDayPolicy: YearlyLeapDayPolicy = YearlyLeapDayPolicy.FEBRUARY_28,
) : DomainModel

data class ScoringConfiguration(
    val onTimePoints: Int = 100,
    val lateCompletionPoints: Int = 60,
    val sameDayPoints: Int = 40,
    val missedPenaltyPoints: Int = 0,
) : DomainModel

data class ReminderPreferences(
    val remindersEnabled: Boolean = true,
    val defaultStartReminderMinutesBefore: Int = 15,
    val defaultDeadlineReminderMinutesBefore: Int = 30,
    val recurringReminderIntervalMinutes: Int? = null,
) : DomainModel

data class BackupPreferences(
    val passwordEncryptionEnabled: Boolean = false,
    val lastManualBackupUri: String? = null,
) : DomainModel

data class AutomaticBackupPreferences(
    val autoLocalBackupEnabled: Boolean = true,
    val localFrequencyDays: Int = 1,
    val autoDriveBackupEnabled: Boolean = false,
    val driveFrequencyDays: Int = 1,
    val retentionCount: Int = 7,
    val notifyOnFailure: Boolean = true,
) : DomainModel
