package com.example.domain.models

enum class TaskPriority {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL,
}

enum class MeasurementType {
    YES_NO,
    QUANTITY,
}

enum class CompletionPolicy {
    STRICT,
    PROPORTIONAL,
}

enum class RecurrenceType {
    NONE,
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
}

enum class MonthlyMissingDayPolicy {
    CLAMP_TO_LAST_DAY,
    SKIP_MONTH,
}

enum class YearlyLeapDayPolicy {
    FEBRUARY_28,
    MARCH_1,
    SKIP_YEAR,
}

enum class CarryOverOverride {
    INHERIT_GLOBAL,
    ENABLED,
    DISABLED,
}

enum class CarryOverDestinationPolicy {
    NEXT_DAY,
    NEXT_AVAILABLE_DAY,
}

enum class CarryOverDestinationOverride {
    INHERIT_GLOBAL,
    NEXT_DAY,
    NEXT_AVAILABLE_DAY,
}

enum class CompletionEventType {
    COMPLETED,
    UNDONE,
}

enum class OccurrenceStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    PARTIAL,
    MISSED,
    CARRIED_OVER,
    SKIPPED,
    CANCELLED,
}

enum class CompletionStatus {
    COMPLETED_ON_TIME,
    COMPLETED_LATE,
    COMPLETED_SAME_DAY,
    PARTIAL,
    MISSED,
}

enum class CompletionSource {
    USER_MANUAL,
    QUICK_ACTION,
    CARRY_OVER,
    SYSTEM_EXPIRY,
}

enum class PointTransactionType {
    TASK_COMPLETION,
    LATE_COMPLETION,
    MISSED_PENALTY,
    STREAK_BONUS,
    ACHIEVEMENT_BONUS,
    REVERSAL_ADJUSTMENT,
}

enum class GamificationScopeType {
    TASK,
    CATEGORY,
    OVERALL,
}

enum class BackupType {
    MANUAL,
    AUTOMATIC,
}

enum class BackupDestinationType {
    LOCAL_APP,
    LOCAL_SAF,
    GOOGLE_DRIVE,
}

enum class BackupStatus {
    IN_PROGRESS,
    SUCCESS,
    FAILED,
}
